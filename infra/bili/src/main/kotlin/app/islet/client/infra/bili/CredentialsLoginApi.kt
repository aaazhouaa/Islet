package app.islet.client.infra.bili

import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import org.json.JSONObject
import app.islet.client.core.domain.CredentialsLoginResult
import app.islet.client.core.domain.CredentialsOutcome
import app.islet.client.core.model.user.GeetestResult
import app.islet.client.core.domain.PasswordLoginRepository
import app.islet.client.core.domain.SmsLoginRepository
import app.islet.client.core.model.user.GeetestChallenge
import app.islet.client.core.model.user.PasswordLoginKey
import app.islet.client.core.model.user.RiskPhoneVerify
import app.islet.client.core.model.user.SmsSendTicket
import app.islet.client.infra.bili.BILI_APP_KEY as APP_KEY
import app.islet.client.infra.bili.BILI_APP_SEC as APP_SEC
import app.islet.client.infra.bili.BILI_PASSPORT as PASSPORT
import app.islet.client.infra.bili.biliMd5 as md5
import app.islet.client.infra.bili.mapper.s as js

/**
 * 账号密码 / 短信验证码登录（App 端，android_hd 客户端身份，与扫码登录一致）。
 * 接口契约参照上游社区客户端的实测实现，参数字段不猜。
 */

private const val CHANNEL = "master"
// 设备伪装值：登录接口只校验字段存在与签名，写死即可。
private const val DEVICE_NAME = "vivo"
private const val DEVICE_PLATFORM = "Android14vivo"

/** RSA 公钥加密，密码登录的 password/dt 与短信登录的 dt 都用它。 */
internal fun biliRsaEncrypt(publicKeyPem: String, plain: String): String {
    val body = publicKeyPem
        .replace("-----BEGIN PUBLIC KEY-----", "")
        .replace("-----END PUBLIC KEY-----", "")
        .replace("\\s".toRegex(), "")
    val key = KeyFactory.getInstance("RSA")
        .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(body)))
    val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    return Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
}

internal fun biliRandomString(length: Int): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    val random = SecureRandom()
    return buildString { repeat(length) { append(chars[random.nextInt(chars.length)]) } }
}

internal fun biliLoginSessionId(buvid: String, timestampMs: Long): String = md5(buvid + timestampMs.toString())

/** 与 PiliPlus 一致的 37 位设备 buvid：XY + md5 三个位置字符 + 32 位大写 md5。 */
internal fun formatBiliDeviceBuvid(md5Hex: String): String =
    "XY${md5Hex[2]}${md5Hex[12]}${md5Hex[22]}$md5Hex".uppercase()

internal fun generateBiliDeviceBuvid(): String =
    formatBiliDeviceBuvid(md5(java.util.UUID.randomUUID().toString() + System.nanoTime()))

/**
 * HD 凭证登录请求头：与 PiliPlus 的 LoginHttp.headers 叠加拦截器 baseHeaders 后的实际线上请求头对齐。
 * 注意 PiliPlus 拦截器会把 app-key 覆盖成 android64，并补上 referer/env/x-bili-aurora-zone。
 */
internal fun hdLoginHeaders(deviceBuvid: String): Map<String, String> = mapOf(
    "User-Agent" to HdClientIdentity.userAgent,
    "app-key" to "android64",
    "env" to "prod",
    "buvid" to deviceBuvid,
    "x-bili-trace-id" to BILI_APP_TRACE_ID,
    "x-bili-aurora-zone" to "sh001",
    "referer" to "https://www.bilibili.com",
    "Content-Type" to "application/x-www-form-urlencoded; charset=utf-8",
)

/** 登录接口通用 POST：参数先做 appkey 签名再放表单；风控接口默认沿用原请求头，账号密码/短信登录传 hdLoginHeaders。 */
private suspend fun BiliApiContext.loginPost(
    path: String,
    params: MutableMap<String, String>,
    headers: Map<String, String> = emptyMap(),
): JSONObject {
    appSigner.sign(params, APP_KEY, APP_SEC, null)
    return withContext(Dispatchers.IO) {
        val builder = okhttp3.Request.Builder()
            .url("$PASSPORT$path")
            .header("User-Agent", HdClientIdentity.userAgent)
            .header("app-key", HdClientIdentity.mobiApp)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .post(
                okhttp3.FormBody.Builder().apply {
                    params.forEach { (key, value) -> add(key, value) }
                }.build(),
            )
        headers.forEach { (key, value) -> builder.header(key, value) }
        http.await(builder.build()).use { response -> loginResponse(path, response) }
    }
}

