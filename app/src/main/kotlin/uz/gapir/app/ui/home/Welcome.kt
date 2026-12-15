package uz.gapir.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import uz.gapir.app.R
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LanguagesScreen
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.Navigator
import uz.gapir.app.ui.common.OfferCell
import uz.gapir.app.ui.common.offers
import uz.gapir.app.ui.common.recommendedLanguages
import uz.gapir.app.ui.kit.Cell
import uz.gapir.app.ui.kit.Chevron
import uz.gapir.app.ui.kit.group
import uz.gapir.app.ui.kit.sectionFooter
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.ModelState

/** First launch: what the app does, and the language to download. */
@Composable
fun Welcome(navigator: Navigator, states: Map<String, ModelState>) {
    val colors = Gapir.colors
    val catalog = LocalContainer.current.models.catalog.models
    val recommended = remember(catalog) {
        val all = offers(catalog)
        recommendedLanguages().mapNotNull { code -> all.firstOrNull { it.language == code } }
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    LazyColumn(
        Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(top = insets.calculateTopPadding() + 40.dp, bottom = insets.calculateBottomPadding() + 32.dp),
    ) {
        item(key = "hero") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppMark()
                Text(
                    stringResource(R.string.welcome_title),
                    style = Gapir.type.largeTitle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 24.dp),
                )
                Text(
                    stringResource(R.string.tagline),
                    style = Gapir.type.title3,
                    color = Gapir.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 28.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Feature(AppIcons.Waveform, colors.red, R.string.feature_live, R.string.feature_live_text)
                    Feature(AppIcons.Offline, colors.tint, R.string.feature_offline, R.string.feature_offline_text)
                    Feature(AppIcons.Lock, colors.green, R.string.feature_private, R.string.feature_private_text)
                }
                Text(
                    stringResource(R.string.choose_language),
                    style = Gapir.type.title3,
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 10.dp, start = 4.dp),
                )
            }
        }
        group(recommended, key = { it.language }) { OfferCell(it, states[it.model.id] ?: ModelState.NotInstalled) }
        item(key = "spacer") { Box(Modifier.padding(top = 20.dp)) }
        group(listOf(Unit), key = { "all" }) {
            Cell(
                stringResource(R.string.all_languages),
                titleColor = colors.tint,
                trailing = { Chevron() },
                onClick = { navigator.open(LanguagesScreen) },
            )
        }
        sectionFooter(R.string.welcome_footer)
    }
}

@Composable
private fun AppMark() {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.size(92.dp).clip(shape).background(Color(0xFF111111)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(138.dp))
    }
}

@Composable
private fun Feature(icon: ImageVector, color: Color, title: Int, text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(36.dp), tint = color)
        Column(Modifier.padding(start = 18.dp)) {
            Text(stringResource(title), style = Gapir.type.headline)
            Text(stringResource(text), style = Gapir.type.subheadline, color = Gapir.colors.secondaryLabel)
        }
    }
}
