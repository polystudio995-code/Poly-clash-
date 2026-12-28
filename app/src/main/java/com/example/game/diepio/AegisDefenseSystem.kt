package com.example.game.diepio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * State machine states for autonomous defensive units (Aegis Citadel orbiting traps & drones).
 */
enum class DefenseState {
    /** Gliding smoothly inside the rotating perimeter ring around the tank. */
    IDLE_ORBIT,

    /** Moving rapidly to restore spacing inside the perimeter ring (e.g. while tank accelerates). */
    REPOSITION_GUARD,

    /** Actively moving into an incoming enemy projectile's trajectory to absorb the hit. */
    INTERCEPTING,

    /** Returning to the assigned orbit slot or formation after an intercept completes. */
    RETURNING
}

/**
 * Shared constants, top-turret positioning math, orbit-ring kinematics, incoming trajectory
 * prediction, and defense state machine transitions for the Level 60 [TankClass.ASTRAL_CITADEL].
 *
 * All math helpers write into caller-supplied [FloatArray] scratch buffers to guarantee
 * zero heap allocations inside the 60 Hz physics loop.
 */
object AegisDefenseSystem {
    const val AEGIS_MAX_DRONES: Int = 35
    const val AEGIS_MAX_ORBIT_TRAPS: Int = 15

    /** Radius around the main tank within which incoming enemy projectiles trigger interception. */
    const val AEGIS_DETECTION_RADIUS: Float = 380f

    /** Minimum base radius of the 15-trap orbiting defensive ring around the tank. */
    const val AEGIS_ORBIT_BASE_RADIUS: Float = 112f

    /** Angular rotation speed (rad/s) of the 15-trap perimeter shield ring. */
    const val AEGIS_ORBIT_ANGULAR_SPEED: Float = 0.85f

    /** Max intercept dash speed for traps/drones lunging to block an incoming shot. */
    const val AEGIS_INTERCEPT_SPEED: Float = 560f

    /** Spring gain keeping orbiting traps tightly synchronized with a moving tank. */
    const val AEGIS_ORBIT_FOLLOW_GAIN: Float = 8.0f

    /** Extra miss-distance cushion around tankRadius so near-misses are still shielded. */
    const val AEGIS_GUARD_MARGIN: Float = 40f

    // ── Stat & Geometry Tuning for Aegis Citadel (LV 60) ──
    /** Equal half-width & half-height of the big square drones (37f × 37f world units). */
    const val AEGIS_SQUARE_DRONE_HALF_SIZE: Float = 18.5f

    /** High durability multiplier so the 35 square drones survive interception & brawls. */
    const val AEGIS_DRONE_HP_MULT: Float = 2.40f

    /** High damage/power multiplier for the 35 surrounding square drones. */
    const val AEGIS_DRONE_DAMAGE_MULT: Float = 2.15f

    /** Very high HP multiplier so the 15 orbiting shield traps absorb heavy enemy fire. */
    const val AEGIS_TRAP_HP_MULT: Float = 7.50f

    /** Minimum guaranteed max HP for each orbiting shield trap even with 0 Penetration points. */
    const val AEGIS_MIN_TRAP_HP: Float = 120f

    /** High bullet-shredding damage multiplier for each orbiting shield trap. */
    const val AEGIS_TRAP_DAMAGE_MULT: Float = 1.90f

    /** Long-range manual control reach for the big square (cube) drones. */
    const val AEGIS_SQUARE_MANUAL_RANGE: Float = 920f

    /** Long-range auto-aggro radius for cube drones hunting enemy tanks. */
    const val AEGIS_SQUARE_AGGRO_RANGE: Float = 960f

    /** Long-range auto-aggro radius for cube drones farming distant shapes. */
    const val AEGIS_SQUARE_SHAPE_RANGE: Float = 760f

    /** Snappy travel speed multiplier so cube drones cross long distances quickly. */
    const val AEGIS_SQUARE_SPEED_MULT: Float = 0.98f

    private const val TWO_PI = (PI * 2.0).toFloat()

    /**
     * Computes world-space mounting center and launcher muzzle position for the secondary
     * top-mounted mini-trapper turret.
     *
     * Formula:
     *   mountX = tankX + cos(turretAngleRad) * (tankRadius * mountOffsetFactor)
     *   mountY = tankY + sin(turretAngleRad) * (tankRadius * mountOffsetFactor)
     *   muzzleX = mountX + cos(turretAngleRad) * (tankRadius * barrelLengthFactor)
     *   muzzleY = mountY + sin(turretAngleRad) * (tankRadius * barrelLengthFactor)
     *
     * Writes `[mountX, mountY, muzzleX, muzzleY]` into [out] (length >= 4).
     */
    fun computeMiniTrapperTurretPos(
        tankX: Float,
        tankY: Float,
        tankRadius: Float,
        turretAngleRad: Float,
        out: FloatArray,
        mountOffsetFactor: Float = 0.0f,
        barrelLengthFactor: Float = 0.96f
    ) {
        val dirX = cos(turretAngleRad)
        val dirY = sin(turretAngleRad)
        val mountDist = tankRadius * mountOffsetFactor
        val mountX = tankX + dirX * mountDist
        val mountY = tankY + dirY * mountDist
        val barrelDist = tankRadius * barrelLengthFactor
        out[0] = mountX
        out[1] = mountY
        out[2] = mountX + dirX * barrelDist
        out[3] = mountY + dirY * barrelDist
    }

