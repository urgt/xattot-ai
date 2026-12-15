package uz.gapir.app.ui.note

import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

class NotePlayer(file: File) {
    private val player = MediaPlayer().apply {
        setDataSource(file.path)
        prepare()
    }
    val duration = player.duration.coerceAtLeast(1)

    var playing by mutableStateOf(false)
        private set
    var position by mutableIntStateOf(0)
        private set
    var speed by mutableFloatStateOf(1f)
        private set

    init {
        player.setOnCompletionListener {
            playing = false
            position = duration
        }
    }

    fun toggle() = if (playing) pause() else play()

    fun play() {
        if (position >= duration - 50) seek(0)
        player.start()
        // setting a speed starts a paused MediaPlayer, so it is only set while playing
        player.playbackParams = player.playbackParams.setSpeed(speed)
        playing = true
    }

    fun pause() {
        if (!playing) return
        player.pause()
        playing = false
    }

    fun seek(ms: Int) {
        player.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
        position = ms
    }

    fun nextSpeed() {
        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
        if (playing) player.playbackParams = player.playbackParams.setSpeed(speed)
    }

    fun refresh() {
        if (playing) position = player.currentPosition
    }

    fun release() = player.release()

    private companion object {
        val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)
    }
}
