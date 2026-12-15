package uz.gapir.core

import java.util.Locale

data class ExportDocument(val words: List<Word>, val text: String)

/** A file format a transcript can be shared as; add one to [exporters] to offer it in the app. */
interface Exporter {
    val label: String
    val extension: String
    val mimeType: String
    fun export(document: ExportDocument): String
}

val exporters: List<Exporter> = listOf(TextExporter, SrtExporter)

object TextExporter : Exporter {
    override val label = "TXT"
    override val extension = "txt"
    override val mimeType = "text/plain"
    override fun export(document: ExportDocument) = document.text + "\n"
}

object SrtExporter : Exporter {
    override val label = "SRT"
    override val extension = "srt"
    override val mimeType = "application/x-subrip"

    private const val MAX_SECONDS = 6f
    private const val MAX_CHARS = 80
    private const val PAUSE = 1.2f

    override fun export(document: ExportDocument): String = cues(document.words).mapIndexed { i, cue ->
        "${i + 1}\n${time(cue.first().start)} --> ${time(cue.last().end)}\n${cue.plainText()}\n"
    }.joinToString("\n")

    internal fun cues(words: List<Word>): List<List<Word>> {
        val cues = mutableListOf<List<Word>>()
        var cue = mutableListOf<Word>()
        for (word in words) {
            if (word.isBreak) {
                if (cue.isNotEmpty()) cues += cue
                cue = mutableListOf()
                continue
            }
            val last = cue.lastOrNull()
            val full = last != null && (
                word.end - cue.first().start > MAX_SECONDS ||
                    cue.plainText().length + word.text.length + 1 > MAX_CHARS ||
                    word.start - last.end > PAUSE ||
                    (last.text.last() in ".?!…。？！" && last.end - cue.first().start > 1f)
                )
            if (full) {
                cues += cue
                cue = mutableListOf()
            }
            cue += word
        }
        if (cue.isNotEmpty()) cues += cue
        return cues
    }

    private fun time(seconds: Float): String {
        val ms = (seconds * 1000).toLong()
        return "%02d:%02d:%02d,%03d".format(Locale.ROOT, ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000)
    }
}
