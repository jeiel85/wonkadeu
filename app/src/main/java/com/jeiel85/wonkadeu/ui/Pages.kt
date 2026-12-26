package com.jeiel85.wonkadeu.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.wonkadeu.R
import com.jeiel85.wonkadeu.core.*
import com.jeiel85.wonkadeu.shop.Offer
import com.jeiel85.wonkadeu.shop.Shop
import com.jeiel85.wonkadeu.shop.Why

private const val POLICY = "https://jeiel85.github.io/wonkadeu/privacy.html"
private val FAINT = Color(0xFF7A6250)
private val LINE = Color(0xFFEBDDC6)

/** A page over the title: the table laid bare, with the page's name on a strip of the wall at the top. What it holds scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(
    // (A touch on the page goes no further: the title is under it.)
    Modifier.fillMaxSize().drawBehind { table() }.pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }, horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.fillMaxWidth().background(WALL).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(56.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        IconButton(close, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = CARD) }
        Text(name, Modifier.padding(start = 52.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CARD)
    }
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(horizontal = 16.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 500.dp).fillMaxWidth(), content = content)
    }
}

/** A sheet of paper on the table, and the words over it. */
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PANEL).padding(horizontal = 16.dp, vertical = 6.dp), content = content)
@Composable
private fun Head(text: String) = Text(text, Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp).semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.Black, color = INK)

// ---------------------------------------------------------------- how to play

private val H5 = 13 + 4; private val H9 = 13 + 8; private val C5 = 39 + 4; private val S9 = 8

/** How to play: what may be laid on what, and then the cards that do something, each with what it does beside it. */
@Composable
fun How(close: () -> Unit) = Page("놀이 방법", close) {
    val measurer = rememberTextMeasurer()
    Plate {
        Text("손에 든 카드를 먼저 다 내면 이겨요", Modifier.padding(top = 10.dp), fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Black, color = INK)
        Text("바닥 카드와 무늬가 같거나 숫자가 같으면 낼 수 있어요.", Modifier.padding(top = 4.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            Shown(listOf(H5), "바닥", measurer); Shown(listOf(H9), "같은 무늬", measurer, true); Shown(listOf(C5), "같은 숫자", measurer, true); Shown(listOf(S9), "안 돼요", measurer, false)
        }
        Text("낼 카드가 없으면 한 장을 가져오고 차례가 넘어가요. 손에 든 카드가 ${LIMIT}장이 되면 져요.", Modifier.padding(bottom = 10.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK)
    }
    Head("공격 카드")
    Plate {
        Does(listOf(1), "2장 가져가게 해요", measurer); HorizontalDivider(color = LINE); Does(listOf(0), "3장 가져가게 해요", measurer); HorizontalDivider(color = LINE)
        Does(listOf(BLACK_JOKER), "5장 가져가게 해요", measurer); HorizontalDivider(color = LINE); Does(listOf(COLOUR_JOKER), "7장 가져가게 해요", measurer); HorizontalDivider(color = LINE)
        Text("공격을 받으면 같거나 더 센 공격 카드로 받아칠 수 있어요. 쌓인 장수는 상대에게 넘어가요. 조커가 아닌 카드로 받아칠 때는 무늬나 숫자도 맞아야 해요.", Modifier.padding(vertical = 10.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK)
    }
    Head("다른 카드")
    Plate {
        Does(listOf(10, 11, 12), "한 번 더 내요", measurer); HorizontalDivider(color = LINE); Does(listOf(6), "다음에 낼 무늬를 정해요", measurer); HorizontalDivider(color = LINE)
        Text("조커는 공격을 받을 때가 아니면 언제든 낼 수 있고, 공격이 끝난 조커 위에는 아무 카드나 낼 수 있어요.", Modifier.padding(vertical = 10.dp), fontSize = 15.sp, lineHeight = 22.sp, color = INK)
    }
    Spacer(Modifier.height(10.dp))
}

/** Cards one over the other, as wide as `w` each. */
@Composable
private fun Cards(cards: List<Int>, measurer: TextMeasurer, w: Dp, faint: Boolean = false) = Box(Modifier.size(w + w * .42f * (cards.size - 1), w * 1.42f + 2.dp)) {
    cards.forEachIndexed { i, card -> Canvas(Modifier.offset(x = w * .42f * i).size(w, w * 1.42f)) { face(card, measurer, faint) } }
}
/** A card with a word under it: whether it may be laid (`ok`), if that is what it shows. */
@Composable
private fun Shown(cards: List<Int>, word: String, measurer: TextMeasurer, ok: Boolean? = null) = Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    Cards(cards, measurer, 58.dp, ok == false); Text(word, Modifier.padding(top = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = when (ok) { true -> TEAL; false -> HIT; null -> INK })
}
@Composable
private fun Does(cards: List<Int>, what: String, measurer: TextMeasurer) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.width(92.dp), contentAlignment = Alignment.Center) { Cards(cards, measurer, 46.dp) }
    Column(Modifier.padding(start = 12.dp)) {
        Text(if (cards.size > 1) "J, Q, K" else if (joker(cards[0])) name(cards[0]) else RANKS[rank(cards[0])], fontSize = 17.sp, fontWeight = FontWeight.Black, color = INK); Text(what, Modifier.padding(top = 1.dp), fontSize = 15.sp, lineHeight = 21.sp, color = INK)
    }
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, taking the ads away for good (`buy` opens Play's sheet), and the games won and lost, which can be wiped (`wipe`).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, scores: List<Score>, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (scores.any { it.any }) scores.forEachIndexed { i, it ->
            if (i > 0) HorizontalDivider(color = LINE)
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Image(ImageBitmap.imageResource(intArrayOf(R.drawable.bear, R.drawable.fox, R.drawable.owl)[i]), null, Modifier.size(40.dp)); Text(PLAYERS[i], Modifier.padding(start = 12.dp).weight(1f), fontSize = 16.sp, color = INK)
                Text("${it.won}승 ${it.lost}패", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = INK)
            }
        } else Text("아직 기록이 없어요", Modifier.padding(top = 14.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = scores.any { it.any }) { Text("기록 지우기", fontSize = 15.sp, color = if (scores.any { it.any }) HIT else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = TEAL); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LINE).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp)) { Text("구매 복원", fontSize = 15.sp, color = INK) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = INK.copy(alpha = .8f), textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("세 상대와 한 판들의 승패가 모두 지워져요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = HIT) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = PANEL,
    )
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = INK) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = INK, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Name(64.dp, null, true)
        Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = INK.copy(alpha = .8f))
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = INK.copy(alpha = .8f), textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}
