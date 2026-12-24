package com.jeiel85.guseulbyeong.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.guseulbyeong.core.Shelf

/** Where a shelf stands. */
class Place(val name: String, ground: Long, ink: Long) { val ground = Color(ground); val ink = Color(ink) }
val PLACES = listOf(Place("창가", 0xFFEAF1F4, 0xFF2D3A42), Place("밤 선반", 0xFF1E2233, 0xFFE9ECF7), Place("나무 선반", 0xFFF1E3CD, 0xFF473422), Place("안개 낀 아침", 0xFFE6ECE4, 0xFF2E3B30))
val Shelf.place get() = PLACES[(number - 1) % PLACES.size]
private val BEADS = listOf(0xFFE56B7A, 0xFFF29E4C, 0xFFF2CF5B, 0xFF7FB069, 0xFF4DB6AC, 0xFF5B8DEF, 0xFF9B7EDE, 0xFFB08968).map { Color(it) }
/** How much higher than wide the place of one jar is: four beads, the glass under them, and room above for a bead lifted out. */
const val TALL = 3.51f

/** Where the jars stand in [width] by [height] around [mid], and where their beads lie. The same for the screen, the touches and the album. */
class Rack(val jars: Int, mid: Offset, width: Float, height: Float, most: Float) {
    private val cols = if (jars <= 5) jars else (jars + 1) / 2
    private val rows = if (jars <= 5) 1 else 2
    val wide = minOf(width / cols, height / (rows * TALL), most).coerceAtLeast(4f)
    val bead = wide * .6f
    private val top = mid.y - rows * wide * TALL / 2
    private fun inRow(row: Int) = if (row == rows - 1) jars - cols * (rows - 1) else cols
    private val x = FloatArray(jars) { mid.x + (it % cols - (inRow(it / cols) - 1) / 2f) * wide }
    /** The bottom of the glass of jar [i]. */
    fun foot(i: Int) = Offset(x[i], top + (i / cols + 1) * wide * TALL - bead * .1f)
    /** The middle of the bead that lies [k]th from the bottom of jar [i]. */
    fun bead(i: Int, k: Int) = foot(i) - Offset(0f, bead * (.2f + k + .5f))
    /** The middle of a bead held above jar [i]. */
    fun above(i: Int) = foot(i) - Offset(0f, bead * (Shelf.CAP + 1.1f))
    fun jarAt(p: Offset) = (0 until jars).firstOrNull { p.x >= x[it] - wide / 2 && p.x < x[it] + wide / 2 && p.y >= foot(it).y - wide * TALL && p.y < foot(it).y + bead * .1f }
}

fun DrawScope.bead(colour: Int, at: Offset, d: Float) {
    val c = BEADS[colour]; val r = d * .46f
    drawCircle(Color.Black.copy(alpha = .14f), r, at + Offset(0f, d * .04f))
    drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, .45f), c, lerp(c, Color.Black, .22f)), at - Offset(r * .35f, r * .4f), r * 1.5f), r, at)
    drawCircle(Color.White.copy(alpha = .7f), r * .16f, at - Offset(r * .38f, r * .42f))
    drawArc(Color.White.copy(alpha = .22f), 20f, 110f, false, at - Offset(r * .72f, r * .72f), Size(r * 1.44f, r * 1.44f), style = Stroke(r * .1f, cap = StrokeCap.Round))
}

/** The glass of a jar standing on [foot]; a jar that is [full] of one colour gets its cork. */
fun DrawScope.jar(foot: Offset, d: Float, ink: Color, full: Boolean, picked: Boolean) {
    val w = d * 1.24f; val h = d * (Shelf.CAP + .4f); val at = foot - Offset(w / 2, h)
    drawRoundRect(Color.Black.copy(alpha = .1f), Offset(at.x + d * .06f, foot.y - d * .12f), Size(w - d * .12f, d * .2f), CornerRadius(d * .1f))
    drawRoundRect(Color.White.copy(alpha = if (picked) .34f else .2f), at, Size(w, h), CornerRadius(d * .32f))
    drawRoundRect(ink.copy(alpha = if (picked) .7f else .38f), at, Size(w, h), CornerRadius(d * .32f), style = Stroke(d * .045f))
    drawLine(Color.White.copy(alpha = .5f), at + Offset(d * .16f, d * .5f), at + Offset(d * .16f, h - d * .5f), d * .05f, StrokeCap.Round)
    drawRoundRect(ink.copy(alpha = if (picked) .7f else .38f), at - Offset(d * .05f, d * .04f), Size(w + d * .1f, d * .14f), CornerRadius(d * .07f))
    if (full) {
        drawRoundRect(Color(0xFF9A7352), at + Offset(d * .16f, -d * .3f), Size(w - d * .32f, d * .3f), CornerRadius(d * .08f))
        drawRoundRect(Color(0xFFC29A74), at + Offset(d * .16f, -d * .3f), Size(w - d * .32f, d * .12f), CornerRadius(d * .08f))
    }
}

/** A sorted shelf as a picture, for the album. */
fun portrait(shelf: Shelf, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val rack = Rack(shelf.colours, center, side * .9f, side * .9f, side * .3f)
        for (i in 0 until shelf.colours) {
            jar(rack.foot(i), rack.bead, shelf.place.ink, full = true, picked = false)
            for (k in 0 until Shelf.CAP) bead((i + shelf.number) % shelf.colours, rack.bead(i, k), rack.bead)
        }
    }
}
