package com.fooddash.app.screens.admin.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.viewmodel.SalesTrendPoint
import com.fooddash.app.viewmodel.SalesTrendState
import java.util.Locale

@Composable
fun SalesChart(
    state: SalesTrendState,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Card Title + Range Subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sales Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.currentRangeLabel} vs ${state.previousRangeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Legend
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Current Period Legend Indicator
                    Box(
                        modifier = Modifier
                            .size(12.dp, 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = state.currentRangeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Previous Period Legend Indicator
                    Box(
                        modifier = Modifier
                            .size(12.dp, 2.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = state.previousRangeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chart Canvas Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                } else if (state.points.isEmpty()) {
                    Text(
                        text = "No sales data available for this range",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                } else {
                    DualLineChartCanvas(
                        points = state.points,
                        currentLabel = state.currentRangeLabel,
                        previousLabel = state.previousRangeLabel
                    )
                }
            }
        }
    }
}

@Composable
private fun DualLineChartCanvas(
    points: List<SalesTrendPoint>,
    currentLabel: String,
    previousLabel: String
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val gradientBottom = primaryColor.copy(alpha = 0.0f)
    val gradientTop = primaryColor.copy(alpha = 0.25f)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points) {
                    detectTapGestures(
                        onTap = { offset ->
                            val width = size.width.toFloat()
                            val stepX = width / (points.size - 1).coerceAtLeast(1)
                            val index = ((offset.x + stepX / 2) / stepX)
                                .toInt()
                                .coerceIn(0, points.size - 1)
                            selectedIndex = if (selectedIndex == index) null else index
                        }
                    )
                }
        ) {
            val width = size.width
            val height = size.height
            val labelPaddingY = 32f
            val chartHeight = height - labelPaddingY

            // Calculate Max Value across both current and previous points
            val maxValue = points.maxOf { maxOf(it.current, it.previous) }.let {
                if (it <= 0) 100.0 else it * 1.15 // 15% head room
            }.toFloat()

            val stepX = width / (points.size - 1).coerceAtLeast(1)

            // Horizontal Gridlines (0%, 50%, 100%)
            listOf(0f, chartHeight / 2f, chartHeight).forEach { yPos ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, yPos),
                    end = Offset(width, yPos),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }

            // Compute Coordinates
            val currentCoordinates = points.mapIndexed { index, point ->
                val x = index * stepX
                val y = chartHeight - ((point.current.toFloat() / maxValue) * chartHeight)
                Offset(x, y)
            }

            val previousCoordinates = points.mapIndexed { index, point ->
                val x = index * stepX
                val y = chartHeight - ((point.previous.toFloat() / maxValue) * chartHeight)
                Offset(x, y)
            }

            // 1. Draw Previous Period Curve (Thinner, Dashed/Light)
            val previousPath = Path().apply {
                if (previousCoordinates.isNotEmpty()) {
                    moveTo(previousCoordinates.first().x, previousCoordinates.first().y)
                    for (i in 0 until previousCoordinates.size - 1) {
                        val p1 = previousCoordinates[i]
                        val p2 = previousCoordinates[i + 1]
                        val controlPoint1 = Offset(p1.x + (p2.x - p1.x) / 2f, p1.y)
                        val controlPoint2 = Offset(p1.x + (p2.x - p1.x) / 2f, p2.y)
                        cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p2.x, p2.y)
                    }
                }
            }
            drawPath(
                path = previousPath,
                color = secondaryColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
            )

            // 2. Draw Current Period Gradient Area Fill
            val fillPath = Path().apply {
                if (currentCoordinates.isNotEmpty()) {
                    moveTo(currentCoordinates.first().x, chartHeight)
                    lineTo(currentCoordinates.first().x, currentCoordinates.first().y)
                    for (i in 0 until currentCoordinates.size - 1) {
                        val p1 = currentCoordinates[i]
                        val p2 = currentCoordinates[i + 1]
                        val controlPoint1 = Offset(p1.x + (p2.x - p1.x) / 2f, p1.y)
                        val controlPoint2 = Offset(p1.x + (p2.x - p1.x) / 2f, p2.y)
                        cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p2.x, p2.y)
                    }
                    lineTo(currentCoordinates.last().x, chartHeight)
                    close()
                }
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(gradientTop, gradientBottom),
                    startY = 0f,
                    endY = chartHeight
                )
            )

            // 3. Draw Current Period Curve (Bold Solid)
            val currentPath = Path().apply {
                if (currentCoordinates.isNotEmpty()) {
                    moveTo(currentCoordinates.first().x, currentCoordinates.first().y)
                    for (i in 0 until currentCoordinates.size - 1) {
                        val p1 = currentCoordinates[i]
                        val p2 = currentCoordinates[i + 1]
                        val controlPoint1 = Offset(p1.x + (p2.x - p1.x) / 2f, p1.y)
                        val controlPoint2 = Offset(p1.x + (p2.x - p1.x) / 2f, p2.y)
                        cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p2.x, p2.y)
                    }
                }
            }
            drawPath(
                path = currentPath,
                color = primaryColor,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // 4. Draw Selected Indicator Guide Line and Points
            selectedIndex?.let { index ->
                val currentOffset = currentCoordinates[index]
                val previousOffset = previousCoordinates[index]

                // Vertical Selection Line
                drawLine(
                    color = primaryColor.copy(alpha = 0.5f),
                    start = Offset(currentOffset.x, 0f),
                    end = Offset(currentOffset.x, chartHeight),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )

                // Previous Point Highlight
                drawCircle(
                    color = secondaryColor,
                    radius = 4.dp.toPx(),
                    center = previousOffset
                )

                // Current Point Highlight
                drawCircle(
                    color = primaryColor,
                    radius = 6.dp.toPx(),
                    center = currentOffset
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = currentOffset
                )
            }
        }

        // Tap Tooltip Overlay
        selectedIndex?.let { index ->
            val point = points[index]
            val stepFraction = if (points.size > 1) index.toFloat() / (points.size - 1) else 0.5f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 24.dp),
                contentAlignment = when {
                    stepFraction < 0.25f -> Alignment.TopStart
                    stepFraction > 0.75f -> Alignment.TopEnd
                    else -> Alignment.TopCenter
                }
            ) {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    SurfaceTooltip(
                        label = point.label,
                        currentLabel = currentLabel,
                        currentAmount = point.current,
                        previousLabel = previousLabel,
                        previousAmount = point.previous
                    )
                }
            }
        }

        // X-Axis Text Labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { point ->
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SurfaceTooltip(
    label: String,
    currentLabel: String,
    currentAmount: Double,
    previousLabel: String,
    previousAmount: Double
) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.95f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.inverseOnSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$currentLabel: ₱${String.format(Locale.US, "%.2f", currentAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$previousLabel: ₱${String.format(Locale.US, "%.2f", previousAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }
    }
}