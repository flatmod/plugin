package me.jxsnack.flatmod.lang

import com.intellij.codeInsight.completion.AddSpaceInsertHandler
import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.util.TextRange

class FlatmodCompletionContributor : CompletionContributor() {
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        val document = parameters.editor.document
        val lineStart = document.getLineStartOffset(document.getLineNumber(parameters.offset))
        val words = document.getText(TextRange(lineStart, parameters.offset))
            .trimStart()
            .split(Regex("""\s+"""))
        val matching = result.withPrefixMatcher(words.last())

        if (words.size == 1) {
            STATEMENTS.keys.forEach {
                matching.addElement(
                    LookupElementBuilder.create(it).bold().withInsertHandler(AddSpaceInsertHandler.INSTANCE)
                )
            }
        } else if (words.size == 2 && (words.first() == "require" || words.first() == "follow")) {
            matching.addElement(LookupElementBuilder.create("github.com/"))
        }

        if (words.size == 2 && words.first() == "require") {
            matching.addElement(LookupElementBuilder.create("git@"))
            matching.addElement(LookupElementBuilder.create("maven@"))
        }
    }
}