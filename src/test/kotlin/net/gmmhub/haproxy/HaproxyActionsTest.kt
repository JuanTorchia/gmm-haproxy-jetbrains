package net.gmmhub.haproxy

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class HaproxyActionsTest : BasePlatformTestCase() {
    fun `test tools actions are registered`() {
        val actions = ActionManager.getInstance()
        assertInstanceOf(actions.getAction("net.gmmhub.haproxy.SelectVersion"), HaproxySelectVersionAction::class.java)
        assertInstanceOf(actions.getAction("net.gmmhub.haproxy.RestartServer"), HaproxyRestartServerAction::class.java)
    }
}
