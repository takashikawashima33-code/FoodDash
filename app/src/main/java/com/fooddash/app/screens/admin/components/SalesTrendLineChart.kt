package com.fooddash.app.screens.admin.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import androidx.compose.material3.MaterialTheme

@Composable
fun SalesTrendLineChart(
    currentData: List<Pair<String, Double>>,
    previousData: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    primaryColor: Color = PrimaryOrange,
    comparisonColor: Color = Color(0xFFB09F95).copy(alpha = 0.6f)
) {
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    if (currentData.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No sales trend data available", fontSize = 12.sp, color = TextMuted)
        }
        return
    }

    // Dynamic maximum value scaling with a 15% headroom buffer to prevent lines from clipping at the top
    val rawMax = (currentData.map { it.second } + previousData.map { it.second }).maxOrNull() ?: 0.0
    val maxVal = if (rawMax <= 0.0) 100.0 else rawMax * 1.15

    Column(modifier = modifier) {
        // --- Tooltip Header Overlay ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            selectedIndex?.let { index ->
                if (index in currentData.indices) {
                    val curr = currentData[index]
                    val prevVal = previousData.getOrNull(index)?.second ?: 0.0
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${curr.first}: ₱${String.format(Locale.US, "%,.0f", curr.second)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor
                        )
                        Text(
                            text = "Prev: ₱${String.format(Locale.US, "%,.0f", prevVal)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Capture before entering Canvas (MaterialTheme can't be read inside drawscope)
        val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

        // --- Styled Vector Line Chart Canvas ---
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(currentData) {
                    detectTapGestures(
                        onTap = { offset ->
                            val pointSpacing = size.width / (currentData.size - 1).coerceAtLeast(1)
                            val index = ((offset.x + pointSpacing / 2) / pointSpacing)
                                .toInt()
                                .coerceIn(0, currentData.size - 1)
                            selectedIndex = if (selectedIndex == index) null else index
                        }
                    )
                }
        ) {
            val width = size.width
            val height = size.height
            val itemCount = currentData.size
            val spacing = if (itemCount > 1) width / (itemCount - 1) else width

            val currentPoints = currentData.mapIndexed { i, pair ->
                val x = i * spacing
                val y = height - ((pair.second / maxVal).coerceIn(0.0, 1.0) * height).toFloat()
                Offset(x, y)
            }

            val previousPoints = previousData.mapIndexed { i, pair ->
                val x = i * spacing
                val y = height - ((pair.second / maxVal).coerceIn(0.0, 1.0) * height).toFloat()
                Offset(x, y)
            }

            // Horizontal Grid Baseline
            drawLine(
                color = gridLineColor,
                start = Offset(0f, height),
                end = Offset(width, height),
                strokeWidth = 1.dp.toPx()
            )

            // Draw Dynamic Comparison Curve (Dashed)
            if (previousPoints.size > 1) {
                val prevPath = Path().apply {
                    moveTo(previousPoints[0].x, previousPoints[0].y)
                    for (i in 0 until previousPoints.size - 1) {
                        val p1 = previousPoints[i]
                        val p2 = previousPoints[i + 1]
                        val cx1 = p1.x + (p2.x - p1.x) / 2
                        val cy1 = p1.y
                        val cx2 = p1.x + (p2.x - p1.x) / 2
                        val cy2 = p2.y
                        cubicTo(cx1, cy1, cx2, cy2, p2.x, p2.y)
                    }
                }
                drawPath(
                    path = prevPath,
                    color = comparisonColor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                )
            }

            // Draw Current Trend Gradient Background Fill & Curve Line
            if (currentPoints.size > 1) {
                val currPath = Path().apply {
                    moveTo(currentPoints[0].x, currentPoints[0].y)
                    for (i in 0 until currentPoints.size - 1) {
                        val p1 = currentPoints[i]
                        val p2 = currentPoints[i + 1]
                        val cx1 = p1.x + (p2.x - p1.x) / 2
                        val cy1 = p1.y
                        val cx2 = p1.x + (p2.x - p1.x) / 2
                        val cy2 = p2.y
                        cubicTo(cx1, cy1, cx2, cy2, p2.x, p2.y)
                    }
                }

                // Gradient Fill below graph line
                val fillPath = Path().apply {
                    addPath(currPath)
                    lineTo(currentPoints.last().x, height)
                    lineTo(currentPoints.first().x, height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.25f), Color.Transparent)
                    )
                )

                drawPath(
                    path = currPath,
                    color = primaryColor,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            // Highlight selected data node
            selectedIndex?.let { idx ->
                if (idx in currentPoints.indices) {
                    val p = currentPoints[idx]
                    drawLine(
                        color = primaryColor.copy(alpha = 0.3f),
                        start = Offset(p.x, 0f),
                        end = Offset(p.x, height),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = 6.dp.toPx(),
                        center = p
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = p
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // --- X-Axis Labels ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            currentData.forEachIndexed { idx, pair ->
                Text(
                    text = pair.first,
                    fontSize = 10.sp,
                    color = if (selectedIndex == idx) primaryColor else TextMuted,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}