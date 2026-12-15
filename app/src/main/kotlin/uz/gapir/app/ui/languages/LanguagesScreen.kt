package uz.gapir.app.ui.languages

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import uz.gapir.app.R
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.Navigator
import uz.gapir.app.ui.common.OfferCell
import uz.gapir.app.ui.common.languageName
import uz.gapir.app.ui.common.megabytes
import uz.gapir.app.ui.common.modelTitle
import uz.gapir.app.ui.common.nativeName
import uz.gapir.app.ui.common.offers
import uz.gapir.app.ui.common.recommendedLanguages
import uz.gapir.app.ui.kit.Alert
import uz.gapir.app.ui.kit.AlertButton
import uz.gapir.app.ui.kit.BackAction
import uz.gapir.app.ui.kit.ButtonRole
import uz.gapir.app.ui.kit.Cell
import uz.gapir.app.ui.kit.LargeTitleScreen
import uz.gapir.app.ui.kit.SearchField
import uz.gapir.app.ui.kit.TextAction
import uz.gapir.app.ui.kit.group
import uz.gapir.app.ui.kit.sectionFooter
import uz.gapir.app.ui.kit.sectionHeader
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.LanguageOffer
import uz.gapir.core.LanguageOffers
import uz.gapir.core.ModelInfo
import uz.gapir.core.ModelState

@Composable
fun Languages(navigator: Navigator) {
    val models = LocalContainer.current.models
    val states by models.states.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<ModelInfo?>(null) }

    val catalog = models.catalog.models
    val installed = catalog.filter { states[it.id] == ModelState.Installed }
    val all = remember(catalog) { offers(catalog) }
    val matches = all.filter { query.isBlank() || searchText(it).contains(query.trim(), ignoreCase = true) }
    val missing = matches.filter { !LanguageOffers.available(it.language, installed) }
    val recommended = recommendedLanguages().mapNotNull { code -> missing.firstOrNull { it.language == code } }
    val others = missing - recommended.toSet()
    val shownInstalled = installed.filter { model -> query.isBlank() || matches.any { it.model == model } }

    LargeTitleScreen(
        title = stringResource(R.string.languages),
        leading = { BackAction(stringResource(R.string.recordings), navigator::back) },
    ) {
        item(key = "search") {
            SearchField(query, { query = it }, stringResource(R.string.search), Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        if (shownInstalled.isNotEmpty()) {
            item(key = "title-on-phone") { SectionTitle(R.string.on_phone) }
            group(shownInstalled, key = { "installed-" + it.id }) { model ->
                Cell(
                    title = modelTitle(model),
                    subtitle = megabytes(model.file.installedBytes),
                    titleLines = 2,
                    trailing = { TextAction(stringResource(R.string.delete), { deleting = model }, color = Gapir.colors.red) },
                )
            }
        }
        offerSection(R.string.recommended, recommended, states)
        offerSection(R.string.all_languages, others, states)
        if (missing.isNotEmpty()) sectionFooter(R.string.languages_footer)
        if (matches.isEmpty()) sectionHeader(R.string.nothing_found)
    }

    deleting?.let { model ->
        Alert(
            title = stringResource(R.string.delete_model_question, modelTitle(model)),
            message = stringResource(R.string.delete_model_text),
            buttons = listOf(
                AlertButton(stringResource(R.string.cancel), ButtonRole.Cancel) { deleting = null },
                AlertButton(stringResource(R.string.delete), ButtonRole.Destructive) {
                    deleting = null
                    models.delete(model.id)
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}

private fun LazyListScope.offerSection(
    title: Int,
    offers: List<LanguageOffer>,
    states: Map<String, ModelState>,
) {
    if (offers.isEmpty()) return
    item(key = "title-$title") { SectionTitle(title) }
    group(offers, key = { "offer-" + it.language }) { OfferCell(it, states[it.model.id] ?: ModelState.NotInstalled) }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        stringResource(title),
        style = Gapir.type.title3,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp),
    )
}

private fun searchText(offer: LanguageOffer): String =
    listOf(languageName(offer.language), nativeName(offer.language), offer.language, offer.model.id)
        .plus(Locale.forLanguageTag(offer.language).getDisplayLanguage(Locale.ENGLISH))
        .joinToString(" ")
