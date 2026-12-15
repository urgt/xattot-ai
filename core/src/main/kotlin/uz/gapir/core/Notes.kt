package uz.gapir.core

import kotlinx.coroutines.flow.StateFlow
import java.io.File

enum class NoteSource { Microphone, File }

data class Note(
    val id: String,
    val createdAt: Long,
    val durationMs: Long,
    val language: String,
    val source: NoteSource,
    val sourceName: String? = null,
    val words: List<Word>,
    val editedText: String? = null,
)

data class NoteSummary(
    val id: String,
    val createdAt: Long,
    val durationMs: Long,
    val language: String,
    val source: NoteSource,
    val sourceName: String?,
    val text: String,
)

interface NotesRepository {
    /** Newest first. */
    val notes: StateFlow<List<NoteSummary>>
    fun newId(): String
    fun audioFile(id: String): File
    suspend fun load(id: String): Note?
    suspend fun save(note: Note)
    suspend fun delete(id: String)
}
