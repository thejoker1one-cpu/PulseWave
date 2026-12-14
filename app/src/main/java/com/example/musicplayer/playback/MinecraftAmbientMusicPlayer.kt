package com.example.musicplayer.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware calm pixel-art ambient piano soundtrack player.
 *
 * Automatically fades out and yields completely (0% CPU) whenever:
 * - the user disables ambient music,
 * - any Spotify / local track is playing, or
 * - the app moves to the background.
 */
class MinecraftAmbientMusicPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val synthesizer = MinecraftAmbientSynthesizer(sampleRate = SAMPLE_RATE)

    @Volatile
    private var shouldPlay: Boolean = false

    @Volatile
    private var currentGain: Float = 0f

    private val lock = Any()
    private var renderJob: Job? = null

    fun updateConditions(
        enabled: Boolean,
        isAppInForeground: Boolean,
        isMainMusicPlaying: Boolean
    ) {
        val nextShouldPlay = enabled && isAppInForeground && !isMainMusicPlaying
        synchronized(lock) {
            shouldPlay = nextShouldPlay
            if (nextShouldPlay && (renderJob == null || renderJob?.isActive != true)) {
                startLoopLocked()
            }
        }
    }

    private fun startLoopLocked() {
        renderJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(CHUNK_FRAMES * 4)

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                    audioTrack.release()
                    return@launch
                }

                track = audioTrack
                audioTrack.play()

                val pcm = ShortArray(CHUNK_FRAMES * 2)
                while (isActive) {
                    val target = if (shouldPlay) 1f else 0f
                    val step = if (target > currentGain) FADE_IN_STEP else FADE_OUT_STEP
                    currentGain = if (currentGain < target) {
                        (currentGain + step).coerceAtMost(target)
                    } else {
                        (currentGain - step).coerceAtLeast(target)
                    }

                    if (!shouldPlay && currentGain <= 0.002f) {
                        // Cleanly fade complete -> stop and free AudioTrack (zero CPU while paused)
                        break
                    }

                    synthesizer.renderStereoPcm(pcm, gain = currentGain)
                    val written = audioTrack.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) break
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Ignore audio device errors gracefully so UI playback is never disrupted
            } finally {
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.release()
                }
                synchronized(lock) {
                    if (renderJob?.isActive != true) {
                        renderJob = null
                    }
                    // If conditions flipped back to true during teardown, spin back up immediately
                    if (shouldPlay && renderJob == null) {
                        startLoopLocked()
                    }
                }
            }
        }
    }

    fun release() {
        synchronized(lock) {
            shouldPlay = false
            renderJob?.cancel()
            renderJob = null
        }
    }

    companion object {
        private const val SAMPLE_RATE = MinecraftAmbientSynthesizer.DEFAULT_SAMPLE_RATE
        private const val CHUNK_FRAMES = 2048 // ~46.4 ms per buffer write
        private const val FADE_IN_STEP = 0.045f  // ~1.0s gentle fade-in
        private const val FADE_OUT_STEP = 0.12f  // ~0.38s crisp fade-out when user hits Play
    }
}
