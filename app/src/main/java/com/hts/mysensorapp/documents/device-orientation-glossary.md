# Bảng thuật ngữ và quy ước đặt tên - App đo hướng và độ nghiêng thiết bị (Android Compose)

## 1. Quy ước chung

- Hậu tố đơn vị: `Deg` (độ), `Rad` (radian), `Ut` (µT), `Ms2` (m/s²).
- Phân biệt dữ liệu: `Raw` (giá trị thô) và `Filtered` (đã làm mượt).
- Tên trong code dùng tiếng Anh (camelCase), nhãn trên UI dùng tiếng Việt.
- Android gọi 3 góc là `azimuth / pitch / roll`. Giữ các từ này ở lớp data, dùng tên ngữ nghĩa (`heading`, `tilt`...) ở lớp UI.

## 1b. Hệ trục toạ độ

### Hệ trục thiết bị (gắn cứng với máy, theo hướng tự nhiên của máy: dọc)

| Trục | Hướng (nhìn vào màn hình, máy cầm dọc) | Góc quay quanh trục | Tên góc |
|---|---|---|---|
| X | Từ trái sang phải màn hình | Ngửa/úp máy | `pitchDeg` |
| Y | Từ cạnh dưới lên cạnh trên (đỉnh máy), nằm trong mặt phẳng màn hình | Nghiêng trái/phải | `rollDeg` |
| Z | Vuông góc màn hình, từ mặt lưng ra mặt màn hình (về phía mắt người dùng) | Xoay phẳng / hướng la bàn | `yawDeg` / `headingDeg` |

Khi máy nằm phẳng, màn hình hướng lên trời, trục Z mới hướng lên trên. Khi cầm dọc, Z hướng về phía người dùng và Y hướng lên trên.

### Hệ trục thế giới (cố định theo Trái Đất, dùng cho vòng la bàn)

| Trục | Hướng |
|---|---|
| X | Đông (E) |
| Y | Bắc (N) |
| Z | Thẳng đứng, hướng lên trời |

## 2. Góc định hướng và nghiêng

| Tiếng Việt (UI) | Identifier (code) | Đơn vị / khoảng | Nguồn / công thức |
|---|---|---|---|
| Hướng la bàn (từ) | `headingMagneticDeg` | 0-360° | `azimuth` từ `SensorManager.getOrientation` |
| Hướng bắc thực | `headingTrueDeg` | 0-360° | `headingMagneticDeg + declinationDeg` |
| Độ lệch từ | `declinationDeg` | ±180° | `GeomagneticField` (cần vị trí) |
| Hướng chữ (B, ĐB, Đ...) | `cardinalDirection` | enum `N, NE, E, SE, S, SW, W, NW` | Suy ra từ `heading` |
| Độ nghiêng dọc (ngửa/úp) | `pitchDeg` | -180…180° | Quay quanh trục X |
| Độ nghiêng ngang (lắc trái/phải) | `rollDeg` | -90…90° (hoặc -180…180°) | Quay quanh trục Y |
| Độ xoay phẳng | `yawDeg` (alias của heading) | 0-360° | Quay quanh trục Z |
| Góc ngẩng camera khi cầm dọc | `cameraElevationDeg` | -90…90° | Xấp xỉ `-pitchDeg - 90` (cần kiểm tra trên máy thật) |
| Tổng độ nghiêng so với mặt phẳng ngang | `tiltFromHorizontalDeg` | 0-180° | `acos(gz / ‖g‖)` |
| Tổng độ nghiêng so với phương thẳng đứng | `tiltFromVerticalDeg` | 0-180° | `abs(90° - tiltFromHorizontalDeg)` |

## 3. Tư thế và màn hình

| Tiếng Việt (UI) | Identifier (code) | Kiểu / khoảng | Nguồn |
|---|---|---|---|
| Tư thế máy | `devicePosture` | enum `FLAT_FACE_UP, FLAT_FACE_DOWN, UPRIGHT, TILTED` | Suy ra từ `pitch/roll` |
| Hướng xoay màn hình | `screenRotation` | `ROTATION_0 / 90 / 180 / 270` | `Display.rotation` |

## 4. Dữ liệu cảm biến thô

| Tiếng Việt (UI) | Identifier (code) | Đơn vị | Cảm biến |
|---|---|---|---|
| Vector trọng lực | `gravityX / gravityY / gravityZ` | m/s² | `TYPE_GRAVITY` |
| Tốc độ xoay | `angularVelocityX / Y / Z` | rad/s hoặc °/s | `TYPE_GYROSCOPE` |
| Cường độ từ trường | `magneticFieldUt` | µT | `TYPE_MAGNETIC_FIELD`, `√(x²+y²+z²)` |
| Độ chính xác cảm biến | `sensorAccuracy` | enum `UNRELIABLE, LOW, MEDIUM, HIGH` | `onAccuracyChanged` |
| Quaternion | `quaternion` (`w, x, y, z`) | không đơn vị | `getQuaternionFromVector` |
| Ma trận xoay | `rotationMatrix` | `FloatArray(9)` | `getRotationMatrixFromVector` |

## 5. Cảm biến sử dụng

| Cảm biến | Vai trò |
|---|---|
| `TYPE_ROTATION_VECTOR` | Nguồn chính, đã hợp nhất (fusion), ổn định nhất |
| `TYPE_GAME_ROTATION_VECTOR` | Không dùng từ kế, không nhiễu từ, không có hướng bắc |
| `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD` | Phương án dự phòng khi thiếu rotation vector |
| `TYPE_GRAVITY` | Độ nghiêng thuần túy |
| `TYPE_GYROSCOPE` | Tốc độ xoay |
| `TYPE_MAGNETIC_FIELD` | Cường độ từ trường, phát hiện nhiễu từ |

## 6. Tên lớp / thành phần trong code

| Thành phần | Tên gợi ý |
|---|---|
| Data class kết quả | `DeviceOrientation` |
| Nguồn cảm biến (Flow) | `OrientationSensorSource` |
| Kiểm tra cảm biến có sẵn | `SensorAvailability` |
| ViewModel | `OrientationViewModel` |
| UI state | `OrientationUiState` |
| Màn hình | `OrientationScreen` |
| Thành phần UI | `CompassView`, `BubbleLevel`, `AngleGauge` |
| Lưu cài đặt | `SettingsRepository` (DataStore) |

## 7. Lưu ý kỹ thuật

1. **Gimbal lock khi cầm dọc:** khi `pitch ≈ -90°`, `azimuth` và `roll` bị nhảy. Dùng `remapCoordinateSystem(R, AXIS_X, AXIS_Z, out)` để tính hướng theo camera sau.
2. **Làm mượt góc vòng tròn:** lọc `sin` và `cos` rồi dùng `atan2`, không lọc trực tiếp trên 0-360°.
3. **Xoay màn hình:** remap trục theo `display.rotation`, nếu không hướng sẽ sai 90° ở chế độ nằm ngang.
4. **Tiết kiệm pin:** thu thập Flow bằng `collectAsStateWithLifecycle()` để cảm biến tự tắt khi app vào nền.