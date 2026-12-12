package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeCategory
import com.example.data.model.FeeRecord
import com.example.data.model.RequirementRecord
import com.example.data.model.RequirementStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusLate
import com.example.ui.theme.StatusPresent
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AttendanceInsightsCard(
    records: List<AttendanceRecord>,
    modifier: Modifier = Modifier
) {
    val presentCount = records.count { it.statusEnum() == AttendanceStatus.PRESENT }
    val lateCount = records.count { it.statusEnum() == AttendanceStatus.LATE }
    val excusedCount = records.count { it.statusEnum() == AttendanceStatus.EXCUSED }
    val absentCount = records.count { it.statusEnum() == AttendanceStatus.ABSENT }
    val total = records.size
    val ratePercent = if (total == 0) 0 else (((presentCount + lateCount).toFloat() / total) * 100).roundToInt()

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Attendance Insights",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(112.dp)) {
                        val strokeWidth = 14.dp.toPx()
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        if (total > 0) {
                            val slices = listOf(
                                presentCount to StatusPresent,
                                lateCount to StatusLate,
                                excusedCount to StatusExcused,
                                absentCount to StatusAbsent
                            ).filter { it.first > 0 }

                            var startAngle = -90f
                            slices.forEach { (count, color) ->
                                val sweep = (count.toFloat() / total.toFloat()) * 360f
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                startAngle += sweep
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (total == 0) "--" else "$ratePercent%",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Present",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendStatRow("Present", presentCount, StatusPresent)
                    LegendStatRow("Late", lateCount, StatusLate)
                    LegendStatRow("Excused", excusedCount, StatusExcused)
                    LegendStatRow("Absent", absentCount, StatusAbsent)
                }
            }
        }
    }
}

@Composable
fun FeeAnalyticsCard(
    fees: List<FeeRecord>,
    modifier: Modifier = Modifier
) {
    val currency = NumberFormat.getCurrencyInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }
    val totalBilled = fees.sumOf { it.totalAmount }
    val totalCollected = fees.sumOf { it.paidAmount }
    val totalPending = (totalBilled - totalCollected).coerceAtLeast(0.0)
    val collectionRatio = if (totalBilled > 0.0) (totalCollected / totalBilled).toFloat().coerceIn(0f, 1f) else 0f

    val categoryTotals = FeeCategory.entries.mapNotNull { cat ->
        val catFees = fees.filter { it.categoryEnum() == cat }
        if (catFees.isEmpty()) null
        else Triple(
            cat.label,
            catFees.sumOf { it.paidAmount }.toFloat(),
            catFees.sumOf { it.totalAmount }.toFloat()
        )
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fee Collection Graph",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(collectionRatio * 100).roundToInt()}% collected",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = StatusPresent
                )
            }

            // Overall Progress Bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    size = size
                )
                if (collectionRatio > 0f) {
                    drawRoundRect(
                        color = StatusPresent,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        size = Size(width = size.width * collectionRatio, height = size.height)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = currency.format(totalCollected),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = StatusPresent
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Pending Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = currency.format(totalPending),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = secondaryColor
                    )
                }
            }

            if (categoryTotals.isNotEmpty()) {
                val maxCatAmount = categoryTotals.maxOf { it.third }.coerceAtLeast(1f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryTotals.take(4).forEach { (label, paid, billed) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${currency.format(paid)} / ${currency.format(billed)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            ) {
                                val totalFraction = (billed / maxCatAmount).coerceIn(0f, 1f)
                                val paidFraction = (paid / maxCatAmount).coerceIn(0f, 1f)
                                drawRoundRect(
                                    color = trackColor,
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                    size = size
                                )
                                if (totalFraction > 0f) {
                                    drawRoundRect(
                                        color = secondaryColor.copy(alpha = 0.35f),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        size = Size(size.width * totalFraction, size.height)
                                    )
                                }
                                if (paidFraction > 0f) {
                                    drawRoundRect(
                                        color = primaryColor,
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        size = Size(size.width * paidFraction, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RequirementsReadinessCard(
    requirements: List<RequirementRecord>,
    modifier: Modifier = Modifier
) {
    val fulfilled = requirements.count { it.statusEnum() == RequirementStatus.FULFILLED }
    val inProgress = requirements.count { it.statusEnum() == RequirementStatus.IN_PROGRESS }
    val pending = requirements.count { it.statusEnum() == RequirementStatus.PENDING }
    val totalNeeded = requirements.sumOf { it.quantityNeeded }.coerceAtLeast(0L)
    val totalReady = requirements.sumOf { it.quantityFulfilled.coerceAtMost(it.quantityNeeded) }
    val readiness = if (totalNeeded > 0L) (totalReady.toFloat() / totalNeeded.toFloat()).coerceIn(0f, 1f) else 0f
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "School Requirements Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(readiness * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    size = size
                )
                val totalCount = requirements.size.coerceAtLeast(1).toFloat()
                var offsetX = 0f
                val segments = listOf(
                    fulfilled to StatusPresent,
                    inProgress to StatusLate,
                    pending to StatusAbsent
                )
                segments.forEach { (count, color) ->
                    if (count > 0 && requirements.isNotEmpty()) {
                        val w = (count.toFloat() / totalCount) * size.width
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(offsetX, 0f),
                            size = Size(width = (w - 2.dp.toPx()).coerceAtLeast(4f), height = size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        offsetX += w
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactDotLabel("Fulfilled: $fulfilled", StatusPresent)
                CompactDotLabel("In Progress: $inProgress", StatusLate)
                CompactDotLabel("Pending: $pending", StatusAbsent)
            }
        }
    }
}

@Composable
private fun LegendStatRow(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CompactDotLabel(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