/**
 * 登录/风控接口通用 GET。
 *
 * safecenter 的几个查询接口（如 user/info）只接受 GET，用 POST 会回 `text/plain` 的
 * `Method Not Allowed`；参数放查询串，不签名（与官方客户端一致）。
 */
private suspend fun BiliApiContext.loginGet(path: String, params: Map<String, String>): JSONObject {
    val base = ("$PASSPORT$path").toHttpUrlOrNull() ?: throw BiliException(-1, "登录服务地址无效")
    val url = base.newBuilder().apply {
        params.forEach { (key, value) -> addQueryParameter(key, value) }
    }.build()
    return withContext(Dispatchers.IO) {
        val request = okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", HdClientIdentity.userAgent)
            .header("app-key", HdClientIdentity.mobiApp)
            .get()
            .build()
        http.await(request).use { response -> loginResponse(path, response) }
    }
}

/**
 * 登录接口的响应收口。
 *
 * Passport 在方法不允许时会回 `text/plain` 的 `Method Not Allowed`（GET 调 oauth2/login 就是这样），
 * 直接交给 JSONObject 会把 org.json 的英文异常原样显示在登录页上，所以这里先判状态码与可解析性。
 */
private fun BiliApiContext.loginResponse(path: String, response: okhttp3.Response): JSONObject {
    val code = response.code
    val body = response.body?.string().orEmpty()
    if (!response.isSuccessful) {
        log("API", "login fail path=$path http=$code body=${body.take(160)}")
        throw BiliException(code, "登录服务暂不可用（HTTP $code），请稍后重试")
    }
    return try {
        JSONObject(body)
    } catch (e: Exception) {
        log("API", "login non-json path=$path http=$code body=${body.take(160)}")
        throw BiliException(-1, "登录服务返回了异常数据（HTTP $code），请稍后重试")
    }
}

// --------------------------------------------------------------- web/key

/** web/key 必须是 GET：POST 会返回纯文本提示，导致 cannot be converted to JSONObject。 */
internal suspend fun BiliApiContext.loginWebKey(): PasswordLoginKey = withContext(Dispatchers.IO) {
    val request = okhttp3.Request.Builder()
        .url("$PASSPORT/x/passport-login/web/key")
        .header("User-Agent", HdClientIdentity.userAgent)
        .header("app-key", HdClientIdentity.mobiApp)
        .get()
        .build()
    val root = http.await(request).use { response ->
        loginResponse("/x/passport-login/web/key", response)
    }
    val data = root.optJSONObject("data") ?: throw BiliException(root.optInt("code", -1), root.optString("message"))
    PasswordLoginKey(hash = data.js("hash"), publicKey = data.js("key"))
}

// --------------------------------------------------------------- 极验挑战解析

private const val RECAPTCHA_TYPE_GEETEST4 = "geetest4"

/**
 * 校验并封装极验挑战：v4 只要求 gt（captchaId）与 token，不依赖 challenge；
 * v3 要求 gt、challenge、token 三者齐全。
 */
internal fun buildGeetestChallenge(
    gt: String,
    challenge: String,
    token: String,
    recaptchaType: String,
): GeetestChallenge? {
    val type = recaptchaType.ifBlank { "geetest" }
    if (gt.isBlank() || token.isBlank()) return null
    if (type != RECAPTCHA_TYPE_GEETEST4 && challenge.isBlank()) return null
    return GeetestChallenge(geeGt = gt, geeChallenge = challenge, recaptchaToken = token, recaptchaType = type)
}

