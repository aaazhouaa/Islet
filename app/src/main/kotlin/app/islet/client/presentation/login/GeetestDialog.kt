package app.islet.client.presentation.login

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import app.islet.client.core.model.user.GeetestChallenge
import app.islet.client.core.model.user.GeetestResult
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 极验弹窗：同时支持 v3（gt.0.4.9.js + initGeetest）与 v4（gt4.js + initGeetest4）。
 *
 * 极验 token 绑定页面 origin，必须真实导航到 passport.bilibili.com 页面后再注入脚本，
 * loadDataWithBaseURL 在部分 WebView 上 origin 不可靠，会导致验证结果被服务端判为无效。
 */
private const val GEETEST_CARRIER_URL = "https://passport.bilibili.com/robots.txt"

data class GeetestResponse(
    val challenge: String = "",
    val validate: String = "",
    val seccode: String = "",
    val lotNumber: String = "",
    val captchaOutput: String = "",
    val passToken: String = "",
    val genTime: String = "",
)

internal data class GeetestBridgeEvent(
    val type: String,
    val response: GeetestResponse? = null,
    val message: String = "",
)

/** 把弹窗回传结果转成仓储入参；v4 也带上会话 challenge（与 PiliPlus 一致），token 用本次挑战的 recaptchaToken。 */
internal fun GeetestResponse.toLoginGeetestResult(session: GeetestChallenge): GeetestResult =
    if (lotNumber.isNotBlank()) {
        GeetestResult(
            challenge = session.geeChallenge,
            token = session.recaptchaToken,
            lotNumber = lotNumber,
            captchaOutput = captchaOutput,
            passToken = passToken,
            genTime = genTime,
        )
    } else {
        GeetestResult(
            challenge = challenge.ifBlank { session.geeChallenge },
            validate = validate,
            seccode = seccode,
            token = session.recaptchaToken,
        )
    }

