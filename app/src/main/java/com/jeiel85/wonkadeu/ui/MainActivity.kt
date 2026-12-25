package com.jeiel85.wonkadeu.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.wonkadeu.R
import com.jeiel85.wonkadeu.core.*
import kotlinx.coroutines.delay
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var game: Game
    private lateinit var record: Record
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    /** Whether the table is in front: the one across the table waits while it is not. */
    private var awake by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        game = Game(kept.getString("game", "").orEmpty()); record = Record(kept.getString("record", "").orEmpty())
        // (A game just dealt is written down at once, so that it is the same game if the app is closed before the first card.)
        save()
        enableEdgeToEdge(SystemBarStyle.light(0, 0), SystemBarStyle.light(0, 0))
        setContent {
            var on by remember { mutableStateOf(kept.getBoolean("sound", true)) }
            sound.on = on
            MaterialTheme(lightColorScheme(primary = TEAL, onPrimary = CARD, surface = PANEL, onSurface = INK)) {
                Table(game, record, sound, on, setSound = { on = !on; kept.edit { putBoolean("sound", on) } }, save = ::save, awake = awake)
            }
        }
    }
    /** The game is written down after every move, cards and all, and the record with it. */
    private fun save() = kept.edit { putString("game", game.log); putString("record", record.log) }
    override fun onResume() { super.onResume(); awake = true }
    override fun onPause() { awake = false; save(); super.onPause() }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private const val RULES = "손에 든 카드를 먼저 다 내면 이겨요.\n\n" +
    "바닥 카드와 무늬가 같거나 숫자가 같은 카드를 낼 수 있어요. 낼 카드가 없으면 한 장을 가져와요. 가져오면 차례가 넘어가요.\n\n" +
    "2는 상대에게 2장, A는 3장, 검은 조커는 5장, 색 조커는 7장을 가져가게 해요.\n\n" +
    "공격을 받으면 같거나 더 센 공격 카드로 받아칠 수 있고, 그러면 쌓인 장수가 상대에게 넘어가요. 2는 2나 같은 무늬 A, 조커로 받아쳐요. A는 A나 조커로, 검은 조커는 색 조커로만 받아쳐요. 색 조커는 받아칠 수 없어요.\n\n" +
    "J, Q, K를 내면 한 번 더 내요.\n\n" +
    "7을 내면 다음에 낼 무늬를 정해요.\n\n" +
    "조커는 언제든 낼 수 있고, 공격이 끝난 조커 위에는 아무 카드나 낼 수 있어요.\n\n" +
    "손에 든 카드가 16장이 되면 져요."
/** How each of the three plays, as the list of opponents tells it. */
private val WAYS = listOf("낼 수 있는 카드를 아무거나 내요.", "조커와 7을 아껴 두고, 내 카드가 한두 장 남으면 공격해요.", "여우처럼 하면서, 내가 못 낸 무늬를 기억해요.")
private val SUBJECTS = listOf("곰이", "여우가", "부엉이가")

/**
 * The whole table: the one across it, the deck and the pile, my hand.
 * `awake` is whether the table is in front. `open`, `told` and `frozen` are for drawing it as a picture: a panel that is open, what was last done, and nobody moving.
 */
