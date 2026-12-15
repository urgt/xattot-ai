package uz.gapir.core

import kotlinx.coroutines.flow.StateFlow

data class Settings(
    val languageMode: LanguageMode = LanguageMode.Auto,
    val lastDetected: LanguageChoice? = null,
    val uzbekVariant: UzbekVariant = UzbekVariant.Mixed,
    val uzbekClassicLetters: Boolean = true,
    val accurate: Boolean = true,
    val lowPower: Boolean = false,
) {
    val beam: Int get() = if (accurate) 4 else 1

    val textProcessors: List<TextProcessor>
        get() = listOfNotNull(UzbekClassicLetters.takeIf { uzbekClassicLetters })
}

interface SettingsStore {
    val settings: StateFlow<Settings>
    fun update(transform: (Settings) -> Settings)
}
