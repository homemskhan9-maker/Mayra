package com.example.wakeword

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "MyraWakeWordService"
private const val CHANNEL_ID = "myra_wake_word_channel"
private const val NOTIFICATION_ID = 7001

object WakeWordBus {
    private val _events = MutableSharedFlow<WakeDetection>(extraBufferCapacity = 8)
    val events: SharedFlow<WakeDetection> = _events.asSharedFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isPausedForActiveMic = MutableStateFlow(false)
    val isPausedForActiveMic: StateFlow<Boolean> = _isPausedForActiveMic.asStateFlow()

    fun emitWake(detection: WakeDetection) {
        _events.tryEmit(detection)
    }

    internal fun setRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun setPausedForActiveMic(paused: Boolean) {
        _isPausedForActiveMic.value = paused
    }
}

class MyraWakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isStopping = false
    private var languageTag = "hi-IN"

    companion object {
        const val ACTION_START = "com.example.wakeword.START"
        const val ACTION_STOP = "com.example.wakeword.STOP"
        const val EXTRA_LANGUAGE_TAG = "extra_language_tag"

        fun start(context: Context, languageTag: String = "hi-IN") {
            val intent = Intent(context, MyraWakeWordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LANGUAGE_TAG, languageTag)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MyraWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isStopping = true
            teardownRecognizer()
            WakeWordBus.setRunning(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        languageTag = intent?.getStringExtra(EXTRA_LANGUAGE_TAG) ?: "hi-IN"

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            Log.w(TAG, "RECORD_AUDIO not granted; stopping wake word service.")
            WakeWordBus.setRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        isStopping = false
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        WakeWordBus.setRunning(true)
        scheduleNextListenCycle(delayMs = 250L)
        return START_STICKY
    }

    private fun scheduleNextListenCycle(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        if (isStopping) return
        mainHandler.postDelayed({
            if (!isStopping) {
                if (WakeWordBus.isPausedForActiveMic.value) {
                    scheduleNextListenCycle(700L)
                } else {
                    startWakeListenPass()
                }
            }
        }, delayMs)
    }

    private fun startWakeListenPass() {
        teardownRecognizer()
        if (isStopping || !SpeechRecognizer.isRecognitionAvailable(this)) return

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this).also {
                speechRecognizer = it
            }
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    teardownRecognizer()
                    val delay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 450L
                    scheduleNextListenCycle(delay)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    val match = WakeWordMatcher.match(text)
                    if (match.detected) {
                        Log.i(TAG, "Wake word detected in partial: $text")
                        // Wait briefly for final utterance if user is mid-sentence, or trigger if command present
                        if (match.trailingCommand.length >= 4) {
                            teardownRecognizer()
                            WakeWordBus.emitWake(match)
                            scheduleNextListenCycle(2500L)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    teardownRecognizer()
                    val match = WakeWordMatcher.match(text)
                    if (match.detected) {
                        Log.i(TAG, "Wake word detected: $text")
                        WakeWordBus.emitWake(match)
                        scheduleNextListenCycle(2500L)
                    } else {
                        scheduleNextListenCycle(350L)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(recognizerIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Wake pass failed", e)
            teardownRecognizer()
            scheduleNextListenCycle(1500L)
        }
    }

    private fun teardownRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    override fun onDestroy() {
        isStopping = true
        mainHandler.removeCallbacksAndMessages(null)
        teardownRecognizer()
        WakeWordBus.setRunning(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_service_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MyraWakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MYRA AI Listening Active")
            .setContentText("Say \"Hey MYRA\" • Mic indicator active for privacy")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Pause Listening", stopIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
