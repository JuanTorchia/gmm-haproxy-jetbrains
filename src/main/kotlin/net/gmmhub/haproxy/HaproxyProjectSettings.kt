package net.gmmhub.haproxy

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

/** Per-project HAProxy version, stored in `.idea/haproxy.xml` like a VS Code workspace setting. */
@Service(Service.Level.PROJECT)
@State(name = "HaproxyProjectSettings", storages = [Storage("haproxy.xml")])
class HaproxyProjectSettings : SimplePersistentStateComponent<HaproxyProjectSettings.ProjectState>(ProjectState()) {

    class ProjectState : BaseState() {
        var version by string()
    }

    /** HAProxy version for this project; null means the application-wide version. */
    var version: String?
        get() = state.version?.takeIf { it in HaproxySettings.SUPPORTED_VERSIONS }
        set(value) {
            state.version = value?.takeIf { it in HaproxySettings.SUPPORTED_VERSIONS }
        }

    fun effectiveVersion(): String = version ?: HaproxySettings.getInstance().version

    companion object {
        fun getInstance(project: Project): HaproxyProjectSettings = project.service()
    }
}
