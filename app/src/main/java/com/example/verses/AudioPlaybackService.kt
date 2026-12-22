package com.example.verses

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Immutable playback state broadcast to UI screens without exposing ExoPlayer internals.
 */
data class PlaybackSnapshot(
    val reciterId: String = AudioCatalog.DEFAULT_RECITER_ID,
    val surahNumber: Int = AudioCatalog.MIN_SURAH,
    val surahName: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isOffline: Boolean = false,
    val repeatSurah: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Foreground Media3 playback service for Surah-level Qur'an recitation.
 *
 * Always prefers a downloaded offline file (`AudioCatalog.surahFile`) when present and non-empty,
 * falling back to Islamic Network CDN streaming (`AudioCatalog.surahUrl`).
 */
class AudioPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    private var activeReciterId: String = AudioCatalog.DEFAULT_RECITER_ID
    private var activeSurahNumber: Int = AudioCatalog.MIN_SURAH
    private var activeSurahName: String = ""
    private var activeIsOffline: Boolean = false
    private var activeRepeatSurah: Boolean = false
    private var activeSpeed: Float = 1.0f
    private var activeError: String? = null

    private val progressHandler = Handler(Looper.getMainLooper())
    private val progressTicker = object : Runnable {
        override fun run() {
            val p = player ?: return
            publishSnapshot(p)
            if (p.isPlaying || p.playbackState == Player.STATE_BUFFERING) {
                progressHandler.postDelayed(this, PROGRESS_TICK_MS)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            player?.let { p ->
                if (isPlaying) {
                    activeError = null
                    scheduleProgressTick()
                } else {
                    progressHandler.removeCallbacks(progressTicker)
                }
                publishSnapshot(p)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            player?.let { p ->
                if (playbackState == Player.STATE_BUFFERING || p.isPlaying) {
                    scheduleProgressTick()
                } else {
                    progressHandler.removeCallbacks(progressTicker)
                }
                publishSnapshot(p)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            activeError = if (activeIsOffline) {
                "Could not play downloaded Surah audio."
            } else {
                "Unable to stream Surah audio. Check your connection or download it for offline use."
            }
            progressHandler.removeCallbacks(progressTicker)
            player?.let { publishSnapshot(it) }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(CMD_PLAY_SURAH)
                .add(CMD_SET_REPEAT)
                .add(CMD_SET_SPEED)
                .add(CMD_NEXT_SURAH)
                .add(CMD_PREV_SURAH)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        @OptIn(UnstableApi::class)
        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_CMD_PLAY_SURAH -> {
                    val reciterId = args.getString(EXTRA_RECITER_ID) ?: AudioCatalog.DEFAULT_RECITER_ID
                    val surah = args.getInt(EXTRA_SURAH_NUMBER, AudioCatalog.MIN_SURAH)
                        .coerceIn(AudioCatalog.MIN_SURAH, AudioCatalog.MAX_SURAH)
                    val surahName = args.getString(EXTRA_SURAH_NAME).orEmpty()
                    playSurahInternal(reciterId, surah, surahName)
                }

                ACTION_CMD_SET_REPEAT -> {
                    activeRepeatSurah = args.getBoolean(EXTRA_REPEAT_SURAH, false)
                    player?.let { p ->
                        p.repeatMode = if (activeRepeatSurah) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        publishSnapshot(p)
                    }
                }

                ACTION_CMD_SET_SPEED -> {
                    val requested = args.getFloat(EXTRA_PLAYBACK_SPEED, 1.0f).coerceIn(0.5f, 2.0f)
                    activeSpeed = requested
                    player?.let { p ->
                        p.setPlaybackSpeed(requested)
                        publishSnapshot(p)
                    }
                }

                ACTION_CMD_NEXT_SURAH -> {
                    val next = if (activeSurahNumber >= AudioCatalog.MAX_SURAH) {
                        AudioCatalog.MIN_SURAH
                    } else {
                        activeSurahNumber + 1
                    }
                    playSurahInternal(activeReciterId, next, "")
                }

                ACTION_CMD_PREV_SURAH -> {
                    val prev = if (activeSurahNumber <= AudioCatalog.MIN_SURAH) {
                        AudioCatalog.MAX_SURAH
                    } else {
                        activeSurahNumber - 1
                    }
                    playSurahInternal(activeReciterId, prev, "")
                }

                else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer.addListener(playerListener)
        player = exoPlayer

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val sessionActivity = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val sessionBuilder = MediaSession.Builder(this, exoPlayer)
            .setCallback(sessionCallback)
        if (sessionActivity != null) {
            sessionBuilder.setSessionActivity(sessionActivity)
        }
        mediaSession = sessionBuilder.build()
        publishSnapshot(exoPlayer)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PLAY_SURAH) {
            val reciterId = intent.getStringExtra(EXTRA_RECITER_ID) ?: AudioCatalog.DEFAULT_RECITER_ID
            val surah = intent.getIntExtra(EXTRA_SURAH_NUMBER, AudioCatalog.MIN_SURAH)
                .coerceIn(AudioCatalog.MIN_SURAH, AudioCatalog.MAX_SURAH)
            val surahName = intent.getStringExtra(EXTRA_SURAH_NAME).orEmpty()
            playSurahInternal(reciterId, surah, surahName)
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = player
        if (currentPlayer == null ||
            !currentPlayer.playWhenReady ||
            currentPlayer.mediaItemCount == 0 ||
            currentPlayer.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        progressHandler.removeCallbacks(progressTicker)
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    private fun playSurahInternal(reciterId: String, surahNumber: Int, surahName: String) {
        val exoPlayer = player ?: return
        val reciter = AudioCatalog.reciterById(reciterId)
        val validSurah = AudioCatalog.requireValidSurah(surahNumber)
        val localFile = AudioCatalog.surahFile(filesDir, reciter.id, validSurah)
        val useOffline = localFile.isFile && localFile.length() > 0L
        val uri = if (useOffline) {
            Uri.fromFile(localFile)
        } else {
            Uri.parse(AudioCatalog.surahUrl(reciter.id, validSurah))
        }

        val displayTitle = if (surahName.isNotBlank()) {
            "Surah $surahName ($validSurah)"
        } else {
            "Surah $validSurah"
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(displayTitle)
            .setArtist(reciter.name)
            .setSubtitle(AudioCatalog.SURAH_ONLY_DISCLOSURE)
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId("${reciter.id}:$validSurah")
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()

        activeReciterId = reciter.id
        activeSurahNumber = validSurah
        activeSurahName = surahName.trim()
        activeIsOffline = useOffline
        activeError = null

        exoPlayer.repeatMode = if (activeRepeatSurah) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.setPlaybackSpeed(activeSpeed)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        scheduleProgressTick()
        publishSnapshot(exoPlayer)
    }

    private fun scheduleProgressTick() {
        progressHandler.removeCallbacks(progressTicker)
        progressHandler.postDelayed(progressTicker, PROGRESS_TICK_MS)
    }

    private fun publishSnapshot(exoPlayer: ExoPlayer) {
        val snapshot = PlaybackSnapshot(
            reciterId = activeReciterId,
            surahNumber = activeSurahNumber,
            surahName = activeSurahName,
            isPlaying = exoPlayer.isPlaying,
            isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
            isOffline = activeIsOffline,
            repeatSurah = activeRepeatSurah,
            playbackSpeed = activeSpeed,
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
            durationMs = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L,
            errorMessage = activeError
        )
        latestSnapshot = snapshot
        mainHandler.post {
            listeners.forEach { it.onPlaybackChanged(snapshot) }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Qur'an Recitation",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Controls for Surah-level Qur'an audio playback"
        }
        manager.createNotificationChannel(channel)
    }

    fun interface StateListener {
        fun onPlaybackChanged(snapshot: PlaybackSnapshot)
    }

    companion object {
        const val CHANNEL_ID = "quran_audio_playback"
        const val ACTION_PLAY_SURAH = "com.example.verses.action.PLAY_SURAH"
        const val EXTRA_RECITER_ID = "reciter_id"
        const val EXTRA_SURAH_NUMBER = "surah_number"
        const val EXTRA_SURAH_NAME = "surah_name"
        const val EXTRA_REPEAT_SURAH = "repeat_surah"
        const val EXTRA_PLAYBACK_SPEED = "playback_speed"

        private const val ACTION_CMD_PLAY_SURAH = "com.example.verses.cmd.PLAY_SURAH"
        private const val ACTION_CMD_SET_REPEAT = "com.example.verses.cmd.SET_REPEAT"
        private const val ACTION_CMD_SET_SPEED = "com.example.verses.cmd.SET_SPEED"
        private const val ACTION_CMD_NEXT_SURAH = "com.example.verses.cmd.NEXT_SURAH"
        private const val ACTION_CMD_PREV_SURAH = "com.example.verses.cmd.PREV_SURAH"
        private const val PROGRESS_TICK_MS = 500L

        private val CMD_PLAY_SURAH = SessionCommand(ACTION_CMD_PLAY_SURAH, Bundle.EMPTY)
        private val CMD_SET_REPEAT = SessionCommand(ACTION_CMD_SET_REPEAT, Bundle.EMPTY)
        private val CMD_SET_SPEED = SessionCommand(ACTION_CMD_SET_SPEED, Bundle.EMPTY)
        private val CMD_NEXT_SURAH = SessionCommand(ACTION_CMD_NEXT_SURAH, Bundle.EMPTY)
        private val CMD_PREV_SURAH = SessionCommand(ACTION_CMD_PREV_SURAH, Bundle.EMPTY)

        private val mainHandler = Handler(Looper.getMainLooper())
        private val listeners = CopyOnWriteArraySet<StateListener>()

        @Volatile
        private var latestSnapshot: PlaybackSnapshot = PlaybackSnapshot()

        @Volatile
        private var controllerFuture: ListenableFuture<MediaController>? = null

        @Volatile
        private var cachedController: MediaController? = null

        fun currentSnapshot(): PlaybackSnapshot = latestSnapshot

        fun addListener(listener: StateListener) {
            listeners.add(listener)
            listener.onPlaybackChanged(latestSnapshot)
        }

        fun removeListener(listener: StateListener) {
            listeners.remove(listener)
        }

        fun buildPlayIntent(
            context: Context,
            reciterId: String,
            surahNumber: Int,
            surahName: String = ""
        ): Intent {
            val reciter = AudioCatalog.reciterById(reciterId)
            val validSurah = AudioCatalog.requireValidSurah(surahNumber)
            return Intent(context, AudioPlaybackService::class.java).apply {
                action = ACTION_PLAY_SURAH
                putExtra(EXTRA_RECITER_ID, reciter.id)
                putExtra(EXTRA_SURAH_NUMBER, validSurah)
                putExtra(EXTRA_SURAH_NAME, surahName)
            }
        }

        fun playSurah(
            context: Context,
            reciterId: String,
            surahNumber: Int,
            surahName: String = ""
        ) {
            val reciter = AudioCatalog.reciterById(reciterId)
            val validSurah = AudioCatalog.requireValidSurah(surahNumber)
            val args = Bundle().apply {
                putString(EXTRA_RECITER_ID, reciter.id)
                putInt(EXTRA_SURAH_NUMBER, validSurah)
                putString(EXTRA_SURAH_NAME, surahName)
            }
            withController(context) { controller ->
                controller.sendCustomCommand(CMD_PLAY_SURAH, args)
            }
        }

        fun togglePlayPause(context: Context) {
            withController(context) { controller ->
                if (controller.isPlaying) {
                    controller.pause()
                } else if (controller.mediaItemCount > 0) {
                    controller.play()
                } else {
                    val snap = latestSnapshot
                    val args = Bundle().apply {
                        putString(EXTRA_RECITER_ID, snap.reciterId)
                        putInt(EXTRA_SURAH_NUMBER, snap.surahNumber)
                        putString(EXTRA_SURAH_NAME, snap.surahName)
                    }
                    controller.sendCustomCommand(CMD_PLAY_SURAH, args)
                }
            }
        }

        fun pause(context: Context) {
            withController(context) { it.pause() }
        }

        fun stop(context: Context) {
            withController(context) { it.stop() }
        }

        fun seekTo(context: Context, positionMs: Long) {
            withController(context) { it.seekTo(positionMs.coerceAtLeast(0L)) }
        }

        fun setRepeatSurah(context: Context, repeat: Boolean) {
            val args = Bundle().apply { putBoolean(EXTRA_REPEAT_SURAH, repeat) }
            withController(context) { it.sendCustomCommand(CMD_SET_REPEAT, args) }
        }

        fun setPlaybackSpeed(context: Context, speed: Float) {
            val args = Bundle().apply { putFloat(EXTRA_PLAYBACK_SPEED, speed.coerceIn(0.5f, 2.0f)) }
            withController(context) { it.sendCustomCommand(CMD_SET_SPEED, args) }
        }

        fun nextSurah(context: Context) {
            withController(context) { it.sendCustomCommand(CMD_NEXT_SURAH, Bundle.EMPTY) }
        }

        fun previousSurah(context: Context) {
            withController(context) { it.sendCustomCommand(CMD_PREV_SURAH, Bundle.EMPTY) }
        }

        private fun withController(context: Context, action: (MediaController) -> Unit) {
            val appContext = context.applicationContext
            val existing = cachedController
            if (existing != null && existing.isConnected) {
                mainHandler.post { action(existing) }
                return
            }

            val pending = synchronized(this) {
                val active = controllerFuture
                if (active != null && !active.isCancelled && !active.isDone) {
                    active
                } else {
                    val token = SessionToken(
                        appContext,
                        ComponentName(appContext, AudioPlaybackService::class.java)
                    )
                    MediaController.Builder(appContext, token).buildAsync().also {
                        controllerFuture = it
                    }
                }
            }

            pending.addListener(
                {
                    runCatching { pending.get() }
                        .onSuccess { controller ->
                            cachedController = controller
                            action(controller)
                        }
                        .onFailure {
                            cachedController = null
                            controllerFuture = null
                        }
                },
                ContextCompat.getMainExecutor(appContext)
            )
        }
    }
}
