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
// Hằng số mô hình 3D (đơn vị tương đối)
// ---------------------------------------------------------------------------
private const val CAMERA_DIST =
    6f      // Khoảng cách từ camera ảo đến tâm hệ tọa độ (giá trị nhỏ -> hiệu ứng viễn cận/perspective mạnh hơn)
private const val GROUND_Z = -1.3f      // Độ cao mặt phẳng nền (vòng la bàn) so với tâm thiết bị
private const val GROUND_R = 1.6f       // Bán kính của vòng tròn la bàn trên mặt nền
private const val HX = 0.35f            // Nửa chiều rộng của điện thoại mô phỏng
private const val HY = 0.70f            // Nửa chiều cao của điện thoại mô phỏng
private const val HZ =
    0.05f            // Nửa độ dày của điện thoại mô phỏng (phóng đại nhẹ để dễ quan sát)

/** Biểu diễn một Vector hoặc điểm trong không gian 3 chiều (X, Y, Z). */
private data class V3(val x: Float, val y: Float, val z: Float)

/**
 * Biểu diễn một mặt phẳng (Face) trong hình khối 3D của điện thoại.
 *
 * @property normal Vector pháp tuyến chỉ hướng ra ngoài của mặt
 * @property corners Danh sách tọa độ 3D các đỉnh cấu thành mặt hình chữ nhật
 * @property color Màu sắc cơ bản của mặt
 * @property isScreen Đánh dấu xem đây có phải mặt màn hình chính hay không
 */
private class Face(
    val normal: V3,
    val corners: List<V3>,
    val color: Color,
    val isScreen: Boolean = false,
)

// Định nghĩa 6 mặt của khối hộp điện thoại trong HỆ TRỤC THIẾT BỊ:
// X sang phải, Y hướng lên đỉnh máy, Z vuông góc ra khỏi màn hình.
private val PHONE_FACES = listOf(
    // Mặt màn hình trước (+Z)
    Face(
        V3(0f, 0f, 1f),
        listOf(V3(-HX, -HY, HZ), V3(HX, -HY, HZ), V3(HX, HY, HZ), V3(-HX, HY, HZ)),
        Color(0xFF37474F), isScreen = true
    ),
    // Mặt lưng sau (-Z)
    Face(
        V3(0f, 0f, -1f),
        listOf(V3(-HX, -HY, -HZ), V3(-HX, HY, -HZ), V3(HX, HY, -HZ), V3(HX, -HY, -HZ)),
        Color(0xFFB0BEC5)
    ),
    // Cạnh bên phải (+X)
    Face(
        V3(1f, 0f, 0f),
        listOf(V3(HX, -HY, -HZ), V3(HX, HY, -HZ), V3(HX, HY, HZ), V3(HX, -HY, HZ)),
        Color(0xFF546E7A)
    ),
    // Cạnh bên trái (-X)
    Face(
        V3(-1f, 0f, 0f),
        listOf(V3(-HX, -HY, -HZ), V3(-HX, -HY, HZ), V3(-HX, HY, HZ), V3(-HX, HY, -HZ)),
        Color(0xFF546E7A)
    ),
    // Cạnh đỉnh máy (+Y) - Tô màu cam nổi bật giúp người dùng dễ nhận biết đầu máy
    Face(
        V3(0f, 1f, 0f),
        listOf(V3(-HX, HY, -HZ), V3(-HX, HY, HZ), V3(HX, HY, HZ), V3(HX, HY, -HZ)),
        Color(0xFFFF7043)
    ),
    // Cạnh đáy máy (-Y)
    Face(
        V3(0f, -1f, 0f),
        listOf(V3(-HX, -HY, -HZ), V3(HX, -HY, -HZ), V3(HX, -HY, HZ), V3(-HX, -HY, HZ)),
        Color(0xFF546E7A)
    ),
)

// Phần lề viền màn hình (Inset) để hiển thị phần hiển thị màu xanh nước biển rực rỡ
private val SCREEN_INSET = listOf(
    V3(-0.31f, -0.62f, HZ + 0.002f),
    V3(0.31f, -0.62f, HZ + 0.002f),
    V3(0.31f, 0.62f, HZ + 0.002f),
    V3(-0.31f, 0.62f, HZ + 0.002f),
)

// ---------------------------------------------------------------------------
// Phép chiếu 3D: Toạ độ thiết bị -> Thế giới (Ma trận xoay) -> Camera -> Màn hình 2D
// ---------------------------------------------------------------------------

/**
 * Lớp chuyển đổi và chiếu tọa độ 3D từ hệ quy chiếu cảm biến thiết bị ra màn hình 2D phẳng.
 *
 * @param r Ma trận xoay 3x3 dạng hàng (row-major) thu được từ cảm biến
 * @param camYaw Góc xoay camera quanh trục Z thế giới (xoay ngang)
 * @param camElev Góc nâng camera nhìn từ trên xuống (xoay dọc)
 * @param center Tọa độ trung tâm khung vẽ 2D trên Canvas
 * @param unit Tỷ lệ quy đổi từ 1 đơn vị không gian 3D ra pixel 2D
 */
