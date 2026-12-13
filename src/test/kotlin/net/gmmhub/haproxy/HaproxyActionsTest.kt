package net.gmmhub.haproxy

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class HaproxyActionsTest : BasePlatformTestCase() {
    fun `test tools actions are registered`() {
        val actions = ActionManager.getInstance()
        assertInstanceOf(actions.getAction("net.gmmhub.haproxy.SelectVersion"), HaproxySelectVersionAction::class.java)
        assertInstanceOf(actions.getAction("net.gmmhub.haproxy.RestartServer"), HaproxyRestartServerAction::class.java)
    }

    fun `test GitHub action is in the Help menu`() {
        val actions = ActionManager.getInstance()
        assertInstanceOf(actions.getAction("net.gmmhub.haproxy.Community"), HaproxyCommunityAction::class.java)
        val help = actions.getAction("HelpMenu") as com.intellij.openapi.actionSystem.DefaultActionGroup
        assertTrue(help.childActionsOrStubs.any { actions.getId(it) == "net.gmmhub.haproxy.Community" })
        assertEquals(HaproxyLinks.REPOSITORY, HaproxyCommunityAction.CHOICES["Star on GitHub"])
    }
}