private fun geetestFromRecaptchaUrl(url: String): GeetestChallenge? {
    if (url.isBlank()) return null
    val parsed = url.toHttpUrlOrNull() ?: return null
    return buildGeetestChallenge(
        gt = parsed.queryParameter("gee_gt").orEmpty(),
        challenge = parsed.queryParameter("gee_challenge").orEmpty(),
        token = parsed.queryParameter("recaptcha_token").orEmpty(),
        recaptchaType = parsed.queryParameter("recaptcha_type").orEmpty(),
    )
}

/** 从响应或 recaptcha_url 里解析极验参数（保留 recaptcha_type）；解析不到时走 captcha/pre 兜底。 */
private suspend fun BiliApiContext.resolveGeetestChallenge(root: JSONObject): GeetestChallenge? {
    val data = root.optJSONObject("data")
    val url = data?.js("url")?.takeIf { it.isNotBlank() } ?: data?.js("recaptcha_url").orEmpty()
    geetestFromRecaptchaUrl(url)?.let { return it }
    val pre = loginPost("/x/safecenter/captcha/pre", mutableMapOf())
    val preData = pre.optJSONObject("data") ?: return null
    return buildGeetestChallenge(
        gt = preData.js("gee_gt"),
        challenge = preData.js("gee_challenge"),
        token = preData.js("recaptcha_token"),
        recaptchaType = preData.js("recaptcha_type"),
    )
}

/**
 * 极验参数转成请求字段：未做验证时整体省略、空值不写（与 PiliPlus 一致，避免显式空 token 参与风控判定）；
 * v4 在 passport-login 下用 lot_number 等无前缀字段，在 safecenter 下用 gee_ 前缀（与 PiliPlus 一致）。
 */
internal fun geetestParams(
    geetest: GeetestResult?,
    safecenterV4: Boolean = false,
): Map<String, String> {
    if (geetest == null) return emptyMap()
    val params = mutableMapOf<String, String>()
    val isV4 = geetest.lotNumber.isNotBlank()
    if (geetest.challenge.isNotBlank() && !(safecenterV4 && isV4)) {
        params["gee_challenge"] = geetest.challenge
    }
    if (isV4) {
        val prefix = if (safecenterV4) "gee_" else ""
        params["${prefix}lot_number"] = geetest.lotNumber
        params["${prefix}captcha_output"] = geetest.captchaOutput
        params["${prefix}pass_token"] = geetest.passToken
        params["${prefix}gen_time"] = geetest.genTime
    } else {
        if (geetest.validate.isNotBlank()) params["gee_validate"] = geetest.validate
        if (geetest.seccode.isNotBlank()) params["gee_seccode"] = geetest.seccode
    }
    if (geetest.token.isNotBlank()) params["recaptcha_token"] = geetest.token
    return params
}

// --------------------------------------------------------------- 密码登录

internal suspend fun BiliApiContext.passwordLogin(
    username: String,
    password: String,
    geetest: GeetestResult?,
): CredentialsOutcome<CredentialsLoginResult> = credentialsOutcome {
    ensureBuvid()
    val deviceBuvid = cookieJar.deviceBuvid
    val key = loginWebKey()
    val deviceId = biliRandomString(32)
    val params = mutableMapOf(
        "bili_local_id" to deviceId,
        "build" to HdClientIdentity.build.toString(),
        "buvid" to deviceBuvid,
        "c_locale" to "zh_CN",
        "channel" to CHANNEL,
        "device" to "phone",
        "device_id" to deviceId,
        "device_name" to DEVICE_NAME,
        "device_platform" to DEVICE_PLATFORM,
        "disable_rcmd" to "0",
        "dt" to biliRsaEncrypt(key.publicKey, biliRandomString(16)),
        "from_pv" to "main.homepage.avatar-nologin.all.click",
        "from_url" to "bilibili://pegasus/promo",
        "local_id" to deviceBuvid,
        "mobi_app" to HdClientIdentity.mobiApp,
        "password" to biliRsaEncrypt(key.publicKey, key.hash + password),
        "permission" to "ALL",
        "platform" to "android",
        "s_locale" to "zh_CN",
        "statistics" to BILI_HD_STATISTICS,
        "username" to username,
    )
    params.putAll(geetestParams(geetest))
    handleLoginResponse(loginPost("/x/passport-login/oauth2/login", params, hdLoginHeaders(deviceBuvid)))
}

// --------------------------------------------------------------- 短信登录

