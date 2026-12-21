package com.hts.mysensorapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hts.mysensorapp.screen.Device3DView
import com.hts.mysensorapp.service.RotationMatrixTracker
import com.hts.mysensorapp.ui.theme.MySensorAppTheme

/**
 * Activity chính của ứng dụng, chịu trách nhiệm khởi tạo giao diện và kết nối dữ liệu từ cảm biến xoay.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bật chế độ tràn màn hình (Edge-to-Edge)
        enableEdgeToEdge()
        
        setContent {
            MySensorAppTheme {
                val context = LocalContext.current
                
                // Khởi tạo và ghi nhớ bộ theo dõi ma trận xoay từ cảm biến
                val rotTracker = remember { RotationMatrixTracker(context) }
                
                // Thu thập ma trận xoay dưới dạng State gắn với vòng đời (lifecycle) của composable
                val rotation by remember(rotTracker) { rotTracker.observe() }
                    .collectAsStateWithLifecycle(initialValue = RotationMatrixTracker.IDENTITY)

                // Kiểm tra nếu thiết bị hỗ trợ cảm biến xoay thì hiển thị mô hình 3D
                if (rotTracker.isAvailable) {
                    Device3DView(
                        rotationMatrix = rotation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    )
                }
            }
        }
    }
}

