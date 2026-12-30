package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.EmeraldTeal500
import com.example.ui.theme.EmeraldTeal600
import com.example.util.ImageBrandingHelper
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class CropAspectPreset(val label: String, val targetRatio: Float?) {
    FREE("Freeform", null),
    SQUARE("1:1 Logo", 1.0f),
    SIGNATURE("3:1 Signature", 3.0f),
    BANNER("5:1 Banner", 5.0f),
    WIDE("16:9 Wide", 16f / 9f)
}

private enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT_EDGE,
    RIGHT_EDGE,
    TOP_EDGE,
    BOTTOM_EDGE,
    CENTER_MOVE
}

@Composable
fun ImageCropperDialog(
    title: String,
    sourceBitmap: Bitmap,
    initialAspectPreset: CropAspectPreset = CropAspectPreset.FREE,
    maxOutputDimension: Int = 560,
    onDismiss: () -> Unit,
    onCropConfirmed: (String) -> Unit
) {
    var workingBitmap by remember(sourceBitmap) { mutableStateOf(sourceBitmap) }
    var selectedPreset by remember(initialAspectPreset) { mutableStateOf(initialAspectPreset) }

    // Normalized crop coordinates [0f..1f] relative to workingBitmap
    var cropLeft by remember { mutableFloatStateOf(0.06f) }
    var cropTop by remember { mutableFloatStateOf(0.06f) }
    var cropRight by remember { mutableFloatStateOf(0.94f) }
    var cropBottom by remember { mutableFloatStateOf(0.94f) }

    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    var displayedImageRect by remember { mutableStateOf(Rect.Zero) }

    fun applyAspectPreset(preset: CropAspectPreset, bmp: Bitmap) {
        val ratio = preset.targetRatio
        if (ratio == null) {
            cropLeft = 0.06f
            cropTop = 0.06f
            cropRight = 0.94f
            cropBottom = 0.94f
            return
        }
        val imgW = bmp.width.coerceAtLeast(1).toFloat()
        val imgH = bmp.height.coerceAtLeast(1).toFloat()
        val imgAspect = imgW / imgH

        // Desired box in normalized coords so that (normW * imgW) / (normH * imgH) == ratio
        // => normW / normH == ratio / imgAspect
        val normRatio = ratio / imgAspect
        val maxFraction = 0.88f
        val (normW, normH) = if (normRatio >= 1f) {
            val w = maxFraction
            val h = (w / normRatio).coerceIn(0.12f, maxFraction)
            val adjustedW = (h * normRatio).coerceIn(0.12f, maxFraction)
            adjustedW to h
        } else {
            val h = maxFraction
            val w = (h * normRatio).coerceIn(0.12f, maxFraction)
            val adjustedH = (w / normRatio).coerceIn(0.12f, maxFraction)
            w to adjustedH
        }
        cropLeft = ((1f - normW) / 2f).coerceIn(0f, 0.9f)
        cropTop = ((1f - normH) / 2f).coerceIn(0f, 0.9f)
        cropRight = (cropLeft + normW).coerceIn(cropLeft + 0.1f, 1f)
        cropBottom = (cropTop + normH).coerceIn(cropTop + 0.1f, 1f)
    }

    LaunchedEffect(workingBitmap, selectedPreset) {
        applyAspectPreset(selectedPreset, workingBitmap)
    }

    val croppedWidthPx = ((cropRight - cropLeft) * workingBitmap.width).roundToInt().coerceAtLeast(1)
    val croppedHeightPx = ((cropBottom - cropTop) * workingBitmap.height).roundToInt().coerceAtLeast(1)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            val canvasHeight = (maxHeight * 0.42f).coerceIn(170.dp, 310.dp)

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("image_cropper_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Crop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Crop $title",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Drag corners, edges, or center box • ${croppedWidthPx}×${croppedHeightPx} px",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel Crop")
                        }
                    }

                    // Aspect Ratio Presets & Rotate / Reset Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CropAspectPreset.entries.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            FilterChip(
                                selected = isSelected,
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    selectedPreset = preset
                                    applyAspectPreset(preset, workingBitmap)
                                },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("crop_preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    // Interactive Cropper Viewport Canvas
                    val composeBitmap = remember(workingBitmap) { workingBitmap.asImageBitmap() }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(canvasHeight)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0B1120))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .pointerInput(workingBitmap, selectedPreset) {
                                val minSpan = 0.10f
                                val hitRadius = 28.dp.toPx()
                                detectDragGestures(
                                    onDragStart = { touchPos ->
                                        val rect = displayedImageRect
                                        if (rect.width <= 1f || rect.height <= 1f) return@detectDragGestures

                                        val cL = rect.left + cropLeft * rect.width
                                        val cT = rect.top + cropTop * rect.height
                                        val cR = rect.left + cropRight * rect.width
                                        val cB = rect.top + cropBottom * rect.height

                                    activeHandle = when {
                                        hypot(touchPos.x - cL, touchPos.y - cT) <= hitRadius -> CropDragHandle.TOP_LEFT
                                        hypot(touchPos.x - cR, touchPos.y - cT) <= hitRadius -> CropDragHandle.TOP_RIGHT
                                        hypot(touchPos.x - cL, touchPos.y - cB) <= hitRadius -> CropDragHandle.BOTTOM_LEFT
                                        hypot(touchPos.x - cR, touchPos.y - cB) <= hitRadius -> CropDragHandle.BOTTOM_RIGHT
                                        abs(touchPos.x - cL) <= hitRadius && touchPos.y in cT..cB -> CropDragHandle.LEFT_EDGE
                                        abs(touchPos.x - cR) <= hitRadius && touchPos.y in cT..cB -> CropDragHandle.RIGHT_EDGE
                                        abs(touchPos.y - cT) <= hitRadius && touchPos.x in cL..cR -> CropDragHandle.TOP_EDGE
                                        abs(touchPos.y - cB) <= hitRadius && touchPos.x in cL..cR -> CropDragHandle.BOTTOM_EDGE
                                        touchPos.x in cL..cR && touchPos.y in cT..cB -> CropDragHandle.CENTER_MOVE
                                        else -> CropDragHandle.CENTER_MOVE
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val rect = displayedImageRect
                                    if (rect.width <= 1f || rect.height <= 1f) return@detectDragGestures

                                    val dx = dragAmount.x / rect.width
                                    val dy = dragAmount.y / rect.height

                                    when (activeHandle) {
                                        CropDragHandle.CENTER_MOVE -> {
                                            val w = cropRight - cropLeft
                                            val h = cropBottom - cropTop
                                            val newL = (cropLeft + dx).coerceIn(0f, 1f - w)
                                            val newT = (cropTop + dy).coerceIn(0f, 1f - h)
                                            cropLeft = newL
                                            cropRight = newL + w
                                            cropTop = newT
                                            cropBottom = newT + h
                                        }
                                        CropDragHandle.TOP_LEFT -> {
                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                        }
                                        CropDragHandle.TOP_RIGHT -> {
                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                        }
                                        CropDragHandle.BOTTOM_LEFT -> {
                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                        }
                                        CropDragHandle.BOTTOM_RIGHT -> {
                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                        }
                                        CropDragHandle.LEFT_EDGE -> {
                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                        }
                                        CropDragHandle.RIGHT_EDGE -> {
                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                        }
                                        CropDragHandle.TOP_EDGE -> {
                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                        }
                                        CropDragHandle.BOTTOM_EDGE -> {
                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                        }
                                        CropDragHandle.NONE -> Unit
                                    }
                                },
                                onDragEnd = {
                                    activeHandle = CropDragHandle.NONE
                                }
                            )
                        }
                        .testTag("crop_canvas_viewport")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pad = 20.dp.toPx()
                        val availW = (size.width - pad * 2).coerceAtLeast(1f)
                        val availH = (size.height - pad * 2).coerceAtLeast(1f)

                        val bmpW = composeBitmap.width.coerceAtLeast(1).toFloat()
                        val bmpH = composeBitmap.height.coerceAtLeast(1).toFloat()
                        val scale = minOf(availW / bmpW, availH / bmpH)
                        val drawW = bmpW * scale
                        val drawH = bmpH * scale
                        val drawL = (size.width - drawW) / 2f
                        val drawT = (size.height - drawH) / 2f

                        val imgRect = Rect(drawL, drawT, drawL + drawW, drawT + drawH)
                        displayedImageRect = imgRect

                        // Draw the source image fitted inside viewport
                        drawImage(
                            image = composeBitmap,
                            dstOffset = IntOffset(drawL.roundToInt(), drawT.roundToInt()),
                            dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt())
                        )

                        // Compute crop box in canvas coordinates
                        val cL = drawL + cropLeft * drawW
                        val cT = drawT + cropTop * drawH
                        val cR = drawL + cropRight * drawW
                        val cB = drawT + cropBottom * drawH
                        val cW = (cR - cL).coerceAtLeast(1f)
                        val cH = (cB - cT).coerceAtLeast(1f)

                        // Darkened overlay outside the crop window
                        val holePath = Path().apply {
                            addRect(Rect(cL, cT, cR, cB))
                        }
                        clipPath(holePath, clipOp = ClipOp.Difference) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.62f),
                                topLeft = Offset(drawL, drawT),
                                size = Size(drawW, drawH)
                            )
                        }

                        // Rule-of-thirds guide lines inside crop box
                        val gridColor = Color.White.copy(alpha = 0.38f)
                        for (i in 1..2) {
                            val gx = cL + (cW * i / 3f)
                            val gy = cT + (cH * i / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(gx, cT),
                                end = Offset(gx, cB),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = gridColor,
                                start = Offset(cL, gy),
                                end = Offset(cR, gy),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Crop box border
                        drawRect(
                            color = EmeraldTeal500,
                            topLeft = Offset(cL, cT),
                            size = Size(cW, cH),
                            style = Stroke(width = 2.2.dp.toPx())
                        )

                        // 4 Corner handles + 4 Mid-edge pill markers
                        val handleRadius = 7.dp.toPx()
                        val corners = listOf(
                            Offset(cL, cT),
                            Offset(cR, cT),
                            Offset(cL, cB),
                            Offset(cR, cB)
                        )
                        corners.forEach { pt ->
                            drawCircle(
                                color = Color.White,
                                radius = handleRadius + 2.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = EmeraldTeal600,
                                radius = handleRadius,
                                center = pt
                            )
                        }

                        val edgeMidpoints = listOf(
                            Offset((cL + cR) / 2f, cT),
                            Offset((cL + cR) / 2f, cB),
                            Offset(cL, (cT + cB) / 2f),
                            Offset(cR, (cT + cB) / 2f)
                        )
                        edgeMidpoints.forEach { pt ->
                            drawCircle(
                                color = Color.White,
                                radius = 4.5.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                // Quick Transform Toolbar: Rotate 90°, Reset Crop, Full Frame
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                workingBitmap = ImageBrandingHelper.rotateBitmap(workingBitmap, 90f)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("crop_rotate_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.RotateRight,
                                contentDescription = "Rotate 90°",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Rotate 90°", style = MaterialTheme.typography.labelLarge)
                        }

                        TextButton(
                            onClick = {
                                selectedPreset = CropAspectPreset.FREE
                                cropLeft = 0.0f
                                cropTop = 0.0f
                                cropRight = 1.0f
                                cropBottom = 1.0f
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("crop_full_frame_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Select Full Image",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Full Image", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val encodedFull = ImageBrandingHelper.bitmapToCompactBase64(
                                workingBitmap,
                                maxOutputDimension
                            )
                            onCropConfirmed(encodedFull)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("skip_crop_use_full_button")
                    ) {
                        Text("Use Uncropped", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            val croppedBmp = ImageBrandingHelper.cropNormalizedBitmap(
                                source = workingBitmap,
                                normLeft = cropLeft,
                                normTop = cropTop,
                                normRight = cropRight,
                                normBottom = cropBottom
                            )
                            val encodedCropped = ImageBrandingHelper.bitmapToCompactBase64(
                                croppedBmp,
                                maxOutputDimension
                            )
                            onCropConfirmed(encodedCropped)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_crop_apply_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Crop & Apply", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        }
    }
}