/** /x/passport-login/sms/send 表单参数：与 PiliPlus sendSmsCode 对齐。 */
internal fun smsSendParams(
    cid: Int,
    tel: String,
    deviceBuvid: String,
    timestampMs: Long,
    geetest: GeetestResult?,
): MutableMap<String, String> {
    val params = mutableMapOf(
        "build" to HdClientIdentity.build.toString(),
        "buvid" to deviceBuvid,
        "c_locale" to "zh_CN",
        "channel" to CHANNEL,
        "cid" to cid.toString(),
        "disable_rcmd" to "0",
        "local_id" to deviceBuvid,
        "login_session_id" to biliLoginSessionId(deviceBuvid, timestampMs),
        "mobi_app" to HdClientIdentity.mobiApp,
        "platform" to "android",
        "s_locale" to "zh_CN",
        "statistics" to BILI_HD_STATISTICS,
        "tel" to tel,
    )
    params.putAll(geetestParams(geetest))
    return params
}

internal suspend fun BiliApiContext.smsSend(
    cid: Int,
    tel: String,
    geetest: GeetestResult?,
): CredentialsOutcome<SmsSendTicket> = credentialsOutcome {
    // sms/send 直连 http 不走网关的 beforeRequest，登出清空 Cookie 后必须先把 buvid3/b_nut Cookie 补齐。
    ensureBuvid()
    val deviceBuvid = cookieJar.deviceBuvid
    val params = smsSendParams(cid, tel, deviceBuvid, System.currentTimeMillis(), geetest)
    val root = loginPost("/x/passport-login/sms/send", params, hdLoginHeaders(deviceBuvid))
    when {
        root.optInt("code", -1) == 0 && root.optJSONObject("data")?.js("recaptcha_url").isNullOrBlank() -> {
            val captchaKey = root.optJSONObject("data")?.js("captcha_key").orEmpty()
            if (captchaKey.isBlank()) CredentialsOutcome.Failure("发送成功但未返回验证凭据")
            else CredentialsOutcome.Success(SmsSendTicket(captchaKey))
        }
        // code=0 但带 recaptcha_url，或 -105：要求极验后重发
        root.optInt("code", -1) == 0 || root.optInt("code", -1) == -105 ->
            resolveGeetestChallenge(root)?.let { CredentialsOutcome.NeedGeetest(it) }
                ?: CredentialsOutcome.Failure("获取人机验证参数失败，请改用扫码登录")
        else -> CredentialsOutcome.Failure(root.optString("message").ifBlank { "发送验证码失败" })
    }
}

internal suspend fun BiliApiContext.smsLogin(
    cid: Int,
    tel: String,
    code: String,
    captchaKey: String,
): CredentialsOutcome<CredentialsLoginResult> = credentialsOutcome {
    ensureBuvid()
    val deviceBuvid = cookieJar.deviceBuvid
    val key = loginWebKey()
    val deviceId = biliRandomString(32)
    val params = mutableMapOf(
        "bili_local_id" to deviceId,
        "build" to HdClientIdentity.build.toString(),
        "buvid" to deviceBuvid,
        "c_locale" to "zh_CN",
        "captcha_key" to captchaKey,
        "channel" to CHANNEL,
        "cid" to cid.toString(),
        "code" to code,
        "device" to "phone",
        "device_id" to deviceId,
        "device_name" to DEVICE_NAME,
        "device_platform" to DEVICE_PLATFORM,
        "disable_rcmd" to "0",
        "dt" to biliRsaEncrypt(key.publicKey, biliRandomString(16)),
        "from_pv" to "main.my-information.my-login.0.click",
        "from_url" to "bilibili://user_center/mine",
        "local_id" to deviceBuvid,
        "mobi_app" to HdClientIdentity.mobiApp,
        "platform" to "android",
        "s_locale" to "zh_CN",
        "statistics" to BILI_HD_STATISTICS,
        "tel" to tel,
    )
    handleLoginResponse(loginPost("/x/passport-login/login/sms", params, hdLoginHeaders(deviceBuvid)))
}

// --------------------------------------------------------------- 风控兑底链（密码登录 status=2/3）