    /**
     * Computes the target world position for an orbiting shield trap so all [totalSlots] traps
     * maintain proximity and move dynamically alongside the tank in a rotating ring.
     *
     * Writes `[targetX, targetY]` into [out] (length >= 2).
     */
    fun computeOrbitTrapTarget(
        tankX: Float,
        tankY: Float,
        tankRadius: Float,
        slotIndex: Int,
        totalSlots: Int,
        simTime: Float,
        out: FloatArray
    ) {
        val count = totalSlots.coerceAtLeast(1)
        val orbitRadius = (tankRadius * 2.55f + 22f).coerceAtLeast(AEGIS_ORBIT_BASE_RADIUS)
        val phaseAngle = simTime * AEGIS_ORBIT_ANGULAR_SPEED + (slotIndex.toFloat() / count) * TWO_PI
        out[0] = tankX + cos(phaseAngle) * orbitRadius
        out[1] = tankY + sin(phaseAngle) * orbitRadius
    }

    /**
     * Determines whether an enemy projectile poses a collision threat to the player tank and
     * computes an optimal point along its future trajectory to intercept and absorb it.
     *
     * Writes `[interceptX, interceptY, timeToClosestSec, missDistance]` into [out] (length >= 4)
     * and returns `true` when the bullet threatens the tank.
     */
    fun computeThreatIntercept(
        tankX: Float,
        tankY: Float,
        tankRadius: Float,
        bX: Float,
        bY: Float,
        bVx: Float,
        bVy: Float,
        out: FloatArray,
        detectionRadius: Float = AEGIS_DETECTION_RADIUS,
        guardMargin: Float = AEGIS_GUARD_MARGIN,
        maxLookaheadSec: Float = 1.20f
    ): Boolean {
        val toTankX = tankX - bX
        val toTankY = tankY - bY
        val distSq = toTankX * toTankX + toTankY * toTankY
        if (distSq > detectionRadius * detectionRadius) return false

        val spdSq = bVx * bVx + bVy * bVy
        if (spdSq < 25f) return false

        // Reject bullets heading away from the tank
        val dot = toTankX * bVx + toTankY * bVy
        if (dot <= 0f) return false

        // Time to closest approach along bullet's velocity ray
        val tClosest = dot / spdSq
        if (tClosest <= 0.02f || tClosest > maxLookaheadSec) return false

        val closestX = bX + bVx * tClosest
        val closestY = bY + bVy * tClosest
        val missDx = tankX - closestX
        val missDy = tankY - closestY
        val missDistSq = missDx * missDx + missDy * missDy
        val hitThreshold = tankRadius + guardMargin
        if (missDistSq > hitThreshold * hitThreshold) return false

        // Place intercept point early along the bullet path, ideally outside the tank body
        val rawT = (tClosest * 0.62f).coerceAtLeast(0.05f)
        var ix = bX + bVx * rawT
        var iy = bY + bVy * rawT
        val offX = ix - tankX
        val offY = iy - tankY
        val offLen = sqrt(offX * offX + offY * offY)
        val minStandOff = tankRadius + 24f
        if (offLen < minStandOff && offLen > 0.01f) {
            val invSpd = 1f / sqrt(spdSq)
            // Back up along the incoming ray toward the shooter so the unit meets the shot early
            ix = tankX - bVx * invSpd * minStandOff
            iy = tankY - bVy * invSpd * minStandOff
        }

        out[0] = ix
        out[1] = iy
        out[2] = tClosest
        out[3] = sqrt(missDistSq)
        return true
    }

    /**
     * Evaluates the next [DefenseState] transition for a trap or drone guardian unit.
     */
    fun resolveDefenseTransition(
        currentState: DefenseState,
        hasActiveThreat: Boolean,
        distToHome: Float
    ): DefenseState = when (currentState) {
        DefenseState.IDLE_ORBIT -> when {
            hasActiveThreat -> DefenseState.INTERCEPTING
            distToHome > 68f -> DefenseState.REPOSITION_GUARD
            else -> DefenseState.IDLE_ORBIT
        }
        DefenseState.REPOSITION_GUARD -> when {
            hasActiveThreat -> DefenseState.INTERCEPTING
            distToHome <= 22f -> DefenseState.IDLE_ORBIT
            else -> DefenseState.REPOSITION_GUARD
        }
        DefenseState.INTERCEPTING -> if (hasActiveThreat) {
            DefenseState.INTERCEPTING
        } else {
            DefenseState.RETURNING
        }
        DefenseState.RETURNING -> when {
            hasActiveThreat -> DefenseState.INTERCEPTING
            distToHome <= 26f -> DefenseState.IDLE_ORBIT
            else -> DefenseState.RETURNING
        }
    }
}
