package com.jeiel85.wonkadeu.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.wonkadeu.R
import com.jeiel85.wonkadeu.core.LEVELS
import com.jeiel85.wonkadeu.core.PLAYERS
import com.jeiel85.wonkadeu.shop.Ads
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How each of the three plays, as the title tells it. */
private val WAYS = listOf("낼 수 있는 카드를 아무거나 내요", "조커와 7을 아끼다가 막판에 공격해요", "내가 못 낸 무늬를 기억해요")
/** With whom an unfinished game is dropped. */
private val WITH = listOf("곰과", "여우와", "부엉이와")

// Where things are in the picture (res/drawable-nodpi/title.webp, see tools/art.py), in parts of its width: its top edge as it was drawn, the foot of the lamp, the heads of the three, the edge of the table, and the middles of the three.
private const val DRAWN = 640f / 1024
private const val LAMP = DRAWN + 162f / 1024
private const val HEADS = DRAWN + 535f / 1024
private const val EDGE_AT = DRAWN + 992f / 1024
private val SEATS = floatArrayOf(190f / 1024, 512f / 1024, 834f / 1024)

/**
 * The title: three sit under a lamp behind their cards, and one of them is chosen to play against: the lamp is on that one. The game's name is three cards dealt above them, the menu lies on the table before them.
 * `level` is who sat across last, and `going` whether that game was left unfinished: then it can be gone on with (`resume`), or a new one begun with whoever is chosen (`start`). `show` opens a page.
 * The band of ads, if there are ads, lies at the foot. `frozen` draws everything where it comes to rest, for a picture.
 */
