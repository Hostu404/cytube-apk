package com.cytube.mobile.ui.channel

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/**
 * Draws what's in it through [matrix], a 4x5 colour matrix: a channel's CSS
 * turning its chat black and white, say (see ChatFilters). Nothing for null.
 *
 * Everything in it, animated emotes too, is drawn into a layer of its own
 * that goes onto the screen through the filter, which costs a little for
 * every frame drawn, so it's only there while a channel's CSS asks for it.
 */
internal fun Modifier.colorMatrixLayer(matrix: List<Float>?): Modifier =
    if (matrix == null || matrix.size != 20) this
    else this.drawWithCache {
        val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix.toFloatArray())) }
        val bounds = Rect(Offset.Zero, size)
        onDrawWithContent {
            drawIntoCanvas { it.saveLayer(bounds, paint) }
            drawContent()
            drawIntoCanvas { it.restore() }
        }
    }
