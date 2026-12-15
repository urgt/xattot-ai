package uz.gapir.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import uz.gapir.app.AppContainer
import uz.gapir.app.R
import uz.gapir.app.ui.common.errorText
import uz.gapir.app.ui.common.languageLabel
import uz.gapir.app.ui.common.modelTitle
import uz.gapir.app.ui.kit.Alert
import uz.gapir.app.ui.kit.AlertButton
import uz.gapir.app.ui.kit.ButtonRole
import uz.gapir.app.ui.kit.DownloadRing
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.FilePhase
import uz.gapir.core.FileState

@Composable
fun GapirRoot(container: AppContainer) {
    val nav = rememberNavController()
    val navigator = remember(nav) { Navigator(nav) }
    val job by container.files.state.collectAsStateWithLifecycle()

    LaunchedEffect(job.noteId, job.phase) {
        val id = job.noteId ?: return@LaunchedEffect
        if (job.phase == FilePhase.Idle) {
            container.files.reset()
            navigator.openNote(id)
        }
    }

    CompositionLocalProvider(LocalContainer provides container) {
        Box(Modifier.fillMaxSize().background(Gapir.colors.background)) {
            val duration = 380
            NavHost(
                nav,
                startDestination = HomeScreen.route,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { slideInHorizontally(tween(duration)) { it } },
                exitTransition = { slideOutHorizontally(tween(duration)) { -it / 3 } },
                popEnterTransition = { slideInHorizontally(tween(duration)) { -it / 3 } },
                popExitTransition = { slideOutHorizontally(tween(duration)) { it } },
            ) {
                for (screen in screens) {
                    composable(screen.route) { entry -> screen.content(navigator, entry) }
                }
            }
            AnimatedVisibility(
                job.active,
                enter = slideInVertically { -it * 2 },
                exit = slideOutVertically { -it * 2 },
                modifier = Modifier.align(Alignment.TopCenter),
            ) { FileActivity(job) }
        }

        job.error?.let { error ->
            Alert(
                title = stringResource(R.string.transcription_failed),
                message = errorText(error),
                buttons = listOf(AlertButton(stringResource(R.string.ok), ButtonRole.Cancel, container.files::reset)),
                onDismiss = container.files::reset,
            )
        }
    }
}

/** A floating capsule at the top while a file is being transcribed, like a Live Activity. */
@Composable
private fun FileActivity(job: FileState) {
    val container = LocalContainer.current
    val colors = Gapir.colors
    Row(
        Modifier
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .shadow(16.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(if (colors.dark) colors.elevated else colors.grouped)
            .padding(start = 18.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false).padding(end = 12.dp)) {
            Text(job.name, style = Gapir.type.subheadline.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            val status = when {
                job.suggestion != null -> stringResource(R.string.missing_model, modelTitle(job.suggestion!!))
                job.phase == FilePhase.Decoding -> stringResource(R.string.file_decoding)
                job.phase == FilePhase.Detecting -> stringResource(R.string.file_detecting)
                else -> stringResource(R.string.file_transcribing_percent, (job.progress * 100).toInt()) +
                    job.language?.let { "  ·  " + languageLabel(it) }.orEmpty()
            }
            Text(status, style = Gapir.type.footnote, color = colors.secondaryLabel, maxLines = 2)
        }
        val progress = job.progress.takeIf { job.phase != FilePhase.Detecting && job.phase != FilePhase.Decoding }
        DownloadRing(progress, onCancel = container.files::cancel, modifier = Modifier.size(30.dp))
    }
}
