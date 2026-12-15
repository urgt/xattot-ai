package uz.gapir.app.ui.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import uz.gapir.core.TextProcessor
import uz.gapir.core.Word
import uz.gapir.core.processed

fun processedText(text: String, language: String, processors: List<TextProcessor>): String =
    listOf(Word(text, 0f, 0f)).processed(language, processors).single().text

fun styledWords(vararg parts: Pair<List<Word>, SpanStyle?>): AnnotatedString = buildAnnotatedString {
    var lineStart = true
    for ((words, style) in parts) {
        val start = length
        for (word in words) {
            if (word.isBreak) {
                append('\n')
                lineStart = true
                continue
            }
            if (!word.joined && !lineStart) append(' ')
            append(word.text)
            lineStart = false
        }
        if (style != null) addStyle(style, start, length)
    }
}
