package com.example.ui.screens

import android.graphics.Bitmap
import java.util.UUID
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import com.example.data.*
import com.example.viewmodel.PhotoViewModel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.SlateGreyLight
import com.example.ui.theme.VibrantAqua
import com.example.ui.theme.ClearWhite
import com.example.ui.theme.MutedAsh

enum class CropHandle { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: PhotoViewModel,
    onNavigateBack: () -> Unit
) {
    val project by viewModel.activeProject.collectAsState()
    val context = LocalContext.current
    val adjustments by viewModel.currentAdjustments.collectAsState()
    val processedBitmap by viewModel.processedBitmap.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val sourceBitmap by viewModel.sourceBitmap.collectAsState()
    var showOriginal by remember { mutableStateOf(false) }
    
    val presets by viewModel.allPresets.collectAsState(initial = emptyList())
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()

    val historyList by viewModel.historyList.collectAsState()
    val activeHistoryIndex by viewModel.activeHistoryIndex.collectAsState()

    var activeTab by remember { mutableStateOf("ADJUST") } // ADJUST, PRESETS, BLUR, RETOUCH, CROP, DRAW, TEXT, ARTISTIC, LAYERS
    var activeSubOption by remember { mutableStateOf("EXPOSURE") } // ADJUST specific sub-sliders: EXPOSURE, BRIGHTNESS, CONTRAST, SATURATION, TEMP, TINT, CLARITY, VIGNETTE
    
    var showExportSheet by remember { mutableStateOf(false) }
    var showLayersMenu by remember { mutableStateOf(false) }
    var showHistoryMenu by remember { mutableStateOf(false) }

    var showShareConfirmDialog by remember { mutableStateOf(false) }
    var shareDescriptionText by remember { mutableStateOf("") }

    // Brush drawing temp state
    var brushColor by remember { mutableStateOf(0xFFFF3030.toInt()) }
    var brushSize by remember { mutableFloatStateOf(10f) }
    var isEraserActive by remember { mutableStateOf(false) }
    var currentStrokePointsX = remember { mutableStateListOf<Float>() }
    var currentStrokePointsY = remember { mutableStateListOf<Float>() }

    // Retouch / Healing brush temp state
    var retouchMode by remember { mutableStateOf("SLIDERS") } // "SLIDERS" or "HEAL"
    var healingBrushSize by remember { mutableFloatStateOf(24f) }
    val currentHealPointsX = remember { mutableStateListOf<Float>() }
    val currentHealPointsY = remember { mutableStateListOf<Float>() }

    // Text overlay temp state
    var textInput by remember { mutableStateOf("") }
    var textFontSize by remember { mutableFloatStateOf(24f) }
    var textColor by remember { mutableStateOf(0xFFFFFFFF.toInt()) }
    var textShadowEnabled by remember { mutableStateOf(false) }
    var textOutlineEnabled by remember { mutableStateOf(false) }

    // Interactive Crop overlay temp state
    var cropActiveLeft by remember { mutableFloatStateOf(0f) }
    var cropActiveTop by remember { mutableFloatStateOf(0f) }
    var cropActiveRight by remember { mutableFloatStateOf(1f) }
    var cropActiveBottom by remember { mutableFloatStateOf(1f) }
    var activeCropHandle by remember { mutableStateOf(CropHandle.NONE) }

    // Zoom and Pan states
    var canvasScale by remember { mutableFloatStateOf(1f) }
    var canvasOffsetX by remember { mutableFloatStateOf(0f) }
    var canvasOffsetY by remember { mutableFloatStateOf(0f) }

    if (project == null) {
        val context = LocalContext.current
        val editorPhotoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
                if (uri != null) {
                    viewModel.startEditingWithUri(context, uri)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
        ) {
            // Workspace Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Go back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LUMINA WORKSPACE",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Photo,
                        contentDescription = "No photo loaded",
                        tint = MutedAsh,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Photo Loaded in Workspace",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "To start editing, select a high-fidelity image from your local machine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedAsh,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                    Spacer(modifier = Modifier.height(28.dp))

                    // Reusable Workspace File Input Zone Component
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_file_input_zone")
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateGreyDark)
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        NeonSkyBlue.copy(alpha = 0.4f),
                                        Color.Transparent,
                                        NeonSkyBlue.copy(alpha = 0.15f)
                                    )
                                ),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                editorPhotoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(NeonSkyBlue.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Upload Photo",
                                    tint = NeonSkyBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Load Local Photo Workspace",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Select high-res files from your local storage to begin adjusting instantly in the studio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedAsh,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                color = NeonSkyBlue,
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "BROWSE IMAGES",
                                        color = Color.Black,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // Elegant editing workspace Header controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            viewModel.saveProjectChanges()
                            onNavigateBack()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Save and close", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = project!!.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                // History (Undo/Redo) and Export controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = canUndo,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) Color.White else Color.DarkGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = canRedo,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) Color.White else Color.DarkGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showHistoryMenu = !showHistoryMenu },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Operational History Stack",
                            tint = if (showHistoryMenu) NeonSkyBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showLayersMenu = !showLayersMenu },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Layers System",
                            tint = if (showLayersMenu) NeonSkyBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    Button(
                        onClick = { showExportSheet = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("export_trigger_btn")
                    ) {
                        Text(
                            "EXPORT",
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Workspace Canvas area exhibiting processed bitmap
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF060608))
                        .pointerInput(activeTab) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                canvasScale = (canvasScale * zoom).coerceIn(1f, 8f)
                                if (activeTab != "DRAW" && activeTab != "CROP") {
                                    canvasOffsetX += pan.x
                                    canvasOffsetY += pan.y
                                } else {
                                    if (canvasScale > 1f) {
                                        canvasOffsetX += pan.x
                                        canvasOffsetY += pan.y
                                    }
                                }
                                if (canvasScale == 1f) {
                                    canvasOffsetX = 0f
                                    canvasOffsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (processedBitmap != null) {
                        val imageAspectRatio = processedBitmap!!.width.toFloat() / processedBitmap!!.height.toFloat()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(imageAspectRatio)
                                .padding(12.dp)
                                .graphicsLayer(
                                    scaleX = canvasScale,
                                    scaleY = canvasScale,
                                    translationX = canvasOffsetX,
                                    translationY = canvasOffsetY
                                )
                        ) {
                            val displayBitmap = if (showOriginal) sourceBitmap else processedBitmap
                            if (displayBitmap != null) {
                                Image(
                                    bitmap = displayBitmap.asImageBitmap(),
                                    contentDescription = "Editing image view",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            if (!showOriginal) {
                                Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .pointerInput(activeTab, isEraserActive, brushColor, brushSize) {
                                        if (activeTab != "DRAW") return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                currentStrokePointsX.clear()
                                                currentStrokePointsY.clear()
                                                val localX = (offset.x / size.width).coerceIn(0f, 1f)
                                                val localY = (offset.y / size.height).coerceIn(0f, 1f)
                                                currentStrokePointsX.add(localX)
                                                currentStrokePointsY.add(localY)
                                            },
                                            onDragEnd = {
                                                if (currentStrokePointsX.isNotEmpty()) {
                                                    val newStroke = DrawingStroke(
                                                        pointsX = currentStrokePointsX.toList(),
                                                        pointsY = currentStrokePointsY.toList(),
                                                        color = if (isEraserActive) Color.Transparent.hashCode() else brushColor,
                                                        size = brushSize,
                                                        isEraser = isEraserActive
                                                    )
                                                    val strokeLabel = if (isEraserActive) "Eraser Stroke" else "Brush Stroke"
                                                    viewModel.updateAdjustment(strokeLabel) { old ->
                                                        old.copy(drawings = old.drawings + newStroke)
                                                    }
                                                    currentStrokePointsX.clear()
                                                    currentStrokePointsY.clear()
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val localX = (change.position.x / size.width).coerceIn(0f, 1f)
                                                val localY = (change.position.y / size.height).coerceIn(0f, 1f)
                                                currentStrokePointsX.add(localX)
                                                currentStrokePointsY.add(localY)
                                            }
                                        )
                                    }
                            ) {
                                val canvasWidth = size.width
                                val canvasHeight = size.height

                                // 1. Draw completed drawings
                                adjustments.drawings.forEach { stroke ->
                                    if (stroke.pointsX.isNotEmpty() && stroke.pointsY.isNotEmpty()) {
                                        val path = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(stroke.pointsX[0] * canvasWidth, stroke.pointsY[0] * canvasHeight)
                                            for (i in 1 until stroke.pointsX.size) {
                                                lineTo(stroke.pointsX[i] * canvasWidth, stroke.pointsY[i] * canvasHeight)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = if (stroke.isEraser) Color.Transparent else Color(stroke.color),
                                            style = Stroke(
                                                width = stroke.size,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            ),
                                            blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
                                        )
                                    }
                                }

                                // 2. Draw current active stroke in real-time
                                if (currentStrokePointsX.isNotEmpty() && currentStrokePointsY.isNotEmpty()) {
                                    val currentPath = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(currentStrokePointsX[0] * canvasWidth, currentStrokePointsY[0] * canvasHeight)
                                        for (i in 1 until currentStrokePointsX.size) {
                                            lineTo(currentStrokePointsX[i] * canvasWidth, currentStrokePointsY[i] * canvasHeight)
                                        }
                                    }
                                    drawPath(
                                        path = currentPath,
                                        color = if (isEraserActive) Color.Transparent else Color(brushColor),
                                        style = Stroke(
                                            width = brushSize,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        ),
                                        blendMode = if (isEraserActive) BlendMode.Clear else BlendMode.SrcOver
                                    )
                                }
                            }

                            if (activeTab == "RETOUCH" && retouchMode == "HEAL") {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                        .pointerInput(healingBrushSize) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    currentHealPointsX.clear()
                                                    currentHealPointsY.clear()
                                                    val localX = (offset.x / size.width).coerceIn(0f, 1f)
                                                    val localY = (offset.y / size.height).coerceIn(0f, 1f)
                                                    currentHealPointsX.add(localX)
                                                    currentHealPointsY.add(localY)
                                                },
                                                onDragEnd = {
                                                    if (currentHealPointsX.isNotEmpty()) {
                                                        val newStroke = HealingStroke(
                                                            pointsX = currentHealPointsX.toList(),
                                                            pointsY = currentHealPointsY.toList(),
                                                            size = healingBrushSize
                                                        )
                                                        viewModel.updateAdjustment("AI Heal Blemish/Object Removal") { old ->
                                                            old.copy(healingStrokes = old.healingStrokes + newStroke)
                                                        }
                                                        currentHealPointsX.clear()
                                                        currentHealPointsY.clear()
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val localX = (change.position.x / size.width).coerceIn(0f, 1f)
                                                    val localY = (change.position.y / size.height).coerceIn(0f, 1f)
                                                    currentHealPointsX.add(localX)
                                                    currentHealPointsY.add(localY)
                                                }
                                            )
                                        }
                                ) {
                                    val canvasWidth = size.width
                                    val canvasHeight = size.height

                                    // Draw existing healing strokes dynamically
                                    adjustments.healingStrokes.forEach { stroke ->
                                        if (stroke.pointsX.isNotEmpty() && stroke.pointsY.isNotEmpty()) {
                                            val path = androidx.compose.ui.graphics.Path().apply {
                                                moveTo(stroke.pointsX[0] * canvasWidth, stroke.pointsY[0] * canvasHeight)
                                                for (i in 1 until stroke.pointsX.size) {
                                                    lineTo(stroke.pointsX[i] * canvasWidth, stroke.pointsY[i] * canvasHeight)
                                                }
                                            }
                                            drawPath(
                                                path = path,
                                                color = Color(0x66FF007F), // soft rose blemish fill color
                                                style = Stroke(
                                                    width = stroke.size,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }

                                    // Draw active draw path
                                    if (currentHealPointsX.isNotEmpty() && currentHealPointsY.isNotEmpty()) {
                                        val currentPath = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(currentHealPointsX[0] * canvasWidth, currentHealPointsY[0] * canvasHeight)
                                            for (i in 1 until currentHealPointsX.size) {
                                                lineTo(currentHealPointsX[i] * canvasWidth, currentHealPointsY[i] * canvasHeight)
                                            }
                                        }
                                        drawPath(
                                            path = currentPath,
                                            color = Color(0xAAFF007F), // bright overlay while drawing
                                            style = Stroke(
                                                width = healingBrushSize,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    }
                                }
                            }
                            } // end of if (!showOriginal) for drawings Canvas

                            if (!showOriginal && activeTab == "CROP") {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("interactive_crop_canvas")
                                        .pointerInput(cropActiveLeft, cropActiveTop, cropActiveRight, cropActiveBottom) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    val w = size.width.toFloat()
                                                    val h = size.height.toFloat()
                                                    val xL = cropActiveLeft * w
                                                    val xR = cropActiveRight * w
                                                    val yT = cropActiveTop * h
                                                    val yB = cropActiveBottom * h

                                                    val touchThreshold = 35.dp.toPx()

                                                    val distTL = kotlin.math.sqrt((offset.x - xL) * (offset.x - xL) + (offset.y - yT) * (offset.y - yT))
                                                    val distTR = kotlin.math.sqrt((offset.x - xR) * (offset.x - xR) + (offset.y - yT) * (offset.y - yT))
                                                    val distBL = kotlin.math.sqrt((offset.x - xL) * (offset.x - xL) + (offset.y - yB) * (offset.y - yB))
                                                    val distBR = kotlin.math.sqrt((offset.x - xR) * (offset.x - xR) + (offset.y - yB) * (offset.y - yB))

                                                    activeCropHandle = when {
                                                        distTL < touchThreshold && distTL <= distTR && distTL <= distBL && distTL <= distBR -> CropHandle.TOP_LEFT
                                                        distTR < touchThreshold && distTR <= distTL && distTR <= distBL && distTR <= distBR -> CropHandle.TOP_RIGHT
                                                        distBL < touchThreshold && distBL <= distTL && distBL <= distTR && distBL <= distBR -> CropHandle.BOTTOM_LEFT
                                                        distBR < touchThreshold && distBR <= distTL && distBR <= distTR && distBR <= distBL -> CropHandle.BOTTOM_RIGHT
                                                        offset.x in xL..xR && offset.y in yT..yB -> CropHandle.CENTER
                                                        else -> CropHandle.NONE
                                                    }
                                                },
                                                onDragEnd = {
                                                    activeCropHandle = CropHandle.NONE
                                                },
                                                onDragCancel = {
                                                    activeCropHandle = CropHandle.NONE
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val w = size.width.toFloat()
                                                    val h = size.height.toFloat()

                                                    if (w <= 0f || h <= 0f) return@detectDragGestures

                                                    val minGap = 0.15f // Minimum size of crop selection

                                                    when (activeCropHandle) {
                                                        CropHandle.TOP_LEFT -> {
                                                            cropActiveLeft = (change.position.x / w).coerceIn(0f, cropActiveRight - minGap)
                                                            cropActiveTop = (change.position.y / h).coerceIn(0f, cropActiveBottom - minGap)
                                                        }
                                                        CropHandle.TOP_RIGHT -> {
                                                            cropActiveRight = (change.position.x / w).coerceIn(cropActiveLeft + minGap, 1f)
                                                            cropActiveTop = (change.position.y / h).coerceIn(0f, cropActiveBottom - minGap)
                                                        }
                                                        CropHandle.BOTTOM_LEFT -> {
                                                            cropActiveLeft = (change.position.x / w).coerceIn(0f, cropActiveRight - minGap)
                                                            cropActiveBottom = (change.position.y / h).coerceIn(cropActiveTop + minGap, 1f)
                                                        }
                                                        CropHandle.BOTTOM_RIGHT -> {
                                                            cropActiveRight = (change.position.x / w).coerceIn(cropActiveLeft + minGap, 1f)
                                                            cropActiveBottom = (change.position.y / h).coerceIn(cropActiveTop + minGap, 1f)
                                                        }
                                                        CropHandle.CENTER -> {
                                                            val dx = dragAmount.x / w
                                                            val dy = dragAmount.y / h
                                                            val currentWidth = cropActiveRight - cropActiveLeft
                                                            val currentHeight = cropActiveBottom - cropActiveTop

                                                            if (cropActiveLeft + dx >= 0f && cropActiveRight + dx <= 1f) {
                                                                cropActiveLeft = (cropActiveLeft + dx).coerceIn(0f, 1f - currentWidth)
                                                                cropActiveRight = cropActiveLeft + currentWidth
                                                            }
                                                            if (cropActiveTop + dy >= 0f && cropActiveBottom + dy <= 1f) {
                                                                cropActiveTop = (cropActiveTop + dy).coerceIn(0f, 1f - currentHeight)
                                                                cropActiveBottom = cropActiveTop + currentHeight
                                                            }
                                                        }
                                                        CropHandle.NONE -> {}
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    val canvasW = size.width
                                    val canvasH = size.height

                                    val xL = cropActiveLeft * canvasW
                                    val xR = cropActiveRight * canvasW
                                    val yT = cropActiveTop * canvasH
                                    val yB = cropActiveBottom * canvasH

                                    // 1. Draw outer dimmed overlay
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                                        size = androidx.compose.ui.geometry.Size(canvasW, yT)
                                    )
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        topLeft = androidx.compose.ui.geometry.Offset(0f, yB),
                                        size = androidx.compose.ui.geometry.Size(canvasW, canvasH - yB)
                                    )
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        topLeft = androidx.compose.ui.geometry.Offset(0f, yT),
                                        size = androidx.compose.ui.geometry.Size(xL, yB - yT)
                                    )
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        topLeft = androidx.compose.ui.geometry.Offset(xR, yT),
                                        size = androidx.compose.ui.geometry.Size(canvasW - xR, yB - yT)
                                    )

                                    // 2. Draw outline border
                                    drawRect(
                                        color = NeonSkyBlue,
                                        topLeft = androidx.compose.ui.geometry.Offset(xL, yT),
                                        size = androidx.compose.ui.geometry.Size(xR - xL, yB - yT),
                                        style = Stroke(width = 2.dp.toPx())
                                    )

                                    // 3. Draw 3x3 grid
                                    val thirdW = (xR - xL) / 3f
                                    val thirdH = (yB - yT) / 3f

                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = androidx.compose.ui.geometry.Offset(xL + thirdW, yT),
                                        end = androidx.compose.ui.geometry.Offset(xL + thirdW, yB),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = androidx.compose.ui.geometry.Offset(xL + 2 * thirdW, yT),
                                        end = androidx.compose.ui.geometry.Offset(xL + 2 * thirdW, yB),
                                        strokeWidth = 1.dp.toPx()
                                    )

                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = androidx.compose.ui.geometry.Offset(xL, yT + thirdH),
                                        end = androidx.compose.ui.geometry.Offset(xR, yT + thirdH),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = androidx.compose.ui.geometry.Offset(xL, yT + 2 * thirdH),
                                        end = androidx.compose.ui.geometry.Offset(xR, yT + 2 * thirdH),
                                        strokeWidth = 1.dp.toPx()
                                    )

                                    // 4. Draw corner drag handles
                                    val handleRadius = 10.dp.toPx()
                                    val handleColor = AmberGold

                                    drawCircle(
                                        color = handleColor,
                                        radius = handleRadius,
                                        center = androidx.compose.ui.geometry.Offset(xL, yT)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = handleRadius * 0.4f,
                                        center = androidx.compose.ui.geometry.Offset(xL, yT)
                                    )

                                    drawCircle(
                                        color = handleColor,
                                        radius = handleRadius,
                                        center = androidx.compose.ui.geometry.Offset(xR, yT)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = handleRadius * 0.4f,
                                        center = androidx.compose.ui.geometry.Offset(xR, yT)
                                    )

                                    drawCircle(
                                        color = handleColor,
                                        radius = handleRadius,
                                        center = androidx.compose.ui.geometry.Offset(xL, yB)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = handleRadius * 0.4f,
                                        center = androidx.compose.ui.geometry.Offset(xL, yB)
                                    )

                                    drawCircle(
                                        color = handleColor,
                                        radius = handleRadius,
                                        center = androidx.compose.ui.geometry.Offset(xR, yB)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = handleRadius * 0.4f,
                                        center = androidx.compose.ui.geometry.Offset(xR, yB)
                                    )
                                }
                            }

                            // 3. Render and handle movable text/sticker assets in Compose overlay
                            if (!showOriginal) {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                val boxWidthPx = constraints.maxWidth.toFloat()
                                val boxHeightPx = constraints.maxHeight.toFloat()

                                adjustments.texts.forEach { overlay ->
                                    var localX by remember(overlay.id, overlay.posX) { mutableStateOf(overlay.posX) }
                                    var localY by remember(overlay.id, overlay.posY) { mutableStateOf(overlay.posY) }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset {
                                                IntOffset(
                                                    (localX * boxWidthPx).toInt(),
                                                    (localY * boxHeightPx).toInt()
                                                )
                                            }
                                            .pointerInput(overlay.id) {
                                                detectDragGestures(
                                                    onDragStart = {},
                                                    onDragEnd = {
                                                        viewModel.updateAdjustment("Move Overlay") { old ->
                                                            old.copy(texts = old.texts.map {
                                                                if (it.id == overlay.id) it.copy(posX = localX, posY = localY) else it
                                                            })
                                                        }
                                                    },
                                                    onDragCancel = {},
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        localX = (localX + dragAmount.x / boxWidthPx).coerceIn(0f, 1f)
                                                        localY = (localY + dragAmount.y / boxHeightPx).coerceIn(0f, 1f)
                                                    }
                                                )
                                            }
                                            // Offset slightly so the text center aligns comfortably with touch position
                                            .offset(x = (-30).dp, y = (-20).dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            // Drag handle indicator dot
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(AmberGold, CircleShape)
                                                    .border(0.5.dp, Color.White, CircleShape)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = overlay.text,
                                                color = Color(overlay.color),
                                                fontSize = overlay.fontSize.sp,
                                                fontWeight = FontWeight.Bold,
                                                style = androidx.compose.ui.text.TextStyle(
                                                    shadow = if (overlay.shadowRadius > 0) {
                                                        androidx.compose.ui.graphics.Shadow(
                                                            color = Color(overlay.shadowColor),
                                                            offset = androidx.compose.ui.geometry.Offset(2f, 2f),
                                                            blurRadius = overlay.shadowRadius
                                                        )
                                                    } else null
                                                ),
                                                modifier = Modifier
                                                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    .border(0.5.dp, NeonSkyBlue.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                            )
                                        }
                                    }
                                }
                            }
                            } // end of if(!showOriginal) for text overlays
                        }
                    } else {
                        CircularProgressIndicator(color = NeonSkyBlue)
                    }

                    // Elegant Floating Info Badge matching HTML specifications
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x80000000))
                            .border(0.5.dp, Color(0x1F8C959E), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "ISO 100 • 50mm • f/1.8 • 1/250",
                            color = Color(0xFFCCCCCC),
                            fontSize = 10.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Elegant Floating Decorative Histogram matching HTML specifications
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .height(24.dp)
                            .width(60.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val heights = listOf(0.2f, 0.4f, 0.3f, 0.6f, 0.5f, 0.9f, 0.4f)
                        heights.forEachIndexed { idx, h ->
                            val color = if (idx == 5) NeonSkyBlue else Color.White.copy(alpha = 0.4f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(h)
                                    .background(color, RoundedCornerShape(topStart = 1.dp, topEnd = 1.dp))
                            )
                        }
                    }

                    if (isProcessing) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(24.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = AmberGold, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("PROST PROCESSING...", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Zoom/Pan HUD Float
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Display ZOOM %
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${(canvasScale * 100).toInt()}%",
                                color = NeonSkyBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // ZOOM IN
                        IconButton(
                            onClick = {
                                canvasScale = (canvasScale + 0.25f).coerceIn(1f, 8f)
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SlateGreyDark)
                                .border(0.5.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                .testTag("zoom_in_btn")
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        // ZOOM OUT
                        IconButton(
                            onClick = {
                                canvasScale = (canvasScale - 0.25f).coerceIn(1f, 8f)
                                if (canvasScale == 1f) {
                                    canvasOffsetX = 0f
                                    canvasOffsetY = 0f
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SlateGreyDark)
                                .border(0.5.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                .testTag("zoom_out_btn")
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        // RESET ZOOM
                        IconButton(
                            onClick = {
                                canvasScale = 1f
                                canvasOffsetX = 0f
                                canvasOffsetY = 0f
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SlateGreyDark)
                                .border(0.5.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                .testTag("zoom_reset_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Zoom", tint = AmberGold, modifier = Modifier.size(20.dp))
                        }

                        // Compact Click Pan Controller
                        if (canvasScale > 1f) {
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SlateGreyDark.copy(alpha = 0.8f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // UP
                                IconButton(
                                    onClick = { canvasOffsetY += 80f },
                                    modifier = Modifier.size(24.dp).testTag("pan_up")
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Pan Up", tint = NeonSkyBlue, modifier = Modifier.size(18.dp))
                                }
                                Row {
                                    // LEFT
                                    IconButton(
                                        onClick = { canvasOffsetX += 80f },
                                        modifier = Modifier.size(24.dp).testTag("pan_left")
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Pan Left", tint = NeonSkyBlue, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    // RIGHT
                                    IconButton(
                                        onClick = { canvasOffsetX -= 80f },
                                        modifier = Modifier.size(24.dp).testTag("pan_right")
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Pan Right", tint = NeonSkyBlue, modifier = Modifier.size(18.dp))
                                    }
                                }
                                // DOWN
                                IconButton(
                                    onClick = { canvasOffsetY -= 80f },
                                    modifier = Modifier.size(24.dp).testTag("pan_down")
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Pan Down", tint = NeonSkyBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Floating original vs modified indicator banner
                    if (showOriginal) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(AmberGold)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "ORIGINAL UNEDITED",
                                color = Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // Floating Compare Button to temporarily check original vs edits
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (showOriginal) AmberGold.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.75f))
                            .border(
                                width = 1.dp,
                                color = if (showOriginal) Color.White else NeonSkyBlue.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { showOriginal = !showOriginal }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("compare_edits_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (showOriginal) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Compare original and edits",
                                tint = if (showOriginal) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showOriginal) "SHOWING ORIGINAL" else "COMPARE ORIGINAL",
                                color = if (showOriginal) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }

                // Horizontal Control Tabs category selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(MaterialTheme.colorScheme.background)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val categories = listOf(
                        "ADJUST" to Icons.Default.Tune,
                        "HSL" to Icons.Default.ColorLens,
                        "PRESETS" to Icons.Default.FilterFrames,
                        "FRAMES" to Icons.Default.CropOriginal,
                        "BLUR" to Icons.Default.BlurOn,
                        "RETOUCH" to Icons.Default.Face,
                        "CROP" to Icons.Default.Crop,
                        "DRAW" to Icons.Default.Brush,
                        "TEXT" to Icons.Default.TextFields,
                        "ARTISTIC" to Icons.Default.Palette,
                        "STICKERS" to Icons.Default.EmojiEmotions,
                        "LAYERS" to Icons.Default.Layers,
                        "GRAPHS" to Icons.Default.ShowChart
                    )

                    categories.forEach { (id, icon) ->
                        val isSelected = activeTab == id
                        Column(
                            modifier = Modifier
                                .clickable { activeTab = id }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = id,
                                tint = if (isSelected) NeonSkyBlue else Color.LightGray,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = id,
                                color = if (isSelected) NeonSkyBlue else Color.LightGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Dynamic Workspace Settings panel depends on selected Tab
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color(0xFF15181F))
                        .padding(14.dp)
                ) {
                    when (activeTab) {
                        "ADJUST" -> AdjustmentsPanel(
                            adjustments = adjustments,
                            activeSubOption = activeSubOption,
                            onSubOptionSelected = { activeSubOption = it },
                            onAdjustmentChanged = { viewModel.updateAdjustment("Adjust ${activeSubOption.lowercase().replaceFirstChar { it.uppercase() }}", it) },
                            processedBitmap = processedBitmap,
                            onAutoBeautifyApplied = { beautified ->
                                viewModel.updateAdjustment("One-Tap AI Auto-Beautify") { _ -> beautified }
                            }
                        )
                        "HSL" -> HslPanel(
                            adjustments = adjustments,
                            onAdjustmentChanged = { viewModel.updateAdjustment("HSL Color Balance", it) }
                        )
                        "PRESETS" -> PresetsPanel(
                            presets = presets,
                            onPresetSelected = { viewModel.applyPreset(it) },
                            onSavePreset = { name -> viewModel.saveCustomPreset(name) },
                            onDeletePreset = { preset -> viewModel.deleteCustomPreset(preset) }
                        )
                        "BLUR" -> BlurPanel(
                            adjustments = adjustments,
                            onAdjustmentChanged = { viewModel.updateAdjustment("Radial/Linear Blur", it) }
                        )
                        "RETOUCH" -> RetouchPanel(
                            adjustments = adjustments,
                            retouchMode = retouchMode,
                            onRetouchModeChanged = { retouchMode = it },
                            healingBrushSize = healingBrushSize,
                            onHealingBrushSizeChanged = { healingBrushSize = it },
                            onClearHealingStrokes = {
                                viewModel.updateAdjustment("Clear Healing") { current ->
                                    current.copy(healingStrokes = emptyList())
                                }
                            },
                            onAdjustmentChanged = { viewModel.updateAdjustment("Retouch Soften/Blemish", it) }
                        )
                        "CROP" -> CropPanel(
                            adjustments = adjustments,
                            cropActiveLeft = cropActiveLeft,
                            cropActiveTop = cropActiveTop,
                            cropActiveRight = cropActiveRight,
                            cropActiveBottom = cropActiveBottom,
                            onCropActiveBoundsChanged = { l, t, r, b ->
                                cropActiveLeft = l
                                cropActiveTop = t
                                cropActiveRight = r
                                cropActiveBottom = b
                            },
                            onApplyCrop = {
                                viewModel.updateAdjustment("Apply Crop") { old ->
                                    old.copy(
                                        cropLeft = cropActiveLeft,
                                        cropTop = cropActiveTop,
                                        cropRight = cropActiveRight,
                                        cropBottom = cropActiveBottom
                                    )
                                }
                                cropActiveLeft = 0f
                                cropActiveTop = 0f
                                cropActiveRight = 1f
                                cropActiveBottom = 1f
                            },
                            onResetCrop = {
                                viewModel.updateAdjustment("Reset Crop") { old ->
                                    old.copy(
                                        cropLeft = 0f,
                                        cropTop = 0f,
                                        cropRight = 1f,
                                        cropBottom = 1f
                                    )
                                }
                                cropActiveLeft = 0f
                                cropActiveTop = 0f
                                cropActiveRight = 1f
                                cropActiveBottom = 1f
                            },
                            imageAspectRatio = processedBitmap?.let { it.width.toFloat() / it.height.toFloat() } ?: 1f,
                            onAdjustmentChanged = { viewModel.updateAdjustment("Manual Crop Bounds", it) }
                        )
                        "DRAW" -> DrawPanel(
                            brushColor = brushColor,
                            brushSize = brushSize,
                            isEraserActive = isEraserActive,
                            onColorSelected = { brushColor = it },
                            onSizeChanged = { brushSize = it },
                            onEraserToggled = { isEraserActive = it },
                            onClearAll = {
                                viewModel.updateAdjustment("Clear Drawings") { old -> old.copy(drawings = emptyList()) }
                            },
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() }
                        )
                        "TEXT" -> TextOverlayPanel(
                            textInput = textInput,
                            textFontSize = textFontSize,
                            textColor = textColor,
                            shadowEnabled = textShadowEnabled,
                            outlineEnabled = textOutlineEnabled,
                            onTextChanged = { textInput = it },
                            onSizeChanged = { textFontSize = it },
                            onColorSelected = { textColor = it },
                            onShadowToggled = { textShadowEnabled = it },
                            onOutlineToggled = { textOutlineEnabled = it },
                            onAddText = {
                                if (textInput.isNotBlank()) {
                                    val newText = TextOverlay(
                                        id = UUID.randomUUID().toString(),
                                        text = textInput,
                                        posX = 0.35f,
                                        posY = 0.40f,
                                        color = textColor,
                                        fontSize = textFontSize,
                                        shadowRadius = if (textShadowEnabled) 8f else 0f,
                                        shadowColor = 0xFF000000.toInt(),
                                        outlineWidth = if (textOutlineEnabled) 3f else 0f,
                                        outlineColor = 0xFF000000.toInt()
                                    )
                                    viewModel.updateAdjustment("Add Text Overlay: $textInput") { old -> old.copy(texts = old.texts + newText) }
                                    textInput = ""
                                }
                            },
                            onAddWatermarkPreset = { text, x, y, col, size, hasShadow ->
                                val newText = TextOverlay(
                                    id = UUID.randomUUID().toString(),
                                    text = text,
                                    posX = x,
                                    posY = y,
                                    color = col,
                                    fontSize = size,
                                    shadowRadius = if (hasShadow) 6f else 0f,
                                    shadowColor = 0xFF000000.toInt()
                                )
                                viewModel.updateAdjustment("Add Watermark: $text") { old -> old.copy(texts = old.texts + newText) }
                            }
                        )
                        "ARTISTIC" -> ArtisticPanel(
                            adjustments = adjustments,
                            onAdjustmentChanged = { viewModel.updateAdjustment("Artistic Filter", it) }
                        )
                        "FRAMES" -> FramesPanel(
                            adjustments = adjustments,
                            onAdjustmentChanged = { viewModel.updateAdjustment("Aesthetic Art Frame", it) }
                        )
                        "STICKERS" -> StickersPanel(
                            onAddSticker = { emoji, size, xOffset, yOffset ->
                                val newText = TextOverlay(
                                    id = UUID.randomUUID().toString(),
                                    text = emoji,
                                    posX = xOffset,
                                    posY = yOffset,
                                    color = 0xFFFFFFFF.toInt(),
                                    fontSize = size
                                )
                                viewModel.updateAdjustment("Add Sticker: $emoji") { old -> old.copy(texts = old.texts + newText) }
                            },
                            onClearStickers = {
                                viewModel.updateAdjustment("Clear Stickers") { old -> old.copy(texts = emptyList()) }
                            }
                        )
                        "GRAPHS" -> GraphsPanel(
                            adjustments = adjustments,
                            processedBitmap = processedBitmap,
                            onAdjustmentChanged = { newAdj -> viewModel.updateAdjustment("Curves Adjustment") { _ -> newAdj } }
                        )
                        "LAYERS" -> LayersPanel(
                            adjustments = adjustments,
                            onAdjustmentChanged = { viewModel.updateAdjustment("Layers Compositing/Masking", it) }
                        )
                    }
                }
            }

            // Interactive Edit History Stack Panel (Timeline)
            if (showHistoryMenu) {
                Surface(
                    color = SlateGreyDark,
                    tonalElevation = 6.dp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                        .width(260.dp)
                        .height(300.dp)
                        .border(1.dp, SlateGreyLight, RoundedCornerShape(12.dp))
                        .testTag("history_stack_panel")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("EDIT HISTORY", fontSize = 12.sp, color = AmberGold, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showHistoryMenu = false }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                            }
                        }
                        
                        Divider(color = SlateGreyLight, modifier = Modifier.padding(vertical = 4.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(historyList) { index, entry ->
                                val isActive = index == activeHistoryIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isActive) SlateGreyLight else Color.Transparent)
                                        .clickable { viewModel.jumpToHistoryIndex(index) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isActive) NeonSkyBlue else Color.Gray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.description,
                                            color = if (isActive) Color.White else Color.LightGray,
                                            fontSize = 11.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = if (index == 0) "Original Photo" else "Step $index",
                                            color = if (isActive) AmberGold else Color.Gray,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Expanded Layers System Panel over overlay (Core 7, Non-destructive multi layer engine)
            if (showLayersMenu) {
                Surface(
                    color = SlateGreyDark,
                    tonalElevation = 6.dp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(16.dp)
                        .width(260.dp)
                        .height(300.dp)
                        .border(1.dp, SlateGreyLight, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("NON-DESTRUCTIVE LAYERS", fontSize = 12.sp, color = AmberGold, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showLayersMenu = false }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                            }
                        }
                        
                        Divider(color = SlateGreyLight, modifier = Modifier.padding(vertical = 8.dp))

                        // Custom static list of layers to represent complete non-destructive model
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LayerItem(
                                name = "Text Annotations Overlay",
                                active = adjustments.texts.isNotEmpty(),
                                visible = adjustments.textLayerVisible,
                                onToggleVisible = {
                                    viewModel.updateAdjustment("Toggle Text Layer Visibility") { old -> 
                                        old.copy(textLayerVisible = !old.textLayerVisible)
                                    }
                                },
                                icon = Icons.Default.TextFields
                            )
                            LayerItem(
                                name = "Sketches Sketchpad",
                                active = adjustments.drawings.isNotEmpty(),
                                visible = adjustments.drawingsLayerVisible,
                                onToggleVisible = {
                                    viewModel.updateAdjustment("Toggle Drawings Layer Visibility") { old -> 
                                        old.copy(drawingsLayerVisible = !old.drawingsLayerVisible)
                                    }
                                },
                                icon = Icons.Default.Brush
                            )
                            LayerItem(
                                name = "Lens Radial Blur Mask",
                                active = adjustments.blurType != "NONE",
                                visible = adjustments.blurLayerVisible,
                                onToggleVisible = {
                                    viewModel.updateAdjustment("Toggle Blur Layer Visibility") { old -> 
                                        old.copy(blurLayerVisible = !old.blurLayerVisible)
                                    }
                                },
                                icon = Icons.Default.BlurOn
                            )
                            LayerItem(
                                name = "Blend Composite Layer",
                                active = adjustments.blendOpacity > 0f,
                                visible = adjustments.blendLayerVisible,
                                onToggleVisible = {
                                    viewModel.updateAdjustment("Toggle Blend Layer Visibility") { old -> 
                                        old.copy(blendLayerVisible = !old.blendLayerVisible)
                                    }
                                },
                                icon = Icons.Default.Layers
                            )
                            LayerItem(
                                name = "Master Color Grading",
                                active = true,
                                visible = adjustments.colorGradingLayerVisible,
                                onToggleVisible = {
                                    viewModel.updateAdjustment("Toggle Color Layer Visibility") { old -> 
                                        old.copy(colorGradingLayerVisible = !old.colorGradingLayerVisible)
                                    }
                                },
                                icon = Icons.Default.Tune
                            )
                        }

                        Divider(color = SlateGreyLight, modifier = Modifier.padding(vertical = 8.dp))
                        Text("All offsets editable in non-destructive workflow.", fontSize = 10.sp, color = MutedAsh)
                    }
                }
            }

            // Beautiful High-Res Format Export Sheet (Core 13)
            if (showExportSheet) {
                ExportSheet(
                    onDismiss = { showExportSheet = false },
                    onPerformExport = { format, quality, size ->
                        showExportSheet = false
                        Toast.makeText(context, "Exporting to gallery...", Toast.LENGTH_SHORT).show()
                        viewModel.exportImage(
                            format = format,
                            quality = quality,
                            onSuccess = { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                viewModel.saveProjectChanges()
                                showShareConfirmDialog = true
                            },
                            onError = { errMsg ->
                                Toast.makeText(context, "Export failed: $errMsg", Toast.LENGTH_LONG).show()
                            }
                        )
                    }
                )
            }

            if (showShareConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { 
                        showShareConfirmDialog = false
                        onNavigateBack()
                    },
                    title = { Text("Publish to Lumina Discovery?", color = Color.White, fontWeight = FontWeight.Bold) },
                    containerColor = SlateGreyDark,
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Your styled photo has been safely exported to your local gallery!\n\nWould you like to share your preset style recipe (exposure, HSL adjustments, and camera frame parameters) with the Lumina Discovery feed so other artists can use this look on their photos?",
                                color = Color.LightGray,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                            
                            OutlinedTextField(
                                value = shareDescriptionText,
                                onValueChange = { shareDescriptionText = it },
                                placeholder = { Text("Describe your look... (e.g. Vintage Golden Hour Retro)", color = Color.Gray, fontSize = 12.sp) },
                                maxLines = 3,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonSkyBlue,
                                    unfocusedBorderColor = SlateGreyLight,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                textStyle = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val activeProj = project
                                if (activeProj != null) {
                                    val finalDesc = shareDescriptionText.ifBlank { "A stunning signature style with premium adjustments." }
                                    viewModel.shareProjectToCommunity(
                                        project = activeProj,
                                        desc = finalDesc,
                                        adjustments = adjustments
                                    )
                                    Toast.makeText(context, "Style recipe shared to Discovery feed!", Toast.LENGTH_SHORT).show()
                                }
                                showShareConfirmDialog = false
                                onNavigateBack()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold)
                        ) {
                            Text("SHARE RECIPE STYLE", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showShareConfirmDialog = false
                                onNavigateBack()
                            }
                        ) {
                            Text("NO THANKS", color = Color.White, fontSize = 11.sp)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun LayerItem(
    name: String,
    active: Boolean,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) SlateGreyLight.copy(alpha = 0.8f) else Color.Transparent)
            .clickable { onToggleVisible() }
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (active && visible) NeonSkyBlue else Color.Gray, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(name, fontSize = 11.sp, color = if (active && visible) Color.White else Color.Gray, fontWeight = FontWeight.SemiBold)
        }
        Icon(
            imageVector = if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = null,
            tint = if (visible) NeonSkyBlue else Color.Gray,
            modifier = Modifier.size(16.dp)
        )
    }
}

fun smartEnhancePhoto(bmp: Bitmap?, current: PhotoAdjustments): PhotoAdjustments {
    if (bmp == null) {
        return current.copy(
            exposure = 0.15f,
            contrast = 0.12f,
            saturation = 0.08f,
            vibrance = 0.15f,
            clarity = 0.12f,
            highlights = -0.10f,
            shadows = 0.15f,
            sharpness = 0.25f,
            texture = 0.10f
        )
    }

    val w = bmp.width
    val h = bmp.height
    var totalLuma = 0.0
    var sampleCount = 0
    val lumas = mutableListOf<Float>()

    val stepX = (w / 20).coerceAtLeast(1)
    val stepY = (h / 20).coerceAtLeast(1)

    for (x in 0 until w step stepX) {
        for (y in 0 until h step stepY) {
            if (x < w && y < h) {
                val pixel = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                val luma = (0.299 * r + 0.587 * g + 0.114 * b)
                totalLuma += luma
                lumas.add(luma.toFloat())
                sampleCount++
            }
        }
    }

    val avgLuma = if (sampleCount > 0) totalLuma / sampleCount else 127.0

    var sumSquaredDiffs = 0.0
    for (l in lumas) {
        val diff = l - avgLuma
        sumSquaredDiffs += diff * diff
    }
    val variance = if (sampleCount > 0) sumSquaredDiffs / sampleCount else 0.0
    val stdDev = Math.sqrt(variance)

    val targetLuma = 120.0
    val rawExposureOffset = ((targetLuma - avgLuma) / 255.0).toFloat() * 0.5f
    val finalExposure = rawExposureOffset.coerceIn(-0.3f, 0.45f)

    val finalContrast = when {
        stdDev < 40.0 -> 0.25f
        stdDev < 55.0 -> 0.15f
        stdDev < 70.0 -> 0.08f
        else -> -0.05f
    }

    val finalShadows = if (avgLuma < 100.0) 0.25f else 0.12f
    val finalHighlights = if (avgLuma > 150.0) -0.20f else -0.08f

    return current.copy(
        exposure = finalExposure,
        contrast = finalContrast,
        shadows = finalShadows,
        highlights = finalHighlights,
        saturation = 0.06f,
        vibrance = 0.12f,
        clarity = 0.15f,
        sharpness = 0.20f,
        texture = 0.08f
    )
}

@Composable
fun AdjustmentsPanel(
    adjustments: PhotoAdjustments,
    activeSubOption: String,
    onSubOptionSelected: (String) -> Unit,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    processedBitmap: Bitmap?,
    onAutoBeautifyApplied: (PhotoAdjustments) -> Unit
) {
    val subOptions = listOf(
        "EXPOSURE" to "Exp",
        "BRIGHTNESS" to "Bri",
        "CONTRAST" to "Con",
        "SATURATION" to "Sat",
        "TEMPERATURE" to "Temp",
        "TINT" to "Tint",
        "CLARITY" to "Clar",
        "VIGNETTE" to "Vig"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Option select pill horizontal bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            subOptions.forEach { (id, label) ->
                val isSelected = activeSubOption == id
                Text(
                    text = label.uppercase(),
                    color = if (isSelected) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) AmberGold else SlateGreyDark)
                        .clickable { onSubOptionSelected(id) }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Dynamic Slider representing chosen adjustment option
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val value = when (activeSubOption) {
                "EXPOSURE" -> adjustments.exposure
                "BRIGHTNESS" -> adjustments.brightness
                "CONTRAST" -> adjustments.contrast
                "SATURATION" -> adjustments.saturation
                "TEMPERATURE" -> adjustments.temperature
                "TINT" -> adjustments.tint
                "CLARITY" -> adjustments.clarity
                else -> adjustments.vignette
            }

            Text(
                text = "${(value * 100).toInt()}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.width(40.dp)
            )

            Slider(
                value = value,
                onValueChange = { scale ->
                    onAdjustmentChanged { current ->
                        when (activeSubOption) {
                            "EXPOSURE" -> current.copy(exposure = scale)
                            "BRIGHTNESS" -> current.copy(brightness = scale)
                            "CONTRAST" -> current.copy(contrast = scale)
                            "SATURATION" -> current.copy(saturation = scale)
                            "TEMPERATURE" -> current.copy(temperature = scale)
                            "TINT" -> current.copy(tint = scale)
                            "CLARITY" -> current.copy(clarity = scale)
                            else -> current.copy(vignette = scale)
                        }
                    }
                },
                valueRange = -1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = NeonSkyBlue,
                    activeTrackColor = NeonSkyBlue,
                    inactiveTrackColor = Color.DarkGray
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("adjustments_slider")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                val enhanced = smartEnhancePhoto(processedBitmap, adjustments)
                onAutoBeautifyApplied(enhanced)
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .height(34.dp)
                .testTag("auto_beautify_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI ONE-TAP SMART AUTO-BEAUTIFY",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PresetsPanel(
    presets: List<CustomPreset>,
    onPresetSelected: (CustomPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (CustomPreset) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Current Adjustment Recipe", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Create a custom preset recipe from your current edits to apply onto any library photo with single-tap ease.", color = Color.LightGray, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        placeholder = { Text("E.g., Cinematic Warmth", color = Color.Gray, fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = NeonSkyBlue,
                            unfocusedBorderColor = Color.DarkGray
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPresetName.isNotBlank()) {
                            onSavePreset(newPresetName.trim())
                            newPresetName = ""
                            showSaveDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue)
                ) {
                    Text("Save", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = Color.White, fontSize = 12.sp)
                }
            },
            containerColor = Color(0xFF1E222D),
            shape = RoundedCornerShape(12.dp)
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PREMIUM & USER RECIPES", color = MutedAsh, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SlateGreyDark)
                    .clickable { showSaveDialog = true }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = "Save current", tint = AmberGold, modifier = Modifier.size(10.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("SAVE CURRENT", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))

        if (presets.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("No recipes available.", color = Color.Gray, fontSize = 11.sp)
            }
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            presets.forEach { preset ->
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
                    modifier = Modifier
                        .width(135.dp)
                        .clickable { onPresetSelected(preset) }
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(preset.category.uppercase(), color = if (preset.category == "User") NeonSkyBlue else AmberGold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        }
                        
                        if (preset.category == "User") {
                            IconButton(
                                onClick = { onDeletePreset(preset) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete custom preset",
                                    tint = Color(0xFFEF5350),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlurPanel(
    adjustments: PhotoAdjustments,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    val types = listOf("NONE", "LENS", "RADIAL", "MOTION", "PORTRAIT", "GRADIENT")

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            types.forEach { type ->
                val isSelected = adjustments.blurType == type
                Text(
                    text = type,
                    color = if (isSelected) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) NeonSkyBlue else SlateGreyDark)
                        .clickable {
                            onAdjustmentChanged { it.copy(blurType = type) }
                        }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("INTENSE", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(60.dp))
            Slider(
                value = adjustments.blurIntensity,
                onValueChange = { intensity ->
                    onAdjustmentChanged { it.copy(blurIntensity = intensity) }
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun RetouchPanel(
    adjustments: PhotoAdjustments,
    retouchMode: String,
    onRetouchModeChanged: (String) -> Unit,
    healingBrushSize: Float,
    onHealingBrushSizeChanged: (Float) -> Unit,
    onClearHealingStrokes: () -> Unit,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mode Selector: PORTRAIT SLIDERS or AI HEALING BRUSH
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onRetouchModeChanged("SLIDERS") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (retouchMode == "SLIDERS") SlateGreyLight else Color.Transparent,
                    contentColor = if (retouchMode == "SLIDERS") AmberGold else Color.Gray
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Face,
                    contentDescription = "Portrait Glow Controls",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("PORTRAIT GLOW", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }

            Button(
                onClick = { onRetouchModeChanged("HEAL") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (retouchMode == "HEAL") AmberGold else Color.Transparent,
                    contentColor = if (retouchMode == "HEAL") Color.Black else Color.Gray
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Brush,
                    contentDescription = "AI Healing Brush",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI HEAL BRUSH", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }
        }

        if (retouchMode == "SLIDERS") {
            // PORTRAIT GLOW SLIDERS
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SMOOTH SKIN", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(100.dp))
                    Slider(
                        value = adjustments.skinSmoothing,
                        onValueChange = { onAdjustmentChanged { old -> old.copy(skinSmoothing = it) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue, activeTrackColor = NeonSkyBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(adjustments.skinSmoothing * 100).toInt()}%",
                        color = NeonSkyBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.End
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TEETH WHITEN", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(100.dp))
                    Slider(
                        value = adjustments.teethWhitening,
                        onValueChange = { onAdjustmentChanged { old -> old.copy(teethWhitening = it) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue, activeTrackColor = NeonSkyBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(adjustments.teethWhitening * 100).toInt()}%",
                        color = NeonSkyBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.End
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("EYE ENHANCE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(100.dp))
                    Slider(
                        value = adjustments.eyeEnhancement,
                        onValueChange = { onAdjustmentChanged { old -> old.copy(eyeEnhancement = it) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue, activeTrackColor = NeonSkyBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(adjustments.eyeEnhancement * 100).toInt()}%",
                        color = NeonSkyBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(36.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        } else {
            // AI HEALING & BLEMISH REMOVAL
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("BRUSH SIZE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(90.dp))
                        Slider(
                            value = healingBrushSize,
                            onValueChange = onHealingBrushSizeChanged,
                            valueRange = 8f..80f,
                            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${healingBrushSize.toInt()}px",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(42.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }

                // Delete/Clear healing buttons
                if (adjustments.healingStrokes.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHealingStrokes,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color.Red.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .border(1.dp, Color.Red.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear all healing blemish strokes",
                            tint = Color.Red,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Beautiful information banner explaining blemish object remover
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateGreyDark.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .border(1.dp, SlateGreyLight.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Healing info",
                    tint = AmberGold,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "Remove blemishes, objects, and distractions seamlessly using AI content-aware fill.",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 13.sp
                    )
                    if (adjustments.healingStrokes.isNotEmpty()) {
                        Text(
                            text = "Applied ${adjustments.healingStrokes.size} retouch spots.",
                            color = AmberGold,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LayersPanel(
    adjustments: PhotoAdjustments,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    var selectedLayerId by remember { mutableStateOf("BLEND") } // "BLEND", "TEXT", "DRAW", "BLUR", "COLOR", "HEAL"

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vertical selector of layers with Quick Visibility Toggles
        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "ACTIVE LAYERS STACK",
                color = AmberGold,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp)
            )

            // 1. Blend composite Matte
            LayerRowItem(
                name = "Blend Composite",
                isSelected = selectedLayerId == "BLEND",
                visible = adjustments.blendLayerVisible,
                onSelect = { selectedLayerId = "BLEND" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(blendLayerVisible = !old.blendLayerVisible) }
                },
                icon = Icons.Default.Layers
            )

            // 2. Text overlay layer
            LayerRowItem(
                name = "Text Annotations",
                isSelected = selectedLayerId == "TEXT",
                visible = adjustments.textLayerVisible,
                onSelect = { selectedLayerId = "TEXT" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(textLayerVisible = !old.textLayerVisible) }
                },
                icon = Icons.Default.TextFields
            )

            // 3. Drawings Layer
            LayerRowItem(
                name = "Sketches Canvas",
                isSelected = selectedLayerId == "DRAW",
                visible = adjustments.drawingsLayerVisible,
                onSelect = { selectedLayerId = "DRAW" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(drawingsLayerVisible = !old.drawingsLayerVisible) }
                },
                icon = Icons.Default.Brush
            )

            // 4. Lens Blur Layer
            LayerRowItem(
                name = "Lens Blur Mask",
                isSelected = selectedLayerId == "BLUR",
                visible = adjustments.blurLayerVisible,
                onSelect = { selectedLayerId = "BLUR" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(blurLayerVisible = !old.blurLayerVisible) }
                },
                icon = Icons.Default.BlurOn
            )

            // 5. Master Color Grading Layer
            LayerRowItem(
                name = "Color/Tone Curve",
                isSelected = selectedLayerId == "COLOR",
                visible = adjustments.colorGradingLayerVisible,
                onSelect = { selectedLayerId = "COLOR" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(colorGradingLayerVisible = !old.colorGradingLayerVisible) }
                },
                icon = Icons.Default.Tune
            )

            // 6. Healing Retouch Layer
            LayerRowItem(
                name = "Blemish Healing",
                isSelected = selectedLayerId == "HEAL",
                visible = adjustments.healingLayerVisible,
                onSelect = { selectedLayerId = "HEAL" },
                onToggleVisible = {
                    onAdjustmentChanged { old -> old.copy(healingLayerVisible = !old.healingLayerVisible) }
                },
                icon = Icons.Default.Face
            )
        }

        // Vertical divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(SlateGreyLight.copy(alpha = 0.5f))
        )

        // Configuration Panel based on selected layer
        Column(
            modifier = Modifier
                .weight(1.5f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (selectedLayerId) {
                "BLEND" -> {
                    Text(
                        text = "BLEND COMPOSITE MATTE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Blend Mode Selection row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("MODE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.3f))
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val blendModes = listOf("NORMAL", "MULTIPLY", "SCREEN", "DARKEN", "LIGHTEN")
                            blendModes.forEach { mode ->
                                val active = adjustments.blendMode.uppercase() == mode
                                Text(
                                    text = mode,
                                    fontSize = 8.sp,
                                    color = if (active) AmberGold else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (active) SlateGreyLight else Color.Transparent)
                                        .clickable {
                                            onAdjustmentChanged { old -> old.copy(blendMode = mode) }
                                        }
                                        .padding(vertical = 4.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Opacity slider
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("OPACITY", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                        Slider(
                            value = adjustments.blendOpacity,
                            onValueChange = { opacity ->
                                onAdjustmentChanged { old -> old.copy(blendOpacity = opacity) }
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = NeonSkyBlue, activeTrackColor = NeonSkyBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(adjustments.blendOpacity * 100).toInt()}%",
                            color = NeonSkyBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(30.dp),
                            textAlign = TextAlign.End
                        )
                    }

                    // Matte Tint Preset row
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TINT", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val colors = listOf(
                                "Cyan" to 0x5500E5FF.toInt(),
                                "Amber" to 0x55FFC107.toInt(),
                                "Pink" to 0x55FF4081.toInt(),
                                "Emerald" to 0x5500E676.toInt(),
                                "Purple" to 0x55D500F9.toInt(),
                                "Orange" to 0x55FF6D00.toInt()
                            )
                            colors.forEach { (name, hex) ->
                                val active = adjustments.blendColor == hex
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex).copy(alpha = 1f))
                                        .border(
                                            width = if (active) 1.5.dp else 0.5.dp,
                                            color = if (active) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onAdjustmentChanged { old -> old.copy(blendColor = hex) }
                                        }
                                )
                            }
                        }
                    }

                    // Precision Mask Mode selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("MASK", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.3f))
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val masks = listOf(
                                "NONE" to "NONE",
                                "LINEAR" to "LINEAR_GRADIENT",
                                "RADIAL" to "RADIAL_VIGNETTE",
                                "LUMA" to "LUMA_MASK"
                            )
                            masks.forEach { (label, value) ->
                                val active = adjustments.maskType.uppercase() == value
                                Text(
                                    text = label,
                                    fontSize = 8.sp,
                                    color = if (active) NeonSkyBlue else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (active) SlateGreyLight else Color.Transparent)
                                        .clickable {
                                            onAdjustmentChanged { old -> old.copy(maskType = value) }
                                        }
                                        .padding(vertical = 4.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Mask tweak controls (feather & invert)
                    if (adjustments.maskType.uppercase() != "NONE") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("FEATHER", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                            Slider(
                                value = adjustments.maskFeather,
                                onValueChange = { feather ->
                                    onAdjustmentChanged { old -> old.copy(maskFeather = feather) }
                                },
                                valueRange = 0.1f..1.5f,
                                colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(adjustments.maskFeather * 100).toInt()}%",
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(30.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("INVERT MASK", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = adjustments.maskInvert,
                                onCheckedChange = { invert ->
                                    onAdjustmentChanged { old -> old.copy(maskInvert = invert) }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AmberGold,
                                    checkedTrackColor = AmberGold.copy(alpha = 0.5f)
                                )
                            )
                        }
                    }
                }
                "TEXT" -> {
                    Text(
                        text = "TEXT OVERLAY LAYER Settings",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "This layer contains ${adjustments.texts.size} non-destructive custom annotations which overlay on top of color grading and compositing filters.",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                    if (adjustments.texts.isNotEmpty()) {
                        Text(
                            text = "Texts stack: ${adjustments.texts.joinToString { "'${it.text}'" }}",
                            color = NeonSkyBlue,
                            fontSize = 10.sp
                        )
                    }
                }
                "DRAW" -> {
                    Text(
                        text = "SKETCHES CANVAS LAYER Settings",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "This layer contains ${adjustments.drawings.size} drawing vectors and touch annotations. Visibility of vectors can be turned off cleanly at any point.",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
                "BLUR" -> {
                    Text(
                        text = "LENS BLUR MASK LAYER Settings",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Current blur mode: ${adjustments.blurType.uppercase()}.",
                        color = Color.Gray,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Applies advanced depth-simulator blur masks (Standard/Lens bokeh, radial zoom, tilt-shift gradient) non-destructively in a safe layer container.",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
                "COLOR" -> {
                    Text(
                        text = "COLOR & TONE CURVE GRADED Settings",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Contains master adjustments including brightness, exposure, contrast, tone curves, RGB mixers, and duotone artistic filters.",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
                "HEAL" -> {
                    Text(
                        text = "BLEMISH HEALING LAYER Settings",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Contains ${adjustments.healingStrokes.size} touch-to-heal vectors. Removing distractors is applied in-place underneath composition effects.",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun LayerRowItem(
    name: String,
    isSelected: Boolean,
    visible: Boolean,
    onSelect: () -> Unit,
    onToggleVisible: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) SlateGreyLight else Color.Transparent)
            .clickable { onSelect() }
            .padding(vertical = 4.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) NeonSkyBlue else Color.Gray,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = name,
                color = if (isSelected) Color.White else Color.LightGray,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        IconButton(onClick = onToggleVisible, modifier = Modifier.size(20.dp)) {
            Icon(
                imageVector = if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = null,
                tint = if (visible) NeonSkyBlue else Color.Gray,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
fun CropPanel(
    adjustments: PhotoAdjustments,
    cropActiveLeft: Float,
    cropActiveTop: Float,
    cropActiveRight: Float,
    cropActiveBottom: Float,
    onCropActiveBoundsChanged: (Float, Float, Float, Float) -> Unit,
    onApplyCrop: () -> Unit,
    onResetCrop: () -> Unit,
    imageAspectRatio: Float,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    onAdjustmentChanged { current ->
                        current.copy(rotation = (current.rotation + 90) % 360)
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.RotateRight, contentDescription = "Rotate", tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ROTATE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    onAdjustmentChanged { current ->
                        current.copy(flipHorizontal = !current.flipHorizontal)
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Flip, contentDescription = "Flip Horizontal", tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("FLIP H", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Straighten Angle
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("STRAIGHTEN", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(90.dp), fontWeight = FontWeight.Bold)
            Slider(
                value = adjustments.straightenAngle,
                onValueChange = { onAdjustmentChanged { old -> old.copy(straightenAngle = it) } },
                valueRange = -45f..45f,
                colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold.copy(alpha = 0.7f)),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Aspect Ratio Presets Selector
        Text(
            text = "ASPECT RATIO",
            color = Color.LightGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val presets = listOf(
                "FREE" to null,
                "1:1" to 1f,
                "4:3" to 4f / 3f,
                "16:9" to 16f / 9f
            )

            presets.forEach { (label, ratio) ->
                val isSelected = if (ratio == null) {
                    cropActiveLeft == 0f && cropActiveTop == 0f && cropActiveRight == 1f && cropActiveBottom == 1f
                } else {
                    val activeRatio = ((cropActiveRight - cropActiveLeft) * imageAspectRatio) / ((cropActiveBottom - cropActiveTop).coerceAtLeast(0.01f))
                    kotlin.math.abs(activeRatio - ratio) < 0.05f
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) AmberGold else SlateGreyDark)
                        .clickable {
                            if (ratio == null) {
                                onCropActiveBoundsChanged(0f, 0f, 1f, 1f)
                            } else {
                                val targetR = ratio
                                if (targetR > imageAspectRatio) {
                                    val height = imageAspectRatio / targetR
                                    val top = (1f - height) / 2f
                                    onCropActiveBoundsChanged(0f, top, 1f, top + height)
                                } else {
                                    val width = targetR / imageAspectRatio
                                    val left = (1f - width) / 2f
                                    onCropActiveBoundsChanged(left, 0f, left + width, 1f)
                                }
                            }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Confirmation Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onResetCrop,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("RESET CROP", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onApplyCrop,
                modifier = Modifier.weight(1.2f),
                colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = "Apply", tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("APPLY CROP", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun DrawPanel(
    brushColor: Int,
    brushSize: Float,
    isEraserActive: Boolean,
    onColorSelected: (Int) -> Unit,
    onSizeChanged: (Float) -> Unit,
    onEraserToggled: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    val colorsList = listOf(
        0xFFFF3030.toInt(),
        0xFF30D5C8.toInt(),
        0xFFFFFF30.toInt(),
        0xFF30FF30.toInt(),
        0xFFFFFFFF.toInt(),
        0xFF000000.toInt()
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Colors list
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colorsList.forEach { col ->
                    val isSelected = brushColor == col && !isEraserActive
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AmberGold else Color.Gray,
                                shape = CircleShape
                            )
                            .clickable {
                                onColorSelected(col)
                                onEraserToggled(false)
                            }
                    )
                }
            }

            // Eraser Toggle and Canvas Undo/Redo/Clear Controls
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onEraserToggled(!isEraserActive) },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isEraserActive) AmberGold else SlateGreyDark)
                ) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = "Eraser",
                        tint = if (isEraserActive) Color.Black else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))

                // Canvas local undo
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (canUndo) SlateGreyDark else SlateGreyDark.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Undo,
                        contentDescription = "Undo stroke",
                        tint = if (canUndo) Color.White else Color.DarkGray,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Canvas local redo
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (canRedo) SlateGreyDark else SlateGreyDark.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Redo,
                        contentDescription = "Redo stroke",
                        tint = if (canRedo) Color.White else Color.DarkGray,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    modifier = Modifier.height(30.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("CLEAR ALL", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BRUSH SIZE", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(90.dp))
            Slider(
                value = brushSize,
                onValueChange = onSizeChanged,
                valueRange = 2f..50f,
                colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun HslPanel(
    adjustments: PhotoAdjustments,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    var selectedChannel by remember { mutableStateOf(0) } // 0:Red to 7:Magenta
    
    val channelColors = listOf(
        "RED" to Color(0xFFFF3B30),
        "ORANGE" to Color(0xFFFF9500),
        "YELLOW" to Color(0xFFFFCC00),
        "GREEN" to Color(0xFF34C759),
        "AQUA" to Color(0xFF32ADE6),
        "BLUE" to Color(0xFF007AFF),
        "PURPLE" to Color(0xFFAF52DE),
        "MAGENTA" to Color(0xFFFF2D55)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontally scrollable list of channels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            channelColors.forEachIndexed { index, (name, color) ->
                val isSelected = selectedChannel == index
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) SlateGreyDark else Color.Transparent)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) AmberGold else Color.Gray.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedChannel = index }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = name,
                        color = if (isSelected) Color.White else Color.LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sliders for selected channel
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val hue = adjustments.hslH.getOrElse(selectedChannel) { 0f }
            val sat = adjustments.hslS.getOrElse(selectedChannel) { 0f }
            val light = adjustments.hslL.getOrElse(selectedChannel) { 0f }

            // Hue Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "HUE",
                    color = Color.LightGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(56.dp)
                )
                Text(
                    text = "${(hue * 100).toInt()}",
                    color = AmberGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(28.dp)
                )
                Slider(
                    value = hue,
                    onValueChange = { newVal ->
                        onAdjustmentChanged { current ->
                            val updatedList = current.hslH.toMutableList()
                            if (selectedChannel in updatedList.indices) {
                                updatedList[selectedChannel] = newVal
                            }
                            current.copy(hslH = updatedList)
                        }
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = channelColors[selectedChannel].second,
                        activeTrackColor = channelColors[selectedChannel].second.copy(alpha = 0.7f),
                        inactiveTrackColor = Color.DarkGray
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("hsl_hue_slider")
                )
            }

            // Saturation Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SAT",
                    color = Color.LightGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(56.dp)
                )
                Text(
                    text = "${(sat * 100).toInt()}",
                    color = AmberGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(28.dp)
                )
                Slider(
                    value = sat,
                    onValueChange = { newVal ->
                        onAdjustmentChanged { current ->
                            val updatedList = current.hslS.toMutableList()
                            if (selectedChannel in updatedList.indices) {
                                updatedList[selectedChannel] = newVal
                            }
                            current.copy(hslS = updatedList)
                        }
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = channelColors[selectedChannel].second,
                        activeTrackColor = channelColors[selectedChannel].second.copy(alpha = 0.7f),
                        inactiveTrackColor = Color.DarkGray
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("hsl_sat_slider")
                )
            }

            // Lightness Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "LIGHT",
                    color = Color.LightGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(56.dp)
                )
                Text(
                    text = "${(light * 100).toInt()}",
                    color = AmberGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(28.dp)
                )
                Slider(
                    value = light,
                    onValueChange = { newVal ->
                        onAdjustmentChanged { current ->
                            val updatedList = current.hslL.toMutableList()
                            if (selectedChannel in updatedList.indices) {
                                updatedList[selectedChannel] = newVal
                            }
                            current.copy(hslL = updatedList)
                        }
                    },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = channelColors[selectedChannel].second,
                        activeTrackColor = channelColors[selectedChannel].second.copy(alpha = 0.7f),
                        inactiveTrackColor = Color.DarkGray
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("hsl_lightness_slider")
                )
            }
        }
    }
}

@Composable
fun TextOverlayPanel(
    textInput: String,
    textFontSize: Float,
    textColor: Int,
    shadowEnabled: Boolean,
    outlineEnabled: Boolean,
    onTextChanged: (String) -> Unit,
    onSizeChanged: (Float) -> Unit,
    onColorSelected: (Int) -> Unit,
    onShadowToggled: (Boolean) -> Unit,
    onOutlineToggled: (Boolean) -> Unit,
    onAddText: () -> Unit,
    onAddWatermarkPreset: (text: String, x: Float, y: Float, color: Int, size: Float, hasShadow: Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = textInput,
                onValueChange = onTextChanged,
                placeholder = { Text("Watermark / Overlay text", color = Color.Gray, fontSize = 12.sp) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = SlateGreyDark,
                    unfocusedContainerColor = SlateGreyDark
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onAddText,
                colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text("ADD", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Outline checkpoint
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = outlineEnabled,
                        onCheckedChange = onOutlineToggled,
                        colors = CheckboxDefaults.colors(checkedColor = NeonSkyBlue)
                    )
                    Text("Outline", color = Color.White, fontSize = 10.sp)
                }

                // Shadow checkpoint
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = shadowEnabled,
                        onCheckedChange = onShadowToggled,
                        colors = CheckboxDefaults.colors(checkedColor = NeonSkyBlue)
                    )
                    Text("Shadow", color = Color.White, fontSize = 10.sp)
                }
            }

            // Brush color list shortcut inline
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0xFFFFFFFF.toInt(), 0xFFFFEB3B.toInt(), 0xFFE91E63.toInt()).forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .clickable { onColorSelected(col) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("PHOTOGRAPHER WATERMARK RECIPES", color = MutedAsh, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        
        val watermarks = listOf(
            Triple("© 2026 PHOTOGRAPHY STUDIO", "Classic signature frame", 0xFFFFFFFF.toInt()),
            Triple("SHOT ON PREMIUM CAM", "Gold tech watermark", 0xFFFFEB3B.toInt()),
            Triple("DRAFT COPY - STRICTLY CONFIDENTIAL", "Subtle diag brand protection", 0xFF607D8B.toInt())
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            watermarks.forEach { (text, desc, col) ->
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
                    modifier = Modifier
                        .width(180.dp)
                        .clickable {
                            val px = when {
                                text.contains("STUDIO") -> 0.05f
                                text.contains("CAM") -> 0.10f
                                else -> 0.15f
                            }
                            val py = when {
                                text.contains("STUDIO") -> 0.85f
                                text.contains("CAM") -> 0.08f
                                else -> 0.45f
                            }
                            onAddWatermarkPreset(text, px, py, col, 18f, true)
                        }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(text, color = Color(col), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(desc, color = Color.Gray, fontSize = 8.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ArtisticPanel(
    adjustments: PhotoAdjustments,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    val effects = listOf("NONE", "SKETCH", "OIL_PAINTING", "WATERCOLOR", "DUOTONE", "COLOR_SPLASH")

    Column(modifier = Modifier.fillMaxSize()) {
        Text("ARTISTIC ENGINE MASKS", color = MutedAsh, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            effects.forEach { label ->
                val isSelected = adjustments.artisticEffect == label
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) AmberGold else SlateGreyDark
                    ),
                    modifier = Modifier
                        .width(100.dp)
                        .clickable { onAdjustmentChanged { old -> old.copy(artisticEffect = label) } }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExportSheet(
    onDismiss: () -> Unit,
    onPerformExport: (String, Int, Float) -> Unit
) {
    var selectedFormat by remember { mutableStateOf("JPEG") } // JPEG, PNG, WEBP, PDF
    var exportQuality by remember { mutableFloatStateOf(95f) }
    var applyWatermark by remember { mutableStateOf(true) }

    Surface(
        color = SlateGreyDark,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clickable(enabled = false) {} // block click through
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Render & High-Res Export", style = MaterialTheme.typography.titleMedium, color = Color.White)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                }
            }

            Divider(color = SlateGreyLight, modifier = Modifier.padding(vertical = 12.dp))

            // Format Selection
            Text("PICTURE FORMAT TYPE", color = MutedAsh, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val formats = listOf("JPEG", "PNG", "WEBP", "PDF")
                formats.forEach { form ->
                    val isSelected = selectedFormat == form
                    Text(
                        text = form,
                        color = if (isSelected) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) NeonSkyBlue else SlateGreyLight)
                            .clickable { selectedFormat = form }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quality Slider
            if (selectedFormat == "JPEG" || selectedFormat == "WEBP") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("QUALITY: ${exportQuality.toInt()}%", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(110.dp))
                    Slider(
                        value = exportQuality,
                        onValueChange = { exportQuality = it },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Watermark Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = applyWatermark,
                    onCheckedChange = { applyWatermark = it },
                    colors = CheckboxDefaults.colors(checkedColor = NeonSkyBlue)
                )
                Text("Embed Lumina watermark protection", color = Color.White, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.weight(1f))

            // Shutter Button Action
            Button(
                onClick = {
                    onPerformExport(selectedFormat, exportQuality.toInt(), 1f)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_export_btn")
            ) {
                Text("RENDER MASTERPIECE", color = Color.Black, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun StickersPanel(
    onAddSticker: (String, Float, Float, Float) -> Unit,
    onClearStickers: () -> Unit
) {
    var stickerSize by remember { mutableFloatStateOf(60f) }
    var xOffset by remember { mutableFloatStateOf(0.5f) }
    var yOffset by remember { mutableFloatStateOf(0.5f) }
    var selectedCategory by remember { mutableStateOf("EMOTIONS") }

    val categories = mapOf(
        "EMOTIONS" to listOf("😊", "😂", "😎", "😍", "😜", "🤔", "😱", "😴", "😇", "🥳", "😈", "🤡"),
        "DECORATIONS" to listOf("🕶️", "👑", "✨", "❤️", "🌟", "🔥", "💥", "🎉", "💖", "⚡", "🌈", "🎈"),
        "TECH & FUN" to listOf("🚀", "💻", "📷", "☀️", "☁️", "🍕", "🍩", "🎬", "🍿", "👻", "👾", "💣"),
        "ANIMALS" to listOf("🐱", "🐶", "🐼", "🦊", "🐰", "🐨", "🦄", "🦁", "🐒", "🐥", "🐸", "🐧")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.keys.forEach { cat ->
                val isSelected = selectedCategory == cat
                AssistChip(
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 10.sp, color = if (isSelected) Color.Black else Color.White) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isSelected) NeonSkyBlue else SlateGreyDark
                    ),
                    border = null
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            categories[selectedCategory]?.forEach { emoji ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SlateGreyDark)
                        .clickable { onAddSticker(emoji, stickerSize, xOffset, yOffset) }
                        .testTag("sticker_$emoji"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 24.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sticker Size: ${stickerSize.toInt()}dp", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(110.dp))
            Slider(
                value = stickerSize,
                onValueChange = { stickerSize = it },
                valueRange = 24f..180f,
                colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                modifier = Modifier.weight(1f)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Horiz Position: ${(xOffset * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(110.dp))
            Slider(
                value = xOffset,
                onValueChange = { xOffset = it },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                modifier = Modifier.weight(1f)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vert Position: ${(yOffset * 100).toInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(110.dp))
            Slider(
                value = yOffset,
                onValueChange = { yOffset = it },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedButton(
            onClick = onClearStickers,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red),
            border = BorderStroke(0.5.dp, Color.Red),
            modifier = Modifier.fillMaxWidth().height(32.dp).testTag("clear_stickers_btn")
        ) {
            Text("CLEAR ALL STICKERS & OVERLAYS", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GraphsPanel(
    adjustments: PhotoAdjustments,
    processedBitmap: Bitmap?,
    onAdjustmentChanged: (PhotoAdjustments) -> Unit
) {
    var graphMode by remember { mutableStateOf("HISTOGRAM") }

    val histogramData = remember(processedBitmap) {
        val rHist = IntArray(256)
        val gHist = IntArray(256)
        val bHist = IntArray(256)
        
        processedBitmap?.let { bmp ->
            try {
                val w = bmp.width
                val h = bmp.height
                val stepX = (w / 60).coerceAtLeast(1)
                val stepY = (h / 60).coerceAtLeast(1)
                
                for (x in 0 until w step stepX) {
                    for (y in 0 until h step stepY) {
                        if (x < w && y < h) {
                            val pixel = bmp.getPixel(x, y)
                            val r = (pixel shr 16) and 0xFF
                            val g = (pixel shr 8) and 0xFF
                            val b = pixel and 0xFF
                            rHist[r]++
                            gHist[g]++
                            bHist[b]++
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        Triple(rHist, gHist, bHist)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "RGB HISTOGRAM",
                color = if (graphMode == "HISTOGRAM") NeonSkyBlue else Color.LightGray,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clickable { graphMode = "HISTOGRAM" }
                    .padding(vertical = 4.dp)
                    .testTag("tab_histogram")
            )
            Text(
                text = "LIGHTROOM TONE CURVE",
                color = if (graphMode == "CURVE") NeonSkyBlue else Color.LightGray,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clickable { graphMode = "CURVE" }
                    .padding(vertical = 4.dp)
                    .testTag("tab_curves")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (graphMode == "HISTOGRAM") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(Color.Black)
                    .border(0.5.dp, Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp)) {
                    val w = size.width
                    val h = size.height
                    
                    val maxFreq = maxOf(
                        histogramData.first.maxOrNull() ?: 1,
                        histogramData.second.maxOrNull() ?: 1,
                        histogramData.third.maxOrNull() ?: 1
                    ).coerceAtLeast(1)

                    fun drawColorPath(freqs: IntArray, color: Color) {
                        val path = androidx.compose.ui.graphics.Path()
                        path.moveTo(0f, h)
                        for (i in 0..255) {
                            val xNorm = i / 255f
                            val x = xNorm * w
                            val yNorm = freqs[i].toFloat() / maxFreq.toFloat()
                            val y = h - (yNorm * h * 0.95f)
                            path.lineTo(x, y)
                        }
                        path.lineTo(w, h)
                        path.close()
                        drawPath(path = path, color = color)
                    }

                    if (histogramData.first.sum() > 0) {
                        drawColorPath(histogramData.first, Color(0x66FF3F3F))
                        drawColorPath(histogramData.second, Color(0x663FFF3F))
                        drawColorPath(histogramData.third, Color(0x663F3FFF))
                    }
                }
                
                Text(
                    text = "Shadows             Midtones             Highlights",
                    color = Color.White.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .background(Color(0xFF0F1115))
                        .border(1.dp, SlateGreyLight),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        val gridPaint = Color.White.copy(alpha = 0.15f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(w * 0.25f, 0f), end = androidx.compose.ui.geometry.Offset(w * 0.25f, h), strokeWidth = 1f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(w * 0.5f, 0f), end = androidx.compose.ui.geometry.Offset(w * 0.5f, h), strokeWidth = 1f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(w * 0.75f, 0f), end = androidx.compose.ui.geometry.Offset(w * 0.75f, h), strokeWidth = 1f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(0f, h * 0.25f), end = androidx.compose.ui.geometry.Offset(w, h * 0.25f), strokeWidth = 1f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(0f, h * 0.5f), end = androidx.compose.ui.geometry.Offset(w, h * 0.5f), strokeWidth = 1f)
                        drawLine(color = gridPaint, start = androidx.compose.ui.geometry.Offset(0f, h * 0.75f), end = androidx.compose.ui.geometry.Offset(w, h * 0.75f), strokeWidth = 1f)

                        drawLine(
                            color = Color.White.copy(alpha = 0.3f),
                            start = androidx.compose.ui.geometry.Offset(0f, h),
                            end = androidx.compose.ui.geometry.Offset(w, 0f),
                            strokeWidth = 1f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )

                        val path = androidx.compose.ui.graphics.Path()
                        val points = adjustments.curveY
                        if (points.size >= 5) {
                            val y0 = h - (points[0] * h)
                            val y1 = h - (points[1] * h)
                            val y2 = h - (points[2] * h)
                            val y3 = h - (points[3] * h)
                            val y4 = h - (points[4] * h)

                            path.moveTo(0f, y0)
                            path.lineTo(w * 0.25f, y1)
                            path.lineTo(w * 0.5f, y2)
                            path.lineTo(w * 0.75f, y3)
                            path.lineTo(w, y4)

                            drawPath(path = path, color = NeonSkyBlue, style = Stroke(width = 3.dp.toPx()))

                            drawCircle(color = AmberGold, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(0f, y0))
                            drawCircle(color = AmberGold, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.25f, y1))
                            drawCircle(color = AmberGold, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.5f, y2))
                            drawCircle(color = AmberGold, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.75f, y3))
                            drawCircle(color = AmberGold, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w, y4))
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Curve Presets:", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { onAdjustmentChanged(adjustments.copy(curveY = listOf(0f, 0.25f, 0.5f, 0.75f, 1f))) },
                            modifier = Modifier.weight(1f).height(24.dp).testTag("curve_linear"),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark)
                        ) {
                            Text("Linear", fontSize = 9.sp, color = Color.White)
                        }

                        Button(
                            onClick = { onAdjustmentChanged(adjustments.copy(curveY = listOf(0f, 0.15f, 0.5f, 0.85f, 1f))) },
                            modifier = Modifier.weight(1f).height(24.dp).testTag("curve_scurve"),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark)
                        ) {
                            Text("S-Curve", fontSize = 9.sp, color = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { onAdjustmentChanged(adjustments.copy(curveY = listOf(0.12f, 0.22f, 0.5f, 0.78f, 0.88f))) },
                            modifier = Modifier.weight(1f).height(24.dp).testTag("curve_matte"),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark)
                        ) {
                            Text("Matte/Fade", fontSize = 9.sp, color = Color.White)
                        }

                        Button(
                            onClick = { onAdjustmentChanged(adjustments.copy(curveY = listOf(0f, 0.1f, 0.45f, 0.9f, 1f))) },
                            modifier = Modifier.weight(1f).height(24.dp).testTag("curve_high_contrast"),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SlateGreyDark)
                        ) {
                            Text("Contrast", fontSize = 9.sp, color = Color.White)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (adjustments.curveY.size >= 5) {
                val currentPoints = adjustments.curveY.toMutableList()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Whites (P4): ${(currentPoints[4]*100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.width(90.dp))
                    Slider(
                        value = currentPoints[4],
                        onValueChange = {
                            currentPoints[4] = it
                            onAdjustmentChanged(adjustments.copy(curveY = currentPoints.toList()))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Highlights (P3): ${(currentPoints[3]*100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.width(90.dp))
                    Slider(
                        value = currentPoints[3],
                        onValueChange = {
                            currentPoints[3] = it
                            onAdjustmentChanged(adjustments.copy(curveY = currentPoints.toList()))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Midtones (P2): ${(currentPoints[2]*100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.width(90.dp))
                    Slider(
                        value = currentPoints[2],
                        onValueChange = {
                            currentPoints[2] = it
                            onAdjustmentChanged(adjustments.copy(curveY = currentPoints.toList()))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Shadows (P1): ${(currentPoints[1]*100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.width(90.dp))
                    Slider(
                        value = currentPoints[1],
                        onValueChange = {
                            currentPoints[1] = it
                            onAdjustmentChanged(adjustments.copy(curveY = currentPoints.toList()))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Blacks (P0): ${(currentPoints[0]*100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.width(90.dp))
                    Slider(
                        value = currentPoints[0],
                        onValueChange = {
                            currentPoints[0] = it
                            onAdjustmentChanged(adjustments.copy(curveY = currentPoints.toList()))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonSkyBlue),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun FramesPanel(
    adjustments: PhotoAdjustments,
    onAdjustmentChanged: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit
) {
    val frames = listOf(
        "NONE" to "Direct / No Frame",
        "LEICA_WHITE" to "Leica Classic White",
        "FILM_BLACK" to "Film Obsidian Black",
        "POLAROID" to "Polaroid Instant",
        "MUSEUM_GOLD" to "Museum Ivory Gold"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "PHOTOGRAPHER ART GALLERY FRAMES",
            color = MutedAsh,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            frames.forEach { (type, label) ->
                val isSelected = adjustments.frameType == type
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) AmberGold else SlateGreyDark
                    ),
                    modifier = Modifier
                        .width(135.dp)
                        .clickable { onAdjustmentChanged { old -> old.copy(frameType = type) } }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (adjustments.frameType != "NONE") {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = adjustments.frameTitle,
                    onValueChange = { newVal ->
                        onAdjustmentChanged { old -> old.copy(frameTitle = newVal) }
                    },
                    label = { Text("Camera Brand & Model", fontSize = 10.sp, color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonSkyBlue,
                        unfocusedBorderColor = SlateGreyLight,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                )

                OutlinedTextField(
                    value = adjustments.frameSubtitle,
                    onValueChange = { newVal ->
                        onAdjustmentChanged { old -> old.copy(frameSubtitle = newVal) }
                    },
                    label = { Text("Exposure & Lens specs", fontSize = 10.sp, color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonSkyBlue,
                        unfocusedBorderColor = SlateGreyLight,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                )
            }
        }
    }
}

