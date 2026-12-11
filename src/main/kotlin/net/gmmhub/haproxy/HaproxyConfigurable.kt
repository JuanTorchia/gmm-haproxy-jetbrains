package net.gmmhub.haproxy

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer

/** Settings | Languages & Frameworks | HAProxy: the project's version on top, application-wide settings below. */
class HaproxyConfigurable(private val project: Project) : BoundConfigurable("HAProxy") {
    private val settings = HaproxySettings.getInstance()
    private val projectSettings = HaproxyProjectSettings.getInstance(project)

    override fun createPanel(): DialogPanel = panel {
        if (!project.isDefault) {
            group("This Project") {
                row("HAProxy version:") {
                    comboBox(
                        listOf(USE_DEFAULT) + HaproxySettings.SUPPORTED_VERSIONS.keys,
                        textListCellRenderer {
                            if (it == USE_DEFAULT) "Same as all projects" else HaproxySettings.SUPPORTED_VERSIONS[it] ?: it
                        },
                    ).bindItem(
                        { projectSettings.version ?: USE_DEFAULT },
                        { projectSettings.version = it?.takeIf { version -> version != USE_DEFAULT } },
                    ).comment("Stored in <code>.idea/haproxy.xml</code>, so it can be shared with the project.")
                }
            }
        }
        group("All Projects") {
            row("HAProxy version:") {
                comboBox(
                    HaproxySettings.SUPPORTED_VERSIONS.keys,
                    textListCellRenderer { HaproxySettings.SUPPORTED_VERSIONS[it] ?: it },
                ).bindItem(
                    { settings.version },
                    { settings.version = it ?: HaproxySettings.DEFAULT_VERSION },
                ).comment("Directives that do not exist, or are deprecated, in this version are reported.")
            }
            row("Node.js executable:") {
                textFieldWithBrowseButton(
                    FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor().withTitle("Select Node.js Executable"),
                ).bindText(settings::nodePath)
                    .align(AlignX.FILL)
                    .comment("Leave empty to use <code>node</code> from PATH. Node.js runs the language server.")
            }
            row {
                checkBox("Validate HAProxy files")
                    .bindSelected(settings::validationEnabled)
                    .comment("Errors, warnings and lint findings while editing.")
            }
            row {
                checkBox(MISSING_FILES_LABEL)
                    .bindSelected(settings::reportMissingFiles)
                    .comment("Turn off when those files only exist on the load balancer.")
            }
            row {
                checkBox("Check TLS settings against the Mozilla profile:")
                    .bindSelected(settings::tlsLintEnabled)
                comboBox(
                    HaproxySettings.TLS_PROFILES.keys,
                    textListCellRenderer { HaproxySettings.TLS_PROFILES[it] ?: it },
                ).bindItem(
                    { settings.tlsProfile },
                    { settings.tlsProfile = it ?: HaproxySettings.DEFAULT_TLS_PROFILE },
                )
            }
            row {
                checkBox("Complete directives and options")
                    .bindSelected(settings::completionEnabled)
            }
            row {
                checkBox("Show \"Open in CertView\" above certificate references")
                    .bindSelected(settings::certViewCodeLens)
                    .comment(
                        if (HaproxyCertView.isInstalled()) {
                            "Opens the certificate in the CertView X.509 plugin."
                        } else {
                            "Needs the free <a href=\"https://plugins.jetbrains.com/plugin/30727-x-509-certificate-viewer\">CertView X.509</a> plugin."
                        },
                    )
            }
        }
    }

    override fun apply() {
        super.apply()
        HaproxyLspIntegrationProvider.resetNodeWarnings()
        ProjectManager.getInstance().openProjects.forEach(HaproxyLspIntegrationProvider::restart)
    }

    companion object {
        const val MISSING_FILES_LABEL = "Report missing acl -f and map files"

        private const val USE_DEFAULT = ""
    }
}
