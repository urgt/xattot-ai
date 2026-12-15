package uz.gapir.app.ui.common

import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import uz.gapir.app.R
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.kit.Cell
import uz.gapir.app.ui.kit.DownloadRing
import uz.gapir.app.ui.kit.PillButton
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.LanguageOffer
import uz.gapir.core.LanguageOffers
import uz.gapir.core.ModelInfo
import uz.gapir.core.ModelState

/** Languages to show first: Uzbek, Russian, English and the phone's own. */
fun recommendedLanguages(): List<String> = listOf("uz", "ru", "en", Locale.getDefault().language).distinct()

fun offers(catalog: List<ModelInfo>): List<LanguageOffer> = LanguageOffers.of(catalog).sortedBy { languageName(it.language) }

/** Download button, progress ring or retry, App Store style. */
@Composable
fun DownloadControl(model: ModelInfo, state: ModelState) {
    val models = LocalContainer.current.models
    when (state) {
        is ModelState.Downloading -> DownloadRing(state.progress, onCancel = { models.cancel(model.id) })
        ModelState.Queued -> DownloadRing(null, onCancel = { models.cancel(model.id) })
        is ModelState.Failed -> PillButton(stringResource(R.string.retry), onClick = { models.download(model.id) })
        ModelState.Installed -> Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = Gapir.colors.green)
        ModelState.NotInstalled -> PillButton(stringResource(R.string.download), onClick = { models.download(model.id) })
    }
}

@Composable
fun OfferCell(offer: LanguageOffer, state: ModelState) {
    val parts = buildList {
        add(megabytes(offer.model.file.downloadBytes))
        if (offer.companions.isNotEmpty()) add(stringResource(R.string.with_languages, companionNames(offer.companions)))
    }
    Cell(
        title = languageName(offer.language),
        subtitle = when (state) {
            is ModelState.Failed -> stringResource(R.string.download_failed)
            else -> parts.joinToString(" · ")
        },
        trailing = { DownloadControl(offer.model, state) },
    )
}
