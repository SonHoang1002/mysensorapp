# Tài Liệu Kỹ Thuật Chi Tiết Dự Án MySensorApp

Tài liệu này tổng hợp toàn bộ giải thích kiến trúc, toán học 3D, nguyên lý cảm biến Android, đồ họa Canvas và quy ước thuật ngữ trong dự án **MySensorApp**.

---

## 1. Tổng Quan Ứng Dụng

Ứng dụng **MySensorApp** là một ứng dụng Android (sử dụng **Jetpack Compose**) có khả năng đo đạc tư thế và hướng nghiêng/xoay của thiết bị theo thời gian thực dựa trên các cảm biến phần cứng của điện thoại, sau đó render một **mô hình điện thoại 3D trực quan trên Canvas 2D**.

### Sơ đồ luồng dữ liệu (Data Flow)

```
[ Phần cứng Cảm biến Android ] 
       │ (Gia tốc kế, Con quay hồi chuyển, Từ kế)
       ▼
[ RotationMatrixTracker.kt ] 
       │ Lắng nghe qua callbackFlow (SensorManager)
       │ Chuyển Quaternion -> Ma trận xoay 3x3
       │ Tối ưu luồng dữ liệu bằng .conflate()
       ▼
[ MainActivity.kt ] 
       │ Thu thập dữ liệu Flow bằng collectAsStateWithLifecycle()
       ▼
[ Device3DView (TiltScreen.kt) ]
       │ 1. Chuyển đổi tọa độ 3D thiết bị -> 3D thế giới (Projector)
       │ 2. Lọc mặt ẩn (Back-Face Culling) & Đổ bóng (Lambertian)
       │ 3. Phép chiếu viễn cận (Perspective Projection) 3D -> 2D
       ▼
[ Canvas 2D màn hình ] (Vẽ Mô hình 3D, Vòng la bàn, Trục X-Y-Z)
```

---

## 2. Nguyên Lý Cảm Biến & Hệ Tọa Độ

### 2.1. Hai Hệ Tọa Độ Trong Không Gian

Để biểu diễn tư thế 3D của chiếc điện thoại, ứng dụng sử dụng 2 hệ tọa độ vuông góc (Cartesian):

#### A. Hệ tọa độ Thiết bị (Device Frame)
Nằm cố định gắn liền với phần cứng chiếc điện thoại:
- 🔴 **Trục X (Màu đỏ)**: Nằm trong mặt phẳng màn hình, hướng từ tâm sang **cạnh phải**.
- 🟢 **Trục Y (Màu xanh lá)**: Nằm trong mặt phẳng màn hình, hướng từ tâm lên **đỉnh máy**.
- 🔵 **Trục Z (Màu xanh dương)**: Vuông góc với mặt phẳng màn hình, hướng từ mặt lưng **ra ngoài phía người dùng**.

#### B. Hệ tọa độ Thế giới (World Frame)
Nằm cố định theo quy ước của Trái Đất:
- **Trục X**: Hướng về phía **Đông (East)**.
- **Trục Y**: Hướng về phía **Bắc từ trường (North)**.
- **Trục Z**: Hướng thẳng **lên trời (Up)**, vuông góc với mặt đất.

---

### 2.2. Hợp Nhất Cảm Biến (Sensor Fusion) & Ma Trận Xoay 3x3

Android kết hợp dữ liệu từ 3 cảm biến vật lý (Sensor Fusion):
1. **Gia tốc kế (Accelerometer)**: Xác định hướng vectơ trọng lực (biết đâu là hướng xuống đất).
2. **Con quay hồi chuyển (Gyroscope)**: Đo tốc độ góc xoay của thiết bị theo thời gian thực.
3. **Từ kế (Magnetometer)**: Đo từ trường Trái Đất (biết đâu là hướng Bắc thực tế).

Lớp `RotationMatrixTracker` ưu tiên sử dụng `Sensor.TYPE_ROTATION_VECTOR` (nếu máy không có từ kế sẽ tự động fallback sang `Sensor.TYPE_GAME_ROTATION_VECTOR`).

Khi nhận sự kiện cảm biến (`SensorEvent`), Android trả về một Quaternion (vector 4 chiều). Hàm `SensorManager.getRotationMatrixFromVector(matrix, values)` chuyển đổi nó thành **Ma trận xoay 3x3** ($R$):

$$R = \begin{bmatrix} r_0 & r_1 & r_2 \\ r_3 & r_4 & r_5 \\ r_6 & r_7 & r_8 \end{bmatrix}$$

