package com.example.musicplayer.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class MinecraftMobType {
    FOX,
    CAT,
    WOLF,
    OWL,
    RABBIT,
    SHEEP,
    FROG,
    BEE
}

enum class NpcBehaviorState {
    WALKING,
    IDLE_LOOK,
    GRAZING,
    GLIDING
}

data class MinecraftNpcMob(
    val id: Int,
    val type: MinecraftMobType,
    var x: Float,
    var y: Float,
    var targetX: Float,
    var targetY: Float,
    var facingRight: Boolean,
    var state: NpcBehaviorState,
    var stateTimer: Float,
    var walkCycle: Float = 0f,
    var jumpOffset: Float = 0f,      // Normalized upward offset (0 = ground, >0 = airborne)
    var jumpVelocity: Float = 0f,
    var lookShift: Float = 0f,       // Subtle NPC head-look shift (-1..1)
    var lookPhase: Float = 0f,       // Independent phase for idle head scanning
    var specialTimer: Float = 0f,    // Blink / glide cooldown / wing phase
    var scale: Float = 1f,
    var baseY: Float = y
)

data class MinecraftNpcParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val colorArgb: Long,
    val sizeUnits: Float = 1f
)

data class MinecraftSkyCloud(
    var x: Float,
    var y: Float,
    val widthFrac: Float,
    val heightFrac: Float,
    val speed: Float
)

/**
 * Autonomous pixel-art meadow creature AI & physics simulation for the Home Screen living background.
 * Pure Kotlin (zero Android dependencies) so behavior is deterministic and unit-testable.
 */
