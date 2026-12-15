package uz.gapir.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.gapir.core.Catalog
import uz.gapir.core.ModelFiles
import uz.gapir.core.ModelInfo
import uz.gapir.core.ModelState
import uz.gapir.core.ModelStore
import uz.gapir.core.RemoteFile

/**
 * Downloads models on demand (resumable, SHA-256 checked, unpacked into [dir]). Support files
 * (voice activity, paragraphs, language ID) come with the first model.
 */
class FileModelStore(
    private val dir: File,
    override val catalog: Catalog,
    private val scope: CoroutineScope,
) : ModelStore {
    private val mutableStates = MutableStateFlow(catalog.models.associate { it.id to stateOnDisk(it) })
    override val states: StateFlow<Map<String, ModelState>> = mutableStates.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val queue = Mutex()

    private fun path(file: RemoteFile) = File(dir, file.name)

    private fun present(file: RemoteFile) = path(file).length() == file.installedBytes

    private fun stateOnDisk(model: ModelInfo): ModelState =
        if (present(model.file) && catalog.support.all(::present)) ModelState.Installed else ModelState.NotInstalled

    private fun set(id: String, state: ModelState) = mutableStates.update { it + (id to state) }

    override fun installed(): List<ModelInfo> = catalog.models.filter { stateOnDisk(it) == ModelState.Installed }

    override fun files(modelId: String): ModelFiles? {
        val model = catalog.model(modelId)?.takeIf { stateOnDisk(it) == ModelState.Installed } ?: return null
        return ModelFiles(path(model.file), path(catalog.vad), path(catalog.paragraphs), path(catalog.languageId))
    }

    override fun download(modelId: String) {
        val model = catalog.model(modelId) ?: return
        if (jobs[modelId]?.isActive == true) return
        set(modelId, ModelState.Queued)
        jobs[modelId] = scope.launch(Dispatchers.IO) {
            try {
                queue.withLock {
                    val files = (catalog.support + model.file).filterNot(::present)
                    val total = files.sumOf { it.downloadBytes }.coerceAtLeast(1)
                    var done = 0L
                    set(modelId, ModelState.Downloading(0f))
                    for (file in files) {
                        fetch(file) { bytes -> set(modelId, ModelState.Downloading((done + bytes).toFloat() / total)) }
                        done += file.downloadBytes
                    }
                }
                set(modelId, stateOnDisk(model))
            } catch (e: CancellationException) {
                set(modelId, stateOnDisk(model))
                throw e
            } catch (e: Exception) {
                set(modelId, ModelState.Failed(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    override fun cancel(modelId: String) {
        jobs.remove(modelId)?.cancel()
    }

    override fun delete(modelId: String) {
        val model = catalog.model(modelId) ?: return
        cancel(modelId)
        path(model.file).delete()
        File(dir, "${model.file.gzName}.part").delete()
        set(modelId, ModelState.NotInstalled)
    }

    private suspend fun fetch(file: RemoteFile, progress: (Long) -> Unit) {
        dir.mkdirs()
        val part = File(dir, "${file.gzName}.part")
        if (part.length() > file.downloadBytes) part.delete()
        var have = part.length()
        if (have < file.downloadBytes) {
            val connection = URL(catalog.baseUrl + file.gzName).openConnection() as HttpURLConnection
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (have > 0) connection.setRequestProperty("Range", "bytes=$have-")
            try {
                val code = connection.responseCode
                val resumed = code == HttpURLConnection.HTTP_PARTIAL
                if (code != HttpURLConnection.HTTP_OK && !resumed) throw IOException("HTTP $code")
                if (!resumed) have = 0
                connection.inputStream.use { input ->
                    FileOutputStream(part, resumed).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            have += n
                            progress(have)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
        }
        if (sha256(part) != file.sha256) {
            part.delete()
            throw IOException("Файл повреждён при загрузке, попробуйте ещё раз")
        }
        val unpacked = File(dir, "${file.name}.tmp")
        GZIPInputStream(part.inputStream()).use { input -> unpacked.outputStream().use { input.copyTo(it) } }
        if (!unpacked.renameTo(path(file))) throw IOException("Не удалось сохранить ${file.name}")
        part.delete()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