> **Ý nghĩa toán học**: Ma trận xoay $R$ là cầu nối chuyển đổi một vector tọa độ từ **Hệ thiết bị** ($\vec{v}_{device}$) sang **Hệ thế giới** ($\vec{v}_{world}$):
>
> $$\vec{v}_{world} = R \cdot \vec{v}_{device}$$
>
> $$\begin{bmatrix} x_{world} \\ y_{world} \\ z_{world} \end{bmatrix} = \begin{bmatrix} r_0 x + r_1 y + r_2 z \\ r_3 x + r_4 y + r_5 z \\ r_6 x + r_7 y + r_8 z \end{bmatrix}$$

---

## 3. Toán Học 3D & Đồ Họa Canvas (`TiltScreen.kt`)

### 3.1. Cấu Trúc Khối Hộp Điện Thoại 3D

Hình khối điện thoại được định nghĩa trong danh sách `PHONE_FACES` gồm 6 mặt hình chữ nhật có kích thước tương đối:
- Nửa chiều rộng $HX = 0.35$
- Nửa chiều cao $HY = 0.70$
- Nửa độ dày $HZ = 0.05$ (được phóng đại nhẹ để dễ quan sát)

Mỗi mặt (`Face`) bao gồm:
- Vector pháp tuyến `normal` (chỉ hướng vuông góc ra ngoài mặt).
- Danh sách 4 đỉnh `corners` trong hệ tọa độ thiết bị.
- Màu sắc cơ bản `color`.

---

### 3.2. Camera Ảo & Phép Chiếu Viễn Cận (Perspective Projection)

Để người dùng quan sát được hình ảnh có độ sâu 3D trên màn hình 2D, lớp `Projector` tính toán phép chiếu theo góc nhìn camera ảo:

#### A. Góc nhìn Camera (`camYaw` và `camElev`)
- `camYaw`: Góc xoay camera quanh trục Z thế giới (người dùng vuốt ngang màn hình).
- `camElev`: Góc nâng camera nhìn từ trên xuống (người dùng vuốt dọc màn hình).

#### B. Độ sâu Hướng nhìn (`depthOf`)
Độ sâu theo góc nhìn camera được tính bằng:
$$\text{depth} = (w_x \sin(\text{yaw}) + w_y \cos(\text{yaw})) \cos(\text{elev}) - w_z \sin(\text{elev})$$

#### C. Công thức Chiếu Viễn Cận (Perspective Transformation)
Điểm ở gần camera sẽ trông lớn hơn, điểm ở xa sẽ trông nhỏ hơn theo tỷ lệ:

$$k = \frac{\text{CAMERA\_DIST}}{\text{CAMERA\_DIST} + \text{depth}}$$

Từ đó, tọa độ 3D trong không gian thế giới được quy đổi thành vị trí 2D $(X_{screen}, Y_{screen})$ trên Canvas:

$$\begin{aligned}
X_{screen} &= \text{center.x} + r_x \cdot k \cdot \text{unit} \\
Y_{screen} &= \text{center.y} - up \cdot k \cdot \text{unit}
\end{aligned}$$

---

### 3.3. Thuật Toán Đồ Họa & Ánh Sáng

#### A. Loại bỏ mặt khuất (Back-Face Culling)
Điện thoại là một khối hộp đặc. Những mặt quay lưng lại với hướng nhìn của camera sẽ bị che khuất bởi các mặt trước.
- **Điều kiện loại bỏ**: Nếu `depthOf(nw) >= 0f` (với `nw` là vector pháp tuyến của mặt trong tọa độ thế giới), mặt đó nằm ở phía sau camera và sẽ được bỏ qua không cần vẽ, giúp tiết kiệm hiệu năng tính toán.

#### B. Mô hình Đổ bóng Lambertian (Lambertian Reflectance)
Để mô hình có khối 3D chân thực, một nguồn sáng cố định `light` = $(0.3, -0.4, 0.87)$ được đặt trong không gian thế giới.

Độ sáng của mỗi mặt được tính bằng tích vô hướng (Dot Product) giữa pháp tuyến mặt `nw` và vector ánh sáng `light`:

$$\text{lambert} = \max(0, \vec{nw} \cdot \vec{light})$$
$$\text{brightness} = 0.55 + 0.45 \times \text{lambert}$$

Mặt nào quay thẳng về hướng nguồn sáng sẽ có $\text{brightness} = 1.0$ (sáng nhất), mặt quay đi hướng khác sẽ tối dần.

