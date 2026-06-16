package com.example.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.viewmodel.PhotoViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.SlateGreyLight
import com.example.ui.theme.ClearWhite
import com.google.accompanist.permissions.rememberPermissionState
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(
    viewModel: PhotoViewModel,
    onPhotoCaptured: (Bitmap) -> Unit
) {
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    LaunchedEffect(Unit) {
        if (!cameraPermissionState.status.isGranted) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    if (cameraPermissionState.status.isGranted) {
        CameraWorkspace(viewModel = viewModel, onPhotoCaptured = onPhotoCaptured)
    } else {
        CameraPermissionFallback(
            onRequestPermission = { cameraPermissionState.launchPermissionRequest() },
            onSimulatePhoto = {
                // Instantly generate fallback simulation photo
                val width = 1000
                val height = 1000
                val mockBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(mockBitmap)
                val paint = android.graphics.Paint()
                
                // Draw lovely scenic photo sunset representation
                paint.shader = android.graphics.LinearGradient(
                    0f, 0f, 0f, 1000f,
                    intArrayOf(android.graphics.Color.rgb(253, 94, 83), android.graphics.Color.rgb(44, 62, 80)),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, 1000f, 1000f, paint)

                paint.reset()
                paint.color = android.graphics.Color.rgb(255, 223, 0)
                canvas.drawCircle(500f, 600f, 120f, paint) // Sun
                
                onPhotoCaptured(mockBitmap)
            }
        )
    }
}

@Composable
fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onSimulatePhoto: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Camera,
                contentDescription = "Camera Permission Required",
                tint = NeonSkyBlue,
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Studio Camera Access",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Capture RAW format photos with manual ISO, shutters, exposure matching, and custom overlays.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.LightGray,
                modifier = Modifier.padding(horizontal = 24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue)
            ) {
                Text("Grant Camera Permission", color = Color.Black, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onSimulatePhoto) {
                Text("Use Simulated RAW Shutter", color = AmberGold, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CameraWorkspace(
    viewModel: PhotoViewModel,
    onPhotoCaptured: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Manual camera parameters
    var manualIso by remember { mutableFloatStateOf(400f) }
    var manualShutter by remember { mutableStateOf("1/250s") }
    var manualFocus by remember { mutableFloatStateOf(0.8f) }
    var whiteBalance by remember { mutableStateOf("AUTO") } // "AUTO", "DAYLIGHT", "CLOUDY", "INCANDESCENT"

    val gridVisible by viewModel.cameraGridVisible.collectAsState()
    val flashMode by viewModel.cameraFlashMode.collectAsState()
    val ratioSpec by viewModel.cameraRatioSpec.collectAsState()
    val rawMode by viewModel.cameraRAWMode.collectAsState()

    var showParametersTab by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Simulated Interactive Camera Preview
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 120.dp, top = 60.dp)
                .background(Color(0xFF15181F))
        ) {
            // Draw a gorgeous photography backdrop to simulate camera preview
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Sunset scene representation on live view finder
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF5252), Color(0xFFE040FB), Color(0xFF303F9F))
                    )
                )

                // Draw scenic silhouettes
                drawCircle(
                    color = Color(0xFFFFD700),
                    radius = w * 0.15f,
                    center = Offset(w * 0.5f, h * 0.6f)
                )

                // Horizon
                drawLine(
                    color = Color(0x66000000),
                    start = Offset(0f, h * 0.8f),
                    end = Offset(w, h * 0.8f),
                    strokeWidth = 8f
                )
            }

            // Grid Overlay (Rule of Thirds)
            if (gridVisible) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Verticals
                    drawLine(
                        color = Color(0x60FFFFFF),
                        start = Offset(w / 3f, 0f),
                        end = Offset(w / 3f, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawLine(
                        color = Color(0x60FFFFFF),
                        start = Offset(2f * w / 3f, 0f),
                        end = Offset(2f * w / 3f, h),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    // Horizontals
                    drawLine(
                        color = Color(0x60FFFFFF),
                        start = Offset(0f, h / 3f),
                        end = Offset(w, h / 3f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawLine(
                        color = Color(0x60FFFFFF),
                        start = Offset(0f, 2f * h / 3f),
                        end = Offset(w, 2f * h / 3f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // Focal box overlay
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .align(Alignment.Center)
                    .border(1.dp, AmberGold, RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(AmberGold, CircleShape)
                        .align(Alignment.Center)
                )
            }

            // Camera status metrics (RAW, ISO, Exposure value)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ISO ${manualIso.toInt()}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "SS $manualShutter",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "FCOS ${String.format("%.2f", manualFocus)}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (rawMode) "DNG [+RAW]" else "JPEG",
                    color = if (rawMode) AmberGold else Color.LightGray,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Top HUD controls bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .background(Color.Black)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flash toggle
            IconButton(
                onClick = {
                    val next = when (flashMode) {
                        "OFF" -> "ON"
                        "ON" -> "AUTO"
                        else -> "OFF"
                    }
                    viewModel.cameraFlashMode.value = next
                }
            ) {
                Icon(
                    imageVector = when (flashMode) {
                        "ON" -> Icons.Default.FlashOn
                        "AUTO" -> Icons.Default.FlashAuto
                        else -> Icons.Default.FlashOff
                    },
                    contentDescription = "Flash mode",
                    tint = if (flashMode != "OFF") AmberGold else Color.White
                )
            }

            // Ratio picker
            Text(
                text = ratioSpec,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(SlateGreyDark)
                    .clickable {
                        val next = when (ratioSpec) {
                            "4:3" -> "16:9"
                            "16:9" -> "1:1"
                            else -> "4:3"
                        }
                        viewModel.cameraRatioSpec.value = next
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )

            // Grid toggle
            IconButton(
                onClick = { viewModel.cameraGridVisible.value = !gridVisible }
            ) {
                Icon(
                    imageVector = if (gridVisible) Icons.Default.GridOn else Icons.Default.GridOff,
                    contentDescription = "Grid overlay",
                    tint = if (gridVisible) NeonSkyBlue else Color.White
                )
            }

            // RAW/DNG toggle
            Text(
                text = "RAW",
                color = if (rawMode) Color.Black else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (rawMode) AmberGold else Color.DarkGray)
                    .clickable { viewModel.cameraRAWMode.value = !rawMode }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Bottom manual adjustment wheels or Shutter controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(130.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 24.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Quick shortcut options (ISO, SS, F, WB)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Text(
                        text = "ISO",
                        color = if (showParametersTab && manualIso != 400f) AmberGold else Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { showParametersTab = !showParametersTab }
                    )
                    Text(
                        text = "SHUTTER",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            manualShutter = if (manualShutter == "1/250s") "1/1000s" else if (manualShutter == "1/1000s") "1/30s" else "1/250s"
                        }
                    )
                    Text(
                        text = "FOCUS",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            manualFocus = if (manualFocus == 0.8f) 0.5f else if (manualFocus == 0.5f) 0.0f else 0.8f
                        }
                    )
                    Text(
                        text = "WB: $whiteBalance",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            whiteBalance = when (whiteBalance) {
                                "AUTO" -> "SUNNY"
                                "SUNNY" -> "INCAN"
                                else -> "AUTO"
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Core Shutter Button Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Profile gallery quick shortcut
                    Box(
                        modifier = Modifier
                            .size(45.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.DarkGray)
                            .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                    }

                    // Large Shutter core trigger button
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .border(4.dp, Color.White, CircleShape)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .clickable {
                                // Capture high quality image representation
                                val width = 1000
                                val height = 1000
                                val snapshot = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(snapshot)
                                val paint = android.graphics.Paint()

                                // Apply nice simulated scenic tones
                                paint.shader = android.graphics.LinearGradient(
                                    0f, 0f, 1000f, 1000f,
                                    intArrayOf(android.graphics.Color.rgb(41, 128, 185), android.graphics.Color.rgb(109, 33, 79)),
                                    null,
                                    android.graphics.Shader.TileMode.CLAMP
                                )
                                canvas.drawRect(0f, 0f, 1000f, 1000f, paint)

                                paint.reset()
                                paint.color = android.graphics.Color.argb(90, 255, 255, 255)
                                canvas.drawCircle(500f, 500f, 350f, paint)

                                onPhotoCaptured(snapshot)
                            }
                            .testTag("camera_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }

                    // Lens Flip shortcut
                    Box(
                        modifier = Modifier
                            .size(45.dp)
                            .clip(CircleShape)
                            .background(SlateGreyDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Switch Camera", tint = Color.White)
                    }
                }
            }
        }
    }
}
