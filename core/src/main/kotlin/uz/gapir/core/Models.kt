package uz.gapir.core

import kotlinx.coroutines.flow.StateFlow
import java.io.File

data class RemoteFile(val gzName: String, val sha256: String, val downloadBytes: Long, val installedBytes: Long) {
    val name: String get() = gzName.removeSuffix(".gz")
}

data class ModelInfo(val id: String, val languages: List<String>, val file: RemoteFile) {
    val baseLanguages: List<String> get() = languages.map(::languageBase).distinct()
}

data class Catalog(
    val baseUrl: String,
    val models: List<ModelInfo>,
    val vad: RemoteFile,
    val paragraphs: RemoteFile,
    val languageId: RemoteFile,
) {
    val support: List<RemoteFile> get() = listOf(vad, paragraphs, languageId)
    fun model(id: String): ModelInfo? = models.firstOrNull { it.id == id }
}

sealed interface ModelState {
    data object NotInstalled : ModelState
    data object Queued : ModelState
    data class Downloading(val progress: Float) : ModelState
    data object Installed : ModelState
    data class Failed(val message: String) : ModelState
}

data class ModelFiles(val asr: File, val vad: File, val paragraphs: File?, val languageId: File?)

interface ModelStore {
    val catalog: Catalog
    val states: StateFlow<Map<String, ModelState>>
    fun installed(): List<ModelInfo>
    fun files(modelId: String): ModelFiles?
    fun download(modelId: String)
    fun cancel(modelId: String)
    fun delete(modelId: String)
}