private class Projector(
    private val r: FloatArray,          // Ma trận xoay 3x3 từ cảm biến
    camYaw: Float,                      // Góc xoay ngang camera (Yaw)
    camElev: Float,                     // Góc xoay dọc camera (Elevation)
    private val center: Offset,
    private val unit: Float,            // Số pixel tương ứng 1 đơn vị mô hình 3D
) {
    private val cy = cos(camYaw)
    private val sy = sin(camYaw)
    private val ce = cos(camElev)
    private val se = sin(camElev)

    /**
     * Chuyển đổi một vector từ Hệ tọa độ thiết bị sang Hệ tọa độ thế giới sử dụng ma trận xoay 3x3.
     */
    fun deviceToWorld(v: V3) = V3(
        r[0] * v.x + r[1] * v.y + r[2] * v.z,
        r[3] * v.x + r[4] * v.y + r[5] * v.z,
        r[6] * v.x + r[7] * v.y + r[8] * v.z,
    )

    /**
     * Tính độ sâu của điểm/vector theo hướng nhìn góc nhìn camera.
     * > 0: Nằm ở phía xa camera.
     * < 0: Hướng về phía gần camera.
     */
    fun depthOf(w: V3): Float {
        val ry = w.x * sy + w.y * cy
        return ry * ce - w.z * se
    }

    /**
     * Phép chiếu viễn cận (Perspective Projection) biến điểm 3D trong tọa độ thế giới thành điểm 2D (Offset) trên Canvas.
     */
    fun toScreen(w: V3): Offset {
        val rx = w.x * cy - w.y * sy
        val ry = w.x * sy + w.y * cy
        val up = ry * se + w.z * ce
        val depth = ry * ce - w.z * se
        // Hệ số phóng đại/thu nhỏ viễn cận
        val k = CAMERA_DIST / (CAMERA_DIST + depth)
        return Offset(center.x + rx * k * unit, center.y - up * k * unit)
    }
}

// ---------------------------------------------------------------------------
// Composable giao diện 3D
// ---------------------------------------------------------------------------

/**
 * Màn hình hiển thị mô hình 3D điện thoại trực quan theo đúng tư thế thực tế trong không gian.
 * 
 * - **Thao tác tương tác**: Kéo rê ngón tay để thay đổi góc nhìn camera 3D (Yaw & Elevation).
 * - **Đường nền**: Vòng la bàn nằm ngang hiển thị 4 hướng địa lý (N - Bắc, E - Đông, S - Nam, W - Tây).
 * - **Hệ trục tọa độ thiết bị**:
 *   - **X (Màu đỏ)**: Từ trái sang phải màn hình.
 *   - **Y (Màu xanh lá)**: Từ dưới lên đỉnh máy.
 *   - **Z (Màu xanh dương)**: Vuông góc màn hình, hướng ra ngoài phía người dùng.
 *
 * @param rotationMatrix Ma trận xoay FloatArray(9) cung cấp từ [com.hts.mysensorapp.service.RotationMatrixTracker.observe]
 * @param modifier Custom Modifier cho composable
 */
@Composable
fun Device3DView(
    rotationMatrix: FloatArray,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    // Lưu góc quay camera theo thao tác kéo của người dùng
    var camYaw by remember { mutableFloatStateOf(0f) }
    var camElev by remember { mutableFloatStateOf(0.45f) }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            // Lắng nghe cử chỉ kéo tay trên màn hình để xoay camera
            detectDragGestures { change, drag ->
                change.consume()
                camYaw += drag.x * 0.01f
                // Giới hạn góc nhìn dọc (elevation) tránh bị lật ngược góc nhìn
                camElev = (camElev + drag.y * 0.01f).coerceIn(0.05f, 1.45f)
            }
        }
    ) {
        // Khởi tạo bộ chiếu 3D với tham số kích thước khung vẽ Canvas thực tế
        val projector = Projector(
            r = rotationMatrix,
            camYaw = camYaw,
            camElev = camElev,
            center = center,
            unit = min(size.width, size.height) / 3f,
        )

        // 1. Vẽ mặt phẳng la bàn và đường đứt nét trọng lực
        drawGround(projector, textMeasurer)

        // 2. Vẽ các mặt của hình khối điện thoại 3D kèm hiệu ứng ánh sáng
        drawPhone(projector)

        // 3. Vẽ các trục tọa độ X, Y, Z gán theo thiết bị
        drawDeviceAxes(projector, textMeasurer)
    }
}

// ---------------------------------------------------------------------------
// Các hàm hỗ trợ vẽ Canvas
// ---------------------------------------------------------------------------

