package com.inkvoice.reader.audio

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.util.Locale

/**
 * Coordinates Media3 ExoPlayer (for Gemini 3.8 expressive WAV narration with lock-screen controls),
 * a direct MediaPlayer fallback if the MediaSession is still binding, and Android TextToSpeech
 * when no Gemini API key is configured.
 *
 * All player calls and callbacks are marshaled safely onto the Main Looper.
 */
class NarrationController(
    private val context: Context,
    private val onParagraphFinished: () -> Unit,
    private val onIsPlayingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var fallbackPlayer: MediaPlayer? = null

    private var systemTts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSystemSpeech: Pair<String, Float>? = null
    private var usingSystemTts = false

    init {
        runCatching {
            val future = MediaController.Builder(
                context,
                SessionToken(context, ComponentName(context, NarrationMediaService::class.java))
            ).buildAsync()
            controllerFuture = future

            future.addListener({
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            if (!usingSystemTts) {
                                mainHandler.post { onIsPlayingChanged(isPlaying) }
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (!usingSystemTts && playbackState == Player.STATE_ENDED) {
                                mainHandler.post { onParagraphFinished() }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            if (!usingSystemTts) {
                                mainHandler.post {
                                    onIsPlayingChanged(false)
                                    onError("Audio playback error: ${error.localizedMessage ?: error.errorCodeName}")
                                }
                            }
                        }
                    })
                }.onFailure { err ->
                    mainHandler.post {
                        onError("Media session unavailable (using direct audio): ${err.message}")
                    }
                }
            }, ContextCompat.getMainExecutor(context))
        }.onFailure { err ->
            mainHandler.post { onError("Media controller init failed: ${err.message}") }
        }

        runCatching {
            systemTts = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    if (status == TextToSpeech.SUCCESS) {
                        runCatching {
                            val res = systemTts?.setLanguage(Locale.US)
                            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                systemTts?.language = Locale.getDefault()
                            }
                            ttsReady = true
                            pendingSystemSpeech?.let { (text, speed) ->
                                pendingSystemSpeech = null
                                speakWithSystemTts(text, speed)
                            }
                        }
                    } else {
                        ttsReady = false
                    }
                }
            }.apply {
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (usingSystemTts) mainHandler.post { onIsPlayingChanged(true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        if (usingSystemTts) {
                            mainHandler.post {
                                onIsPlayingChanged(false)
                                onParagraphFinished()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (usingSystemTts) {
                            mainHandler.post {
                                onIsPlayingChanged(false)
                                onError("Device TTS could not speak this passage.")
                            }
                        }
                    }
                })
            }
        }
    }

    fun playAudioFile(
        audioFile: File,
        bookTitle: String,
        chapterTitle: String,
        author: String,
        artworkPath: String?,
        speed: Float
    ) {
        mainHandler.post {
            stopSystemTts()
            stopFallbackPlayer()
            usingSystemTts = false

            if (!audioFile.exists() || audioFile.length() == 0L) {
                onIsPlayingChanged(false)
                onError("Generated audio file is empty.")
                return@post
            }

            val controller = mediaController
            if (controller != null) {
                runCatching {
                    val metadataBuilder = MediaMetadata.Builder()
                        .setTitle(chapterTitle)
                        .setArtist(author)
                        .setAlbumTitle(bookTitle)

                    // Use embedded artwork bytes instead of file:// URI to avoid FileUriExposedException
                    if (!artworkPath.isNullOrBlank()) {
                        val artFile = File(artworkPath)
                        if (artFile.exists() && artFile.length() in 1L..512_000L) {
                            runCatching {
                                metadataBuilder.setArtworkData(
                                    artFile.readBytes(),
                                    MediaMetadata.PICTURE_TYPE_FRONT_COVER
                                )
                            }
                        }
                    }

                    val item = MediaItem.Builder()
                        .setUri(Uri.fromFile(audioFile))
                        .setMediaMetadata(metadataBuilder.build())
                        .build()

                    controller.setMediaItem(item)
                    controller.playbackParameters = PlaybackParameters(speed.coerceIn(0.6f, 2.0f))
                    controller.prepare()
                    controller.play()
                    onIsPlayingChanged(true)
                }.onFailure {
                    playWithFallbackMediaPlayer(audioFile, speed)
                }
            } else {
                playWithFallbackMediaPlayer(audioFile, speed)
            }
        }
    }

    private fun playWithFallbackMediaPlayer(audioFile: File, speed: Float) {
        runCatching {
            stopFallbackPlayer()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    PlatformAudioAttributes.Builder()
                        .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                        .setContentType(PlatformAudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioFile.absolutePath)
                setOnPreparedListener { player ->
                    runCatching {
                        player.playbackParams = player.playbackParams.setSpeed(speed.coerceIn(0.6f, 2.0f))
                    }
                    player.start()
                    onIsPlayingChanged(true)
                }
                setOnCompletionListener {
                    onIsPlayingChanged(false)
                    onParagraphFinished()
                }
                setOnErrorListener { _, what, extra ->
                    onIsPlayingChanged(false)
                    onError("Audio playback failed (code $what/$extra).")
                    true
                }
                prepareAsync()
            }
            fallbackPlayer = mp
        }.onFailure { err ->
            onIsPlayingChanged(false)
            onError("Could not start audio playback: ${err.message}")
        }
    }

    fun speakWithSystemTts(text: String, speed: Float) {
        mainHandler.post {
            runCatching { mediaController?.pause() }
            stopFallbackPlayer()
            usingSystemTts = true

            if (!ttsReady) {
                pendingSystemSpeech = text to speed
                onError("Initializing device voice… tap Play again in a moment, or add a Gemini API key in Settings.")
                onIsPlayingChanged(false)
                return@post
            }
            runCatching {
                systemTts?.setSpeechRate(speed.coerceIn(0.6f, 2.0f))
                val result = systemTts?.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "para_${System.currentTimeMillis()}"
                )
                if (result == TextToSpeech.SUCCESS) {
                    onIsPlayingChanged(true)
                } else {
                    onIsPlayingChanged(false)
                    onError("Device TTS engine is not ready. Check Android Text-to-Speech settings or add a Gemini API key.")
                }
            }.onFailure { err ->
                onIsPlayingChanged(false)
                onError("Device TTS failed: ${err.message}")
            }
        }
    }

    fun pause() {
        mainHandler.post {
            pendingSystemSpeech = null
            if (usingSystemTts) {
                stopSystemTts()
                onIsPlayingChanged(false)
            } else {
                runCatching { mediaController?.pause() }
                runCatching {
                    fallbackPlayer?.let { if (it.isPlaying) it.pause() }
                }
                onIsPlayingChanged(false)
            }
        }
    }

    fun stopAll() {
        mainHandler.post {
            pendingSystemSpeech = null
            stopSystemTts()
            stopFallbackPlayer()
            runCatching { mediaController?.stop() }
            onIsPlayingChanged(false)
        }
    }

    fun setSpeed(speed: Float) {
        mainHandler.post {
            val clamped = speed.coerceIn(0.6f, 2.0f)
            runCatching { mediaController?.playbackParameters = PlaybackParameters(clamped) }
            runCatching {
                fallbackPlayer?.let {
                    if (it.isPlaying) it.playbackParams = it.playbackParams.setSpeed(clamped)
                }
            }
            runCatching { systemTts?.setSpeechRate(clamped) }
        }
    }

    private fun stopSystemTts() {
        runCatching { systemTts?.stop() }
    }

    private fun stopFallbackPlayer() {
        runCatching {
            fallbackPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        }
        fallbackPlayer = null
    }

    fun release() {
        stopAll()
        runCatching { systemTts?.shutdown() }
        controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
    }
}
