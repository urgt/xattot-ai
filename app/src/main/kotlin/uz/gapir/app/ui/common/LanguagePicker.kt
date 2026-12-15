package uz.gapir.app.ui.common

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.gapir.app.R
import uz.gapir.app.ui.kit.Cell
import uz.gapir.app.ui.kit.Checkmark
import uz.gapir.app.ui.kit.Chevron
import uz.gapir.app.ui.kit.Sheet
import uz.gapir.app.ui.kit.group
import uz.gapir.app.ui.kit.sectionHeader
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.LanguageChoice
import uz.gapir.core.LanguageMode
import uz.gapir.core.ModelInfo
import uz.gapir.core.UzbekVariant
import uz.gapir.core.languageBase

@OptIn(ExperimentalMaterial3Api::class)
/** [selected] is null when the list offers only languages, without "automatically". */
@Composable
fun LanguagePicker(
    installed: List<ModelInfo>,
    selected: LanguageMode?,
    onSelect: (LanguageMode) -> Unit,
    onMore: () -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(onDismiss, title = stringResource(R.string.language), done = stringResource(R.string.done)) {
        LazyColumn(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            if (selected != null) {
                sectionHeader(" ", key = "auto-space")
                group(listOf(LanguageMode.Auto), key = { "auto" }) {
                    Cell(
                        stringResource(R.string.auto_language_full),
                        subtitle = stringResource(R.string.auto_language_hint),
                        trailing = { Checkmark(selected == LanguageMode.Auto) },
                        onClick = { onSelect(LanguageMode.Auto) },
                    )
                }
            }
            for (model in installed) {
                val order = model.id.split('-')
                val choices = model.languages
                    .sortedWith(compareBy({ order.indexOf(languageBase(it)).takeIf { i -> i >= 0 } ?: order.size }, { it != UzbekVariant.Mixed.code }))
                    .map { LanguageChoice(model.id, it) }
                sectionHeader(modelTitle(model), key = "model-" + model.id)
                group(choices, key = { it.modelId + "/" + it.code }) { choice ->
                    Cell(
                        languageLabel(choice.code),
                        trailing = { Checkmark((selected as? LanguageMode.Fixed)?.choice == choice) },
                        onClick = { onSelect(LanguageMode.Fixed(choice)) },
                    )
                }
            }
            sectionHeader(" ", key = "more-space")
            group(listOf(Unit), key = { "more" }) {
                Cell(stringResource(R.string.download_more), titleColor = Gapir.colors.tint, trailing = { Chevron() }, onClick = onMore)
            }
        }
    }
}
