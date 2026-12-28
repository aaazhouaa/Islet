package app.islet.client.presentation.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.islet.client.core.model.user.GeetestChallenge

/** 极验 WebView bridge 回传解析的纯 JVM 测试。 */
class GeetestBridgeParserTest {

    @Test
    fun `v3 success payload parses and maps with session token`() {
        val raw = "success:{\"geetest_challenge\":\"c2\",\"geetest_validate\":\"v\",\"geetest_seccode\":\"v|jordan\"}"
        val event = parseGeetestBridgeEvent(raw)
        assertNotNull(event)
        assertEquals("success", event?.type)
        val response = event?.response
        assertEquals("c2", response?.challenge)
        val result = response?.toLoginGeetestResult(GeetestChallenge("gt", "c1", "token-v3", "geetest"))
        assertEquals("c2", result?.challenge)
        assertEquals("v", result?.validate)
        assertEquals("v|jordan", result?.seccode)
        assertEquals("token-v3", result?.token)
        assertEquals("", result?.lotNumber)
    }

    @Test
    fun `v4 success payload parses and maps without gee validate`() {
        val raw = "success:{\"lot_number\":\"lot\",\"captcha_output\":\"out\",\"pass_token\":\"pass\",\"gen_time\":\"1700000000\"}"
        val event = parseGeetestBridgeEvent(raw)
        val response = event?.response
        assertNotNull(response)
        val result = response?.toLoginGeetestResult(GeetestChallenge("gt4", "session-c", "token-v4", "geetest4"))
        assertEquals("session-c", result?.challenge)
        assertEquals("token-v4", result?.token)
        assertEquals("lot", result?.lotNumber)
        assertEquals("out", result?.captchaOutput)
        assertEquals("pass", result?.passToken)
        assertEquals("1700000000", result?.genTime)
        assertEquals("", result?.validate)
        assertEquals("", result?.seccode)
    }

    @Test
    fun `incomplete success and non success events are handled safely`() {
        assertNull(parseGeetestBridgeEvent("success:{\"geetest_validate\":\"v\"}"))
        assertNull(parseGeetestBridgeEvent("success:{\"lot_number\":\"lot\"}"))
        assertNull(parseGeetestBridgeEvent("success:not-json"))
        assertEquals("error", parseGeetestBridgeEvent("error:{\"message\":\"boom\"}")?.type)
        assertEquals("boom", parseGeetestBridgeEvent("error:{\"message\":\"boom\"}")?.message)
        assertEquals("close", parseGeetestBridgeEvent("close:{}")?.type)
        assertNull(parseGeetestBridgeEvent(""))
        assertNull(parseGeetestBridgeEvent("unknown:{}"))
    }

    @Test
    fun `inject script selects v3 or v4 sdk`() {
        val v4 = buildGeetestInjectScript("id4", "ch", true)
        assertTrue(v4.contains("initGeetest4"))
        assertTrue(v4.contains("gt4.js"))
        assertTrue(v4.contains("id4"))

        val v3 = buildGeetestInjectScript("gt3", "ch3", false)
        assertTrue(v3.contains("initGeetest({"))
        assertTrue(v3.contains("gt.0.4.9.js"))
        assertTrue(v3.contains("ch3"))
        assertFalse(v3.contains("initGeetest4"))
    }
}
