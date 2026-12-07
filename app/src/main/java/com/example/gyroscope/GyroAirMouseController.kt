package com.example.gyroscope

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.core.InputEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class GyroState(
    val isHardwareAvailable: Boolean = false,
    val isActive: Boolean = false,
    val isCalibrating: Boolean = false,
    val isSuspendedForIdle: Boolean = false,
    val rateXRadSec: Float = 0f,
    val rateYRadSec: Float = 0f,
    val biasX: Float = 0f,
    val biasY: Float = 0f,
    val biasZ: Float = 0f
)

/**
 * Real SensorManager-backed gyroscope controller with stationary bias calibration,
 * dead-zone filtering, user-tunable exponential smoothing, axis inversion,
 * low-latency / battery-saver sampling selection, and throttled UI telemetry updates.
 */
class GyroAirMouseController(
    context: Context,
    private val inputEngine: InputEngine
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _state = MutableStateFlow(
        GyroState(isHardwareAvailable = gyroSensor != null)
    )
    val state: StateFlow<GyroState> = _state.asStateFlow()

    @Volatile private var sensitivity: Float = 1.0f
    @Volatile private var deadZone: Float = 0.04f
    @Volatile private var smoothingAlpha: Float = 0.45f
    @Volatile private var invertX: Boolean = false
    @Volatile private var invertY: Boolean = false
    @Volatile private var accelerationEnabled: Boolean = true
    @Volatile private var lowLatencyMode: Boolean = true
    @Volatile private var batterySaverMode: Boolean = false

    private var smoothDx = 0f
    private var smoothDy = 0f
    private var lastMotionTimestampNs = 0L
    private var lastUiUpdateNs = 0L

    // Calibration accumulator
    private var calibrationSamples = 0
    private var sumX = 0f
    private var sumY = 0f
    private var sumZ = 0f

    fun updateConfig(
        sensitivity: Float,
        deadZone: Float,
        invertX: Boolean,
        invertY: Boolean,
        accelerationEnabled: Boolean,
        smoothingAlpha: Float = 0.45f,
        lowLatencyMode: Boolean = true,
        batterySaverMode: Boolean = false
    ) {
        val samplingChanged = this.lowLatencyMode != lowLatencyMode || this.batterySaverMode != batterySaverMode
        this.sensitivity = sensitivity.coerceIn(0.4f, 2.5f)
        this.deadZone = deadZone.coerceIn(0.01f, 0.20f)
        this.smoothingAlpha = smoothingAlpha.coerceIn(0.20f, 0.85f)
        this.invertX = invertX
        this.invertY = invertY
        this.accelerationEnabled = accelerationEnabled
        this.lowLatencyMode = lowLatencyMode
        this.batterySaverMode = batterySaverMode

        if (samplingChanged && _state.value.isActive) {
            stop()
            start()
        }
    }

    fun start(rateUs: Int? = null) {
        val manager = sensorManager ?: return
        val sensor = gyroSensor ?: return
        if (_state.value.isActive) return
        val selectedRate = rateUs ?: when {
            batterySaverMode -> SensorManager.SENSOR_DELAY_UI
            lowLatencyMode -> SensorManager.SENSOR_DELAY_FASTEST
            else -> SensorManager.SENSOR_DELAY_GAME
        }
        lastMotionTimestampNs = System.nanoTime()
        lastUiUpdateNs = 0L
        smoothDx = 0f
        smoothDy = 0f
        val registered = runCatching {
            manager.registerListener(this, sensor, selectedRate)
        }.getOrDefault(false)
        if (registered) {
            _state.value = _state.value.copy(isActive = true, isSuspendedForIdle = false)
        }
    }

    fun stop() {
        runCatching { sensorManager?.unregisterListener(this) }
        smoothDx = 0f
        smoothDy = 0f
        _state.value = _state.value.copy(
            isActive = false,
            isCalibrating = false,
            rateXRadSec = 0f,
            rateYRadSec = 0f
        )
    }

    fun calibrate() {
        if (gyroSensor == null) return
        calibrationSamples = 0
        sumX = 0f
        sumY = 0f
        sumZ = 0f
        _state.value = _state.value.copy(isCalibrating = true)
        if (!_state.value.isActive) {
            start()
        }
    }

    fun recenter() {
        smoothDx = 0f
        smoothDy = 0f
        lastMotionTimestampNs = System.nanoTime()
        _state.value = _state.value.copy(isSuspendedForIdle = false)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_GYROSCOPE || event.values.size < 3) return
        val rawX = event.values[0]
        val rawY = event.values[1]
        val rawZ = event.values[2]

        val current = _state.value
        if (current.isCalibrating) {
            sumX += rawX
            sumY += rawY
            sumZ += rawZ
            calibrationSamples++
            if (calibrationSamples >= 35) {
                val bx = sumX / calibrationSamples
                val by = sumY / calibrationSamples
                val bz = sumZ / calibrationSamples
                _state.value = current.copy(
                    isCalibrating = false,
                    biasX = bx,
                    biasY = by,
                    biasZ = bz
                )
            }
            return
        }

        // Apply calibrated bias correction: Z rotation maps horizontally, X pitch maps vertically
        val correctedZ = rawZ - current.biasZ
        val correctedX = rawX - current.biasX

        val dx = if (abs(correctedZ) < deadZone) 0f else -correctedZ
        val dy = if (abs(correctedX) < deadZone) 0f else -correctedX

        // Throttle UI rate telemetry emissions to ~15Hz to avoid Compose recomposition churn
        if (event.timestamp - lastUiUpdateNs >= 66_000_000L) {
            lastUiUpdateNs = event.timestamp
            _state.value = current.copy(
                rateXRadSec = dx,
                rateYRadSec = dy
            )
        }

        if (dx == 0f && dy == 0f) {
            val idleSeconds = (event.timestamp - lastMotionTimestampNs) / 1_000_000_000f
            if (idleSeconds > 12f && !current.isSuspendedForIdle) {
                _state.value = _state.value.copy(isSuspendedForIdle = true)
            }
            return
        }

        lastMotionTimestampNs = event.timestamp
        if (current.isSuspendedForIdle) {
            _state.value = _state.value.copy(isSuspendedForIdle = false)
        }

        val signedDx = if (invertX) -dx else dx
        val signedDy = if (invertY) -dy else dy

        val alpha = smoothingAlpha
        smoothDx = smoothDx * (1f - alpha) + (signedDx * 22f) * alpha
        smoothDy = smoothDy * (1f - alpha) + (signedDy * 22f) * alpha

        inputEngine.movePointer(
            rawDx = smoothDx,
            rawDy = smoothDy,
            speedMultiplier = sensitivity,
            accelerationEnabled = accelerationEnabled
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
