package net.gmmhub.haproxy

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.TemplateContextType

/** Live templates ported from the VS Code snippets apply in every file recognized as HAProxy. */
class HaproxyTemplateContextType : TemplateContextType("HAProxy") {
    override fun isInContext(templateActionContext: TemplateActionContext): Boolean =
        templateActionContext.file.originalFile.virtualFile?.let(HaproxyFiles::isHaproxyConfig) == true
}
