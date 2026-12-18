package com.hts.mysensorapp.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Hằng số mô hình (đơn vị tương đối)
// ---------------------------------------------------------------------------
private const val CAMERA_DIST = 6f      // khoảng cách camera ảo -> càng nhỏ càng "viễn cận" mạnh
private const val GROUND_Z = -1.3f      // độ cao mặt phẳng nền (la bàn) so với tâm máy
private const val GROUND_R = 1.6f       // bán kính vòng la bàn
private const val HX = 0.35f            // nửa chiều rộng máy
private const val HY = 0.70f            // nửa chiều cao máy
private const val HZ = 0.05f            // nửa độ dày máy (phóng đại để dễ nhìn)

private data class V3(val x: Float, val y: Float, val z: Float)

private class Face(
    val normal: V3,
    val corners: List<V3>,
    val color: Color,
    val isScreen: Boolean = false,
)

// Toạ độ trong HỆ TRỤC THIẾT BỊ: X sang phải, Y lên đỉnh máy, Z ra khỏi màn hình.
private val PHONE_FACES = listOf(
    // Mặt màn hình (+Z)
    Face(
        V3(0f, 0f, 1f),
        listOf(V3(-HX, -HY, HZ), V3(HX, -HY, HZ), V3(HX, HY, HZ), V3(-HX, HY, HZ)),
        Color(0xFF37474F), isScreen = true
    ),
    // Mặt lưng (-Z)
    Face(
        V3(0f, 0f, -1f),
        listOf(V3(-HX, -HY, -HZ), V3(-HX, HY, -HZ), V3(HX, HY, -HZ), V3(HX, -HY, -HZ)),
        Color(0xFFB0BEC5)
    ),
    // Cạnh phải (+X)
    Face(
        V3(1f, 0f, 0f),
        listOf(V3(HX, -HY, -HZ), V3(HX, HY, -HZ), V3(HX, HY, HZ), V3(HX, -HY, HZ)),
        Color(0xFF546E7A)
    ),
    // Cạnh trái (-X)
    Face(
        V3(-1f, 0f, 0f),
        listOf(V3(-HX, -HY, -HZ), V3(-HX, -HY, HZ), V3(-HX, HY, HZ), V3(-HX, HY, -HZ)),
        Color(0xFF546E7A)
    ),
    // Cạnh đỉnh (+Y) - tô cam để biết đâu là "đầu" máy
    Face(
        V3(0f, 1f, 0f),
        listOf(V3(-HX, HY, -HZ), V3(-HX, HY, HZ), V3(HX, HY, HZ), V3(HX, HY, -HZ)),
        Color(0xFFFF7043)
    ),
    // Cạnh đáy (-Y)
    Face(
        V3(0f, -1f, 0f),
        listOf(V3(-HX, -HY, -HZ), V3(HX, -HY, -HZ), V3(HX, -HY, HZ), V3(-HX, -HY, HZ)),
        Color(0xFF546E7A)
    ),
)

private val SCREEN_INSET = listOf(
    V3(-0.31f, -0.62f, HZ + 0.002f),
    V3(0.31f, -0.62f, HZ + 0.002f),
    V3(0.31f, 0.62f, HZ + 0.002f),
    V3(-0.31f, 0.62f, HZ + 0.002f),
)

// ---------------------------------------------------------------------------
// Phép chiếu: thiết bị -> thế giới (ma trận xoay) -> camera -> màn hình 2D
// ---------------------------------------------------------------------------
private class Projector(
    private val r: FloatArray,          // ma trận xoay 3x3 row-major từ cảm biến
    camYaw: Float,                      // góc xoay camera quanh trục Z (kéo ngang)
    camElev: Float,                     // góc nhìn từ trên xuống (kéo dọc)
    private val center: Offset,
    private val unit: Float,            // số pixel cho 1 đơn vị mô hình
) {
    private val cy = cos(camYaw)
    private val sy = sin(camYaw)
    private val ce = cos(camElev)
    private val se = sin(camElev)

    fun deviceToWorld(v: V3) = V3(
        r[0] * v.x + r[1] * v.y + r[2] * v.z,
        r[3] * v.x + r[4] * v.y + r[5] * v.z,
        r[6] * v.x + r[7] * v.y + r[8] * v.z,
    )

    /** Độ sâu theo hướng nhìn: > 0 là xa camera, < 0 là quay về phía camera. */
    fun depthOf(w: V3): Float {
        val ry = w.x * sy + w.y * cy
        return ry * ce - w.z * se
    }

    fun toScreen(w: V3): Offset {
        val rx = w.x * cy - w.y * sy
        val ry = w.x * sy + w.y * cy
        val up = ry * se + w.z * ce
        val depth = ry * ce - w.z * se
        val k = CAMERA_DIST / (CAMERA_DIST + depth)
        return Offset(center.x + rx * k * unit, center.y - up * k * unit)
    }
}

// ---------------------------------------------------------------------------
// Composable
// ---------------------------------------------------------------------------

/**
 * Hiển thị 3D điện thoại theo đúng tư thế thật trong không gian.
 * - Kéo ngón tay để xoay góc nhìn camera.
 * - Vòng tròn dưới là mặt phẳng ngang với nhãn N/E/S/W (hướng thế giới).
 * - Trục theo hệ quy chiếu của thiết bị (khi cầm thẳng, màn hình hướng về phía người dùng):
 *   X đỏ: từ trái sang phải màn hình
 *   Y xanh lá: từ cạnh dưới lên cạnh trên (đỉnh máy), nằm trong mặt phẳng màn hình
 *   Z xanh dương: vuông góc màn hình, từ mặt lưng ra mặt màn hình (hướng về mắt người dùng)
 *
 * @param rotationMatrix FloatArray(9) từ [RotationMatrixTracker.observe]
 */
