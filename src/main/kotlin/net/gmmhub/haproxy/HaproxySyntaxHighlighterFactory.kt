package net.gmmhub.haproxy

import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import org.jetbrains.plugins.textmate.language.syntax.highlighting.TextMateSyntaxHighlighterFactory

/**
 * TextMate picks a grammar by exact file name or extension only; it ignores `filenamePatterns`.
 * Every file this plugin treats as HAProxy is highlighted as if it were named `haproxy.cfg`,
 * so `haproxy-edge.cfg`, `haproxy/edge.conf` and files detected by their headers get the HAProxy grammar.
 */
class HaproxySyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    private val textMate = TextMateSyntaxHighlighterFactory()

    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?): SyntaxHighlighter =
        textMate.getSyntaxHighlighter(project, grammarFile(virtualFile))

    companion object {
        private val GRAMMAR_FILE = LightVirtualFile("haproxy.cfg")

        internal fun grammarFile(file: VirtualFile?): VirtualFile? =
            if (file != null && HaproxyFiles.isHaproxyConfig(file)) GRAMMAR_FILE else file
    }
}
