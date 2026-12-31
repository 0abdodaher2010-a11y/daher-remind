package com.daher.remind.alarm

import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.IBinder
import android.util.Log
import com.daher.remind.data.RemindDatabase
import com.daher.remind.data.Reminder
import com.daher.remind.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlertAudioService : Service() {
    private var player: MediaPlayer? = null
    private var audioJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        val reminderId = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        if (reminderId < 1) {
            stopSelf()
            return START_NOT_STICKY
        }
        activeReminderId = reminderId
        audioJob?.cancel()
        startForeground(
            reminderId,
            ReminderNotifications.build(
                this,
                Reminder(id = reminderId, title = getString(com.daher.remind.R.string.app_name), triggerAtMillis = System.currentTimeMillis())
            )
        )
        audioJob = CoroutineScope(Dispatchers.IO).launch {
            val reminder = RemindDatabase.get(this@AlertAudioService).reminders().getById(reminderId)
            if (reminder == null || reminder.completed || !reminder.enabled) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            val vibration = SettingsRepository(this@AlertAudioService).settings.first().vibration
            startForeground(
                reminder.id,
                ReminderNotifications.build(this@AlertAudioService, reminder, vibration)
            )
            play(reminder.soundUri, reminder.volume)
        }
        return START_NOT_STICKY
    }

    private fun play(sound: String, volume: Float) {
        runCatching { player?.release() }
        val uri = sound.takeIf { it.isNotBlank() }?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        try {
            player = newPlayer(uri, volume)
        } catch (error: Exception) {
            Log.e(TAG, "Unable to play selected reminder sound", error)
            val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (uri != defaultUri) {
                try {
                    player = newPlayer(defaultUri, volume)
                } catch (fallbackError: Exception) {
                    Log.e(TAG, "Unable to play the default alarm sound", fallbackError)
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            } else {
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
    }

    private fun newPlayer(uri: Uri, volume: Float): MediaPlayer =
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(this@AlertAudioService, uri)
            isLooping = false
            setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
            setOnPreparedListener { mediaPlayer ->
                mediaPlayer.start()
            }
            setOnCompletionListener {
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
            prepareAsync()
        }

    override fun onDestroy() {
        audioJob?.cancel()
        runCatching { player?.stop() }
        player?.release()
        player = null
        activeReminderId = -1
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.daher.remind.START_AUDIO"
        private const val TAG = "AlertAudioService"
        @Volatile private var activeReminderId = -1

        fun stopIfCurrent(context: android.content.Context, reminderId: Int) {
            if (activeReminderId == reminderId) {
                context.stopService(Intent(context, AlertAudioService::class.java))
            }
        }
    }
}
