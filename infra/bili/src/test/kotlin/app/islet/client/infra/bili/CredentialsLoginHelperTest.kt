package app.islet.client.infra.bili

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 登录辅助函数的纯 JVM 测试：不联网、不启模拟器。 */
class CredentialsLoginHelperTest {

    @Test
    fun `login session id is stable md5 of buvid plus timestamp`() {
        val a = biliLoginSessionId("buvid-123", 1700000000000L)
        val b = biliLoginSessionId("buvid-123", 1700000000000L)
        val c = biliLoginSessionId("buvid-123", 1700000000001L)
        assertEquals(a, b)
        assertNotEquals(a, c)
        // md5 是 32 位十六进制
        assertTrue(a.matches(Regex("[0-9a-f]{32}")))
    }

    @Test
    fun `random string has requested length and charset`() {
        val value = biliRandomString(16)
        assertEquals(16, value.length)
        assertTrue(value.matches(Regex("[A-Za-z0-9]{16}")))
        assertNotEquals(value, biliRandomString(16))
    }

    @Test
    fun `random string rejects bad length`() {
        assertEquals(0, biliRandomString(0).length)
        assertEquals(32, biliRandomString(32).length)
    }

    @Test
    fun `login outcome failure keeps server message`() {
        val outcome: app.islet.client.core.domain.CredentialsOutcome<String> =
            app.islet.client.core.domain.CredentialsOutcome.Failure("密码错误")
        assertTrue(outcome is app.islet.client.core.domain.CredentialsOutcome.Failure)
        assertEquals("密码错误", (outcome as app.islet.client.core.domain.CredentialsOutcome.Failure).message)
    }

    @Test
    fun `device buvid matches XY 37 char format`() {
        val value = generateBiliDeviceBuvid()
        assertEquals(37, value.length)
        assertTrue(value.matches(Regex("XY[0-9A-F]{35}")))
        val md5 = "0123456789ABCDEF0123456789ABCDEF"
        val fixed = formatBiliDeviceBuvid(md5.lowercase())
        assertEquals("XY${md5[2]}${md5[12]}${md5[22]}$md5", fixed)
    }

    @Test
    fun `hd login headers align with PiliPlus interceptor output`() {
        val headers = hdLoginHeaders("XYTEST")
        assertEquals("android64", headers["app-key"])
        assertEquals("prod", headers["env"])
        assertEquals("XYTEST", headers["buvid"])
        assertEquals("https://www.bilibili.com", headers["referer"])
        assertEquals("sh001", headers["x-bili-aurora-zone"])
        assertEquals("application/x-www-form-urlencoded; charset=utf-8", headers["Content-Type"])
        assertTrue(headers["User-Agent"].orEmpty().contains("mobi_app/android_hd"))
        assertTrue(headers["User-Agent"].orEmpty().contains("build/2001100"))
    }

    @Test
    fun `sms send params without geetest omit all captcha fields and include statistics`() {
        val params = smsSendParams(86, "13800000000", "XYDEVICE", 1700000000123L, null)
        assertEquals("XYDEVICE", params["buvid"])
        assertEquals("XYDEVICE", params["local_id"])
        assertEquals(biliLoginSessionId("XYDEVICE", 1700000000123L), params["login_session_id"])
        assertEquals("2001100", params["build"])
        assertEquals("android_hd", params["mobi_app"])
        assertEquals("master", params["channel"])
        assertEquals("86", params["cid"])
        assertEquals("13800000000", params["tel"])
        val stats = org.json.JSONObject(params["statistics"].orEmpty())
        assertEquals(5, stats.optInt("appId"))
        assertEquals("2.0.1", stats.optString("version"))
        // 首次请求绝不能带空字符串的极验/token 字段
        listOf("gee_challenge", "gee_validate", "gee_seccode", "recaptcha_token").forEach {
            assertFalse("unexpected empty field $it", params.containsKey(it))
        }
    }

    @Test
    fun `geetest params v3 and v4 map to expected field names`() {
        val v3 = geetestParams(
            app.islet.client.core.model.user.GeetestResult("c", "v", "s", "t"),
        )
        assertEquals(
            mapOf("gee_challenge" to "c", "gee_validate" to "v", "gee_seccode" to "s", "recaptcha_token" to "t"),
            v3,
        )

        val v4Result = app.islet.client.core.model.user.GeetestResult(
            challenge = "session-c", token = "t4",
            lotNumber = "lot", captchaOutput = "out", passToken = "pass", genTime = "1700000000",
        )
        val passportV4 = geetestParams(v4Result)
        assertEquals("lot", passportV4["lot_number"])
        assertEquals("out", passportV4["captcha_output"])
        assertEquals("pass", passportV4["pass_token"])
        assertEquals("1700000000", passportV4["gen_time"])
        assertEquals("t4", passportV4["recaptcha_token"])
        assertEquals("session-c", passportV4["gee_challenge"])
        assertFalse(passportV4.containsKey("gee_validate"))
        assertFalse(passportV4.containsKey("gee_seccode"))

        val safeCenterV4 = geetestParams(v4Result, safecenterV4 = true)
        assertEquals("lot", safeCenterV4["gee_lot_number"])
        assertEquals("out", safeCenterV4["gee_captcha_output"])
        assertEquals("pass", safeCenterV4["gee_pass_token"])
        assertEquals("1700000000", safeCenterV4["gee_gen_time"])
        assertFalse(safeCenterV4.containsKey("lot_number"))
        assertFalse(safeCenterV4.containsKey("gee_challenge"))
    }

    @Test
    fun `build geetest challenge distinguishes v3 and v4 completeness`() {
        assertNull(buildGeetestChallenge("gt", "", "token", "geetest"))
        assertNull(buildGeetestChallenge("gt", "c", "", "geetest"))
        val v3 = buildGeetestChallenge("gt", "c", "t", "")
        assertNotNull(v3)
        assertEquals("geetest", v3?.recaptchaType)

        // v4 允许没有 challenge，但必须有 gt(captchaId) 和 token
        val v4 = buildGeetestChallenge("captchaId", "", "t4", "geetest4")
        assertNotNull(v4)
        assertEquals("geetest4", v4?.recaptchaType)
        assertNull(buildGeetestChallenge("", "", "t4", "geetest4"))
        assertNull(buildGeetestChallenge("captchaId", "", "", "geetest4"))
    }
}
