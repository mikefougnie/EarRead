package com.earread.app

import android.app.Notification
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import java.util.Locale

class MessageListenerService : NotificationListenerService(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var audioManager: AudioManager
    private var mediaSession: MediaSession? = null
    private var focusRequest: AudioFocusRequest? = null
    private var ready = false

    // Only accept notifications from known SMS/MMS apps, never general app notifications.
    private val smsPackages = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.messaging",
        "com.android.mms",
        "com.motorola.messaging",
        "com.verizon.messaging.vzmsgs"
    )
    private val recentlySpoken = LinkedHashMap<String, String>()

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(this, this)
        mediaSession = MediaSession(this, "EarRead").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(mediaButtonIntent: android.content.Intent): Boolean {
                    val event = mediaButtonIntent.getParcelableExtra<KeyEvent>(android.content.Intent.EXTRA_KEY_EVENT)
                    if (event?.action == KeyEvent.ACTION_DOWN &&
                        (event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                         event.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE ||
                         event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK)) {
                        stopReading()
                        return true
                    }
                    return super.onMediaButtonEvent(mediaButtonIntent)
                }
            })
        }
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) tts.language = Locale.getDefault()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!ready || !hasHeadphonesConnected()) return
        if (sbn.packageName !in smsPackages || sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        // SMS apps must identify this as a message notification, or provide Android's
        // structured MessagingStyle message data. This rejects unrelated app alerts.
        val extras = notification.extras ?: return
        val messageBundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        val latestMessage = messageBundles
            ?.mapNotNull { it as? Bundle }
            ?.lastOrNull()
        val isMessageNotification =
            notification.category == Notification.CATEGORY_MESSAGE || latestMessage != null
        if (!isMessageNotification) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val body = (latestMessage?.getCharSequence("text")
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (body.isBlank()) return

        val sender = (latestMessage?.getCharSequence("sender")
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))
            ?.toString()?.trim().orEmpty()
        val dedupeKey = sbn.key
        if (recentlySpoken[dedupeKey] == body) return
        recentlySpoken[dedupeKey] = body
        while (recentlySpoken.size > 100) {
            recentlySpoken.remove(recentlySpoken.keys.first())
        }

        if (!ContactFilter.allows(this, sender)) return
        val spokenText = if (sender.isBlank()) body else "$sender says: $body"

        requestAudioFocus()
        mediaSession?.isActive = true
        mediaSession?.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PAUSE)
            .setState(PlaybackState.STATE_PLAYING, 0L, 1f).build())
        // Flush older queued speech so only the newest incoming message is read.
        tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, Bundle(), "earread-${sbn.key}")
    }

    private fun hasHeadphonesConnected(): Boolean {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any {
            when (it.type) {
                android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
                android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER,
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
                android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> true
                else -> false
            }
        }
    }

    private fun requestAudioFocus() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener { }
                .build()
            audioManager.requestAudioFocus(focusRequest!!)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private fun stopReading() {
        if (ready) tts.stop()
        mediaSession?.isActive = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        recentlySpoken.remove(sbn.key)
    }

    override fun onDestroy() {
        stopReading()
        mediaSession?.release()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
