package com.hts.mysensorapp.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Phát ma trận xoay 3x3 (row-major, FloatArray(9)) biến vector từ hệ trục thiết bị
 * sang hệ trục thế giới (X = Đông, Y = Bắc, Z = hướng lên trời).
 *
 * Dùng TYPE_ROTATION_VECTOR (có từ kế -> có hướng bắc thật).
 * Nếu máy không có thì dùng TYPE_GAME_ROTATION_VECTOR (không từ kế -> "bắc" chỉ là tương đối).
 */
class RotationMatrixTracker(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val sensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    val isAvailable: Boolean get() = sensor != null

    /** true nếu hướng "N" trong mô hình 3D là hướng bắc từ thật. */
    val usesMagnetometer: Boolean get() = sensor?.type == Sensor.TYPE_ROTATION_VECTOR

    fun observe(
        samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME
    ): Flow<FloatArray> = callbackFlow {
        val activeSensor = sensor
        if (activeSensor == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // Một số máy cũ trả về >4 giá trị gây lỗi, chỉ lấy 4 giá trị đầu.
                val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
                val matrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(matrix, values)
                trySend(matrix)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, activeSensor, samplingPeriodUs)
        awaitClose { sensorManager.unregisterListener(listener) }
    }.conflate()

    companion object {
        /** Máy nằm phẳng, màn hình hướng lên, đỉnh máy hướng bắc. */
        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    }
}