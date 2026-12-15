package uz.gapir.app

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import uz.gapir.core.DictationPhase
import uz.gapir.core.ModelState

/** Keeps recording, file transcription and downloads alive while the app is in the background. */
class WorkService : Service() {
    private val scope = MainScope()
    private var observer: Job? = null
    private var lastStartId = 0
    private val container get() = (application as GapirApp).container

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationManagerCompat.from(this).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(getString(R.string.notification_channel))
                .build(),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        promote(container.currentWork())
        if (intent?.action == ACTION_STOP) stopWork()
        if (observer == null) {
            observer = scope.launch {
                container.work.conflate().collect { work ->
                    if (work == null) {
                        ServiceCompat.stopForeground(this@WorkService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf(lastStartId)
                    } else {
                        promote(work)
                        delay(500)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopWork()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun stopWork() {
        val c = container
        when {
            c.dictation.state.value.active -> c.dictation.stop()
            c.files.state.value.active -> c.files.cancel()
            else -> c.models.states.value.forEach { (id, state) ->
                if (state is ModelState.Downloading || state == ModelState.Queued) c.models.cancel(id)
            }
        }
    }

    private fun promote(work: Work?) {
        val recording = work?.dictation != null
        var type = 0
        if (recording && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (!recording || work?.fileProgress != null || work?.downloadProgress != null) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION, notification(work), type) }
            .onFailure { Log.w("Gapir", "foreground service", it) }
    }

    private fun notification(work: Work?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, WorkService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        val fileProgress = work?.fileProgress
        val downloadProgress = work?.downloadProgress
        when {
            work?.dictation != null -> {
                val paused = work.dictation == DictationPhase.Paused
                builder.setContentTitle(getString(if (paused) R.string.notification_paused else R.string.notification_recording))
                if (!paused) {
                    builder.setShowWhen(true)
                        .setUsesChronometer(true)
                        .setWhen(System.currentTimeMillis() - container.dictation.elapsedMs.value)
                }
                builder.addAction(0, getString(R.string.stop), stop)
            }
            fileProgress != null -> builder.setContentTitle(getString(R.string.notification_file))
                .setProgress(100, (fileProgress * 100).toInt(), false)
                .addAction(0, getString(R.string.cancel), stop)
            downloadProgress != null -> builder.setContentTitle(getString(R.string.notification_download))
                .setProgress(100, (downloadProgress * 100).toInt(), downloadProgress == 0f)
                .addAction(0, getString(R.string.cancel), stop)
            else -> builder.setContentTitle(getString(R.string.app_name))
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL = "work"
        private const val NOTIFICATION = 1
        private const val ACTION_STOP = "uz.gapir.app.STOP"

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, WorkService::class.java)) }
                .onFailure { Log.w("Gapir", "cannot start service", it) }
        }
    }
}