@Composable
fun Device3DView(
    rotationMatrix: FloatArray,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camElev by remember { mutableFloatStateOf(0.45f) }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures { change, drag ->
                change.consume()
                camYaw += drag.x * 0.01f
                camElev = (camElev + drag.y * 0.01f).coerceIn(0.05f, 1.45f)
            }
        }
    ) {
        val projector = Projector(
            r = rotationMatrix,
            camYaw = camYaw,
            camElev = camElev,
            center = center,
            unit = min(size.width, size.height) / 3f,
        )
        drawGround(projector, textMeasurer)
        drawPhone(projector)
        drawDeviceAxes(projector, textMeasurer)
    }
}

// ---------------------------------------------------------------------------
// Các hàm vẽ
// ---------------------------------------------------------------------------

private fun DrawScope.drawGround(p: Projector, tm: TextMeasurer) {
    // Vòng la bàn nằm ngang
    val ring = (0 until 64).map { i ->
        val t = (2.0 * PI * i / 64).toFloat()
        p.toScreen(V3(GROUND_R * cos(t), GROUND_R * sin(t), GROUND_Z))
    }.toPath()
    drawPath(ring, Color(0x1F78909C))
    drawPath(ring, Color(0x6678909C), style = Stroke(width = 1.5.dp.toPx()))

    // Đường chỉ hướng bắc trên nền
    drawLine(
        color = Color(0xFFE53935),
        start = p.toScreen(V3(0f, 0f, GROUND_Z)),
        end = p.toScreen(V3(0f, GROUND_R, GROUND_Z)),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )

    // Nhãn N / E / S / W
    val labelR = GROUND_R + 0.25f
    label(tm, "N", p.toScreen(V3(0f, labelR, GROUND_Z)), Color(0xFFE53935))
    label(tm, "E", p.toScreen(V3(labelR, 0f, GROUND_Z)), Color(0xFF78909C))
    label(tm, "S", p.toScreen(V3(0f, -labelR, GROUND_Z)), Color(0xFF78909C))
    label(tm, "W", p.toScreen(V3(-labelR, 0f, GROUND_Z)), Color(0xFF78909C))

    // Đường trọng lực (từ tâm máy xuống nền)
    drawLine(
        color = Color(0xFF9E9E9E),
        start = p.toScreen(V3(0f, 0f, 0f)),
        end = p.toScreen(V3(0f, 0f, GROUND_Z)),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
    )
}

private fun DrawScope.drawPhone(p: Projector) {
    // Hướng ánh sáng cố định trong không gian thế giới -> mặt nào hướng lên sẽ sáng hơn
    val light = V3(0.3f, -0.4f, 0.87f)

    for (face in PHONE_FACES) {
        val nw = p.deviceToWorld(face.normal)
        // Khối hộp lồi: chỉ cần bỏ các mặt quay lưng với camera, không cần sắp xếp độ sâu.
        if (p.depthOf(nw) >= 0f) continue

        val lambert = max(0f, nw.x * light.x + nw.y * light.y + nw.z * light.z)
        val brightness = 0.55f + 0.45f * lambert

        val path = face.corners.map { p.toScreen(p.deviceToWorld(it)) }.toPath()
        drawPath(path, face.color.shade(brightness))
        drawPath(path, Color.Black.copy(alpha = 0.6f), style = Stroke(width = 1.5.dp.toPx()))

        if (face.isScreen) {
            val screen = SCREEN_INSET.map { p.toScreen(p.deviceToWorld(it)) }.toPath()
            drawPath(screen, Color(0xFF29B6F6).shade(brightness))
        }
    }
}

private fun DrawScope.drawDeviceAxes(p: Projector, tm: TextMeasurer) {
    val origin = p.toScreen(V3(0f, 0f, 0f))
    val axes = listOf(
        Triple(V3(0.9f, 0f, 0f), Color(0xFFE53935), "X (phải)"),
        Triple(V3(0f, 1.2f, 0f), Color(0xFF43A047), "Y (đỉnh máy)"),
        Triple(V3(0f, 0f, 0.8f), Color(0xFF1E88E5), "Z (ra khỏi màn hình)"),
    )
    for ((axis, color, name) in axes) {
        val tip = p.toScreen(p.deviceToWorld(axis))
        drawLine(color, origin, tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        val dir = tip - origin
        val len = dir.getDistance().coerceAtLeast(1f)
        label(tm, name, tip + dir / len * 16.dp.toPx(), color)
    }
}

// ---------------------------------------------------------------------------
// Tiện ích
// ---------------------------------------------------------------------------

private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, color: Color) {
    val layout = tm.measure(text, TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold))
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f),
    )
}

private fun List<Offset>.toPath(): Path = Path().apply {
    forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
    close()
}

private fun Color.shade(s: Float) = Color(
    red = (red * s).coerceIn(0f, 1f),
    green = (green * s).coerceIn(0f, 1f),
    blue = (blue * s).coerceIn(0f, 1f),
    alpha = alpha,
)