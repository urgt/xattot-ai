package uz.gapir.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.gapir.core.LanguageChoice
import uz.gapir.core.LanguageMode
import uz.gapir.core.Settings
import uz.gapir.core.SettingsStore
import uz.gapir.core.UzbekVariant

class PrefsSettingsStore(context: Context, defaults: Settings) : SettingsStore {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val mutableSettings = MutableStateFlow(read(defaults))
    override val settings: StateFlow<Settings> = mutableSettings.asStateFlow()

    @Synchronized
    override fun update(transform: (Settings) -> Settings) {
        val next = transform(mutableSettings.value)
        mutableSettings.value = next
        prefs.edit {
            putString("mode", (next.languageMode as? LanguageMode.Fixed)?.choice?.encode())
            putString("lastDetected", next.lastDetected?.encode())
            putString("uzbekVariant", next.uzbekVariant.name)
            putBoolean("uzbekClassic", next.uzbekClassicLetters)
            putBoolean("accurate", next.accurate)
            putBoolean("lowPower", next.lowPower)
        }
    }

    private fun read(d: Settings) = Settings(
        languageMode = choice("mode")?.let { LanguageMode.Fixed(it) } ?: LanguageMode.Auto,
        lastDetected = choice("lastDetected"),
        uzbekVariant = UzbekVariant.entries.firstOrNull { it.name == prefs.getString("uzbekVariant", null) } ?: d.uzbekVariant,
        uzbekClassicLetters = prefs.getBoolean("uzbekClassic", d.uzbekClassicLetters),
        accurate = prefs.getBoolean("accurate", d.accurate),
        lowPower = prefs.getBoolean("lowPower", d.lowPower),
    )

    private fun LanguageChoice.encode() = "$modelId:$code"

    private fun choice(key: String): LanguageChoice? =
        prefs.getString(key, null)?.split(':', limit = 2)?.takeIf { it.size == 2 }?.let { LanguageChoice(it[0], it[1]) }
}
