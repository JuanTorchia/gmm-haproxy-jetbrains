package net.gmmhub.haproxy

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.extensions.PluginAware
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.ProjectWideLspClientDescriptor
import com.intellij.platform.lsp.api.customization.LspCodeLensCustomizer
import com.intellij.platform.lsp.api.customization.LspCodeLensSupport
import com.intellij.platform.lsp.api.customization.LspCommandsCustomizer
import com.intellij.platform.lsp.api.customization.LspCommandsSupport
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspDiagnosticsCustomizer
import com.intellij.platform.lsp.api.customization.LspDiagnosticsSupport
import com.intellij.platform.lsp.api.customization.LspFormattingCustomizer
import com.intellij.platform.lsp.api.customization.LspFormattingSupport
import org.eclipse.lsp4j.CodeLens
import org.eclipse.lsp4j.Command
import org.eclipse.lsp4j.ConfigurationItem
import org.eclipse.lsp4j.Diagnostic
import java.awt.event.MouseEvent
import java.io.File
import java.nio.file.Path

class HaproxyLspIntegrationProvider : LspIntegrationProvider, PluginAware {
    private lateinit var plugin: PluginDescriptor

    override fun setPluginDescriptor(pluginDescriptor: PluginDescriptor) {
        plugin = pluginDescriptor
    }

    override fun fileOpened(
        project: Project,
        file: VirtualFile,
        clientStarter: LspIntegrationProvider.LspClientStarter,
    ) {
        if (!HaproxyFiles.isSupportedDocument(file)) return
        when (val node = HaproxyNode.resolve(HaproxySettings.getInstance().nodePath)) {
            is NodeLookup.Found -> {
                val serverScript = HaproxyPlugin.serverScript(plugin.pluginPath)
                clientStarter.ensureClientStarted(HaproxyLspClientDescriptor(project, node.executable, serverScript))
                HaproxyRatingPrompt.getInstance().onFileValidated(project)
            }
            is NodeLookup.ConfiguredPathInvalid -> notifyNodeUnavailable(
                project,
                "The configured Node.js executable <code>${node.path}</code> does not exist or is not executable.",
            )
            NodeLookup.NotOnPath -> notifyNodeUnavailable(
                project,
                "Node.js was not found on PATH. Install Node.js (LTS) or set its path in the HAProxy settings.",
            )
        }
    }

    private fun notifyNodeUnavailable(project: Project, reason: String) {
        if (project.getUserData(NODE_WARNING_SHOWN) == true) return
        project.putUserData(NODE_WARNING_SHOWN, true)
        NotificationGroupManager.getInstance()
            .getNotificationGroup("HAProxy Language Support")
            .createNotification(
                "HAProxy language server unavailable",
                "$reason Validation, completion, hover, and navigation need it. Syntax highlighting still works.",
                NotificationType.WARNING,
            )
            .addAction(NotificationAction.createSimpleExpiring("Configure Node.js…") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, HaproxyConfigurable::class.java)
            })
            .notify(project)
    }

    companion object {
        private val NODE_WARNING_SHOWN = Key.create<Boolean>("haproxy.node.warning.shown")

        /** Lets a settings change report a still-missing Node.js again. */
        fun resetNodeWarnings() {
            ProjectManager.getInstance().openProjects.forEach { it.putUserData(NODE_WARNING_SHOWN, null) }
        }

        /** Restarts the server so it reads the settings again; files still open start it if it was not running. */
        fun restart(project: Project) {
            project.putUserData(NODE_WARNING_SHOWN, null)
            LspClientManager.getInstance(project).stopAndRestartClientsIfNeeded(HaproxyLspIntegrationProvider::class.java)
        }
    }
}

private class HaproxyLspClientDescriptor(
    project: Project,
    private val node: File,
    private val serverScript: Path,
) : ProjectWideLspClientDescriptor(project, "HAProxy") {

    override fun isSupportedFile(file: VirtualFile): Boolean = HaproxyFiles.isSupportedDocument(file)

    override fun createCommandLine(): GeneralCommandLine =
        GeneralCommandLine(node.path, serverScript.toString(), "--stdio")

    override fun getLanguageId(file: VirtualFile): String =
        if (file.extension.equals("yaml", true) || file.extension.equals("yml", true)) "yaml" else "haproxy"

    override fun getWorkspaceConfiguration(item: ConfigurationItem): Any? =
        if (item.section == "haproxy") {
            HaproxySettings.getInstance().asLspConfiguration(
                HaproxyProjectSettings.getInstance(project).effectiveVersion(),
                HaproxyCertView.isInstalled(),
            )
        } else {
            null
        }

    override val lspCustomization: LspCustomization = object : LspCustomization() {
        // The default only formats through the server when it registers formatting dynamically and the IDE
        // has no formatter; this server declares it statically and TextMate files have the plain-text one.
        // The platform checks the server's formatting capability before asking.
        override val formattingCustomizer: LspFormattingCustomizer = object : LspFormattingSupport() {
            override fun shouldFormatThisFileExclusivelyByServer(
                file: VirtualFile,
                ideCanFormatThisFileItself: Boolean,
                serverExplicitlyWantsToFormatThisFile: Boolean,
            ): Boolean = HaproxyFiles.isHaproxyConfig(file)
        }

        override val diagnosticsCustomizer: LspDiagnosticsCustomizer = object : LspDiagnosticsSupport() {
            override fun getMessage(diagnostic: Diagnostic): String = HaproxyMessages.forJetBrains(super.getMessage(diagnostic))

            override fun getTooltip(diagnostic: Diagnostic): String = HaproxyMessages.forJetBrains(super.getTooltip(diagnostic))
        }

        // The server only sends "Open in CertView" lenses when CertView is installed (see getWorkspaceConfiguration).
        override val codeLensCustomizer: LspCodeLensCustomizer = object : LspCodeLensSupport() {
            override fun shouldDisplayCodeLens(file: VirtualFile, codeLens: CodeLens): Boolean {
                codeLens.command?.let { it.title = HaproxyCertView.lensTitle(it.title) }
                return codeLens.command?.command != HaproxyCertView.OPEN_COMMAND || HaproxyCertView.isInstalled()
            }

            override fun codeLensClicked(lspClient: LspClient, contextFile: VirtualFile, command: Command, mouseEvent: MouseEvent?) {
                if (!openInCertView(command)) super.codeLensClicked(lspClient, contextFile, command, mouseEvent)
            }
        }

        // Also handles the "Open in CertView" link in certificate hovers.
        override val commandsCustomizer: LspCommandsCustomizer = object : LspCommandsSupport() {
            override fun executeCommand(lspClient: LspClient, contextFile: VirtualFile, command: Command) {
                if (!openInCertView(command)) super.executeCommand(lspClient, contextFile, command)
            }
        }
    }

    private fun openInCertView(command: Command): Boolean {
        if (command.command != HaproxyCertView.OPEN_COMMAND) return false
        val uri = command.arguments?.firstOrNull()?.let(HaproxyCertView::argumentText) ?: return true
        HaproxyCertView.open(project, uri)
        return true
    }
}

/** Server messages name VS Code settings; point to the JetBrains settings page instead. */
internal object HaproxyMessages {
    private const val MISSING_FILES_SETTING = "disable this check with 'haproxy.validate.missingFiles'"

    fun forJetBrains(message: String): String = message.replace(
        MISSING_FILES_SETTING,
        "turn off '${HaproxyConfigurable.MISSING_FILES_LABEL}' in Settings | Languages & Frameworks | HAProxy",
    )
}
