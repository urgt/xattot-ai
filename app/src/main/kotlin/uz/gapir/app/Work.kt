package uz.gapir.app

import uz.gapir.core.DictationPhase
import uz.gapir.core.DictationState
import uz.gapir.core.FileState
import uz.gapir.core.ModelState

/** What is running now; while it is not null, [WorkService] keeps the process in the foreground. */
data class Work(val dictation: DictationPhase?, val fileProgress: Float?, val downloadProgress: Float?) {
    companion object {
        fun of(dictation: DictationState, file: FileState, models: Map<String, ModelState>): Work? {
            val downloads = models.values.mapNotNull {
                when (it) {
                    is ModelState.Downloading -> it.progress
                    ModelState.Queued -> 0f
                    else -> null
                }
            }
            return Work(
                dictation.phase.takeIf { dictation.active },
                file.progress.takeIf { file.active },
                downloads.maxOrNull(),
            ).takeIf { it.dictation != null || it.fileProgress != null || it.downloadProgress != null }
        }
    }
}
