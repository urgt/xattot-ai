package uz.gapir.app.ui.common

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import uz.gapir.app.R
import uz.gapir.core.DictationError

@Composable
fun errorText(error: DictationError): String = when (error) {
    DictationError.NoModel -> stringResource(R.string.error_no_model)
    DictationError.NothingHeard -> stringResource(R.string.error_nothing_heard)
    is DictationError.Failed -> stringResource(R.string.error_failed, error.message)
}

fun duration(ms: Long): String {
    val seconds = ms / 1000
    return if (seconds >= 3600) {
        "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    } else {
        "%d:%02d".format(seconds / 60, seconds % 60)
    }
}

fun megabytes(bytes: Long): String = "%d %s".format((bytes + 500_000) / 1_000_000, if (uiLocale().language == "ru") "МБ" else "MB")

@Composable
fun shortDate(millis: Long): String {
    val context = LocalContext.current
    return when {
        DateUtils.isToday(millis) -> DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_TIME)
        DateUtils.isToday(millis + DateUtils.DAY_IN_MILLIS) -> stringResource(R.string.yesterday)
        else -> DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
    }
}

@Composable
fun dateTime(millis: Long): String = DateUtils.formatDateTime(
    LocalContext.current,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
)
