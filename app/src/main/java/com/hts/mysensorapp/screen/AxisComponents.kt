package com.hts.mysensorapp.screen

import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Chứa dữ liệu thông số đã bóc tách riêng biệt cho 3 trục X, Y, Z từ ma trận xoay.
 */
data class OrientationData(
    // Trục X (Pitch)
    val pitchDeg: Float,
    val xVector: Triple<Float, Float, Float>,
    val pitchStatus: String,

    // Trục Y (Roll)
    val rollDeg: Float,
    val yVector: Triple<Float, Float, Float>,
    val rollStatus: String,

    // Trục Z (Yaw / Azimuth)
    val azimuthDeg: Float,
    val zVector: Triple<Float, Float, Float>,
    val compassDirection: String
) {
    companion object {
        /**
         * Trích xuất các thông số theo trục X, Y, Z từ ma trận xoay 3x3 [rotationMatrix].
         */
        fun fromMatrix(rotationMatrix: FloatArray): OrientationData {
            val orientation = FloatArray(3)
            SensorManager.getOrientation(rotationMatrix, orientation)

            val azimuthRad = orientation[0]
            val pitchRad = orientation[1]
            val rollRad = orientation[2]

            // Đổi sang độ (Degree)
            val azimuthDeg = ((Math.toDegrees(azimuthRad.toDouble()) + 360) % 360).toFloat()
            val pitchDeg = Math.toDegrees(pitchRad.toDouble()).toFloat()
            val rollDeg = Math.toDegrees(rollRad.toDouble()).toFloat()

            // Vector trục X (r0, r3, r6), Trục Y (r1, r4, r7), Trục Z (r2, r5, r8) trong tọa độ thế giới
            val xVector = Triple(rotationMatrix[0], rotationMatrix[3], rotationMatrix[6])
            val yVector = Triple(rotationMatrix[1], rotationMatrix[4], rotationMatrix[7])
            val zVector = Triple(rotationMatrix[2], rotationMatrix[5], rotationMatrix[8])

            // Trạng thái Trục X (Pitch)
            val pitchStatus = when {
                pitchDeg in -15f..15f -> "Nằm phẳng ngang"
                pitchDeg > 45f -> "Đỉnh máy chúc lên cao"
                pitchDeg < -45f -> "Đỉnh máy dốc xuống"
                else -> "Nghiêng vừa"
            }

            // Trạng thái Trục Y (Roll)
            val rollStatus = when {
                rollDeg in -5f..5f -> "Cân bằng hoàn hảo"
                rollDeg > 5f -> "Nghiêng sang phải"
                else -> "Nghiêng sang trái"
            }

            // Hướng chữ Trục Z (Azimuth)
            val compassDirection = when (azimuthDeg) {
                in 22.5f..67.5f -> "Đông Bắc (NE)"
                in 67.5f..112.5f -> "Đông (E)"
                in 112.5f..157.5f -> "Đông Nam (SE)"
                in 157.5f..202.5f -> "Nam (S)"
                in 202.5f..247.5f -> "Tây Nam (SW)"
                in 247.5f..292.5f -> "Tây (W)"
                in 292.5f..337.5f -> "Tây Bắc (NW)"
                else -> "Bắc (N)"
            }

            return OrientationData(
                pitchDeg = pitchDeg,
                xVector = xVector,
                pitchStatus = pitchStatus,
                rollDeg = rollDeg,
                yVector = yVector,
                rollStatus = rollStatus,
                azimuthDeg = azimuthDeg,
                zVector = zVector,
                compassDirection = compassDirection
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 1. COMPONENT TRỤC X (Màu Đỏ - Pitch / Nghiêng Dọc)
// ---------------------------------------------------------------------------

/**
 * Component hiển thị thông số riêng biệt cho **Trục X (Đỏ)**:
 * - Góc nghiêng Pitch (Ngửa / Úp máy)
 * - Thước đo góc nghiêng dạng Arc Canvas
 * - Vector chỉ hướng X trong tọa độ thế giới
 */
@Composable
fun XAxisComponent(
    pitchDeg: Float,
    xVector: Triple<Float, Float, Float>,
    status: String,
    modifier: Modifier = Modifier
) {
    val axisColor = Color(0xFFE53935) // Đỏ

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Tiêu đề Component Trục X
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(axisColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Trục X: Nghiêng Dọc (Pitch)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = axisColor
                    )
                }
                Text(
                    text = "${pitchDeg.roundToInt()}°",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = axisColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thước đo Pitch Canvas 2D
                Canvas(modifier = Modifier.size(70.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.width / 2f - 4.dp.toPx()

                    // Vòng tròn nền
                    drawCircle(color = axisColor.copy(alpha = 0.2f), radius = radius, center = center)
                    drawCircle(color = axisColor, radius = radius, center = center, style = Stroke(2.dp.toPx()))

                    // Đường mức nằm ngang cố định
                    drawLine(
                        color = Color.Gray.copy(alpha = 0.5f),
                        start = Offset(center.x - radius + 4f, center.y),
                        end = Offset(center.x + radius - 4f, center.y),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    // Thanh nghiêng phản ánh góc Pitch
                    rotate(degrees = -pitchDeg, pivot = center) {
                        drawLine(
                            color = axisColor,
                            start = Offset(center.x - radius + 8f, center.y),
                            end = Offset(center.x + radius - 8f, center.y),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Các thông số chi tiết của Trục X
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trạng thái: $status",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Vector Thế giới (X):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "X=%.2f | Y=%.2f | Z=%.2f".format(xVector.first, xVector.second, xVector.third),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = axisColor
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. COMPONENT TRỤC Y (Màu Xanh Lá - Roll / Nghiêng Ngang)
// ---------------------------------------------------------------------------

/**
 * Component hiển thị thông số riêng biệt cho **Trục Y (Xanh lá)**:
 * - Góc nghiêng Roll (Lắc trái / phải)
 * - Thước đo cân bằng bọt nước (Bubble Level Canvas)
 * - Vector chỉ hướng Y (đỉnh máy) trong tọa độ thế giới
 */
@Composable
fun YAxisComponent(
    rollDeg: Float,
    yVector: Triple<Float, Float, Float>,
    status: String,
    modifier: Modifier = Modifier
) {
    val axisColor = Color(0xFF43A047) // Xanh lá

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Tiêu đề Component Trục Y
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(axisColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Trục Y: Nghiêng Ngang (Roll)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = axisColor
                    )
                }
                Text(
                    text = "${rollDeg.roundToInt()}°",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = axisColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thước đo bọt nước Canvas 2D (Bubble Level)
                Canvas(modifier = Modifier.size(70.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val widthPx = size.width - 8.dp.toPx()
                    val heightPx = 24.dp.toPx()

                    // Khung thủy ngân nằm ngang
                    drawRoundRect(
                        color = axisColor.copy(alpha = 0.2f),
                        topLeft = Offset(center.x - widthPx / 2f, center.y - heightPx / 2f),
                        size = androidx.compose.ui.geometry.Size(widthPx, heightPx),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                    )
                    drawRoundRect(
                        color = axisColor,
                        topLeft = Offset(center.x - widthPx / 2f, center.y - heightPx / 2f),
                        size = androidx.compose.ui.geometry.Size(widthPx, heightPx),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                        style = Stroke(2.dp.toPx())
                    )

                    // Vạch đích chính giữa
                    drawLine(
                        color = Color.Gray,
                        start = Offset(center.x, center.y - heightPx / 2f),
                        end = Offset(center.x, center.y + heightPx / 2f),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    // Bọt nước di chuyển theo góc Roll
                    val maxOffset = (widthPx / 2f) - 10.dp.toPx()
                    val bubbleOffset = (rollDeg / 45f).coerceIn(-1f, 1f) * maxOffset
                    drawCircle(
                        color = axisColor,
                        radius = 8.dp.toPx(),
                        center = Offset(center.x + bubbleOffset, center.y)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Các thông số chi tiết của Trục Y
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trạng thái: $status",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Vector Thế giới (Y - Đỉnh):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "X=%.2f | Y=%.2f | Z=%.2f".format(yVector.first, yVector.second, yVector.third),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = axisColor
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. COMPONENT TRỤC Z (Màu Xanh Dương - Yaw / Azimuth / La Bàn)
// ---------------------------------------------------------------------------

/**
 * Component hiển thị thông số riêng biệt cho **Trục Z (Xanh dương)**:
 * - Hướng phương vị Azimuth / Yaw (Hướng la bàn 0-360°)
 * - Kim la bàn Canvas xoay theo hướng thực tế
 * - Vector chỉ hướng Z (vuông góc màn hình) trong tọa độ thế giới
 */
@Composable
fun ZAxisComponent(
    azimuthDeg: Float,
    zVector: Triple<Float, Float, Float>,
    compassDir: String,
    modifier: Modifier = Modifier
) {
    val axisColor = Color(0xFF1E88E5) // Xanh dương

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Tiêu đề Component Trục Z
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(axisColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Trục Z: Hướng La Bàn (Yaw)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = axisColor
                    )
                }
                Text(
                    text = "${azimuthDeg.roundToInt()}°",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = axisColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Kim la bàn Canvas 2D
                Canvas(modifier = Modifier.size(70.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.width / 2f - 4.dp.toPx()

                    // Khung hình tròn la bàn
                    drawCircle(color = axisColor.copy(alpha = 0.15f), radius = radius, center = center)
                    drawCircle(color = axisColor, radius = radius, center = center, style = Stroke(2.dp.toPx()))

                    // Vẽ kim chỉ hướng (Kim màu đỏ chỉ Bắc, màu xám chỉ Nam)
                    rotate(degrees = -azimuthDeg, pivot = center) {
                        // Kim phương Bắc (Đỏ)
                        val northPath = Path().apply {
                            moveTo(center.x, center.y - radius + 6f)
                            lineTo(center.x - 6f, center.y)
                            lineTo(center.x + 6f, center.y)
                            close()
                        }
                        drawPath(northPath, Color(0xFFE53935))

                        // Kim phương Nam (Xám)
                        val southPath = Path().apply {
                            moveTo(center.x, center.y + radius - 6f)
                            lineTo(center.x - 6f, center.y)
                            lineTo(center.x + 6f, center.y)
                            close()
                        }
                        drawPath(southPath, Color.Gray)
                    }

                    // Tâm la bàn
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = center)
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Các thông số chi tiết của Trục Z
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hướng địa lý: $compassDir",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Vector Thế giới (Z - Vuông góc):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "X=%.2f | Y=%.2f | Z=%.2f".format(zVector.first, zVector.second, zVector.third),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = axisColor
                    )
                }
            }
        }
    }
}
