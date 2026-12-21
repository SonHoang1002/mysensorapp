package com.hts.mysensorapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hts.mysensorapp.screen.Device3DView
import com.hts.mysensorapp.screen.OrientationData
import com.hts.mysensorapp.screen.XAxisComponent
import com.hts.mysensorapp.screen.YAxisComponent
import com.hts.mysensorapp.screen.ZAxisComponent
import com.hts.mysensorapp.service.RotationMatrixTracker
import com.hts.mysensorapp.ui.theme.MySensorAppTheme

/**
 * Activity chính của ứng dụng, chịu trách nhiệm khởi tạo giao diện và kết nối dữ liệu từ cảm biến xoay.
 * Hiển thị mô hình 3D và 3 Component thông số tách biệt theo trục X, Y, Z.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bật chế độ tràn màn hình (Edge-to-Edge)
        enableEdgeToEdge()
        
        setContent {
            MySensorAppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val context = LocalContext.current
                    
                    // Khởi tạo và ghi nhớ bộ theo dõi ma trận xoay từ cảm biến
                    val rotTracker = remember { RotationMatrixTracker(context) }
                    
                    // Thu thập ma trận xoay dưới dạng State gắn với vòng đời (lifecycle) của composable
                    val rotation by remember(rotTracker) { rotTracker.observe() }
                        .collectAsStateWithLifecycle(initialValue = RotationMatrixTracker.IDENTITY)

                    // Bóc tách thông số riêng biệt theo 3 trục X, Y, Z từ ma trận xoay
                    val data = remember(rotation) { OrientationData.fromMatrix(rotation) }

                    // Kiểm tra nếu thiết bị hỗ trợ cảm biến xoay thì hiển thị giao diện
                    if (rotTracker.isAvailable) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                        ) {
                            // 1. Mô hình điện thoại 3D trực quan
                            Device3DView(
                                rotationMatrix = rotation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                            )

                            Text(
                                text = "Thông Số Riêng Biệt Trục X - Y - Z",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            // 2. Component riêng biệt cho Trục X (Đỏ - Pitch / Nghiêng Dọc)
                            XAxisComponent(
                                pitchDeg = data.pitchDeg,
                                xVector = data.xVector,
                                status = data.pitchStatus
                            )

                            // 3. Component riêng biệt cho Trục Y (Xanh lá - Roll / Nghiêng Ngang)
                            YAxisComponent(
                                rollDeg = data.rollDeg,
                                yVector = data.yVector,
                                status = data.rollStatus
                            )

                            // 4. Component riêng biệt cho Trục Z (Xanh dương - Yaw / La Bàn)
                            ZAxisComponent(
                                azimuthDeg = data.azimuthDeg,
                                zVector = data.zVector,
                                compassDir = data.compassDirection
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

