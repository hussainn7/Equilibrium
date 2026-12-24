package com.hussainn7.equilibrium.ui.trends

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.hussainn7.equilibrium.ui.design.Centers
import com.hussainn7.equilibrium.ui.design.EngravedRule
import com.hussainn7.equilibrium.ui.design.LargestText
import com.hussainn7.equilibrium.ui.design.Role
import com.hussainn7.equilibrium.ui.design.Text
import com.hussainn7.equilibrium.ui.design.margin
import com.hussainn7.equilibrium.ui.design.palette
import com.hussainn7.equilibrium.ui.design.rememberCenters
import com.hussainn7.equilibrium.ui.shell.page
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role as SemanticsRole

private val fade = 44.dp

/** The values to look at, engraved along the top. A tick slides under the open one. */
@Composable
fun MetricStrip(selected: TrendMetric, onSelect: (TrendMetric) -> Unit) {
    val colors = palette
    val scroll = rememberScrollState()
    val centers = rememberCenters(TrendMetric.entries.size)
    val position by animateFloatAsState(selected.ordinal.toFloat(), tween(260), label = "metric")
    val start = with(LocalDensity.current) { margin.toPx() }
    LaunchedEffect(selected) {
        val center = centers.at(selected.ordinal.toFloat()) ?: return@LaunchedEffect
        scroll.animateScrollTo((start + center - scroll.viewportSize / 2f).roundToInt(), tween(260))
    }

    Column(Modifier.statusBarsPadding().page()) {
        LargestText(1.5f) {
            Row(
                Modifier.fadedEdges().horizontalScroll(scroll).padding(start = margin, end = fade).selectableGroup().drawBehind {
                    val x = centers.at(position) ?: return@drawBehind
                    drawRect(colors.ink, Offset(x - 1.2.dp.toPx(), size.height - 12.dp.toPx()), Size(2.4.dp.toPx(), 9.dp.toPx()))
                },
                Arrangement.spacedBy(22.dp),
            ) {
                for (metric in TrendMetric.entries) Name(metric, metric == selected, centers) { onSelect(metric) }
            }
        }
        EngravedRule()
    }
}

@Composable
private fun Name(metric: TrendMetric, isOn: Boolean, centers: Centers, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier.selectable(isOn, remember { MutableInteractionSource() }, indication = null, role = SemanticsRole.Tab) {
            if (!isOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        }.onPlaced { centers[metric.ordinal] = it.positionInParent().x + it.size.width / 2f }
            .defaultMinSize(minHeight = 48.dp).padding(top = 10.dp, bottom = 16.dp),
        Alignment.Center,
    ) {
        // The bold name keeps its room, so nothing shifts when another one opens.
        Text(metric.label, Role.ROW, Modifier.alpha(0f).clearAndSetSemantics {}, weight = 650, maxLines = 1)
        Text(metric.label, Role.ROW, color = if (isOn) palette.ink else palette.ink2, weight = if (isOn) 650 else 500, maxLines = 1)
    }
}

/** Names run out at the edge, so it shows that there are more. */
private fun Modifier.fadedEdges(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val left = (margin - 4.dp).toPx()
        val right = size.width - fade.toPx()
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, left), size = Size(left, size.height),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), right, size.width), Offset(right, 0f),
            Size(size.width - right, size.height), blendMode = BlendMode.DstIn,
        )
    }