class MinecraftNpcWorld(
    seed: Long = 42_2026L
) {
    private val rng = Random(seed)

    val mobs: MutableList<MinecraftNpcMob> = mutableListOf(
        // Upper open pixel meadow right under greeting: Bee, Cat, Sheep & Fox roaming calmly
        MinecraftNpcMob(
            id = 1,
            type = MinecraftMobType.BEE,
            x = 0.78f,
            y = 0.145f,
            targetX = 0.24f,
            targetY = 0.155f,
            facingRight = false,
            state = NpcBehaviorState.WALKING,
            stateTimer = 4.5f,
            scale = 0.95f,
            baseY = 0.15f
        ),
        MinecraftNpcMob(
            id = 2,
            type = MinecraftMobType.CAT,
            x = 0.22f,
            y = 0.195f,
            targetX = 0.68f,
            targetY = 0.195f,
            facingRight = true,
            state = NpcBehaviorState.WALKING,
            stateTimer = 3.8f,
            scale = 0.96f
        ),
        MinecraftNpcMob(
            id = 3,
            type = MinecraftMobType.SHEEP,
            x = 0.74f,
            y = 0.198f,
            targetX = 0.36f,
            targetY = 0.198f,
            facingRight = false,
            state = NpcBehaviorState.WALKING,
            stateTimer = 3.2f,
            scale = 0.92f
        ),
        // Mid screen corridor: Night Owl fluttering between perches with starlight sparkles
        MinecraftNpcMob(
            id = 4,
            type = MinecraftMobType.OWL,
            x = 0.82f,
            y = 0.49f,
            targetX = 0.50f,
            targetY = 0.49f,
            facingRight = false,
            state = NpcBehaviorState.IDLE_LOOK,
            stateTimer = 2.6f,
            specialTimer = 5.5f,
            scale = 0.98f
        ),
        // Curious Pixel Fox wandering the upper meadow and occasionally glancing forward with blinks
        MinecraftNpcMob(
            id = 5,
            type = MinecraftMobType.FOX,
            x = 0.50f,
            y = 0.20f,
            targetX = 0.36f,
            targetY = 0.20f,
            facingRight = true,
            state = NpcBehaviorState.IDLE_LOOK,
            stateTimer = 4.5f,
            specialTimer = 4.2f,
            scale = 1.00f
        ),
        // Lower-mid corridor: Wolf, Rabbit & hopping Frog
        MinecraftNpcMob(
            id = 6,
            type = MinecraftMobType.WOLF,
            x = 0.18f,
            y = 0.74f,
            targetX = 0.65f,
            targetY = 0.75f,
            facingRight = true,
            state = NpcBehaviorState.WALKING,
            stateTimer = 4.4f,
            scale = 0.96f
        ),
        MinecraftNpcMob(
            id = 7,
            type = MinecraftMobType.RABBIT,
            x = 0.78f,
            y = 0.755f,
            targetX = 0.28f,
            targetY = 0.745f,
            facingRight = false,
            state = NpcBehaviorState.WALKING,
            stateTimer = 3.5f,
            scale = 0.96f
        ),
        MinecraftNpcMob(
            id = 8,
            type = MinecraftMobType.FROG,
            x = 0.52f,
            y = 0.76f,
            targetX = 0.84f,
            targetY = 0.76f,
            facingRight = true,
            state = NpcBehaviorState.WALKING,
            stateTimer = 1.6f,
            scale = 0.94f
        )
    )

    val particles: MutableList<MinecraftNpcParticle> = mutableListOf()

    val clouds: MutableList<MinecraftSkyCloud> = mutableListOf(
        MinecraftSkyCloud(x = 0.10f, y = 0.055f, widthFrac = 0.28f, heightFrac = 0.022f, speed = 0.0085f),
        MinecraftSkyCloud(x = 0.62f, y = 0.095f, widthFrac = 0.22f, heightFrac = 0.018f, speed = 0.0065f),
        MinecraftSkyCloud(x = 0.35f, y = 0.165f, widthFrac = 0.19f, heightFrac = 0.015f, speed = 0.0050f)
    )

    var elapsedTime: Float = 0f
        private set

    fun step(rawDtSeconds: Float) {
        val dt = rawDtSeconds.coerceIn(0f, 0.05f)
        if (dt <= 0f) return
        elapsedTime += dt

        // Move drifting blocky pixel clouds
        for (cloud in clouds) {
            cloud.x += cloud.speed * dt
            if (cloud.x > 1.25f) {
                cloud.x = -cloud.widthFrac - 0.1f
            }
        }

        // Update floating pixel particles
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
            }
        }

        // Step autonomous behavior for each pixel creature
        for (mob in mobs) {
            stepMob(mob, dt)
        }
    }

    private fun stepMob(mob: MinecraftNpcMob, dt: Float) {
        mob.stateTimer -= dt

        // Update jump gravity physics for ground creatures
        if (mob.type != MinecraftMobType.BEE) {
            if (mob.jumpOffset > 0f || mob.jumpVelocity > 0f) {
                mob.jumpOffset += mob.jumpVelocity * dt
                mob.jumpVelocity -= GRAVITY * dt
                if (mob.jumpOffset <= 0f) {
                    mob.jumpOffset = 0f
                    mob.jumpVelocity = 0f
                }
            }
        }

        when (mob.type) {
            MinecraftMobType.FOX -> stepFox(mob, dt)
            MinecraftMobType.BEE -> stepBee(mob, dt)
            MinecraftMobType.FROG -> stepFrog(mob, dt)
            MinecraftMobType.OWL -> stepOwl(mob, dt)
            else -> stepGroundWalker(mob, dt)
        }

        // Clamp within visible meadow bounds
        mob.x = mob.x.coerceIn(MIN_X, MAX_X)
        mob.y = mob.y.coerceIn(MIN_Y, MAX_Y)
    }

    /**
     * Curious Pixel Fox strolls along the pixel meadow and pauses periodically to blink.
     */
    private fun stepFox(mob: MinecraftNpcMob, dt: Float) {
        // specialTimer counts down to a brief 0.14s blink (stored as negative while eyes closed)
        mob.specialTimer -= dt
        if (mob.specialTimer < -0.14f) {
            mob.specialTimer = rng.nextFloat().lerp(3.6f, 6.2f)
        }

        val walkSpeed = 0.046f
        when (mob.state) {
            NpcBehaviorState.WALKING -> {
                val dx = mob.targetX - mob.x
                val dy = mob.targetY - mob.y
                val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (dist < 0.025f || mob.stateTimer <= 0f) {
                    mob.state = NpcBehaviorState.IDLE_LOOK
                    mob.stateTimer = rng.nextFloat().lerp(3.2f, 5.4f)
                    mob.lookShift = 0f
                } else {
                    mob.facingRight = dx >= 0f
                    mob.x += (dx / dist) * walkSpeed * dt
                    mob.y += (dy / dist) * (walkSpeed * 0.25f) * dt
                    mob.walkCycle += dt * (walkSpeed * 145f)
                    mob.lookShift = 0f
                }
            }

            NpcBehaviorState.IDLE_LOOK, NpcBehaviorState.GRAZING, NpcBehaviorState.GLIDING -> {
                mob.lookPhase += dt
                mob.lookShift = sin((mob.lookPhase * 1.4f).toDouble()).toFloat() * 0.35f
                if (mob.stateTimer <= 0f) {
                    pickNewWaypoint(mob)
                    mob.state = NpcBehaviorState.WALKING
                    mob.stateTimer = rng.nextFloat().lerp(2.4f, 4.4f)
                }
            }
        }
    }

    private fun stepBee(mob: MinecraftNpcMob, dt: Float) {
        mob.specialTimer += dt * 22f // Rapid wing flutter phase
        mob.walkCycle += dt * 3.5f

        val dx = mob.targetX - mob.x
        if (abs(dx) < 0.03f || mob.stateTimer <= 0f) {
            mob.targetX = rng.nextFloat().lerp(0.12f, 0.88f)
            mob.baseY = rng.nextFloat().lerp(0.10f, 0.24f)
            mob.stateTimer = rng.nextFloat().lerp(3.5f, 6.5f)
        } else {
            val dir = if (dx > 0f) 1f else -1f
            mob.facingRight = dir > 0f
            mob.x += dir * 0.068f * dt
        }
        // Smooth lazy figure-8 sine hover
        mob.y = (mob.baseY + sin(mob.walkCycle.toDouble()).toFloat() * 0.022f).coerceIn(0.08f, 0.26f)
    }

    private fun stepFrog(mob: MinecraftNpcMob, dt: Float) {
        mob.walkCycle += dt * 6f
        val dx = mob.targetX - mob.x
        val dy = mob.targetY - mob.y

        if (mob.jumpOffset > 0f) {
            val speed = 0.088f
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.001f)
            mob.x += (dx / dist) * speed * dt
            mob.y += (dy / dist) * (speed * 0.35f) * dt
            mob.facingRight = dx >= 0f
        } else if (mob.stateTimer <= 0f) {
            if (abs(dx) < 0.05f || rng.nextFloat() < 0.28f) {
                mob.targetX = rng.nextFloat().lerp(0.12f, 0.88f)
                mob.targetY = rng.nextFloat().lerp(0.72f, 0.79f)
            }
            mob.jumpVelocity = 0.145f
            mob.stateTimer = rng.nextFloat().lerp(0.9f, 1.8f)
            spawnParticles(mob.x, mob.y, count = 3, colorArgb = 0xFF7BE85AL)
        }
    }

    private fun stepOwl(mob: MinecraftNpcMob, dt: Float) {
        mob.specialTimer -= dt

        // Ambient soft starlight sparkles around the night owl
        if (rng.nextFloat() < dt * 2.2f && particles.size < MAX_PARTICLES) {
            particles.add(
                MinecraftNpcParticle(
                    x = mob.x + (rng.nextFloat() - 0.5f) * 0.06f,
                    y = mob.y - 0.03f + (rng.nextFloat() - 0.5f) * 0.05f,
                    vx = (rng.nextFloat() - 0.5f) * 0.02f,
                    vy = -0.025f - rng.nextFloat() * 0.02f,
                    life = 0.85f,
                    maxLife = 0.85f,
                    colorArgb = 0xFF9E8CFFL,
                    sizeUnits = 1.1f
                )
            )
        }

        // Periodic swift swoop to a new perch
        if (mob.specialTimer <= 0f) {
            spawnParticles(mob.x, mob.y - 0.03f, count = 8, colorArgb = 0xFFB5A3FFL)
            var nextX = rng.nextFloat().lerp(0.14f, 0.86f)
            if (abs(nextX - mob.x) < 0.18f) {
                nextX = if (mob.x > 0.5f) 0.18f else 0.82f
            }
            mob.x = nextX
            mob.y = rng.nextFloat().lerp(0.32f, 0.72f)
            mob.targetX = rng.nextFloat().lerp(0.14f, 0.86f)
            mob.targetY = (mob.y + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0.30f, 0.74f)
            mob.state = NpcBehaviorState.IDLE_LOOK
            mob.stateTimer = 1.6f
            mob.specialTimer = rng.nextFloat().lerp(7.5f, 12.5f)
            spawnParticles(mob.x, mob.y - 0.03f, count = 8, colorArgb = 0xFF7DD3FCL)
            return
        }

        stepGroundWalker(mob, dt)
    }

    private fun stepGroundWalker(mob: MinecraftNpcMob, dt: Float) {
        val walkSpeed = when (mob.type) {
            MinecraftMobType.WOLF -> 0.044f
            MinecraftMobType.CAT -> 0.048f
            MinecraftMobType.OWL -> 0.050f
            MinecraftMobType.RABBIT -> 0.054f
            MinecraftMobType.SHEEP -> 0.042f
            else -> 0.045f
        }

        when (mob.state) {
            NpcBehaviorState.WALKING -> {
                val dx = mob.targetX - mob.x
                val dy = mob.targetY - mob.y
                val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()

                if (dist < 0.025f || mob.stateTimer <= 0f) {
                    mob.state = if (mob.type == MinecraftMobType.SHEEP && rng.nextFloat() < 0.55f) {
                        NpcBehaviorState.GRAZING
                    } else {
                        NpcBehaviorState.IDLE_LOOK
                    }
                    mob.stateTimer = rng.nextFloat().lerp(1.6f, 3.8f)
                    mob.lookShift = (rng.nextFloat() - 0.5f) * 1.6f
                } else {
                    mob.facingRight = dx >= 0f
                    mob.x += (dx / dist) * walkSpeed * dt
                    mob.y += (dy / dist) * (walkSpeed * 0.32f) * dt
                    mob.walkCycle += dt * (walkSpeed * 145f)

                    if (mob.jumpOffset == 0f && rng.nextFloat() < dt * 0.16f) {
                        mob.jumpVelocity = 0.115f
                    }
                }
            }

            NpcBehaviorState.IDLE_LOOK -> {
                mob.lookPhase += dt
                mob.lookShift = sin((mob.lookPhase * 1.7f).toDouble()).toFloat() * 0.7f
                if (mob.stateTimer <= 0f) {
                    pickNewWaypoint(mob)
                    mob.state = NpcBehaviorState.WALKING
                    mob.stateTimer = rng.nextFloat().lerp(3.0f, 6.2f)
                }
            }

            NpcBehaviorState.GRAZING -> {
                mob.walkCycle += dt * 8f
                if (rng.nextFloat() < dt * 2.5f) {
                    spawnParticles(
                        x = mob.x + if (mob.facingRight) 0.03f else -0.03f,
                        y = mob.y,
                        count = 1,
                        colorArgb = 0xFF5FB83BL
                    )
                }
                if (mob.stateTimer <= 0f) {
                    pickNewWaypoint(mob)
                    mob.state = NpcBehaviorState.WALKING
                    mob.stateTimer = rng.nextFloat().lerp(3.0f, 5.5f)
                }
            }

            NpcBehaviorState.GLIDING -> {
                mob.state = NpcBehaviorState.IDLE_LOOK
                mob.stateTimer = 1.2f
            }
        }
    }

    private fun pickNewWaypoint(mob: MinecraftNpcMob) {
        val band = when (mob.type) {
            MinecraftMobType.FOX -> 0.192f..0.206f
            MinecraftMobType.CAT -> 0.185f..0.205f
            MinecraftMobType.SHEEP -> 0.188f..0.206f
            MinecraftMobType.OWL -> 0.46f..0.76f
            MinecraftMobType.WOLF -> 0.72f..0.78f
            MinecraftMobType.RABBIT -> 0.72f..0.78f
            else -> 0.19f..0.82f
        }
        mob.targetX = rng.nextFloat().lerp(0.14f, 0.86f)
        mob.targetY = rng.nextFloat().lerp(band.start, band.endInclusive)
    }

    private fun spawnParticles(x: Float, y: Float, count: Int, colorArgb: Long) {
        repeat(count) {
            if (particles.size >= MAX_PARTICLES) return
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = rng.nextFloat().lerp(0.02f, 0.065f)
            particles.add(
                MinecraftNpcParticle(
                    x = x,
                    y = y,
                    vx = cos(angle.toDouble()).toFloat() * speed,
                    vy = sin(angle.toDouble()).toFloat() * speed - 0.02f,
                    life = rng.nextFloat().lerp(0.45f, 0.95f),
                    maxLife = 0.95f,
                    colorArgb = colorArgb,
                    sizeUnits = rng.nextFloat().lerp(0.8f, 1.35f)
                )
            )
        }
    }

    private fun Float.lerp(min: Float, max: Float): Float = min + (max - min) * this

    companion object {
        private const val MIN_X = 0.06f
        private const val MAX_X = 0.94f
        private const val MIN_Y = 0.08f
        private const val MAX_Y = 0.93f
        private const val GRAVITY = 0.48f
        private const val MAX_PARTICLES = 42
    }
}