@Composable
fun Table(game: Game, record: Record, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, awake: Boolean = true, open: String = "", told: String = "", frozen: Boolean = false) {
    var beat by remember { mutableIntStateOf(0) }
    var sheet by rememberSaveable { mutableStateOf(if (open == "suit") "" else open) }
    /** The 7 that waits for its suit, or -1. */
    var naming by rememberSaveable { mutableIntStateOf(if (open == "suit") game.hands[ME].firstOrNull { names(it) && game.fits(it) } ?: -1 else -1) }
    var last by rememberSaveable { mutableStateOf(told) }
    /** Who laid the card on top of the pile, for the way it comes in. */
    var from by remember { mutableIntStateOf(NOBODY) }
    /** How many cards were laid while the table was up: the card on top comes in when this goes up (and not when the pile is turned over into a new deck). */
    var laid by remember { mutableIntStateOf(0) }
    val random = remember { Random(System.nanoTime()) }
    val measurer = rememberTextMeasurer()
    val art = Art(ImageBitmap.imageResource(R.drawable.back), listOf(ImageBitmap.imageResource(R.drawable.bear), ImageBitmap.imageResource(R.drawable.fox), ImageBitmap.imageResource(R.drawable.owl)))

    // (The game is not something Compose watches: every move counts `beat` up, and what is shown is read here, after it.)
    val turn = beat.let { game.turn }
    val over = game.over; val mine = game.hands[ME].toList(); val theirs = game.hands[THEM].size
    val can = if (turn == ME && !over) game.playable.toSet() else emptySet()
    val top = game.top; val under = game.pile.getOrNull(game.pile.size - 2); val wants = game.wants; val pending = game.pending; val deck = game.deck.size; val toTake = game.toTake
    val level = record.level; val them = PLAYERS[level - 1]; val won = record.won[level - 1]; val lost = record.lost[level - 1]

    fun act(move: Move) {
        val who = game.turn; val called = if (who == ME) "나" else them
        if (move.takes) { val n = game.take(); last = "$called: ${n}장 가져감"; sound.take() }
        else {
            if (!game.play(move.card, move.named)) return
            from = who; laid++; last = "$called: ${name(move.card)}" + if (names(move.card) && !game.over) ", 다음 무늬 ${SUITS[game.wants]}" else ""
            if (attack(move.card) > 0) sound.attack() else sound.card()
        }
        if (game.over) { record.note(game.winner); if (game.winner == ME) sound.won() else sound.lost() }
        save(); beat++
    }
    /** Whether a touch on the table counts now: it is my turn and no panel lies over it. (A panel keeps fingers off the table, but a screen reader still reaches what shows beside it.) */
    fun free() = sheet == "" && naming < 0 && !game.over && game.turn == ME
    fun fresh() { game.again(); last = ""; from = NOBODY; naming = -1; save(); beat++ }

    // The one across the table takes a moment over each card, and waits while a panel is open or the table is out of sight.
    LaunchedEffect(beat, sheet, naming, awake, frozen) {
        if (frozen || !awake || sheet != "" || naming >= 0 || game.over || game.turn != THEM) return@LaunchedEffect
        delay(950); act(choose(game, record.level, random))
    }
    val drop = remember { Animatable(1f) }
    LaunchedEffect(laid) { if (!frozen && laid > 0) { drop.snapTo(0f); drop.animateTo(1f, tween(240)) } }

    BackHandler(sheet != "" || naming >= 0) { sheet = ""; naming = -1 }
    Box(Modifier.fillMaxSize().drawBehind { table() }) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= 600.dp && maxWidth > maxHeight
            val low = maxHeight < 600.dp
            /** The width of a card in the hand, and of one on the table. */
            val cw = if (low && !wide) 46.dp else 58.dp
            val big = if (low) 64.dp else if (!wide && maxHeight >= 700.dp) 96.dp else 84.dp

            @Composable fun Bar() = Row(Modifier.fillMaxWidth().height(if (low) 44.dp else 52.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("원카드", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = INK, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Round(Icons.AutoMirrored.Outlined.HelpOutline, "놀이 방법") { sheet = "rules" }
                Round(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", setSound)
            }
            @Composable fun Them() = Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .28f))
                    .clickable(onClickLabel = "상대 바꾸기", role = Role.Button) { sheet = "who" }
                    .semantics { contentDescription = "상대 $them, 카드 ${theirs}장, ${won}승 ${lost}패" }.padding(horizontal = 10.dp, vertical = if (low) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(art.faces[level - 1], null, Modifier.size(if (low) 44.dp else 62.dp))
                Column(Modifier.padding(start = 10.dp).weight(1f).clearAndSetSemantics { }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(them, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = INK, maxLines = 1)
                        if (theirs == 1 && !over) Badge("원카드")
                    }
                    Text("${won}승 ${lost}패", fontSize = 13.sp, color = INK.copy(alpha = .7f), maxLines = 1)
                }
                Backs(theirs, art, if (low) 22.dp else 26.dp)
                Text("${theirs}장", Modifier.padding(start = 8.dp).widthIn(min = 30.dp).clearAndSetSemantics { }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = INK, maxLines = 1)
            }
            @Composable fun Middle() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (low) 14.dp else 24.dp)) {
                val tall = big * 1.42f
                Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "남은 카드 ${deck}장" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(big + 4.dp, tall + 4.dp)) {
                        if (deck > 1) Image(art.back, null, Modifier.offset(4.dp, 0.dp).size(big, tall), contentScale = ContentScale.FillBounds)
                        if (deck > 0) Image(art.back, null, Modifier.offset(0.dp, 4.dp).size(big, tall), contentScale = ContentScale.FillBounds)
                        else Box(Modifier.offset(0.dp, 4.dp).size(big, tall).border(2.dp, INK.copy(alpha = .25f), RoundedCornerShape(8.dp)))
                    }
                    Text("${deck}장", Modifier.padding(top = 2.dp).clearAndSetSemantics { }, fontSize = 13.sp, color = INK.copy(alpha = .75f))
                }
                val asks = if (pending > 0) "공격 ${pending}장" else if (wants == ANY) "아무 카드나 낼 수 있음" else "낼 무늬 ${SUITS[wants]}"
                Box(Modifier.size(big + 18.dp, tall + 10.dp).semantics { contentDescription = "바닥 ${name(top)}, $asks" }, contentAlignment = Alignment.Center) {
                    if (under != null) Canvas(Modifier.size(big, tall).graphicsLayer { rotationZ = -9f; translationX = -7.dp.toPx() }) { face(under, measurer) }
                    Canvas(Modifier.size(big, tall).graphicsLayer {
                        val t = drop.value; translationY = (1 - t) * (if (from == ME) 70 else -70).dp.toPx(); alpha = .35f + .65f * t; scaleX = 1.14f - .14f * t; scaleY = scaleX
                    }) { face(top, measurer) }
                    // On the corner of the pile: how many cards an attack has piled up, or what the pile asks for where the card on top does not show it
                    // (after a 7 that named another suit, and after a joker).
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 22.dp, y = (-12).dp).clearAndSetSemantics { }) {
                        if (pending > 0 && !over) Text("+$pending", Modifier.clip(RoundedCornerShape(12.dp)).background(HIT).padding(horizontal = 11.dp, vertical = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        else if (!over && (wants == ANY || wants != suit(top))) Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(PANEL).border(1.dp, INK.copy(alpha = .25f), RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (wants == ANY) "아무 카드" else "낼 무늬", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = INK, maxLines = 1)
                            if (wants != ANY) Canvas(Modifier.padding(start = 5.dp).size(18.dp)) { pip(wants, center, size.height) }
                        }
                    }
                }
            }
            @Composable fun Said() = Column(Modifier.fillMaxWidth().padding(vertical = if (low) 2.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(last.ifEmpty { " " }, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 13.sp, color = INK.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val now = when {
                    over -> " "
                    turn != ME -> "$them 차례"
                    pending > 0 -> if (can.isEmpty()) "받아칠 카드가 없어요" else "받아치거나 ${pending}장을 가져가요"
                    can.isEmpty() -> "낼 카드가 없어요"
                    else -> "내 차례"
                }
                Text(now, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            @Composable fun Mine() = Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Hand(mine, can, turn == ME && !over, measurer, cw) { card -> if (free()) { if (names(card) && mine.size > 1) naming = card else act(Move(card)) } }
                // (My last card is called out beside it, as theirs is beside their name.)
                if (mine.size == 1 && !over) Box(Modifier.offset(x = cw / 2 + 34.dp).semantics { contentDescription = "내 카드 한 장 남음" }) { Badge("원카드") }
            }
            @Composable fun Take() {
                val mayTake = turn == ME && !over; val must = mayTake && can.isEmpty()
                Button(
                    { if (free()) act(TAKE) }, Modifier.padding(top = if (low) 4.dp else 10.dp).fillMaxWidth().heightIn(min = 48.dp), enabled = mayTake, shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (must) TEAL else PANEL, contentColor = if (must) CARD else INK, disabledContainerColor = PANEL.copy(alpha = .5f), disabledContentColor = INK.copy(alpha = .45f)),
                ) { Text(if (mayTake) "${toTake}장 가져가기" else "카드 가져가기", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
            }

            if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) { Bar(); Them(); Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Middle() } }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Said(); Mine(); Take() }
            } else Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Bar(); Them(); Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Middle() }; Said(); Mine(); Take(); Spacer(Modifier.height(if (low) 6.dp else 14.dp))
            }
        }

        if (over && sheet == "") Panel(if (game.winner == ME) "이겼어요" else "졌어요", null) {
            val out = game.hands[game.winner].isEmpty()
            Text(
                if (game.winner == ME) { if (out) "카드를 다 냈어요." else "$them 카드가 ${LIMIT}장이 됐어요." } else { if (out) "${SUBJECTS[level - 1]} 카드를 다 냈어요." else "내 카드가 ${LIMIT}장이 됐어요." },
                fontSize = 15.sp, color = INK,
            )
            Text("$them 상대로 ${won}승 ${lost}패", Modifier.padding(top = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            Button({ fresh() }, Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text("한 판 더", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            TextButton({ sheet = "who" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("상대 바꾸기", fontSize = 15.sp, color = INK) }
        }
        if (naming >= 0 && sheet == "") Panel("다음에 낼 무늬", { naming = -1 }) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (s in 0..3) {
                    val have = mine.count { it != naming && suit(it) == s }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(CARD).border(1.dp, INK.copy(alpha = .2f), RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { val card = naming; naming = -1; if (sheet == "" && !game.over && game.turn == ME) act(Move(card, s)) }
                            .semantics { contentDescription = "${SUITS[s]}, 내 손에 ${have}장" }.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(34.dp)) { pip(s, center, size.height) }
                        Text("${have}장", Modifier.padding(top = 6.dp).clearAndSetSemantics { }, fontSize = 13.sp, color = INK.copy(alpha = .75f))
                    }
                }
            }
            TextButton({ naming = -1 }, Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text("내지 않기", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "who") Panel("상대 고르기", { sheet = "" }) {
            if (!over) Text("다른 상대를 고르면 하던 판은 그만두고 새로 시작해요.", Modifier.padding(bottom = 10.dp), fontSize = 13.sp, color = INK.copy(alpha = .75f))
            for (l in 1..LEVELS) Row(
                Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (l == level) TEAL.copy(alpha = .14f) else Color.Transparent)
                    .border(if (l == level) 2.dp else 1.dp, if (l == level) TEAL else INK.copy(alpha = .18f), RoundedCornerShape(16.dp))
                    .selectable(l == level, role = Role.RadioButton) { if (l != level || over) { record.level = l; fresh() }; sheet = "" }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(art.faces[l - 1], null, Modifier.size(56.dp))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(PLAYERS[l - 1], fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                    Text(WAYS[l - 1], fontSize = 13.sp, color = INK.copy(alpha = .8f))
                    Text("${record.won[l - 1]}승 ${record.lost[l - 1]}패", Modifier.padding(top = 2.dp), fontSize = 13.sp, color = INK.copy(alpha = .65f))
                }
            }
            TextButton({ sheet = "" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "rules") Panel("놀이 방법", { sheet = "" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, says: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(48.dp)) { Icon(icon, says, tint = INK) }

@Composable
private fun Badge(words: String) = Text(words, Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(HIT).padding(horizontal = 7.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)

/** The cards of the one across the table, face down, one over the other. */
@Composable
private fun Backs(count: Int, art: Art, w: Dp) {
    val step = if (count <= 1) 0.dp else minOf(w * .5f, (112.dp - w) / (count - 1))
    Box(Modifier.size(step * (count - 1).coerceAtLeast(0) + w, w * 1.42f).clearAndSetSemantics { }) {
        for (i in 0 until count) Image(art.back, null, Modifier.offset(x = step * i).size(w, w * 1.42f), contentScale = ContentScale.FillBounds)
    }
}

/**
 * My hand: one row up to seven cards, two beyond, each card over the one before it so that its corner still shows.
 * On my turn the cards that may be played stand a little higher, and the others are faint.
 */
@Composable
private fun Hand(cards: List<Int>, can: Set<Int>, myTurn: Boolean, measurer: TextMeasurer, cw: Dp, play: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val rows = if (cards.size <= 7) 1 else 2
    val per = ((cards.size + rows - 1) / rows).coerceAtLeast(1)
    val tall = cw * 1.42f; val lift = 10.dp
    val step = if (per <= 1) 0.dp else minOf(cw + 6.dp, (maxWidth - cw) / (per - 1))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // (Two rows are kept even with few cards left in the second, so that the table does not jump as cards go.)
        for (row in cards.chunked(per)) Box(Modifier.size(step * (row.size - 1) + cw, tall + lift)) {
            row.forEachIndexed { i, card ->
                key(card) {
                    val ok = myTurn && card in can
                    val down by animateDpAsState(if (ok) 0.dp else lift, label = "lift")
                    Canvas(
                        Modifier.offset(x = step * i, y = down).size(cw, tall)
                            .clickable(enabled = ok, onClickLabel = "내기", role = Role.Button) { play(card) }
                            .semantics { contentDescription = "내 카드: ${name(card)}" + if (ok) ", 낼 수 있음" else "" },
                    ) { face(card, measurer, faint = myTurn && !ok) }
                }
            }
        }
    }
}

/** A panel over the table. A touch beside it closes it, if it can be closed. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(close) { detectTapGestures { close?.invoke() } }.safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(22.dp)).background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = INK)
        content()
    }
}
