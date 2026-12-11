package com.example.render3d

import com.example.model.CameraPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CameraController {
    @Volatile var isFirstPerson: Boolean = false
        private set

    // Orbit parameters (degrees and feet)
    @Volatile var yawDeg: Float = 38f
    @Volatile var pitchDeg: Float = 32f
    @Volatile var distanceFt: Float = 68f
    @Volatile var targetX: Float = 0f
    @Volatile var targetY: Float = 8f
    @Volatile var targetZ: Float = 0f

    // Smooth target values for presets
    private var desiredYawDeg: Float = 38f
    private var desiredPitchDeg: Float = 32f
    private var desiredDistanceFt: Float = 68f
    private var desiredTargetX: Float = 0f
    private var desiredTargetY: Float = 8f
    private var desiredTargetZ: Float = 0f
    private var isAnimatingPreset: Boolean = false

    // First-person walkthrough parameters
    @Volatile var fpX: Float = 0f
    @Volatile var fpY: Float = 6.7f
    @Volatile var fpZ: Float = 4f
    @Volatile var fpYawDeg: Float = 180f // Facing -Z (into the house from front)
    @Volatile var fpPitchDeg: Float = -3f

    private var modelSpanFt: Float = 45f
    private var modelHeightFt: Float = 18f

    @Synchronized
    fun updateModelBounds(spanFt: Float, totalHeightFt: Float) {
        modelSpanFt = spanFt.coerceIn(20f, 220f)
        modelHeightFt = totalHeightFt.coerceIn(10f, 60f)
    }

    @Synchronized
    fun applyPreset(
        preset: CameraPreset,
        activeFloorBaseY: Float = 1.2f,
        interiorStartX: Float = 0f,
        interiorStartZ: Float = 4f
    ) {
        val defaultDist = (modelSpanFt * 1.55f).coerceIn(38f, 180f)
        val midY = modelHeightFt * 0.45f

        when (preset) {
            CameraPreset.ORBIT_3D -> {
                isFirstPerson = false
                desiredYawDeg = 38f
                desiredPitchDeg = 32f
                desiredDistanceFt = defaultDist
                desiredTargetX = 0f
                desiredTargetY = midY
                desiredTargetZ = 0f
                isAnimatingPreset = true
            }
            CameraPreset.TOP -> {
                isFirstPerson = false
                desiredYawDeg = 0f
                desiredPitchDeg = 88f
                desiredDistanceFt = defaultDist * 1.12f
                desiredTargetX = 0f
                desiredTargetY = midY * 0.5f
                desiredTargetZ = 0f
                isAnimatingPreset = true
            }
            CameraPreset.FRONT -> {
                isFirstPerson = false
                desiredYawDeg = 0f
                desiredPitchDeg = 10f
                desiredDistanceFt = defaultDist
                desiredTargetX = 0f
                desiredTargetY = midY
                desiredTargetZ = 0f
                isAnimatingPreset = true
            }
            CameraPreset.LEFT -> {
                isFirstPerson = false
                desiredYawDeg = -90f
                desiredPitchDeg = 12f
                desiredDistanceFt = defaultDist
                desiredTargetX = 0f
                desiredTargetY = midY
                desiredTargetZ = 0f
                isAnimatingPreset = true
            }
            CameraPreset.RIGHT -> {
                isFirstPerson = false
                desiredYawDeg = 90f
                desiredPitchDeg = 12f
                desiredDistanceFt = defaultDist
                desiredTargetX = 0f
                desiredTargetY = midY
                desiredTargetZ = 0f
                isAnimatingPreset = true
            }
            CameraPreset.FIRST_PERSON -> {
                isFirstPerson = true
                isAnimatingPreset = false
                fpX = interiorStartX
                fpY = activeFloorBaseY + 5.5f
                fpZ = interiorStartZ
                fpYawDeg = 180f
                fpPitchDeg = -2f
            }
        }
    }

    @Synchronized
    fun onDragRotate(deltaX: Float, deltaY: Float) {
        isAnimatingPreset = false
        if (isFirstPerson) {
            fpYawDeg = (fpYawDeg - deltaX * 0.28f) % 360f
            fpPitchDeg = (fpPitchDeg - deltaY * 0.22f).coerceIn(-65f, 65f)
        } else {
            yawDeg = (yawDeg - deltaX * 0.38f) % 360f
            pitchDeg = (pitchDeg + deltaY * 0.30f).coerceIn(4f, 88.5f)
        }
    }

    @Synchronized
    fun onZoom(scaleFactor: Float) {
        isAnimatingPreset = false
        if (isFirstPerson) {
            // Pinch forward/back walks slightly in FP mode
            walkFirstPerson(forward = (scaleFactor - 1f) * 8f, strafe = 0f)
        } else {
            distanceFt = (distanceFt / scaleFactor).coerceIn(12f, 220f)
        }
    }

    @Synchronized
    fun zoomByStep(zoomIn: Boolean) {
        isAnimatingPreset = false
        val factor = if (zoomIn) 0.84f else 1.19f
        if (isFirstPerson) {
            walkFirstPerson(forward = if (zoomIn) 2.5f else -2.5f, strafe = 0f)
        } else {
            distanceFt = (distanceFt * factor).coerceIn(12f, 220f)
        }
    }

    @Synchronized
    fun moveVertical(deltaFt: Float) {
        isAnimatingPreset = false
        if (isFirstPerson) {
            fpY = (fpY + deltaFt).coerceIn(3f, modelHeightFt + 15f)
        } else {
            targetY = (targetY + deltaFt).coerceIn(0f, modelHeightFt + 15f)
        }
    }

    @Synchronized
    fun walkFirstPerson(forward: Float, strafe: Float) {
        if (!isFirstPerson) return
        val rad = fpYawDeg * PI.toFloat() / 180f
        val fwdX = sin(rad)
        val fwdZ = cos(rad)
        val rightX = -cos(rad)
        val rightZ = sin(rad)
        val limit = modelSpanFt * 0.75f
        fpX = (fpX + fwdX * forward + rightX * strafe).coerceIn(-limit, limit)
        fpZ = (fpZ + fwdZ * forward + rightZ * strafe).coerceIn(-limit, limit)
    }

    @Synchronized
    fun stepAnimation(): Boolean {
        if (!isAnimatingPreset || isFirstPerson) return false
        val t = 0.18f
        yawDeg = lerpAngle(yawDeg, desiredYawDeg, t)
        pitchDeg += (desiredPitchDeg - pitchDeg) * t
        distanceFt += (desiredDistanceFt - distanceFt) * t
        targetX += (desiredTargetX - targetX) * t
        targetY += (desiredTargetY - targetY) * t
        targetZ += (desiredTargetZ - targetZ) * t

        val done = kotlin.math.abs(angleDiff(yawDeg, desiredYawDeg)) < 0.25f &&
            kotlin.math.abs(pitchDeg - desiredPitchDeg) < 0.25f &&
            kotlin.math.abs(distanceFt - desiredDistanceFt) < 0.25f &&
            kotlin.math.abs(targetY - desiredTargetY) < 0.1f
        if (done) {
            yawDeg = desiredYawDeg
            pitchDeg = desiredPitchDeg
            distanceFt = desiredDistanceFt
            targetX = desiredTargetX
            targetY = desiredTargetY
            targetZ = desiredTargetZ
            isAnimatingPreset = false
        }
        return !done
    }

    private fun angleDiff(from: Float, to: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun lerpAngle(from: Float, to: Float, t: Float): Float =
        from + angleDiff(from, to) * t

    data class CameraVectors(
        val eyeX: Float, val eyeY: Float, val eyeZ: Float,
        val lookX: Float, val lookY: Float, val lookZ: Float
    )

    @Synchronized
    fun computeCameraVectors(): CameraVectors {
        return if (isFirstPerson) {
            val yawRad = fpYawDeg * PI.toFloat() / 180f
            val pitchRad = fpPitchDeg * PI.toFloat() / 180f
            val dirX = cos(pitchRad) * sin(yawRad)
            val dirY = sin(pitchRad)
            val dirZ = cos(pitchRad) * cos(yawRad)
            CameraVectors(
                eyeX = fpX,
                eyeY = fpY,
                eyeZ = fpZ,
                lookX = fpX + dirX * 10f,
                lookY = fpY + dirY * 10f,
                lookZ = fpZ + dirZ * 10f
            )
        } else {
            val yawRad = yawDeg * PI.toFloat() / 180f
            val pitchRad = pitchDeg * PI.toFloat() / 180f
            val horiz = distanceFt * cos(pitchRad)
            val eyeX = targetX + horiz * sin(yawRad)
            val eyeY = targetY + distanceFt * sin(pitchRad)
            val eyeZ = targetZ + horiz * cos(yawRad)
            CameraVectors(eyeX, eyeY, eyeZ, targetX, targetY, targetZ)
        }
    }
}
