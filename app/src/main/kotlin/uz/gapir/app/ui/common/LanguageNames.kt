package uz.gapir.app.ui.common

import java.util.Locale
import uz.gapir.core.ModelInfo
import uz.gapir.core.languageBase
import uz.gapir.core.languageVariant

private val translated = setOf("en", "ru", "uz")

/** The language the interface is shown in: the phone's, or English when there is no translation. */
fun uiLocale(): Locale = Locale.getDefault().takeIf { it.language in translated } ?: Locale.ENGLISH

private fun inUiLanguage(en: String, ru: String, uz: String): String = when (uiLocale().language) {
    "ru" -> ru
    "uz" -> uz
    else -> en
}

private fun lowercaseName(code: String): String {
    val base = languageBase(code)
    return Locale.forLanguageTag(base).getDisplayLanguage(uiLocale()).ifEmpty { base }
}

private fun String.capitalized() = replaceFirstChar { it.titlecase(uiLocale()) }

fun languageName(code: String): String = lowercaseName(code).capitalized()

fun languageLabel(code: String): String {
    val name = languageName(code)
    val variant = languageVariant(code) ?: return name
    val note = when (variant.lowercase()) {
        "latin-russian" -> return "$name + ${inUiLanguage("Russian", "русский", "ruscha")}"
        "latn" -> inUiLanguage("Latin", "латиница", "lotin")
        "cyrl" -> inUiLanguage("Cyrillic", "кириллица", "kirill")
        "deva" -> inUiLanguage("Devanagari", "деванагари", "devanagari")
        "hira" -> inUiLanguage("Hiragana", "хирагана", "hiragana")
        "kana" -> inUiLanguage("Katakana", "катакана", "katakana")
        "hans" -> inUiLanguage("Simplified", "упрощённые иероглифы", "soddalashtirilgan")
        "hant" -> inUiLanguage("Traditional", "традиционные иероглифы", "anʼanaviy")
        "bokmål" -> inUiLanguage("Bokmål", "букмол", "bukmol")
        "nynorsk" -> inUiLanguage("Nynorsk", "нюнорск", "nyunorsk")
        "gulf" -> inUiLanguage("Gulf", "Залив", "Fors koʻrfazi")
        "levantine" -> inUiLanguage("Levantine", "левантийский", "levant")
        else -> if (variant.length == 2) Locale.Builder().setRegion(variant).build().getDisplayCountry(uiLocale()) else variant
    }
    return "$name · $note"
}

fun modelTitle(model: ModelInfo): String {
    val order = model.id.split('-')
    val bases = model.baseLanguages.toMutableList()
    if (model.languages.any { languageVariant(it) == "Latin-Russian" }) bases.add(1.coerceAtMost(bases.size), "ru")
    return bases.distinct()
        .sortedBy { order.indexOf(it).takeIf { i -> i >= 0 } ?: order.size }
        .joinToString(", ") { lowercaseName(it) }
        .capitalized()
}

fun nativeName(code: String): String {
    val locale = Locale.forLanguageTag(languageBase(code))
    return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
}

/** "English, Ukrainian" — the other languages a download brings. */
fun companionNames(languages: List<String>): String = languages.joinToString(", ") { lowercaseName(it) }
