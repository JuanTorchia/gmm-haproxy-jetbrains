package net.gmmhub.haproxy

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.codeInsight.template.impl.TemplateSettings
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class HaproxyLiveTemplatesTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
    }

    fun `test ports every VS Code snippet`() {
        val names = TemplateSettings.getInstance().templates.filter { it.groupName == "HAProxy" }.map { it.key }
        assertSameElements(
            names,
            "global", "defaults", "frontend", "frontend-ssl", "backend", "backend-ssl", "listen",
            "acl", "use_backend", "server", "httpchk",
        )
    }

    fun `test expands in HAProxy files`() {
        myFixture.configureByText("haproxy.cfg", "backend app\n    server<caret>")
        expandAndFinish()
        myFixture.checkResult("backend app\n    server web1 10.0.0.1:8080 check inter 3s rise 2 fall 3<caret>")
    }

    fun `test choice placeholders default to the first choice`() {
        myFixture.configureByText("haproxy.cfg", "httpchk<caret>")
        expandAndFinish()
        myFixture.checkResult("option httpchk GET /health HTTP/1.0<caret>")
    }

    fun `test backend health check sends its Host header the way HAProxy accepts`() {
        myFixture.configureByText("haproxy.cfg", "backend<caret>")
        expandAndFinish()
        myFixture.checkResult(
            """
            backend backend-name
                mode http
                balance roundrobin
                option httpchk GET /health HTTP/1.1
                http-check send hdr Host localhost
                http-check expect status 200
                default-server inter 3s rise 2 fall 3
                server web1 10.0.0.1:8080 check
            <caret>
            """.trimIndent(),
        )
    }

    fun `test does not expand outside HAProxy files`() {
        myFixture.configureByText("notes.txt", "server<caret>")
        expandAndFinish()
        myFixture.checkResult("server<caret>")
    }

    private fun expandAndFinish() {
        myFixture.performEditorAction(IdeActions.ACTION_EXPAND_LIVE_TEMPLATE_BY_TAB)
        TemplateManagerImpl.getTemplateState(myFixture.editor)?.gotoEnd(false)
    }
}
