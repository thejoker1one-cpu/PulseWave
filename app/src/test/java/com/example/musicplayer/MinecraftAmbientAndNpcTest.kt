package com.example.musicplayer

import com.example.musicplayer.playback.MinecraftAmbientSynthesizer
import com.example.musicplayer.ui.components.MinecraftMobType
import com.example.musicplayer.ui.components.MinecraftNpcWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MinecraftAmbientAndNpcTest {

    @Test
    fun ambientSynthesizerProducesWarmNonZeroStereoPcmAndRespectsGain() {
        val synth = MinecraftAmbientSynthesizer(sampleRate = 44_100)
        val buffer = ShortArray(4096) // 2048 stereo frames

        var maxPeak = 0
        var stereoDiffCount = 0
        repeat(24) {
            synth.renderStereoPcm(buffer, gain = 1.0f)
            for (i in 0 until buffer.size step 2) {
                val l = abs(buffer[i].toInt())
                val r = abs(buffer[i + 1].toInt())
                if (l > maxPeak) maxPeak = l
                if (r > maxPeak) maxPeak = r
                if (buffer[i] != buffer[i + 1]) stereoDiffCount++
            }
        }

        assertTrue("Expected audible ambient piano signal, peak=$maxPeak", maxPeak > 800)
        assertTrue("Expected soft ambient headroom without harsh clipping, peak=$maxPeak", maxPeak < 30_000)
        assertTrue("Expected stereo separation from panning and reverb", stereoDiffCount > 100)

        // Gain = 0f must produce exact silence
        val muted = ShortArray(1024)
        synth.renderStereoPcm(muted, gain = 0f)
        assertTrue("Muted gain must yield exact zero samples", muted.all { it == 0.toShort() })
    }

    @Test
    fun ambientSynthesizerLoopsSeamlesslyAcrossFullCycle() {
        val synth = MinecraftAmbientSynthesizer(sampleRate = 22_050)
        val chunk = ShortArray(4096) // ~92ms per chunk
        var totalEnergy = 0.0

        // Simulate > 48 seconds (past one complete 43.6s loop cycle)
        repeat(540) {
            synth.renderStereoPcm(chunk, gain = 1.0f)
            for (sample in chunk) {
                totalEnergy += abs(sample.toDouble())
            }
        }
        assertTrue("Expected continuous musical energy across loop wrap-around", totalEnergy > 1_000_000.0)
    }

    @Test
    fun npcWorldContainsAllEightPixelCreaturesAndSimulatesAutonomousBehavior() {
        val world = MinecraftNpcWorld(seed = 12345L)
        val species = world.mobs.map { it.type }.toSet()
        assertEquals(MinecraftMobType.entries.toSet(), species)
        assertTrue("Pixel Fox must be present in the meadow", MinecraftMobType.FOX in species)

        val initialPositions = world.mobs.associate { it.id to (it.x to it.y) }
        val initialCloudX = world.clouds.first().x

        var frogEverAirborne = false
        var owlSwooped = false
        var owlPrevX = world.mobs.first { it.type == MinecraftMobType.OWL }.x
        var foxBlinked = false
        var everSpawnedParticles = false

        // Simulate 15 seconds at ~60 FPS
        repeat(900) {
            world.step(1f / 60f)
            val frog = world.mobs.first { it.type == MinecraftMobType.FROG }
            if (frog.jumpOffset > 0.01f) frogEverAirborne = true

            val fox = world.mobs.first { it.type == MinecraftMobType.FOX }
            if (fox.specialTimer < 0f) foxBlinked = true

            val owl = world.mobs.first { it.type == MinecraftMobType.OWL }
            if (abs(owl.x - owlPrevX) > 0.08f) {
                owlSwooped = true
            }
            owlPrevX = owl.x

            if (world.particles.isNotEmpty()) {
                everSpawnedParticles = true
            }

            // Every creature must remain strictly clamped inside visible meadow bounds
            for (mob in world.mobs) {
                assertTrue("Creature ${mob.type} x out of bounds: ${mob.x}", mob.x in 0.05f..0.95f)
                assertTrue("Creature ${mob.type} y out of bounds: ${mob.y}", mob.y in 0.07f..0.94f)
            }
        }

        val movedCount = world.mobs.count { mob ->
            val (ix, iy) = initialPositions.getValue(mob.id)
            abs(mob.x - ix) > 0.02f || abs(mob.y - iy) > 0.01f
        }

        assertTrue("Expected autonomous pixel creatures to roam around Home screen, moved=$movedCount", movedCount >= 6)
        assertTrue("Expected Pixel Fox to perform a natural blink", foxBlinked)
        assertTrue("Expected Pixel Frog to hop rhythmically", frogEverAirborne)
        assertTrue("Expected Pixel Owl to swoop between perches", owlSwooped)
        assertTrue("Expected pixel particles to spawn", everSpawnedParticles)
        assertTrue("Expected blocky pixel clouds to drift", world.clouds.first().x != initialCloudX)
    }
}
