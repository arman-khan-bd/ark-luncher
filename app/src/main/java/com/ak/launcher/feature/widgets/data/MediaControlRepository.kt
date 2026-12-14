package com.ak.launcher.feature.widgets.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.ak.launcher.feature.notifications.AkNotificationListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

object MediaPlaybackMath {

    fun computeLivePositionMs(
        basePositionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float,
        lastUpdateElapsedMs: Long,
        nowElapsedMs: Long,
    ): Long {
        if (durationMs <= 0L) return basePositionMs.coerceAtLeast(0L)
        val safeBase = basePositionMs.coerceIn(0L, durationMs)
        if (!isPlaying || lastUpdateElapsedMs <= 0L) return safeBase
        val deltaMs = (nowElapsedMs - lastUpdateElapsedMs).coerceAtLeast(0L)
        val speed = if (playbackSpeed > 0f) playbackSpeed else 1f
        return (safeBase + (deltaMs * speed).toLong()).coerceIn(0L, durationMs)
    }

    fun computeFraction(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun targetPositionMs(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (fraction.coerceIn(0f, 1f) * durationMs.toDouble()).toLong().coerceIn(0L, durationMs)
    }

    fun formatDurationMs(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

data class MediaControlState(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val packageName: String? = null,
    val appLabel: String? = null,
    val albumArt: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastPositionUpdateElapsedMs: Long = 0L,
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
    private val mainHandler = Handler(Looper.getMainLooper())

    val stateChangesFlow: Flow<MediaControlState> = callbackFlow {
        var attachedController: MediaController? = null
        var controllerCallback: MediaController.Callback? = null

        fun detachController() {
            val cb = controllerCallback
            val ctrl = attachedController
            if (cb != null && ctrl != null) {
                runCatching { ctrl.unregisterCallback(cb) }
            }
            attachedController = null
            controllerCallback = null
        }

        fun reattachAndEmit() {
            detachController()
            val active = activeControllerOrNull()
            if (active != null) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        trySend(readState())
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        trySend(readState())
                    }

                    override fun onSessionDestroyed() {
                        trySend(readState())
                    }
                }
                runCatching {
                    active.registerCallback(cb, mainHandler)
                    attachedController = active
                    controllerCallback = cb
                }
            }
            trySend(readState())
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener {
            reattachAndEmit()
        }

        var listenerRegistered = false
        try {
            mediaSessionManager?.addOnActiveSessionsChangedListener(
                sessionsListener,
                listenerComponent,
                mainHandler,
            )
            listenerRegistered = true
        } catch (_: SecurityException) {
            listenerRegistered = false
        }

        reattachAndEmit()

        awaitClose {
            detachController()
            if (listenerRegistered) {
                runCatching {
                    mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
                }
            }
        }
    }.distinctUntilChanged()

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
        val pkg = controller.packageName
        val appLabel = pkg?.let { resolveAppLabel(it) }
        val durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val rawPos = playback?.position ?: -1L
        val positionMs = if (rawPos >= 0L) rawPos else 0L
        val speed = (playback?.playbackSpeed ?: 1f).let { if (it > 0f) it else 1f }
        val updatedAt = playback?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        return MediaControlState(
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            packageName = pkg,
            appLabel = appLabel,
            albumArt = scaleAlbumArt(rawArt),
            durationMs = durationMs,
            positionMs = positionMs,
            playbackSpeed = speed,
            lastPositionUpdateElapsedMs = updatedAt,
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            hasSessionAccess = true,
        )
    }

    fun seekTo(positionMs: Long) {
        val controller = activeControllerOrNull() ?: return
        runCatching {
            controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun openActiveMediaApp(): Boolean {
        val controller = activeControllerOrNull() ?: return false
        val sentPending = runCatching {
            controller.sessionActivity?.send()
            controller.sessionActivity != null
        }.getOrDefault(false)
        if (sentPending) return true
        val pkg = controller.packageName ?: return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching {
            launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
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

    private fun resolveAppLabel(packageName: String): String? {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun scaleAlbumArt(bitmap: Bitmap?, maxEdgePx: Int = 192): Bitmap? {
        if (bitmap == null || bitmap.isRecycled) return null
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        if (w <= maxEdgePx && h <= maxEdgePx) return bitmap
        val ratio = maxEdgePx.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return runCatching {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }.getOrDefault(bitmap)
    }
}