---

### 3.4. Các Thành Phần Khung Nền & Trục Tọa Độ

1. **Vòng la bàn nằm ngang (`drawGround`)**:
   - Một đường tròn 64 điểm nằm trên mặt phẳng $Z = -1.3$.
   - Vẽ nhãn 4 hướng địa lý **N** (Bắc - màu đỏ), **E** (Đông), **S** (Nam), **W** (Tây).
2. **Đường trọng lực nét đứt**:
   - Nối từ tâm điện thoại $(0, 0, 0)$ xuống tâm la bàn $(0, 0, -1.3)$ thể hiện chiều kéo của trọng lực.
3. **Trục tọa độ thiết bị (`drawDeviceAxes`)**:
   - Vẽ 3 tia xuất phát từ tâm máy đại diện cho 3 trục $X, Y, Z$ để người dùng dễ theo dõi chuyển động xoay.

---

## 4. Chi Tiết Mã Nguồn (Code Walkthrough)

### 4.1. `MainActivity.kt`
- Khởi tạo giao diện Compose tràn màn hình (`enableEdgeToEdge()`).
- Sử dụng `remember { RotationMatrixTracker(context) }` để lưu giữ bộ theo dõi cảm biến.
- Thu thập Flow dữ liệu bằng `collectAsStateWithLifecycle()` giúp tự động ngừng đăng ký cảm biến khi ứng dụng vào background để tiết kiệm pin.

### 4.2. `SensorRollService.kt` (`RotationMatrixTracker`)
- Đăng ký `SensorEventListener` với tần số lấy mẫu `SENSOR_DELAY_GAME`.
- Sử dụng `callbackFlow` phát ra ma trận xoay `FloatArray(9)` liên tục.
- Dùng toán tử `.conflate()` để loại bỏ sự kiện cũ nếu UI render không kịp, đảm bảo giao diện luôn hiển thị dữ liệu mới nhất mà không bị giật lag.
- Hủy đăng ký lắng nghe cảm biến trong hàm `awaitClose`.

### 4.3. `TiltScreen.kt` (`Device3DView`)
- `pointerInput` & `detectDragGestures`: Lắng nghe sự kiện kéo tay trên màn hình để xoay camera ảo.
- `Canvas`: Thực hiện vẽ các lớp đồ họa theo thứ tự:
  1. `drawGround`: Vẽ vòng la bàn nền và đường trọng lực.
  2. `drawPhone`: Vẽ khối 3D điện thoại kèm đổ bóng.
  3. `drawDeviceAxes`: Vẽ 3 trục tọa độ $X, Y, Z$.

---

## 5. Bảng Thuật Ngữ & Quy Ước Kỹ Thuật (Glossary)

### 5.1. Hệ Trục Tọa Độ

| Trục | Hướng (Khi cầm máy dọc) | Góc quay quanh trục | Tên góc tiêu chuẩn |
|---|---|---|---|
| **X** | Từ trái sang phải màn hình | Ngửa / Úp máy | `pitch` |
| **Y** | Từ dưới lên đỉnh máy | Nghiêng trái / phải | `roll` |
| **Z** | Vuông góc màn hình, hướng về người dùng | Xoay phẳng / Hướng la bàn | `yaw` / `azimuth` |

### 5.2. Các Cảm Biến Được Sử Dụng

| Cảm biến | Vai trò |
|---|---|
| `TYPE_ROTATION_VECTOR` | Nguồn chính, hợp nhất cảm biến (Fusion), có hướng Bắc thực tế. |
| `TYPE_GAME_ROTATION_VECTOR` | Fallback khi máy thiếu từ kế (không bị nhiễu từ nhưng không có Bắc thực). |
| `TYPE_ACCELEROMETER` | Đo gia tốc & hướng trọng lực Trái Đất. |
| `TYPE_GYROSCOPE` | Đo vận tốc góc xoay tức thời. |
| `TYPE_MAGNETIC_FIELD` | Đo từ trường Trái Đất (định hướng Bắc). |

### 5.3. Quy Ước Đặt Tên Trong Code

- Hậu tố đơn vị: `Deg` (độ), `Rad` (radian), `Ms2` ($m/s^2$).
- Phân biệt dữ liệu: `Raw` (thô) và `Filtered` (làm mượt).
- Mã nguồn dùng Tiếng Anh (camelCase), hiển thị UI dùng Tiếng Việt.
- Sử dụng `collectAsStateWithLifecycle()` khi lắng nghe cảm biến trong Compose UI.