@Composable
fun Title(scores: List<Score>, level: Int, going: Boolean, sound: Sounds, ads: Ads, frozen: Boolean = false, start: (Int) -> Unit, resume: () -> Unit, show: (String) -> Unit) {
    var pick by rememberSaveable { mutableIntStateOf(level) }
    val picture = ImageBitmap.imageResource(R.drawable.title); val density = LocalDensity.current
    val shade = List(LEVELS) { animateFloatAsState(if (pick == it + 1) 0f else 1f, tween(260), label = "shade") }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val high = maxHeight; val across = maxWidth; val wide = across > high; val low = !wide && high < 620.dp
        val top = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }; val foot = high - with(density) { WindowInsets.safeDrawing.getBottom(this).toDp() } - if (ads.on) 64.dp else 6.dp
        // The picture as wide as the screen (its left half, on a screen lying on its side); the edge of the table so high that the menu has its room before it.
        val w = if (wide) minOf(across * .5f, high * 1.15f) else minOf(across, 560.dp); val left = if (wide) 0.dp else (across - w) / 2
        val plate = if (low) 44.dp else 54.dp
        val menu = if (wide) plate + 42.dp else plate + (if (low) 118.dp else if (going) 232.dp else 186.dp)
        val edge = minOf(foot - menu, high * .66f); val upper = edge - w * EDGE_AT; val heads = upper + w * HEADS
        Canvas(Modifier.fillMaxSize()) {
            val s = w.toPx() / picture.width; val x = left.toPx(); val y = upper.toPx(); val h = (picture.height * s).roundToInt()
            // (Beside the picture the wall and the table go on as they are at its edges.)
            if (x > 0f) drawImage(picture, IntOffset.Zero, IntSize(2, picture.height), IntOffset(0, y.toInt()), IntSize(x.toInt() + 1, h))
            val end = x + w.toPx(); if (end < size.width) drawImage(picture, IntOffset(picture.width - 2, 0), IntSize(2, picture.height), IntOffset(end.toInt() - 1, y.toInt()), IntSize((size.width - end).toInt() + 2, h))
            drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height), IntOffset(x.roundToInt(), y.toInt()), IntSize(w.roundToPx(), h))
            for (i in 0 until LEVELS) dim(Offset(x + w.toPx() * SEATS[i], (heads + (edge - heads) * .5f).toPx()), w.toPx() * .22f, shade[i].value)
        }
        // The three, each to be touched anywhere from the ears down to the plate with the name.
        for (i in 0 until LEVELS) {
            val each = w * .315f; val chosen = pick == i + 1
            Box(
                Modifier.offset(left + w * SEATS[i] - each / 2, heads).size(each, edge - heads + plate).clip(RoundedCornerShape(14.dp))
                    .selectable(chosen, remember { MutableInteractionSource() }, null, role = Role.RadioButton) { if (!chosen) sound.card(); pick = i + 1 }.semantics { contentDescription = "${PLAYERS[i]}, ${scores[i].won}승 ${scores[i].lost}패" },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    Modifier.padding(horizontal = 4.dp).fillMaxWidth().height(plate - 6.dp).clip(RoundedCornerShape(12.dp)).background(if (chosen) TEAL else PANEL).border(2.dp, if (chosen) CARD else EDGE, RoundedCornerShape(12.dp)).clearAndSetSemantics { },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    val small = with(density) { minOf(12.sp.toDp(), plate * .22f).toSp() }; val large = with(density) { minOf(17.sp.toDp(), plate * .32f).toSp() }
                    Text(PLAYERS[i], fontSize = large, lineHeight = large * 1.2f, fontWeight = FontWeight.Black, color = if (chosen) CARD else INK, maxLines = 1)
                    Text("${scores[i].won}승 ${scores[i].lost}패", fontSize = small, lineHeight = small * 1.25f, color = if (chosen) CARD else INK.copy(alpha = .75f), maxLines = 1)
                }
            }
        }
        val same = going && pick == level
        val said: @Composable () -> Unit = {
            Text(
                if (going && !same) "${WITH[level - 1]} 하던 판은 그만두고 새로 시작해요" else WAYS[pick - 1], Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                fontSize = with(density) { minOf(15.sp.toDp(), w * .04f).toSp() }, fontWeight = FontWeight.SemiBold, color = if (wide) CARD else INK, textAlign = TextAlign.Center, maxLines = 1,
            )
        }
        val buttons: @Composable () -> Unit = {
            if (same && (low || wide)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Lie("이어 하기", true, resume, Modifier.weight(1.3f)); Lie("새로 하기", false, { start(pick) }, Modifier.weight(1f)) }
            else if (same) { Lie("이어 하기", true, resume); Lie("새로 하기", false, { start(pick) }) } else Lie("게임 시작", true, { start(pick) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Lie("놀이 방법", false, { show("how") }, Modifier.weight(1f)); Lie("설정", false, { show("settings") }, Modifier.weight(.8f)); Lie("만든 이들", false, { show("credits") }, Modifier.weight(1f)) }
        }
        if (wide) {
            val room = across - w - 24.dp
            Column(Modifier.offset(w + 4.dp, top).size(room, foot - top).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                Name(minOf(room * .2f, (foot - top) * .27f), sound, frozen); Spacer(Modifier.height(2.dp)); said(); buttons()
            }
        } else {
            // (Under the lamp, if the lamp is on the screen.)
            val from = maxOf(top, upper + w * LAMP).let { if (heads - it < 96.dp) top else it }; val space = heads - from; val card = minOf(space * .6f, w * .21f, 96.dp)
            Box(Modifier.offset(y = from).size(across, space), contentAlignment = Alignment.Center) { Name(card, sound, frozen) }
            Column(
                Modifier.offset(left, edge + plate).size(w, foot - edge - plate).padding(horizontal = if (low) 10.dp else 22.dp).padding(top = if (low) 6.dp else 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { if (!low) said(); buttons() }
        }
        Box(Modifier.align(Alignment.BottomCenter).safeDrawingPadding()) { ads.Banner(Modifier) }
    }
}

/** The dark around one who is not chosen. */
private fun DrawScope.dim(at: Offset, r: Float, how: Float) { if (how > 0f) drawCircle(Brush.radialGradient(0f to Color(0xFF03201F).copy(alpha = .62f * how), .55f to Color(0xFF03201F).copy(alpha = .5f * how), 1f to Color.Transparent, center = at, radius = r * 1.15f), r * 1.15f, at) }

/** The game's name on three cards, a letter on each, dealt one after the other. `wide` is how wide a card is. */
@Composable
internal fun Name(wide: Dp, sound: Sounds?, frozen: Boolean) {
    val dealt = remember { List(3) { Animatable(if (frozen) 1f else 0f) } }
    if (!frozen) LaunchedEffect(Unit) { delay(180); for (d in dealt) { launch { d.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }; sound?.card(); delay(230) } }
    val letter = with(LocalDensity.current) { (wide * .62f).toSp() }
    Row(Modifier.clearAndSetSemantics { contentDescription = "원카드"; heading() }, horizontalArrangement = Arrangement.spacedBy(-wide * .02f)) {
        for (i in 0..2) Box(
            Modifier.graphicsLayer {
                val t = dealt[i].value; rotationZ = (i - 1) * 7f + (1 - t) * 60f; translationY = (if (i == 1) -.05f else .03f) * size.height - (1 - t) * size.height * 3f; alpha = (t * 5f).coerceAtMost(1f)
            }.size(wide, wide * 1.42f).drawBehind {
                val u = size.width; val round = CornerRadius(u * .1f); val suit = intArrayOf(1, 0, 2)[i]
                drawRoundRect(Color.Black.copy(alpha = .3f), Offset(0f, u * .05f), size, round); drawRoundRect(CARD, size = size, cornerRadius = round)
                pip(suit, Offset(u * .17f, u * .2f), u * .2f); pip(suit, Offset(u * .83f, size.height - u * .2f), u * .2f)
            },
            contentAlignment = Alignment.Center,
        ) { Text("원카드"[i].toString(), fontSize = letter, lineHeight = letter * 1.1f, fontWeight = FontWeight.Black, color = if (i == 1) DARK else RED) }
    }
}

/** Something of the menu, lying on the table as a card does. */
@Composable
private fun Lie(text: String, first: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.fillMaxWidth().heightIn(min = if (first) 56.dp else 48.dp).drawBehind {
        val round = CornerRadius(12.dp.toPx()); drawRoundRect(Color.Black.copy(alpha = .28f), Offset(0f, 3.dp.toPx()), Size(size.width, size.height), round); drawRoundRect(if (first) TEAL else CARD, size = size, cornerRadius = round)
        if (first) { pip(1, Offset(26.dp.toPx(), size.height / 2), 17.dp.toPx(), CARD.copy(alpha = .9f)); pip(0, Offset(size.width - 26.dp.toPx(), size.height / 2), 17.dp.toPx(), CARD.copy(alpha = .9f)) }
    }.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(text, Modifier.padding(horizontal = if (first) 40.dp else 6.dp, vertical = 6.dp), fontSize = if (first) 20.sp else 15.sp, fontWeight = if (first) FontWeight.Black else FontWeight.Bold, color = if (first) CARD else INK, maxLines = 1, softWrap = false) }
