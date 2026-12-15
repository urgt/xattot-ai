package uz.gapir.app.ui.common

import java.util.Locale
import uz.gapir.core.ModelInfo
import uz.gapir.core.languageBase
import uz.gapir.core.languageVariant

private val russian = Locale.forLanguageTag("ru")

private fun lowercaseName(code: String): String {
    val base = languageBase(code)
    return Locale.forLanguageTag(base).getDisplayLanguage(russian).ifEmpty { base }
}

private fun String.capitalized() = replaceFirstChar { it.titlecase(russian) }

fun languageName(code: String): String = lowercaseName(code).capitalized()

fun languageLabel(code: String): String {
    val name = languageName(code)
    val variant = languageVariant(code) ?: return name
    val note = when (variant.lowercase()) {
        "latin-russian" -> return "$name + русский"
        "latn" -> "латиница"
        "cyrl" -> "кириллица"
        "deva" -> "деванагари"
        "hira" -> "хирагана"
        "kana" -> "катакана"
        "hans" -> "упрощённые иероглифы"
        "hant" -> "традиционные иероглифы"
        "bokmål" -> "букмол"
        "nynorsk" -> "нюнорск"
        "gulf" -> "Залив"
        "levantine" -> "левантийский"
        else -> if (variant.length == 2) Locale.Builder().setRegion(variant).build().getDisplayCountry(russian) else variant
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

/** "английский, украинский" — the other languages a download brings. */
fun companionNames(languages: List<String>): String = languages.joinToString(", ") { lowercaseName(it) }
