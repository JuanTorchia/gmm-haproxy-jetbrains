package net.gmmhub.haproxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaproxySettingsTest {
    @Test
    fun `defaults to HAProxy 3_2 and node from PATH`() {
        val settings = HaproxySettings()
        assertEquals("3.2", settings.version)
        assertEquals("", settings.nodePath)
        assertTrue(settings.reportMissingFiles)
        assertTrue(settings.validationEnabled)
        assertTrue(settings.completionEnabled)
        assertTrue(settings.tlsLintEnabled)
        assertEquals("intermediate", settings.tlsProfile)
        assertTrue(settings.certViewCodeLens)
    }

    @Test
    fun `offers the same versions as the VS Code extension`() {
        assertEquals(
            listOf("2.4", "2.6", "2.8", "3.0", "3.1", "3.2", "3.3", "3.4", "3.5"),
            HaproxySettings.SUPPORTED_VERSIONS.keys.toList(),
        )
    }

    @Test
    fun `falls back to the default for unsupported stored versions`() {
        val settings = HaproxySettings()
        settings.loadState(HaproxySettings.SettingsState().apply { version = "1.8" })
        assertEquals(HaproxySettings.DEFAULT_VERSION, settings.version)
    }

    @Test
    fun `keeps a supported version through a state round trip`() {
        val settings = HaproxySettings()
        settings.version = "3.4"
        settings.nodePath = "  /opt/node/bin/node  "

        val restored = HaproxySettings()
        restored.loadState(settings.state)
        assertEquals("3.4", restored.version)
        assertEquals("/opt/node/bin/node", restored.nodePath)
    }

    @Test
    fun `blank node path is not stored`() {
        val settings = HaproxySettings()
        settings.nodePath = "   "
        assertNull(settings.state.nodePath)
    }

    @Test
    fun `exposes the haproxy section to the language server`() {
        val settings = HaproxySettings()
        settings.version = "2.8"
        settings.reportMissingFiles = false
        settings.completionEnabled = false
        settings.tlsProfile = "modern"
        assertEquals(
            mapOf(
                "version" to "2.8",
                "validate" to mapOf("enable" to true, "missingFiles" to false),
                "completion" to mapOf("enable" to false),
                "tls" to mapOf("lint" to mapOf("enable" to true), "profile" to "modern"),
                "certView" to mapOf("codeLens" to false),
            ),
            settings.asLspConfiguration(),
        )
    }

    @Test
    fun `sends the CertView CodeLens only when CertView is installed and the setting is on`() {
        val settings = HaproxySettings()
        assertEquals(mapOf("codeLens" to true), settings.asLspConfiguration("3.2", certViewInstalled = true)["certView"])
        assertEquals(mapOf("codeLens" to false), settings.asLspConfiguration("3.2", certViewInstalled = false)["certView"])
        settings.certViewCodeLens = false
        assertEquals(mapOf("codeLens" to false), settings.asLspConfiguration("3.2", certViewInstalled = true)["certView"])
    }

    @Test
    fun `sends the project version instead of the application one`() {
        val settings = HaproxySettings()
        settings.validationEnabled = false
        val configuration = settings.asLspConfiguration("3.4")
        assertEquals("3.4", configuration["version"])
        assertEquals(mapOf("enable" to false, "missingFiles" to true), configuration["validate"])
    }

    @Test
    fun `falls back to the intermediate profile for unknown stored profiles`() {
        val settings = HaproxySettings()
        settings.loadState(HaproxySettings.SettingsState().apply { tlsProfile = "old" })
        assertEquals("intermediate", settings.tlsProfile)
    }
}