internal fun buildGeetestInjectScript(gt: String, challenge: String, isV4: Boolean): String {
    val gtLiteral = JSONObject.quote(gt)
    val challengeLiteral = JSONObject.quote(challenge)
    val config = if (isV4) {
        "initGeetest4({captchaId:$gtLiteral,product:'bind',protocol:'https://',language:'zho',hideBar:[]}"
    } else {
        "initGeetest({gt:$gtLiteral,challenge:$challengeLiteral,offline:false,new_captcha:true," +
            "product:'float',width:'100%',https:true,protocol:'https://'}"
    }
    val scriptUrl = if (isV4) "https://static.geetest.com/v4/gt4.js" else "https://static.geetest.com/static/js/gt.0.4.9.js"
    val checkFn = if (isV4) "initGeetest4" else "initGeetest"
    return """
        (function(){
          if (window.__isletGeetestStarted) return;
          window.__isletGeetestStarted = true;
          function emit(t, o){ try { window.android.onResult(t + ':' + JSON.stringify(o || {})); } catch(e){} }
          window.onerror = function(m){ emit('error', {message: String(m)}); return true; };
          if (location.host !== 'passport.bilibili.com') { emit('error', {message: 'origin=' + location.host}); return; }
          document.documentElement.innerHTML = '<head><meta charset="utf-8">' +
            '<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">' +
            '<style>html,body{margin:0;padding:0;background:#fff}' +
            '#cap{width:100%;min-height:360px;display:flex;align-items:center;justify-content:center}' +
            '#tip{color:#666;font-size:14px;padding:12px;text-align:center}</style></head>' +
            '<body><div id="cap"></div><div id="geetest-box"></div><div id="tip">正在加载安全验证…</div></body>';
          var s = document.createElement('script');
          s.charset = 'UTF-8';
          s.src = '$scriptUrl';
          s.onload = function(){
            if (typeof $checkFn !== 'function') { emit('error', {message: '$checkFn missing'}); return; }
            try {
              $config, function(c){
                try { c.appendTo('#cap'); } catch(e) { try { c.appendTo('#geetest-box'); } catch(e2){} }
                c.onReady(function(){
                  var tip = document.getElementById('tip');
                  if (tip) tip.innerHTML = '';
                  try { c.showCaptcha(); } catch(e){ try { c.verify(); } catch(e2){} }
                });
                c.onSuccess(function(){ emit('success', c.getValidate()); });
                c.onError(function(e){ emit('error', e || {message: 'geetest error'}); });
                c.onClose(function(){ emit('close', {}); });
                try { c.showCaptcha(); } catch(e){}
              });
            } catch(e) { emit('error', {message: String(e)}); }
          };
          s.onerror = function(){ emit('error', {message: 'geetest script load failed'}); };
          document.head.appendChild(s);
        })();
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GeetestDialog(
    gt: String,
    challenge: String,
    isV4: Boolean = false,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "安全验证", fontSize = 16.sp, color = colors.onBackground, modifier = Modifier.weight(1f))
                Text(
                    text = "关闭",
                    fontSize = 14.sp,
                    color = colors.primary,
                    modifier = Modifier.clickable(onClick = onDismiss),
                )
            }
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { context ->
                    resetPendingBridge()
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        val bridge = Bridge()
                        addJavascriptInterface(bridge, "android")
                        var injected = false
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!injected && url != null && url.startsWith("https://passport.bilibili.com/")) {
                                    injected = true
                                    view?.evaluateJavascript(buildGeetestInjectScript(gt, challenge, isV4), null)
                                }
                            }
                        }
                        loadUrl(GEETEST_CARRIER_URL)
                    }
                },
            )
        }
    }
}

// JS bridge 回调发生在 WebView 私有线程，用同一把锁读写，避免消费时覆盖刚到的结果。
private val bridgeLock = Any()
private var pendingBridgeRaw: String? = null

private class Bridge {
    @JavascriptInterface
    fun onResult(raw: String) {
        synchronized(bridgeLock) { pendingBridgeRaw = raw }
    }
}

private fun resetPendingBridge() {
    synchronized(bridgeLock) { pendingBridgeRaw = null }
}

internal fun consumeGeetestEvent(): GeetestBridgeEvent? {
    val raw = synchronized(bridgeLock) {
        val value = pendingBridgeRaw
        pendingBridgeRaw = null
        value
    } ?: return null
    return parseGeetestBridgeEvent(raw)
}

internal fun parseGeetestBridgeEvent(raw: String): GeetestBridgeEvent? {
    val event = raw.substringBefore(':', missingDelimiterValue = "")
    val payload = raw.substringAfter(':', missingDelimiterValue = "")
    return when (event) {
        "success" -> parseGeetestSuccess(payload)?.let { GeetestBridgeEvent("success", response = it) }
        "error" -> {
            val message = runCatching { JSONObject(payload).optString("message") }.getOrDefault("").ifBlank { payload }
            GeetestBridgeEvent("error", message = message)
        }
        "close" -> GeetestBridgeEvent("close")
        else -> null
    }
}

private fun parseGeetestSuccess(payload: String): GeetestResponse? = runCatching {
    val json = JSONObject(payload)
    if (json.has("lot_number")) {
        val lot = json.optString("lot_number")
        val output = json.optString("captcha_output")
        val pass = json.optString("pass_token")
        val gen = json.optString("gen_time")
        if (lot.isBlank() || output.isBlank() || pass.isBlank() || gen.isBlank()) {
            null
        } else {
            GeetestResponse(lotNumber = lot, captchaOutput = output, passToken = pass, genTime = gen)
        }
    } else {
        val validate = json.optString("geetest_validate")
        val seccode = json.optString("geetest_seccode")
        val challenge = json.optString("geetest_challenge")
        if (validate.isBlank() || seccode.isBlank() || challenge.isBlank()) {
            null
        } else {
            GeetestResponse(challenge = challenge, validate = validate, seccode = seccode)
        }
    }
}.getOrNull()
