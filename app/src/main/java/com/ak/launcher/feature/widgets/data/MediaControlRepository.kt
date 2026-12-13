package com.ak.launcher.feature.widgets.data

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import com.ak.launcher.feature.notifications.AkNotificationListener
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class MediaControlState(
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val hasSessionAccess: Boolean = false,
)

@Singleton
class MediaControlRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val listenerComponent = ComponentName(context, AkNotificationListener::class.java)

    fun readState(): MediaControlState {
        val controller = activeControllerOrNull()
        if (controller == null) {
            return MediaControlState(
                title = if (audioManager?.isMusicActive == true) "Audio Active" else null,
                artist = null,
                isPlaying = audioManager?.isMusicActive == true,
                hasSessionAccess = hasNotificationAccess(),
            )
        }
        val meta = controller.metadata
        val playback = controller.playbackState
        return MediaControlState(
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            hasSessionAccess = true,
        )
    }

    fun playPause() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun next() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun previous() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    private fun activeControllerOrNull(): MediaController? {
        return try {
            val sessions = mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
            sessions.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: sessions.firstOrNull()
        } catch (_: SecurityException) {
            null
        }
    }

    private fun hasNotificationAccess(): Boolean {
        return try {
            mediaSessionManager?.getActiveSessions(listenerComponent)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
