package net.gmmhub.haproxy

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer

abstract class HaproxyProjectAction : DumbAwareAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.project != null
    }
}

class HaproxyRestartServerAction : HaproxyProjectAction() {
    override fun actionPerformed(e: AnActionEvent) {
        HaproxyLspIntegrationProvider.restart(e.project ?: return)
    }
}

/** Sets this project's HAProxy version, like the VS Code status bar item and command. */
class HaproxySelectVersionAction : HaproxyProjectAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val projectSettings = HaproxyProjectSettings.getInstance(project)
        val current = projectSettings.effectiveVersion()
        JBPopupFactory.getInstance()
            .createPopupChooserBuilder(HaproxySettings.SUPPORTED_VERSIONS.keys.toList())
            .setTitle("HAProxy Version for This Project")
            .setRenderer(textListCellRenderer { version ->
                val label = HaproxySettings.SUPPORTED_VERSIONS[version] ?: version
                if (version == current) "$label (active)" else label
            })
            .setSelectedValue(current, true)
            .setItemChosenCallback { version ->
                projectSettings.version = version
                HaproxyLspIntegrationProvider.restart(project)
            }
            .createPopup()
            .showInBestPositionFor(e.dataContext)
    }
}
