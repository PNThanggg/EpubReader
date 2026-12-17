package com.dev.epubr_eader.ui.component.ink

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import androidx.core.graphics.withTranslation
import androidx.core.graphics.withRotation

/** Thiên tự văn: 48 characters, one ring of runes. */
private const val RUNES =
    "天地玄黃宇宙洪荒日月盈昃辰宿列張寒來暑往秋收冬藏閏餘成歲律呂調陽雲騰致雨露結為霜金生麗水玉出崑岡"

/** Trigram lines from inside out (true = solid), placed at an angle from the top. */
private val TRIGRAMS = listOf(
    0f to listOf(true, true, true),
    45f to listOf(false, true, true),
    90f to listOf(false, true, false),
    135f to listOf(false, false, true),
    180f to listOf(false, false, false),
    225f to listOf(true, false, false),
    270f to listOf(true, false, true),
    315f to listOf(true, true, false),
)

private const val VIEW = 600f
private const val HALF = VIEW / 2
private const val CYCLE_SECONDS = 720

/**
 * Decorative formation: rune ring, bagua and taiji core, rotating 240 s / 180 s (reverse) / 120 s.
 * Never takes touches, never read by accessibility, frozen when system animations are off.
 */
@Composable
fun FormationArray(
    modifier: Modifier = Modifier,
    color: Color = Ink.colors.formation,
    glow: Boolean = Ink.colors.isNight,
) {
    val paper = Ink.colors.paper
    val context = LocalContext.current
    val animationsOff = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
    val seconds: State<Float> = if (animationsOff) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "formation").animateFloat(
            initialValue = 0f,
            targetValue = CYCLE_SECONDS.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = CYCLE_SECONDS * 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "seconds",
        )
    }
    val layers =
        remember(color, paper, glow) { FormationLayers(color.toArgb(), paper.toArgb(), glow) }
    Box(
        modifier = modifier.clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier.fillMaxSize(),
        ) {
            val side = min(size.width, size.height) * 0.95f
            val t = seconds.value
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                c.withTranslation(size.width / 2, size.height / 2) {
                    scale(side / VIEW, side / VIEW)
                    layers.draw(this, t / 240f * 360f, layers.outer)
                    layers.draw(this, -t / 180f * 360f, layers.bagua)
                    layers.draw(this, t / 120f * 360f, layers.core)
                }
            }
        }
    }
}

/** The three layers, each recorded once into a [Picture] whose origin is the formation center + [HALF]. */
private class FormationLayers(color: Int, private val paper: Int, glow: Boolean) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        if (glow) maskFilter = BlurMaskFilter(2f, BlurMaskFilter.Blur.SOLID)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
        if (glow) maskFilter = BlurMaskFilter(2f, BlurMaskFilter.Blur.SOLID)
    }

    val outer: Picture = record(::drawOuter)
    val bagua: Picture = record(::drawBagua)
    val core: Picture = record(::drawCore)

    fun draw(canvas: Canvas, degrees: Float, layer: Picture) {
        canvas.withRotation(degrees) {
            translate(-HALF, -HALF)
            drawPicture(layer)
        }
    }

    private fun record(block: (Canvas) -> Unit): Picture = Picture().also { p ->
        val c = p.beginRecording(VIEW.toInt(), VIEW.toInt())
        c.translate(HALF, HALF)
        block(c)
        p.endRecording()
    }

    private fun polarX(r: Float, deg: Float) = r * cos((deg - 90) * PI / 180).toFloat()
    private fun polarY(r: Float, deg: Float) = r * sin((deg - 90) * PI / 180).toFloat()

    private fun line(c: Canvas, r1: Float, r2: Float, deg: Float) =
        c.drawLine(polarX(r1, deg), polarY(r1, deg), polarX(r2, deg), polarY(r2, deg), stroke)

    private fun polygon(r: Float, sides: Int, offset: Float = 0f) = android.graphics.Path().apply {
        for (i in 0 until sides) {
            val deg = offset + i * 360f / sides
            if (i == 0) moveTo(polarX(r, deg), polarY(r, deg)) else lineTo(
                polarX(r, deg), polarY(r, deg)
            )
        }
        close()
    }

    private fun drawOuter(c: Canvas) {
        stroke.strokeWidth = 2.5f
        c.drawCircle(0f, 0f, 288f, stroke)
        stroke.strokeWidth = 1f
        c.drawCircle(0f, 0f, 258f, stroke)
        val text = Paint(fill).apply {
            textSize = 20f
            typeface = Typeface.SERIF
            textAlign = Paint.Align.CENTER
        }
        val baselineShift = -(text.ascent() + text.descent()) / 2
        val runes = RUNES.codePoints().toArray()
        runes.forEachIndexed { i, cp ->
            c.withRotation(i * 360f / runes.size) {
                drawText(String(Character.toChars(cp)), 0f, -264f + baselineShift, text)
            }
        }
        for (i in 0 until 24) {
            c.drawCircle(
                polarX(246f, i * 15f), polarY(246f, i * 15f), if (i % 3 == 0) 4f else 2f, fill
            )
        }
    }

    private fun drawBagua(c: Canvas) {
        stroke.strokeWidth = 1.5f
        c.drawCircle(0f, 0f, 236f, stroke)
        c.drawCircle(0f, 0f, 192f, stroke)
        for (i in 0 until 8) line(c, 192f, 236f, 22.5f + i * 45)
        TRIGRAMS.forEach { (angle, lines) ->
            c.withRotation(angle) {
                translate(0f, -214f)
                lines.forEachIndexed { i, solid ->
                    val y = 11f - i * 11 - 3
                    if (solid) {
                        drawRect(-20f, y, 20f, y + 6, fill)
                    } else {
                        drawRect(-20f, y, -4f, y + 6, fill)
                        drawRect(4f, y, 20f, y + 6, fill)
                    }
                }
            }
        }
    }

    private fun drawCore(c: Canvas) {
        stroke.strokeWidth = 1.5f
        c.drawPath(polygon(180f, 8, 22.5f), stroke)
        c.drawPath(polygon(160f, 4), stroke)
        c.drawPath(polygon(160f, 4, 45f), stroke)
        c.drawCircle(0f, 0f, 120f, stroke)
        c.drawCircle(0f, 0f, 70f, stroke)
        for (i in 0 until 8) line(c, 70f, 120f, i * 45f)
        stroke.strokeWidth = 2f
        c.drawCircle(0f, 0f, 48f, stroke)
        val yin = android.graphics.Path().apply {
            moveTo(0f, -48f)
            arcTo(RectF(-48f, -48f, 48f, 48f), -90f, 180f)
            arcTo(RectF(-24f, 0f, 24f, 48f), 90f, 180f)
            arcTo(RectF(-24f, -48f, 24f, 0f), 90f, -180f)
            close()
        }
        c.drawPath(yin, fill)
        c.drawCircle(0f, -24f, 7f, fill)
        c.drawCircle(0f, 24f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper })
    }
}

@Preview(showBackground = true, name = "Formation – Ngày")
@Composable
private fun FormationDayPreview() {
    InkTheme(night = false) {
        PaperBackground {
            FormationArray(
                modifier = Modifier.size(300.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "Formation – Đêm")
@Composable
private fun FormationNightPreview() {
    InkTheme(night = true) {
        PaperBackground {
            FormationArray(
                modifier = Modifier.size(300.dp),
            )
        }
    }
}
