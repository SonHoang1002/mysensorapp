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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MySensorAppTheme {
                val context = LocalContext.current
                val rotTracker = remember { RotationMatrixTracker(context) }
                val rotation by remember(rotTracker) { rotTracker.observe() }
                    .collectAsStateWithLifecycle(initialValue = RotationMatrixTracker.IDENTITY)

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

