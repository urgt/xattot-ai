package uz.gapir.core

data class Word(val text: String, val start: Float, val end: Float, val joined: Boolean = false) {
    val isBreak: Boolean get() = text.isNotEmpty() && text.all { it == '\n' }
}

fun List<Word>.plainText(): String {
    val out = StringBuilder()
    for (word in this) {
        if (!word.isBreak && !word.joined && out.isNotEmpty() && out.last() != '\n') out.append(' ')
        out.append(word.text)
    }
    return out.toString().trim()
}

fun List<Word>.shifted(seconds: Float): List<Word> =
    if (seconds == 0f) this else map { it.copy(start = it.start + seconds, end = it.end + seconds) }

fun List<Word>.paragraphs(maxWords: Int = 80): List<List<Word>> {
    val result = mutableListOf<List<Word>>()
    var current = mutableListOf<Word>()
    fun flush() {
        if (current.isNotEmpty()) result += current
        current = mutableListOf()
    }
    for (word in this) {
        if (word.isBreak) {
            flush()
            continue
        }
        current += word
        val sentenceEnd = word.text.last() in ".?!…。？！"
        if (current.size >= maxWords && (sentenceEnd || current.size >= maxWords * 2)) flush()
    }
    flush()
    return result
}
