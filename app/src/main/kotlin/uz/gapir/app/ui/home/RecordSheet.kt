package uz.gapir.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.gapir.app.R
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.common.OfferCell
import uz.gapir.app.ui.common.dateTime
import uz.gapir.app.ui.common.duration
import uz.gapir.app.ui.common.languageLabel
import uz.gapir.app.ui.common.languageName
import uz.gapir.app.ui.kit.Alert
import uz.gapir.app.ui.kit.AlertButton
import uz.gapir.app.ui.kit.ButtonRole
import uz.gapir.app.ui.kit.Group
import uz.gapir.app.ui.kit.TextAction
import uz.gapir.app.ui.kit.pressable
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.DictationPhase
import uz.gapir.core.DictationState
import uz.gapir.core.LanguageOffer
import uz.gapir.core.ModelState
import uz.gapir.core.Settings

/** The recording card that slides up over the list, like in Voice Memos. */
@Composable
fun RecordSheet(state: DictationState, settings: Settings, modelStates: Map<String, ModelState>) {
    val colors = Gapir.colors
    val dictation = LocalContainer.current.dictation
    val startedAt = remember { System.currentTimeMillis() }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val paused = state.phase == DictationPhase.Paused

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            .background(colors.grouped)
            .clickable(remember { MutableInteractionSource() }, null) {}
            .navigationBarsPadding(),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).size(36.dp, 5.dp).clip(CircleShape).background(colors.tertiaryLabel))
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
            Text(stringResource(R.string.new_recording), style = Gapir.type.title2)
            val language = state.language?.let { languageLabel(it) }
            Text(
                listOfNotNull(dateTime(startedAt), language).joinToString("  ·  "),
                style = Gapir.type.subheadline,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val status = when {
                state.phase == DictationPhase.Preparing -> stringResource(R.string.preparing)
                state.phase == DictationPhase.Finishing -> stringResource(R.string.finishing)
                else -> null
            }
            if (status != null && state.transcript.isEmpty) {
                Text(status, style = Gapir.type.reading, color = colors.secondaryLabel, modifier = Modifier.padding(24.dp))
            } else {
                TranscriptView(state, settings.textProcessors)
            }
        }
        state.suggestion?.takeIf { modelStates[it.id] != ModelState.Installed }?.let { model ->
            val language = model.baseLanguages.first()
            Text(
                stringResource(R.string.missing_language, languageName(language)),
                style = Gapir.type.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(start = 36.dp, end = 36.dp, bottom = 6.dp),
            )
            Group(
                Modifier.padding(bottom = 8.dp),
                rows = listOf { OfferCell(LanguageOffer(language, model), modelStates[model.id] ?: ModelState.NotInstalled) },
            )
        }
        Text(
            if (state.detecting) stringResource(R.string.detecting) else " ",
            style = Gapir.type.footnote,
            color = colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        LiveWaveform(dictation.meter, paused, Modifier.height(88.dp).padding(vertical = 8.dp))
        Elapsed(paused)
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                TextAction(stringResource(R.string.cancel), { confirmDiscard = true }, color = colors.red, enabled = state.phase != DictationPhase.Finishing)
            }
            RecordButton(recording = true, onClick = dictation::stop, enabled = state.phase != DictationPhase.Finishing)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                PauseButton(paused, enabled = state.phase == DictationPhase.Recording || paused) {
                    if (paused) dictation.resume() else dictation.pause()
                }
            }
        }
    }

    if (confirmDiscard) {
        Alert(
            title = stringResource(R.string.discard_question),
            message = stringResource(R.string.discard_text),
            buttons = listOf(
                AlertButton(stringResource(R.string.keep_recording), ButtonRole.Cancel) { confirmDiscard = false },
                AlertButton(stringResource(R.string.delete), ButtonRole.Destructive) {
                    confirmDiscard = false
                    dictation.discard()
                },
            ),
            onDismiss = { confirmDiscard = false },
        )
    }
}

@Composable
private fun Elapsed(paused: Boolean) {
    val elapsed by LocalContainer.current.dictation.elapsedMs.collectAsStateWithLifecycle()
    Text(
        duration(elapsed),
        style = Gapir.type.largeTitle.copy(fontWeight = FontWeight.Light, fontSize = 40.sp, fontFeatureSettings = "tnum"),
        color = if (paused) Gapir.colors.secondaryLabel else Gapir.colors.label,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PauseButton(paused: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = Gapir.colors
    Box(
        Modifier.width(56.dp).height(56.dp).clip(CircleShape).background(colors.fill).pressable(enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (paused) AppIcons.Play else AppIcons.Pause,
            stringResource(if (paused) R.string.resume else R.string.pause),
            Modifier.size(24.dp),
            tint = if (paused) colors.red else colors.label,
        )
    }
}
