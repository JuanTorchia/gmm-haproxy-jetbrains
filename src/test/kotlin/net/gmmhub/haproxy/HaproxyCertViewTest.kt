package net.gmmhub.haproxy

import org.junit.Assert.assertEquals
import com.google.gson.JsonPrimitive
import org.junit.Test

class HaproxyCertViewTest {
    @Test
    fun `handles the command the bundled server sends`() {
        assertEquals("haproxy.openInCertView", HaproxyCertView.OPEN_COMMAND)
    }

    @Test
    fun `drops the VS Code codicon from lens titles`() {
        assertEquals(
            "Open site.pem in CertView · expires in 30 days",
            HaproxyCertView.lensTitle("\$(shield) Open site.pem in CertView · expires in 30 days"),
        )
    }

    @Test
    fun `reads the file URI from string and JSON arguments`() {
        assertEquals("file:///etc/haproxy/site.pem", HaproxyCertView.argumentText(JsonPrimitive("file:///etc/haproxy/site.pem")))
        assertEquals("file:///etc/haproxy/site.pem", HaproxyCertView.argumentText("\"file:///etc/haproxy/site.pem\""))
    }
}
