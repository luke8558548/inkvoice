package com.inkvoice.reader.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import java.io.File
import java.util.Locale

/**
 * Coordinates Media3 ExoPlayer (for Gemini 3.8 expressive WAV narration with lock-screen controls)
 * and provides an automatic Android TextToSpeech fallback when no Gemini API key is configured.
 */
class NarrationController(
    private val context: Context,
    private val onParagraphFinished: () -> Unit,
    private val onIsPlayingChanged: (Boolean) -> Unit
) {
    private var mediaController: MediaController? = null
    private var controllerFuture = MediaController.Builder(
        context,
        SessionToken(context, ComponentName(context, NarrationMediaService::class.java))
    ).buildAsync()

    private var systemTts: TextToSpeech? = null
    private var ttsReady = false
    private var usingSystemTts = false

    init {
        controllerFuture.addListener({
            runCatching {
                val controller = controllerFuture.get()
                mediaController = controller
                controller.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (!usingSystemTts) {
                            onIsPlayingChanged(isPlaying)
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (!usingSystemTts && playbackState == Player.STATE_ENDED) {
                            onParagraphFinished()
                        }
                    }
                })
            }
        }, MoreExecutors.directExecutor())

        systemTts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                systemTts?.language = Locale.US
                ttsReady = true
            }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (usingSystemTts) onIsPlayingChanged(true)
                }

                override fun onDone(utteranceId: String?) {
                    if (usingSystemTts) {
                        onIsPlayingChanged(false)
                        onParagraphFinished()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (usingSystemTts) onIsPlayingChanged(false)
                }
            })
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
        stopSystemTts()
        usingSystemTts = false
        val controller = mediaController ?: return

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(chapterTitle)
            .setArtist(author)
            .setAlbumTitle(bookTitle)
        if (!artworkPath.isNullOrBlank()) {
            val artFile = File(artworkPath)
            if (artFile.exists()) {
                metadataBuilder.setArtworkUri(Uri.fromFile(artFile))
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
    }

    fun speakWithSystemTts(text: String, speed: Float) {
        mediaController?.pause()
        usingSystemTts = true
        if (!ttsReady) {
            onIsPlayingChanged(false)
            return
        }
        systemTts?.setSpeechRate(speed.coerceIn(0.6f, 2.0f))
        systemTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "para_${System.currentTimeMillis()}")
    }

    fun pause() {
        if (usingSystemTts) {
            stopSystemTts()
            onIsPlayingChanged(false)
        } else {
            mediaController?.pause()
        }
    }

    fun resume() {
        if (!usingSystemTts) {
            mediaController?.play()
        }
    }

    fun stopAll() {
        stopSystemTts()
        mediaController?.stop()
        onIsPlayingChanged(false)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.6f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        systemTts?.setSpeechRate(clamped)
    }

    private fun stopSystemTts() {
        systemTts?.stop()
    }

    fun release() {
        stopAll()
        systemTts?.shutdown()
        MediaController.releaseFuture(controllerFuture)
    }
}
