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
 * Lớp quản lý và lắng nghe dữ liệu cảm biến hướng/xoay của thiết bị.
 * 
 * Phát ma trận xoay 3x3 (row-major, FloatArray(9)) biến vector từ hệ trục thiết bị
 * sang hệ trục thế giới (X = Đông, Y = Bắc, Z = hướng lên trời).
 *
 * Sử dụng [Sensor.TYPE_ROTATION_VECTOR] (có từ kế -> hướng Bắc thực tế).
 * Nếu thiết bị không hỗ trợ thì tự động fallback sang [Sensor.TYPE_GAME_ROTATION_VECTOR] 
 * (không có từ kế -> hướng Bắc mang tính tương đối).
 */
class RotationMatrixTracker(context: Context) {

    // Quản lý cảm biến hệ thống Android
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // Ưu tiên chọn cảm biến ROTATION_VECTOR, nếu không có thì dùng GAME_ROTATION_VECTOR
    private val sensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    /** Kiểm tra xem thiết bị có hỗ trợ ít nhất một trong các cảm biến xoay hay không. */
    val isAvailable: Boolean get() = sensor != null

    /** `true` nếu hướng "N" trong mô hình 3D đại diện cho hướng Bắc từ trường thật. */
    val usesMagnetometer: Boolean get() = sensor?.type == Sensor.TYPE_ROTATION_VECTOR

    /**
     * Lắng nghe sự thay đổi của cảm biến và trả về ma trận xoay 3x3 dưới dạng Kotlin [Flow].
     *
     * @param samplingPeriodUs Tốc độ lấy mẫu dữ liệu (mặc định SENSOR_DELAY_GAME phù hợp cho đồ họa/3D).
     * @return [Flow] phát ra ma trận 9 phần tử float liên tục khi tư thế thiết bị thay đổi.
     */
    fun observe(
        samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME
    ): Flow<FloatArray> = callbackFlow {
        val activeSensor = sensor
        if (activeSensor == null) {
            close()
            return@callbackFlow
        }

        // Tạo SensorEventListener để tiếp nhận sự kiện từ hệ thống Android
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // Một số thiết bị trả về nhiều hơn 4 phần tử trong event.values,
                // ta chỉ lấy 4 phần tử đầu tiên (quaternion) để tránh lỗi API.
                val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
                val matrix = FloatArray(9)
                
                // Chuyển đổi vector xoay (quaternion) thành ma trận xoay 3x3
                SensorManager.getRotationMatrixFromVector(matrix, values)
                trySend(matrix)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // Đăng ký lắng nghe sự kiện cảm biến
        sensorManager.registerListener(listener, activeSensor, samplingPeriodUs)
        
        // Tự động hủy đăng ký khi Coroutine Scope bị đóng (người dùng rời màn hình)
        awaitClose { sensorManager.unregisterListener(listener) }
    }.conflate() // Loại bỏ các sự kiện cũ nếu UI xử lý không kịp, chỉ giữ lại ma trận mới nhất

    companion object {
        /** Ma trận đơn vị (Identity Matrix): thiết bị đặt nằm phẳng, màn hình hướng lên, đỉnh máy hướng Bắc. */
        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    }
}