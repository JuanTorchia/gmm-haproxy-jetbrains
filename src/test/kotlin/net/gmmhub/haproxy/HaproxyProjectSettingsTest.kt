package net.gmmhub.haproxy

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class HaproxyProjectSettingsTest : BasePlatformTestCase() {
    private lateinit var projectSettings: HaproxyProjectSettings

    override fun setUp() {
        super.setUp()
        projectSettings = HaproxyProjectSettings.getInstance(project)
        projectSettings.version = null
    }

    fun `test uses the application version until the project sets one`() {
        assertEquals(HaproxySettings.getInstance().version, projectSettings.effectiveVersion())

        projectSettings.version = "2.6"
        assertEquals("2.6", projectSettings.effectiveVersion())
    }

    fun `test ignores unsupported versions`() {
        projectSettings.version = "1.8"
        assertNull(projectSettings.version)
        assertEquals(HaproxySettings.getInstance().version, projectSettings.effectiveVersion())
    }

    override fun tearDown() {
        try {
            projectSettings.version = null
        } finally {
            super.tearDown()
        }
    }
}
