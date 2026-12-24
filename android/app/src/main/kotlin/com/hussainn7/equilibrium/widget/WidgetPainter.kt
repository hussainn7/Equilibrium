package com.hussainn7.equilibrium.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Icon
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.hussainn7.equilibrium.MainActivity
import com.hussainn7.equilibrium.R
import com.hussainn7.equilibrium.ui.design.Palette
import com.hussainn7.equilibrium.ui.design.inDp
import com.hussainn7.equilibrium.widget.face.Board
import com.hussainn7.equilibrium.widget.face.Face
import com.hussainn7.equilibrium.widget.face.Pen
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import android.graphics.Canvas as AndroidCanvas

/**
 * Draws widgets with the drawings of the app. Launchers can't load our typeface, so a widget is
 * a picture with exactly the pixels it gets, once for light and once for dark.
 *
 * Pictures travel as PNG data. Unlike bitmaps they don't count against the memory a widget may
 * use, however large it is and however many sizes the launcher asks for.
 */
class WidgetPainter(private val context: Context, private val reading: Reading) {
    private val density = context.resources.displayMetrics.density
    private val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.5f)
    private val measurer = TextMeasurer(fonts(context), Density(density), LayoutDirection.Ltr)

    /** @param sizes in dp, one for each place the launcher may show the widget in. */
    fun views(kind: WidgetKind, sizes: List<SizeF>): RemoteViews {
        val views = sizes.associateWith { views(kind, it) }
        return when {
            views.size == 1 -> views.values.first()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(views)
            else -> RemoteViews(views.getValue(sizes.maxBy { it.width }), views.getValue(sizes.minBy { it.width }))
        }
    }

    private fun views(kind: WidgetKind, size: SizeF): RemoteViews {
        val face = kind.face(reading, size)
        val views = RemoteViews(context.packageName, if (face.hasValues) R.layout.widget_with_values else R.layout.widget)
        val day = icon(face, size, Palette.Light)
        val night = icon(face, size, Palette.Dark)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setIcon(R.id.widget_day, "setImageIcon", day, night)
            views.setViewVisibility(R.id.widget_day, View.VISIBLE)
            views.setViewVisibility(R.id.widget_night, View.GONE)
        } else {
            views.setImageViewIcon(R.id.widget_day, day)
            views.setImageViewIcon(R.id.widget_night, night)
        }
        if (face.hasValues) {
            views.leadsTo(R.id.widget_top, kind.link, kind.spoken(reading))
            views.leadsTo(R.id.widget_recovery, "recovery", reading.spokenRecovery)
            views.leadsTo(R.id.widget_sleep, "sleep", reading.spokenSleep)
            views.leadsTo(R.id.widget_load, "balance", reading.spokenLoad)
        } else {
            views.leadsTo(android.R.id.background, kind.link, kind.spoken(reading))
        }
        return views
    }

    private fun RemoteViews.leadsTo(area: Int, link: String, spoken: String) {
        val intent = Intent(Intent.ACTION_VIEW, "equilibrium://$link".toUri(), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        setOnClickPendingIntent(area, PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        setContentDescription(area, spoken)
    }

    private fun icon(face: Face, size: SizeF, palette: Palette): Icon {
        val bitmap = picture(face, size, palette)
        val data = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        bitmap.recycle()
        return Icon.createWithData(data, 0, data.size)
    }

    fun picture(face: Face, size: SizeF, palette: Palette): Bitmap {
        val bitmap = createBitmap((size.width * density).roundToInt().coerceAtLeast(1), (size.height * density).roundToInt().coerceAtLeast(1))
        // Zoom is part of the density, so that lines still end on whole pixels.
        val zoomed = Density(density * face.zoom(size.width, size.height), fontScale)
        CanvasDrawScope().draw(
            zoomed, LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
        ) {
            inDp { width, height -> face.draw(Board(this, width, height, palette, Pen(measurer, zoomed))) }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) bitmap.roundCorners()
        return bitmap
    }

    /** From Android 12 the launcher cuts the corners itself. */
    private fun Bitmap.roundCorners() {
        val radius = context.resources.getDimension(R.dimen.widget_radius)
        val outside = Path().apply {
            fillType = Path.FillType.INVERSE_WINDING
            addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW)
        }
        val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        AndroidCanvas(this).drawPath(outside, eraser)
    }

    private companion object {
        /** Loading the typeface takes longer than drawing a widget. */
        @Volatile
        private var resolver: FontFamily.Resolver? = null

        fun fonts(context: Context): FontFamily.Resolver =
            resolver ?: createFontFamilyResolver(context.applicationContext).also { resolver = it }
    }
}