internal suspend fun BiliApiContext.riskSendSms(
    info: RiskPhoneVerify,
    geetest: GeetestResult?,
): CredentialsOutcome<SmsSendTicket> = credentialsOutcome {
    val params = mutableMapOf(
        "disable_rcmd" to "0",
        "sms_type" to "loginTelCheck",
        "tmp_code" to info.tmpCode,
    )
    params.putAll(geetestParams(geetest, safecenterV4 = true))
    val root = loginPost("/x/safecenter/common/sms/send", params)
    val code = root.optInt("code", -1)
    // -105 是服务端要求先过极验（消息常写“验证码错误”），不能当成发送失败。
    if (code == -105) {
        return@credentialsOutcome resolveGeetestChallenge(root)
            ?.let { CredentialsOutcome.NeedGeetest(it) }
            ?: CredentialsOutcome.Failure("发送验证码需要人机验证，但获取极验参数失败，请改用扫码登录")
    }
    if (code != 0) {
        return@credentialsOutcome CredentialsOutcome.Failure(
            "发送短信失败($code) ${root.optString("message")}",
        )
    }
    val captchaKey = root.optJSONObject("data")?.js("captcha_key").orEmpty()
    if (captchaKey.isBlank()) CredentialsOutcome.Failure("发送短信成功但未返回验证凭据")
    else CredentialsOutcome.Success(SmsSendTicket(captchaKey))
}

internal suspend fun BiliApiContext.riskVerifyPhone(
    info: RiskPhoneVerify,
    code: String,
): CredentialsOutcome<CredentialsLoginResult> = credentialsOutcome {
    val verify = loginPost(
        "/x/safecenter/login/tel/verify",
        mutableMapOf(
            "type" to "loginTelCheck",
            "code" to code,
            "tmp_code" to info.tmpCode,
            "request_id" to info.requestId,
            "source" to info.source,
            "captcha_key" to riskCaptchaKey(info),
        ),
    )
    if (verify.optInt("code", -1) != 0) {
        return@credentialsOutcome CredentialsOutcome.Failure(
            "短信验证失败(${verify.optInt("code", -1)}) ${verify.optString("message")}",
        )
    }
    val exchangeCode = verify.optJSONObject("data")?.js("code").orEmpty()
    if (exchangeCode.isBlank()) {
        return@credentialsOutcome CredentialsOutcome.Failure("验证成功但未返回授权码")
    }
    // 风控验证是 web 流程：授权码只能走 exchange_cookie 换 Cookie，
    // 拿 App 的 oauth2/access_token 去换会失败。
    val root = loginPost(
        "/x/passport-login/web/exchange_cookie",
        mutableMapOf("source" to "risk", "code" to exchangeCode),
    )
    if (root.optInt("code", -1) != 0) {
        return@credentialsOutcome CredentialsOutcome.Failure(
            "登录失败(${root.optInt("code", -1)}) ${root.optString("message")}",
        )
    }
    val cookieUrl = root.optJSONObject("data")?.js("url").orEmpty()
    if (cookieUrl.isBlank()) {
        return@credentialsOutcome CredentialsOutcome.Failure("登录成功但未返回身份凭据")
    }
    saveExchangeCookies(cookieUrl)
    CredentialsOutcome.Success(CredentialsLoginResult.Success(nav()))
}

/** exchange_cookie 把 SESSDATA 等放在返回的跨域 url 查询串里，逐个写回 Cookie 容器。 */
private fun BiliApiContext.saveExchangeCookies(url: String) {
    val parsed = url.toHttpUrlOrNull() ?: return
    listOf("SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid").forEach { name ->
        val value = parsed.queryParameter(name).orEmpty()
        if (value.isNotBlank()) cookieJar.put(name, value)
    }
}

/** verify 需要带上发送阶段的 captcha_key；由兑底流程暂存在临时字段里。 */
private var lastRiskCaptchaKey = ""
internal suspend fun BiliApiContext.riskCaptchaKey(info: RiskPhoneVerify): String = lastRiskCaptchaKey
internal fun BiliApiContext.rememberRiskCaptchaKey(key: String) { lastRiskCaptchaKey = key }

// --------------------------------------------------------------- 响应收口