/** Vẽ vòng la bàn địa lý N/E/S/W nằm trên mặt phẳng ngang dưới chân thiết bị. */
private fun DrawScope.drawGround(p: Projector, tm: TextMeasurer) {
    // Tạo đường cong khép kín mô phỏng vòng tròn 3D nằm ngang (64 điểm)
    val ring = (0 until 64).map { i ->
        val t = (2.0 * PI * i / 64).toFloat()
        p.toScreen(V3(GROUND_R * cos(t), GROUND_R * sin(t), GROUND_Z))
    }.toPath()
    drawPath(ring, Color(0x1F78909C))
    drawPath(ring, Color(0x6678909C), style = Stroke(width = 1.5.dp.toPx()))

    // Đường chỉ dẫn màu đỏ hướng về phương Bắc thế giới
    drawLine(
        color = Color(0xFFE53935),
        start = p.toScreen(V3(0f, 0f, GROUND_Z)),
        end = p.toScreen(V3(0f, GROUND_R, GROUND_Z)),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )

    // Vẽ văn bản ký hiệu các hướng N (Bắc), E (Đông), S (Nam), W (Tây)
    val labelR = GROUND_R + 0.25f
    label(tm, "N", p.toScreen(V3(0f, labelR, GROUND_Z)), Color(0xFFE53935))
    label(tm, "E", p.toScreen(V3(labelR, 0f, GROUND_Z)), Color(0xFF78909C))
    label(tm, "S", p.toScreen(V3(0f, -labelR, GROUND_Z)), Color(0xFF78909C))
    label(tm, "W", p.toScreen(V3(-labelR, 0f, GROUND_Z)), Color(0xFF78909C))

    // Vẽ đường nét đứt biểu diễn chiều trọng lực nối từ tâm thiết bị xuống nền
    drawLine(
        color = Color(0xFF9E9E9E),
        start = p.toScreen(V3(0f, 0f, 0f)),
        end = p.toScreen(V3(0f, 0f, GROUND_Z)),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
    )
}

/** Vẽ hình khối 3D chiếc điện thoại kèm hiệu ứng đổ bóng Lambertian. */
private fun DrawScope.drawPhone(p: Projector) {
    // Vector nguồn sáng cố định trong không gian thế giới
    val light = V3(0.3f, -0.4f, 0.87f)

    for (face in PHONE_FACES) {
        // Biến đổi vector pháp tuyến mặt sang tọa độ thế giới
        val nw = p.deviceToWorld(face.normal)

        // Thuật toán Back-Face Culling: Loại bỏ mặt quay lưng với góc nhìn camera (depthOf >= 0)
        if (p.depthOf(nw) >= 0f) continue

        // Tính toán độ sáng mặt dựa theo mô hình chiếu sáng Lambertian (tích vô hướng)
        val lambert = max(0f, nw.x * light.x + nw.y * light.y + nw.z * light.z)
        val brightness = 0.55f + 0.45f * lambert

        // Chiếu các đỉnh 3D thành Path 2D và tiến hành tô màu
        val path = face.corners.map { p.toScreen(p.deviceToWorld(it)) }.toPath()
        drawPath(path, face.color.shade(brightness))
        drawPath(path, Color.Black.copy(alpha = 0.6f), style = Stroke(width = 1.5.dp.toPx()))

        // Nếu là mặt màn hình phía trước, vẽ thêm viền màn hình hiển thị màu xanh
        if (face.isScreen) {
            val screen = SCREEN_INSET.map { p.toScreen(p.deviceToWorld(it)) }.toPath()
            drawPath(screen, Color(0xFF29B6F6).shade(brightness))
        }
    }
}

/** Vẽ 3 trục tọa độ X, Y, Z gắn liền với thiết bị điện thoại. */
private fun DrawScope.drawDeviceAxes(p: Projector, tm: TextMeasurer) {
    val origin = p.toScreen(V3(0f, 0f, 0f))
    val axes = listOf(
        Triple(V3(0.9f, 0f, 0f), Color(0xFFE53935), "X (phải)"),
        Triple(V3(0f, 1.2f, 0f), Color(0xFF43A047), "Y (đỉnh máy)"),
        Triple(V3(0f, 0f, 0.8f), Color(0xFF1E88E5), "Z (ra khỏi màn hình)"),
    )
    for ((axis, color, name) in axes) {
        val tip = p.toScreen(p.deviceToWorld(axis))
        // Vẽ mũi tên/đường thẳng biểu diễn trục
        drawLine(color, origin, tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

        // Định vị vị trí đặt nhãn tên của trục
        val dir = tip - origin
        val len = dir.getDistance().coerceAtLeast(1f)
        label(tm, name, tip + dir / len * 16.dp.toPx(), color)
    }
}

// ---------------------------------------------------------------------------
// Các tiện ích phụ trợ (Extensions & Utilities)
// ---------------------------------------------------------------------------

/** Content-extension hỗ trợ vẽ nhãn văn bản căn giữa điểm [at]. */
private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, color: Color) {
    val layout = tm.measure(text, TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold))
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f),
    )
}

/** Chuyển danh sách các điểm 2D [Offset] thành đối tượng [Path] của Canvas. */
private fun List<Offset>.toPath(): Path = Path().apply {
    forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
    close()
}

/** Điều chỉnh độ sáng của một màu bằng cách nhân các thành phần RGB với hệ số [s]. */
private fun Color.shade(s: Float) = Color(
    red = (red * s).coerceIn(0f, 1f),
    green = (green * s).coerceIn(0f, 1f),
    blue = (blue * s).coerceIn(0f, 1f),
    alpha = alpha,
)