package uz.gapir.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.gapir.app.R
import uz.gapir.app.share.openLink
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LanguagesScreen
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.Navigator
import uz.gapir.app.ui.common.megabytes
import uz.gapir.app.ui.kit.BackAction
import uz.gapir.app.ui.kit.Cell
import uz.gapir.app.ui.kit.Checkmark
import uz.gapir.app.ui.kit.Chevron
import uz.gapir.app.ui.kit.IconBadge
import uz.gapir.app.ui.kit.IosSwitch
import uz.gapir.app.ui.kit.LargeTitleScreen
import uz.gapir.app.ui.kit.SegmentedControl
import uz.gapir.app.ui.kit.ValueText
import uz.gapir.app.ui.kit.group
import uz.gapir.app.ui.kit.sectionFooter
import uz.gapir.app.ui.kit.sectionHeader
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.ModelState
import uz.gapir.core.UzbekVariant

@Composable
fun SettingsContent(navigator: Navigator) {
    val container = LocalContainer.current
    val store = container.settings
    val settings by store.settings.collectAsStateWithLifecycle()
    val modelStates by container.models.states.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = Gapir.colors
    val installed = container.models.catalog.models.filter { modelStates[it.id] == ModelState.Installed }
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }

    LargeTitleScreen(
        title = stringResource(R.string.settings),
        leading = { BackAction(stringResource(R.string.recordings), navigator::back) },
    ) {
        group(listOf(Unit), key = { "languages" }, separatorInset = 58.dp) {
            Cell(
                stringResource(R.string.languages),
                leading = { IconBadge(AppIcons.Globe, colors.tint) },
                trailing = {
                    ValueText(megabytes(installed.sumOf { it.file.installedBytes }))
                    Chevron()
                },
                onClick = { navigator.open(LanguagesScreen) },
            )
        }

        sectionHeader(R.string.uzbek)
        group(UzbekVariant.entries, key = { it }) { variant ->
            Cell(
                stringResource(
                    when (variant) {
                        UzbekVariant.Mixed -> R.string.uzbek_variant_mixed
                        UzbekVariant.Latin -> R.string.uzbek_variant_latin
                        UzbekVariant.Cyrillic -> R.string.uzbek_variant_cyrillic
                    },
                ),
                trailing = { Checkmark(settings.uzbekVariant == variant) },
                onClick = { store.update { it.copy(uzbekVariant = variant) } },
            )
        }
        sectionHeader(" ", key = "classic-space")
        group(listOf(Unit), key = { "classic" }) {
            Cell(
                stringResource(R.string.uzbek_classic),
                trailing = { IosSwitch(settings.uzbekClassicLetters) { on -> store.update { it.copy(uzbekClassicLetters = on) } } },
            )
        }
        sectionFooter(R.string.uzbek_classic_hint)

        sectionHeader(R.string.recognition)
        group(listOf(Unit), key = { "quality" }) {
            Box(Modifier.padding(12.dp)) {
                SegmentedControl(
                    listOf(stringResource(R.string.accurate), stringResource(R.string.fast)),
                    selected = if (settings.accurate) 0 else 1,
                    onSelect = { i -> store.update { it.copy(accurate = i == 0) } },
                )
            }
        }
        sectionFooter(R.string.quality_hint)
        sectionHeader(" ", key = "power-space")
        group(listOf(Unit), key = { "power" }) {
            Cell(
                stringResource(R.string.low_power),
                trailing = { IosSwitch(settings.lowPower) { on -> store.update { it.copy(lowPower = on) } } },
            )
        }
        sectionFooter(R.string.low_power_hint)

        sectionHeader(R.string.about)
        group(listOf(0, 1, 2), key = { "about-$it" }) { row ->
            when (row) {
                0 -> Cell(stringResource(R.string.version_title), trailing = { ValueText(version) })
                1 -> Cell(
                    stringResource(R.string.privacy_policy),
                    titleColor = colors.tint,
                    trailing = { Chevron() },
                    onClick = { openLink(context, "https://github.com/urgt/xattot-ai/blob/main/PRIVACY.md") },
                )
                else -> Cell(
                    stringResource(R.string.source_code),
                    titleColor = colors.tint,
                    trailing = { Chevron() },
                    onClick = { openLink(context, "https://github.com/urgt/xattot-ai") },
                )
            }
        }
        sectionFooter(R.string.about_text)
    }
}
