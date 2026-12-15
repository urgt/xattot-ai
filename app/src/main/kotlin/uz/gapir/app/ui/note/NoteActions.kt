package uz.gapir.app.ui.note

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import java.io.File
import uz.gapir.app.R
import uz.gapir.app.share.copyText
import uz.gapir.app.share.shareFile
import uz.gapir.app.share.shareText
import uz.gapir.app.share.writeExport
import uz.gapir.app.ui.AppIcons
import uz.gapir.core.ExportDocument
import uz.gapir.core.Note
import uz.gapir.core.Word
import uz.gapir.core.exporters

data class NoteContent(val note: Note, val text: String, val words: List<Word>, val audio: File) {
    val fileName: String get() = "xattot-${note.id}"
}

/** Something to do with a saved note; add an entry here to offer it in the note's share menu. */
class NoteAction(val label: (Context) -> String, val icon: ImageVector? = null, val run: (Context, NoteContent) -> Unit)

val noteActions: List<NoteAction> = listOf(
    NoteAction({ it.getString(R.string.copy) }, AppIcons.Copy) { context, note -> copyText(context, note.text) },
    NoteAction({ it.getString(R.string.share_text) }, AppIcons.Share) { context, note -> shareText(context, note.text) },
) + exporters.map { exporter ->
    NoteAction({ it.getString(R.string.export_file, exporter.label) }, AppIcons.Folder) { context, note ->
        val content = exporter.export(ExportDocument(note.words, note.text))
        val file = writeExport(context, "${note.fileName}.${exporter.extension}", content)
        shareFile(context, file, exporter.mimeType)
    }
} + NoteAction({ it.getString(R.string.share_audio) }, AppIcons.Waveform) { context, note ->
    shareFile(context, note.audio, "audio/wav", "${note.fileName}.wav")
}