/** oauth2/login / login/sms 成功响应：0=直接成功；status=2/3=风控；-105=极验。 */
private suspend fun BiliApiContext.handleLoginResponse(
    root: JSONObject,
): CredentialsOutcome<CredentialsLoginResult> {
    val code = root.optInt("code", -1)
    val data = root.optJSONObject("data")
    return when {
        code == -105 -> resolveGeetestChallenge(root)?.let { CredentialsOutcome.NeedGeetest(it) }
            ?: CredentialsOutcome.Failure("需要人机验证但获取极验参数失败，请改用扫码登录")
        code != 0 -> CredentialsOutcome.Failure(root.optString("message").ifBlank { "登录失败" })
        data == null -> CredentialsOutcome.Failure("接口未返回数据：${root.optString("message")}")
        data.optInt("status", 0) == 2 || data.optInt("status", 0) == 3 -> {
            val url = data.js("url")
            if (url.isBlank()) {
                CredentialsOutcome.Failure(data.js("message").ifBlank { "登录环境存在风险，请改用扫码登录" })
            } else {
                riskVerifyInfo(url)?.let { CredentialsOutcome.RiskVerify(it) }
                    ?: CredentialsOutcome.Failure("获取风控验证信息失败，请改用扫码登录")
            }
        }
        data.optJSONObject("token_info") == null || data.optJSONObject("cookie_info") == null ->
            CredentialsOutcome.Failure("登录异常，接口未返回身份信息，请改用扫码登录")
        else -> {
            saveTvLogin(data)
            CredentialsOutcome.Success(CredentialsLoginResult.Success(nav()))
        }
    }
}

/** 从风控 URL 解出 tmp_token/request_id/source，并查脱敏手机号。 */
private suspend fun BiliApiContext.riskVerifyInfo(url: String): RiskPhoneVerify? {
    val parsed = url.toHttpUrlOrNull() ?: return null
    val tmpCode = parsed.queryParameter("tmp_token") ?: return null
    val info = loginGet("/x/safecenter/user/info", mapOf("tmp_code" to tmpCode))
    val accountInfo = info.optJSONObject("data")?.optJSONObject("account_info")
    if (info.optInt("code", -1) != 0 || accountInfo == null) return null
    if (!accountInfo.optBoolean("tel_verify", false)) return null
    return RiskPhoneVerify(
        tmpCode = tmpCode,
        requestId = parsed.queryParameter("request_id").orEmpty(),
        source = parsed.queryParameter("source").orEmpty(),
        hideTel = accountInfo.js("hide_tel").ifBlank { null },
        refererUrl = url,
    )
}

/** 统一把仓储异常折叠为 Failure，CancellationException 原样抛出。 */
private inline fun <T> credentialsOutcome(block: () -> CredentialsOutcome<T>): CredentialsOutcome<T> = try {
    block()
} catch (cancel: CancellationException) {
    throw cancel
} catch (failure: Exception) {
    CredentialsOutcome.Failure(failure.message ?: "网络异常")
}

// --------------------------------------------------------------- 仓储实现

internal class BiliPasswordLoginRepository(private val context: BiliApiContext) : PasswordLoginRepository {
    override suspend fun login(username: String, password: String, geetest: GeetestResult?) =
        with(context) { passwordLogin(username, password, geetest) }
    override suspend fun sendRiskSms(info: RiskPhoneVerify, geetest: GeetestResult?) =
        with(context) {
            val outcome = riskSendSms(info, geetest)
            (outcome as? CredentialsOutcome.Success)?.value?.captchaKey?.let { rememberRiskCaptchaKey(it) }
            outcome
        }
    override suspend fun verifyRiskPhone(info: RiskPhoneVerify, code: String) =
        with(context) { riskVerifyPhone(info, code) }
}

internal class BiliSmsLoginRepository(private val context: BiliApiContext) : SmsLoginRepository {
    override suspend fun send(cid: Int, tel: String, geetest: GeetestResult?) =
        with(context) { smsSend(cid, tel, geetest) }
    override suspend fun login(cid: Int, tel: String, code: String, captchaKey: String) =
        with(context) { smsLogin(cid, tel, code, captchaKey) }
}
