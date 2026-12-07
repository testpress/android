package `in`.testpress.testpress.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.io.IOException
import javax.net.ssl.SSLHandshakeException

@RunWith(JUnit4::class)
class DebugLogManagerTest {

    @Before
    fun setUp() {
        DebugLogManager.clearInMemoryLogsForTest()
    }

    @Test
    fun redactSensitiveInfo_redactsHeadersJsonAndQueryTokens() {
        val raw = """
            Authorization: JWT super-secret-jwt
            Cookie: sessionid=abc123
            {"username":"student","password":"my-password","token":"tok-123"}
            GET https://example.com/auth?token=xyz987&next=/home
        """.trimIndent()

        val redacted = DebugLogManager.redactSensitiveInfo(raw)

        assertFalse(redacted.contains("super-secret-jwt"))
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("my-password"))
        assertFalse(redacted.contains("tok-123"))
        assertFalse(redacted.contains("xyz987"))
        assertTrue(redacted.contains("Authorization: [REDACTED]"))
        assertTrue(redacted.contains("Cookie: [REDACTED]"))
        assertTrue(redacted.contains("\"password\":\"[REDACTED]\""))
        assertTrue(redacted.contains("\"token\":\"[REDACTED]\""))
        assertTrue(redacted.contains("token=[REDACTED]&next=/home"))
    }

    @Test
    fun formatShortSummary_includesPrimaryAndRootCause() {
        val root = SSLHandshakeException("Chain validation failed")
        val outer = RuntimeException("Request failed", root)

        val summary = DebugLogManager.formatShortSummary(outer)

        assertTrue(summary.contains("RuntimeException: Request failed"))
        assertTrue(summary.contains("Root cause: SSLHandshakeException: Chain validation failed"))
    }

    @Test
    fun formatShortSummary_handlesNullAndSingleException() {
        assertEquals("", DebugLogManager.formatShortSummary(null))
        assertEquals(
            "IOException: timeout",
            DebugLogManager.formatShortSummary(IOException("timeout"))
        )
    }

    @Test
    fun logAndLogError_bufferSanitizedEntriesInMemory() {
        DebugLogManager.log("Retrofit", "Authorization: Token secret-abc")
        DebugLogManager.logError("MainActivity", "Settings failed", IOException("Connection reset"))

        val logs = DebugLogManager.getLogText()

        assertFalse(logs.contains("secret-abc"))
        assertTrue(logs.contains("I/Retrofit: Authorization: [REDACTED]"))
        assertTrue(logs.contains("E/MainActivity: Settings failed"))
        assertTrue(logs.contains("IOException: Connection reset"))
    }
}
