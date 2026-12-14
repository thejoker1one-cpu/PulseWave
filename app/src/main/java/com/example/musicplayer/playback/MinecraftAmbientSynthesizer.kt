package com.example.musicplayer.playback

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin real-time DSP synthesizer producing peaceful, nostalgic C418-inspired
 * Minecraft Overworld ambient felt-piano + warm cavern reverb + soft ethereal pad music.
 *
 * Zero external assets or network dependencies; guaranteed click-free stereo 16-bit PCM.
 */
class MinecraftAmbientSynthesizer(
    val sampleRate: Int = DEFAULT_SAMPLE_RATE
) {
    companion object {
        const val DEFAULT_SAMPLE_RATE = 44_100
        private const val TWO_PI = 2.0 * PI
        private const val MAX_VOICES = 14
    }

    private data class ScheduledNote(
        val startBeat: Double,
        val midiNote: Int,
        val durationBeats: Double,
        val velocity: Double,
        val isPad: Boolean = false
    )

    private class ActiveVoice(
        var active: Boolean = false,
        var freqHz: Double = 440.0,
        var velocity: Double = 0.5,
        var isPad: Boolean = false,
        var ageSeconds: Double = 0.0,
        var durationSeconds: Double = 2.0,
        var phase1: Double = 0.0,
        var phase2: Double = 0.0,
        var phase3: Double = 0.0,
        var pan: Double = 0.0
    )

    // 3 gentle, contemplative Overworld movements in D Major / B Minor (~66 BPM, 48 beats = ~43.6s seamless cycle)
    private val tempoBpm = 66.0
    private val secondsPerBeat = 60.0 / tempoBpm
    private val loopLengthBeats = 48.0

    private val score: List<ScheduledNote> = listOf(
        // --- Phrase 1: "Dawn over Overworld" (Dmaj7 -> Bm7 -> Gmaj7 -> Aadd9) ---
        // Bar 1-2: Dmaj7
        ScheduledNote(0.0, 50, 7.5, 0.42, isPad = true),   // D3 warm pad
        ScheduledNote(0.0, 62, 4.5, 0.52),                 // D4
        ScheduledNote(1.5, 66, 3.8, 0.48),                 // F#4
        ScheduledNote(3.0, 73, 4.5, 0.55),                 // C#5
        ScheduledNote(5.0, 69, 3.2, 0.44),                 // A4
        ScheduledNote(6.5, 66, 2.5, 0.36),                 // F#4

        // Bar 3-4: Bm7
        ScheduledNote(8.0, 47, 7.5, 0.40, isPad = true),   // B2 pad
        ScheduledNote(8.0, 59, 4.8, 0.50),                 // B3
        ScheduledNote(9.5, 66, 4.0, 0.48),                 // F#4
        ScheduledNote(11.0, 74, 4.6, 0.56),                // D5
        ScheduledNote(13.0, 73, 3.2, 0.44),                // C#5
        ScheduledNote(14.5, 69, 3.0, 0.38),                // A4

        // Bar 5-6: Gmaj7
        ScheduledNote(16.0, 43, 7.5, 0.42, isPad = true),  // G2 pad
        ScheduledNote(16.0, 55, 5.0, 0.52),                // G3
        ScheduledNote(17.5, 62, 4.0, 0.46),                // D4
        ScheduledNote(19.0, 71, 4.5, 0.54),                // B4
        ScheduledNote(21.0, 78, 3.8, 0.44),                // F#5 shimmer
        ScheduledNote(22.5, 74, 3.0, 0.40),                // D5

        // Bar 7-8: Aadd9 -> gentle breath
        ScheduledNote(24.0, 45, 7.2, 0.40, isPad = true),  // A2 pad
        ScheduledNote(24.0, 57, 4.8, 0.50),                // A3
        ScheduledNote(25.5, 64, 4.2, 0.46),                // E4
        ScheduledNote(27.0, 71, 4.4, 0.50),                // B4
        ScheduledNote(29.0, 73, 4.0, 0.42),                // C#5

        // --- Phrase 2: "Sunset Biome" (F#m7 -> Gmaj7 -> Em9 -> Dmaj9) ---
        ScheduledNote(32.0, 54, 7.2, 0.38, isPad = true),  // F#3 pad
        ScheduledNote(32.0, 61, 4.5, 0.46),                // C#4
        ScheduledNote(33.5, 69, 4.2, 0.54),                // A4
        ScheduledNote(35.0, 76, 4.4, 0.50),                // E5
        ScheduledNote(37.0, 74, 3.4, 0.44),                // D5

        ScheduledNote(40.0, 52, 7.5, 0.40, isPad = true),  // E3 pad
        ScheduledNote(40.0, 59, 4.5, 0.48),                // B3
        ScheduledNote(41.5, 66, 4.2, 0.46),                // F#4
        ScheduledNote(43.0, 71, 4.5, 0.50),                // B4
        ScheduledNote(44.5, 69, 3.6, 0.44),                // A4
        ScheduledNote(46.0, 66, 3.0, 0.36)                 // F#4 resolve back to D
    )

    private val voices = Array(MAX_VOICES) { ActiveVoice() }
    private var nextNoteIndex = 0
    private var currentBeat = 0.0
    private var loopCycle = 0

    // Lush 4-tap stereo cavern / Overworld reverb ring buffers
    private val reverbSize = (sampleRate * 0.85).toInt()
    private val reverbBufL = FloatArray(reverbSize)
    private val reverbBufR = FloatArray(reverbSize)
    private var reverbPos = 0

    private val tap1 = (sampleRate * 0.173).toInt()
    private val tap2 = (sampleRate * 0.311).toInt()
    private val tap3 = (sampleRate * 0.487).toInt()
    private val tap4 = (sampleRate * 0.719).toInt()

    // Gentle 1-pole low-pass filter state to keep piano feeling warm & felted (C418 signature)
    private var lpL = 0.0
    private var lpR = 0.0

    fun reset() {
        voices.forEach { it.active = false }
        nextNoteIndex = 0
        currentBeat = 0.0
        loopCycle = 0
        reverbBufL.fill(0f)
        reverbBufR.fill(0f)
        reverbPos = 0
        lpL = 0.0
        lpR = 0.0
    }

    /**
     * Fills [output] with interleaved stereo 16-bit PCM frames (L, R, L, R, ...).
     * [gain] smoothly scales amplitude (used for fade-in/fade-out).
     */
    fun renderStereoPcm(output: ShortArray, gain: Float = 1.0f) {
        val frames = output.size / 2
        val dt = 1.0 / sampleRate
        val dBeat = dt / secondsPerBeat
        val safeGain = gain.coerceIn(0f, 1f).toDouble()

        for (i in 0 until frames) {
            // Trigger any notes scheduled at or before currentBeat
            while (nextNoteIndex < score.size && score[nextNoteIndex].startBeat <= currentBeat) {
                triggerNote(score[nextNoteIndex])
                nextNoteIndex++
            }

            var dryL = 0.0
            var dryR = 0.0

            for (v in voices) {
                if (!v.active) continue

                val age = v.ageSeconds
                val env = if (v.isPad) {
                    // Ultra-soft breathing warm string/synth pad envelope
                    val attack = (age / 1.4).coerceIn(0.0, 1.0)
                    val release = if (age > v.durationSeconds) {
                        exp(-(age - v.durationSeconds) * 1.4)
                    } else {
                        1.0
                    }
                    attack * release * 0.24
                } else {
                    // Soft felt-hammer upright piano envelope (14ms attack, long natural decay)
                    val attack = (age / 0.014).coerceIn(0.0, 1.0)
                    val decayRate = 0.52 + (v.freqHz / 1200.0) * 0.45
                    val bodyDecay = exp(-age * decayRate)
                    val release = if (age > v.durationSeconds) {
                        exp(-(age - v.durationSeconds) * 2.2)
                    } else {
                        1.0
                    }
                    attack * bodyDecay * release
                }

                if (env < 0.0004 && age > 0.25) {
                    v.active = false
                    continue
                }

                val sample = if (v.isPad) {
                    // Warm detuned sine + soft octave fifth shimmer
                    val s1 = sin(v.phase1)
                    val s2 = sin(v.phase2) * 0.42
                    (s1 + s2) * env * v.velocity
                } else {
                    // Felt piano harmonic recipe: warm fundamental + gentle 2nd/3rd harmonics that mellow with age
                    val brightness = exp(-age * 1.6)
                    val f1 = sin(v.phase1)
                    val f2 = sin(v.phase2) * (0.28 * brightness + 0.06)
                    val f3 = sin(v.phase3) * (0.10 * brightness)
                    (f1 + f2 + f3) * env * v.velocity
                }

                val leftWeight = (1.0 - v.pan).coerceIn(0.25, 1.0)
                val rightWeight = (1.0 + v.pan).coerceIn(0.25, 1.0)
                dryL += sample * leftWeight
                dryR += sample * rightWeight

                val inc1 = TWO_PI * v.freqHz * dt
                v.phase1 += inc1
                if (v.phase1 >= TWO_PI) v.phase1 -= TWO_PI

                val inc2 = if (v.isPad) TWO_PI * (v.freqHz * 1.003) * dt else TWO_PI * (v.freqHz * 2.0) * dt
                v.phase2 += inc2
                if (v.phase2 >= TWO_PI) v.phase2 -= TWO_PI

                val inc3 = TWO_PI * (v.freqHz * 3.0) * dt
                v.phase3 += inc3
                if (v.phase3 >= TWO_PI) v.phase3 -= TWO_PI

                v.ageSeconds += dt
            }

            // Warm felt low-pass filter (~3.4 kHz gentle roll-off)
            val lpAlpha = 0.28
            lpL += lpAlpha * (dryL - lpL)
            lpR += lpAlpha * (dryR - lpR)

            // Multi-tap stereo ambient reverb
            val rL1 = reverbBufL[(reverbPos - tap1 + reverbSize) % reverbSize].toDouble()
            val rL2 = reverbBufR[(reverbPos - tap2 + reverbSize) % reverbSize].toDouble()
            val rL3 = reverbBufL[(reverbPos - tap3 + reverbSize) % reverbSize].toDouble()
            val rL4 = reverbBufR[(reverbPos - tap4 + reverbSize) % reverbSize].toDouble()

            val rR1 = reverbBufR[(reverbPos - tap1 + reverbSize) % reverbSize].toDouble()
            val rR2 = reverbBufL[(reverbPos - tap2 + reverbSize) % reverbSize].toDouble()
            val rR3 = reverbBufR[(reverbPos - tap3 + reverbSize) % reverbSize].toDouble()
            val rR4 = reverbBufL[(reverbPos - tap4 + reverbSize) % reverbSize].toDouble()

            val wetL = rL1 * 0.34 + rL2 * 0.25 + rL3 * 0.18 + rL4 * 0.12
            val wetR = rR1 * 0.34 + rR2 * 0.25 + rR3 * 0.18 + rR4 * 0.12

            reverbBufL[reverbPos] = ((lpL * 0.55) + wetL * 0.42).toFloat()
            reverbBufR[reverbPos] = ((lpR * 0.55) + wetR * 0.42).toFloat()
            reverbPos = (reverbPos + 1) % reverbSize

            // Soft limiter + comfortable ambient master headroom (~0.34 so it feels peaceful and never harsh)
            val mixedL = tanh((lpL * 0.68 + wetL * 0.52) * 0.55) * 0.42 * safeGain
            val mixedR = tanh((lpR * 0.68 + wetR * 0.52) * 0.55) * 0.42 * safeGain

            output[i * 2] = (mixedL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            output[i * 2 + 1] = (mixedR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()

            currentBeat += dBeat
            if (currentBeat >= loopLengthBeats) {
                currentBeat -= loopLengthBeats
                nextNoteIndex = 0
                loopCycle++
            }
        }
    }

    private fun triggerNote(note: ScheduledNote) {
        // Subtle octave shimmer variation on alternate loops so the soundtrack feels organic
        val transpose = if (!note.isPad && loopCycle % 2 == 1 && note.midiNote >= 71 && note.startBeat.toInt() % 4 == 3) {
            12
        } else {
            0
        }
        val midi = note.midiNote + transpose
        val freq = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

        // Reuse an inactive voice or steal the oldest one
        val slot = voices.firstOrNull { !it.active }
            ?: voices.maxByOrNull { it.ageSeconds }
            ?: voices[0]

        slot.active = true
        slot.freqHz = freq
        slot.velocity = note.velocity
        slot.isPad = note.isPad
        slot.ageSeconds = 0.0
        slot.durationSeconds = note.durationBeats * secondsPerBeat
        slot.phase1 = 0.0
        slot.phase2 = 0.0
        slot.phase3 = 0.0
        // Gentle stereo piano image: lower notes slightly left, higher notes slightly right
        slot.pan = ((midi - 62) / 28.0).coerceIn(-0.42, 0.42)
    }
}
