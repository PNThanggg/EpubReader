package com.dev.epubr_eader.ui.component.ink

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

private const val GRAIN_TILE = 240

/** White noise tile whose alpha carries the grain; tinted with the grain colour when drawn. Built once. */
private val grainTile: ImageBitmap by lazy {
    val random = Random(7)
    val pixels = IntArray(GRAIN_TILE * GRAIN_TILE) {
        val alpha = (random.nextDouble().pow(1.6) * 255).roundToInt()
        (alpha shl 24) or 0xFFFFFF
    }
    Bitmap.createBitmap(pixels, GRAIN_TILE, GRAIN_TILE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private val grainBrush: ShaderBrush by lazy {
    ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
}

/** Paper colour with a fine fibre grain on top. */
@Composable
fun PaperBackground(
    modifier: Modifier = Modifier,
    color: Color = Ink.colors.paper,
    grain: Color = Ink.colors.grain,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .background(color)
            .drawBehind {
                drawRect(
                    brush = grainBrush,
                    colorFilter = ColorFilter.tint(grain, BlendMode.SrcIn),
                )
            },
        content = content,
    )
}

@Preview(showBackground = true, name = "Paper – Ngày")
@Composable
private fun PaperDayPreview() {
    InkTheme(night = false) {
        PaperBackground(
            modifier = Modifier.size(200.dp),
        ) {}
    }
}

@Preview(showBackground = true, name = "Paper – Đêm")
@Composable
private fun PaperNightPreview() {
    InkTheme(night = true) {
        PaperBackground(
            modifier = Modifier.size(200.dp),
        ) {}
    }
}
