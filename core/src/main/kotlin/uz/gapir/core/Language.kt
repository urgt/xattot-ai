package uz.gapir.core

/** "uz-Latin-Russian" → "uz", "sr_latn" → "sr". */
fun languageBase(code: String): String = code.substringBefore('-').substringBefore('_').lowercase()

fun languageVariant(code: String): String? = code.drop(languageBase(code).length).trimStart('-', '_').ifEmpty { null }

enum class UzbekVariant(val code: String) {
    Mixed("uz-Latin-Russian"),
    Latin("uz-Latn"),
    Cyrillic("uz-Cyrl"),
}

data class LanguageChoice(val modelId: String, val code: String)

sealed interface LanguageMode {
    data object Auto : LanguageMode
    data class Fixed(val choice: LanguageChoice) : LanguageMode
}

/** Speech seconds heard and language probabilities, most likely first. */
data class LanguageGuess(val seconds: Float, val probabilities: List<Pair<String, Float>>)

sealed interface Detection {
    data class Use(val choice: LanguageChoice, val probability: Float) : Detection
    data class Missing(val language: String, val model: ModelInfo) : Detection
    data object Unsure : Detection
}

object LanguagePolicy {
    private val preferred = mapOf(
        "en" to listOf("en-ru-uk", "en-es-it-pt", "en-fa", "en-km", "uz"),
        "ru" to listOf("en-ru-uk", "uz"),
    )

    fun choiceFor(language: String, models: List<ModelInfo>, uzbek: UzbekVariant): LanguageChoice? {
        val base = languageBase(language)
        val order = preferred[base].orEmpty()
        val model = order.firstNotNullOfOrNull { id -> models.firstOrNull { it.id == id } }
            ?: models.firstOrNull { base in it.baseLanguages }
            ?: return null
        val code = when {
            model.id == "uz" && (base == "uz" || base == "ru") -> if (base == "ru") UzbekVariant.Mixed.code else uzbek.code
            else -> model.languages.firstOrNull { it == language }
                ?: model.languages.firstOrNull { languageBase(it) == base }
                ?: return null
        }
        return LanguageChoice(model.id, code)
    }

    fun defaultChoice(models: List<ModelInfo>, uzbek: UzbekVariant): LanguageChoice? =
        choiceFor("ru", models, uzbek)
            ?: models.firstOrNull()?.let { LanguageChoice(it.id, it.languages.first()) }

    fun detect(
        guess: LanguageGuess,
        minProbability: Float,
        installed: List<ModelInfo>,
        catalog: List<ModelInfo>,
        uzbek: UzbekVariant,
    ): Detection {
        val (language, probability) = guess.probabilities.firstOrNull() ?: return Detection.Unsure
        if (probability < minProbability || language == "other") return Detection.Unsure
        choiceFor(language, installed, uzbek)?.let { return Detection.Use(it, probability) }
        val suggestion = choiceFor(language, catalog, uzbek) ?: return Detection.Unsure
        return Detection.Missing(language, catalog.first { it.id == suggestion.modelId })
    }
}

/** A language the user can download on its own: it comes with [model], which may also bring other languages. */
data class LanguageOffer(val language: String, val model: ModelInfo) {
    val companions: List<String> get() = model.baseLanguages.filter { it != language }
}

object LanguageOffers {
    fun of(catalog: List<ModelInfo>): List<LanguageOffer> =
        catalog.flatMap { it.baseLanguages }.distinct().mapNotNull { language ->
            val choice = LanguagePolicy.choiceFor(language, catalog, UzbekVariant.Mixed) ?: return@mapNotNull null
            LanguageOffer(language, catalog.first { it.id == choice.modelId })
        }

    fun available(language: String, installed: List<ModelInfo>): Boolean = installed.any { language in it.baseLanguages }
}
