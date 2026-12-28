package me.jxsnack.flatmod.lang

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as Colors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement

// Coloring
private const val WORD = """(?:\s+(\S+))?"""
private const val REST = """(?:\s+(.*\S))?"""

// Validation
private const val ID = """[A-Za-z_]\w*(\.[A-Za-z_]\w*)*"""
private const val ANY = """.+"""

internal class Statement(
    val usage: String,
    highlight: String,
    valid: String,
    vararg val colors: TextAttributesKey,
) {
    val highlight = Regex("""^\s*$highlight""")
    val valid = Regex("""\s*$valid\s*""")
}

internal val STATEMENTS = mapOf(
    "group" to Statement(
        "group <id>",
        """(group)$WORD""",
        """group\s+$ID""",
        Colors.KEYWORD, Colors.IDENTIFIER
    ),
    "follow" to Statement(
        "follow <repository> <branch>",
        """(follow)$WORD$WORD""",
        """follow\s+$ANY\s+\S+""",
        Colors.KEYWORD, Colors.STRING, Colors.NUMBER
    ),
    "require" to Statement(
        "require [<vendor>@]<link> <version>",
        """(require)$WORD$WORD""",
        """require\s+$ANY\s+$ANY""",
        Colors.KEYWORD, Colors.STRING, Colors.NUMBER
    ),
    "maven" to Statement(
        "maven <repository>",
        """(maven)$REST""",
        """maven\s+\S.*""",
        Colors.KEYWORD, Colors.STRING
    ),
    "ignore" to Statement(
        "ignore <directory or file>",
        """(ignore)$REST""",
        """ignore\s+\S.*""",
        Colors.KEYWORD, Colors.STRING
    ),
)

private val LINE = Regex("""[^\r\n]+""")

class FlatmodAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is FlatmodFile) return
        LINE.findAll(element.text).forEach { annotateLine(it.value, it.range.first, holder) }
    }

    private fun annotateLine(line: String, offset: Int, holder: AnnotationHolder) {
        if (line.isBlank()) return

        val keyword = line.trim().substringBefore(' ').substringBefore('\t')
        val statement = STATEMENTS[keyword] ?: return holder.error(
            "Unknown keyword '$keyword'",
            TextRange.from(offset, line.length)
        )

        statement.highlight.find(line)?.let { match ->
            statement.colors.forEachIndexed { index, color ->
                val range = match.groups[index + 1]?.range ?: return@forEachIndexed
                holder.color(color, TextRange(offset + range.first, offset + range.last + 1))
            }
        }

        if (!statement.valid.matches(line)) {
            holder.error("Expected: ${statement.usage}", TextRange.from(offset, line.length))
        }
    }

    private fun AnnotationHolder.color(key: TextAttributesKey, range: TextRange) =
        newSilentAnnotation(HighlightSeverity.INFORMATION).range(range).textAttributes(key).create()

    private fun AnnotationHolder.error(message: String, range: TextRange) =
        newAnnotation(HighlightSeverity.ERROR, message).range(range).create()
}