package com.jeiel85.wonkadeu.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import com.jeiel85.wonkadeu.core.BLACK_JOKER
import com.jeiel85.wonkadeu.core.RANKS
import com.jeiel85.wonkadeu.core.again
import com.jeiel85.wonkadeu.core.attack
import com.jeiel85.wonkadeu.core.joker
import com.jeiel85.wonkadeu.core.names
import com.jeiel85.wonkadeu.core.rank
import com.jeiel85.wonkadeu.core.suit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The wooden table and its darker edge, the letters, the face of a card, and the panels that lie over the table. */
val TABLE = Color(0xFFD6AE7B)
val EDGE = Color(0xFFB98A55)
/** The wall behind the three of the title. */
val WALL = Color(0xFF0F3F3D)
val INK = Color(0xFF3A2618)
val CARD = Color(0xFFFFFCF3)
val PANEL = Color(0xFFFFF7E8)
val TEAL = Color(0xFF1E6B5C)
/** The two colours of the suits, and the colours of what a card does (written along its foot): an attack, another turn, naming the suit. */
val RED = Color(0xFFD0443A)
val DARK = Color(0xFF2B2A30)
val HIT = Color(0xFFC2410C)
val MORE = Color(0xFF0F766E)
val NAME = Color(0xFF6D3FC4)
fun tone(suit: Int) = if (suit == 1 || suit == 2) RED else DARK

class Art(val back: ImageBitmap, val faces: List<ImageBitmap>)

/** A suit's mark, `s` tall, with its middle at `c`: 0 spade, 1 heart, 2 diamond, 3 club. */
fun DrawScope.pip(suit: Int, c: Offset, s: Float, color: Color = tone(suit)) {
    val p = Path()
    when (suit) {
        1 -> { p.moveTo(c.x, c.y + .46f * s); p.cubicTo(c.x - .68f * s, c.y - .04f * s, c.x - .3f * s, c.y - .58f * s, c.x, c.y - .2f * s); p.cubicTo(c.x + .3f * s, c.y - .58f * s, c.x + .68f * s, c.y - .04f * s, c.x, c.y + .46f * s) }
        2 -> { p.moveTo(c.x, c.y - .5f * s); p.lineTo(c.x + .37f * s, c.y); p.lineTo(c.x, c.y + .5f * s); p.lineTo(c.x - .37f * s, c.y); p.close() }
        0 -> {
            p.moveTo(c.x, c.y - .5f * s); p.cubicTo(c.x + .72f * s, c.y + .02f * s, c.x + .3f * s, c.y + .5f * s, c.x, c.y + .16f * s); p.cubicTo(c.x - .3f * s, c.y + .5f * s, c.x - .72f * s, c.y + .02f * s, c.x, c.y - .5f * s)
            p.moveTo(c.x, c.y + .08f * s); p.lineTo(c.x + .17f * s, c.y + .5f * s); p.lineTo(c.x - .17f * s, c.y + .5f * s); p.close()
        }
        else -> {
            for ((dx, dy) in listOf(0f to -.25f, -.25f to .06f, .25f to .06f)) drawCircle(color, .215f * s, Offset(c.x + dx * s, c.y + dy * s))
            p.moveTo(c.x, c.y - .02f * s); p.lineTo(c.x + .15f * s, c.y + .5f * s); p.lineTo(c.x - .15f * s, c.y + .5f * s); p.close()
        }
    }
    drawPath(p, color)
}

/** What is written along the foot of a card that does something. */
fun does(card: Int) = if (attack(card) > 0) "+${attack(card)}" else if (again(card)) "한 번 더" else if (names(card)) "무늬" else ""

/** The face of a card, filling the canvas. `faint` is for a card in the hand that cannot be played now. */
fun DrawScope.face(card: Int, measurer: TextMeasurer, faint: Boolean = false) {
    val w = size.width; val h = size.height; val r = CornerRadius(w * .1f)
    drawRoundRect(Color.Black.copy(alpha = .16f), Offset(0f, w * .03f), size, r)
    drawRoundRect(CARD, size = size, cornerRadius = r); drawRoundRect(INK.copy(alpha = .28f), size = size, cornerRadius = r, style = Stroke(w * .018f))
    val what = does(card)
    if (joker(card)) {
        // A star: black for the black joker, of many colours for the other.
        val star = Path(); val c = Offset(w / 2, h * .46f)
        for (i in 0 until 10) { val far = if (i % 2 == 0) w * .34f else w * .14f; val a = -PI / 2 + i * PI / 5; val at = Offset(c.x + (far * cos(a)).toFloat(), c.y + (far * sin(a)).toFloat()); if (i == 0) star.moveTo(at.x, at.y) else star.lineTo(at.x, at.y) }
        star.close()
        if (card == BLACK_JOKER) drawPath(star, DARK) else drawPath(star, Brush.sweepGradient(listOf(RED, Color(0xFFE7A93B), Color(0xFF4C9F5B), Color(0xFF3F7FD0), NAME, RED), c))
        drawText(measurer, "조커", Offset(w * .1f, w * .06f), TextStyle(color = if (card == BLACK_JOKER) DARK else NAME, fontSize = (w * .2f).toSp(), fontWeight = FontWeight.Bold))
    } else {
        val color = tone(suit(card)); val letters = measurer.measure(RANKS[rank(card)], TextStyle(color = color, fontSize = (w * .3f).toSp(), fontWeight = FontWeight.Bold))
        drawText(letters, topLeft = Offset(w * .1f, w * .03f)); pip(suit(card), Offset(w * .1f + letters.size.width / 2f, w * .05f + letters.size.height + w * .09f), w * .22f)
        pip(suit(card), Offset(w * .58f, h * (if (what == "") .58f else .52f)), w * .46f)
    }
    if (what != "") {
        val foot = measurer.measure(what, TextStyle(color = if (attack(card) > 0) HIT else if (again(card)) MORE else NAME, fontSize = (w * (if (what.length > 2) .17f else .2f)).toSp(), fontWeight = FontWeight.Bold))
        drawText(foot, topLeft = Offset((w - foot.size.width) / 2, h - foot.size.height - w * .05f))
    }
    if (faint) drawRoundRect(TABLE.copy(alpha = .5f), size = size, cornerRadius = r)
}

/** The table: wood, lighter in the middle, with a darker edge all round. */
fun DrawScope.table() {
    drawRect(TABLE); drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent), center = Offset(size.width / 2, size.height * .45f), radius = size.maxDimension * .6f))
    drawRect(EDGE.copy(alpha = .5f), style = Stroke(size.minDimension * .03f))
}
