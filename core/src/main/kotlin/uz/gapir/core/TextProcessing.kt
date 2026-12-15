package uz.gapir.core

/** A step applied to recognized words before they are shown or exported. */
fun interface TextProcessor {
    fun process(words: List<Word>, language: String): List<Word>
}

fun List<Word>.processed(language: String, processors: List<TextProcessor>): List<Word> =
    processors.fold(this) { words, processor -> processor.process(words, language) }

/** The model writes Uzbek in the reform alphabet (ö ğ ş ç); this gives the current one (oʻ gʻ sh ch). */
object UzbekClassicLetters : TextProcessor {
    override fun process(words: List<Word>, language: String): List<Word> =
        if (languageBase(language) != "uz") words else words.map { it.copy(text = convert(it.text)) }

    fun convert(text: String): String {
        if (text.none { it in "öÖğĞşŞçÇ" }) return text
        return buildString {
            for ((i, c) in text.withIndex()) {
                val next = text.getOrNull(i + 1)
                val caps = if (next?.isLetter() == true) next.isUpperCase() else text.getOrNull(i - 1)?.isUpperCase() == true
                append(
                    when (c) {
                        'ö' -> "oʻ"
                        'Ö' -> "Oʻ"
                        'ğ' -> "gʻ"
                        'Ğ' -> "Gʻ"
                        'ş' -> "sh"
                        'Ş' -> if (caps) "SH" else "Sh"
                        'ç' -> "ch"
                        'Ç' -> if (caps) "CH" else "Ch"
                        else -> c
                    },
                )
            }
        }
    }
}
