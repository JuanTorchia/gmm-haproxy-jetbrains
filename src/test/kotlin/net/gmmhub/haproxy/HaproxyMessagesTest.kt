package net.gmmhub.haproxy

import org.junit.Assert.assertEquals
import org.junit.Test

class HaproxyMessagesTest {
    @Test
    fun `points the missing file hint to the JetBrains settings`() {
        val server = "File 'blocklist.lst' was not found next to this config or in the workspace. " +
            "HAProxy refuses to start if it is missing on the load balancer. " +
            "If it only exists in production, disable this check with 'haproxy.validate.missingFiles'."
        assertEquals(
            "File 'blocklist.lst' was not found next to this config or in the workspace. " +
                "HAProxy refuses to start if it is missing on the load balancer. " +
                "If it only exists in production, turn off 'Report missing acl -f and map files' " +
                "in Settings | Languages & Frameworks | HAProxy.",
            HaproxyMessages.forJetBrains(server),
        )
    }

    @Test
    fun `leaves other messages unchanged`() {
        assertEquals("Unknown directive 'foo'.", HaproxyMessages.forJetBrains("Unknown directive 'foo'."))
    }
}
