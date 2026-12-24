package com.hussainn7.equilibrium.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Line icons cut like the lettering: even strokes, round ends. */
enum class IconKind(val width: Int, val height: Int, val stroke: Float, val data: String) {
    TODAY(
        26, 24, 1.7f,
        "M4 6.6Q13 4.6 22 6.6Q24 6.8 24 8.5V15.5Q24 17.2 22 17.4Q13 19.4 4 17.4Q2 17.2 2 15.5V8.5Q2 6.8 4 6.6Z" +
            "M9 3.5V20.5M17 3.5V20.5M11.8 12a1.2 1 0 1 0 2.4 0a1.2 1 0 1 0 -2.4 0Z",
    ),
    TRENDS(26, 24, 1.8f, "M3 20V16M8 20V13M13 20V15M18 20V10M23 20V5"),
    BODY(26, 24, 1.7f, "M9.2 7a3.8 3.8 0 1 0 7.6 0a3.8 3.8 0 1 0 -7.6 0ZM4.5 20.5C5.1 15.9 8.5 13.5 13 13.5S20.9 15.9 21.5 20.5"),
    SETTINGS(
        24, 24, 1.7f,
        "M3 7H12M18 7H21M3 17H6M12 17H21M12.4 7a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0ZM6.4 17a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z",
    ),
    DOWN(12, 8, 1.8f, "M2 2L6 6L10 2"),
    RIGHT(9, 15, 1.8f, "M1.5 1.5L7.5 7.5L1.5 13.5"),
    BACK(12, 19, 2f, "M10 2L2.5 9.5L10 17"),
    CLOSE(24, 24, 1.8f, "M6 6L18 18M18 6L6 18"),
    CHECK(24, 24, 1.8f, "M5 12.5L10 17.5L19.5 7"),
    PLUS(24, 24, 1.8f, "M12 5V19M5 12H19"),
    ASK(
        24, 24, 1.7f,
        "M5 4.5H19Q21 4.5 21 6.5V14.5Q21 16.5 19 16.5H11.5L7 20.5V16.5H5Q3 16.5 3 14.5V6.5Q3 4.5 5 4.5Z",
    ),

    /** At the end of a row that can be dragged. */
    HANDLE(20, 14, 1.8f, "M1 2H19M1 7H19M1 12H19"),
    /** Leads out of the app. */
    OUT(14, 14, 1.8f, "M2 12L12 2M4.5 2H12V9.5"),

    /** Sends a question. */
    UP(16, 18, 2.2f, "M8 17V1.5M1.5 8L8 1.5L14.5 8"),
    SHARE(24, 24, 1.7f, "M12 14.5V3.5M8 7L12 3.2L16 7M8 10.5H5V20.5H19V10.5H16"),
}

/** An icon at its own size. Put the label on the button around it. */
@Composable
fun Icon(kind: IconKind, modifier: Modifier = Modifier, color: Color = palette.ink, scale: Float = 1f) {
    val path = remember(kind) { icon(kind.data) }
    Canvas(modifier.size((kind.width * scale).dp, (kind.height * scale).dp)) {
        inDp { _, _ ->
            drawContext.transform.scale(scale, scale, Offset.Zero)
            drawPath(path, color, style = Stroke(kind.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun icon(data: String): Path = PathParser().parsePathString(data).toPath()
