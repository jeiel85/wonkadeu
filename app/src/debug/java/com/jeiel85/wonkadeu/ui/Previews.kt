package com.jeiel85.wonkadeu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.wonkadeu.R
import com.jeiel85.wonkadeu.core.*
import com.jeiel85.wonkadeu.shop.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nobody moves in any of them. */
private object Mute : Sounds { override fun card() {}; override fun take() {}; override fun attack() {}; override fun won() {}; override fun lost() {} }

@Composable
private fun Screen(game: () -> Game, record: String = "1;1;0.0.0;0.0.0", open: String = "", told: String = "") {
    MaterialTheme(lightColorScheme(primary = TEAL, onPrimary = CARD, surface = PANEL, onSurface = INK)) {
        Table(remember { game() }, remember { Record(record) }, Mute, true, {}, {}, open = open, told = told, leave = {}, frozen = true)
    }
}

/** A card by its letters: suit S, H, D or C and the rank ("H7", "S10", "DK"); "JB" and "JC" are the jokers. */
private fun c(s: String) = when (s) { "JB" -> BLACK_JOKER; "JC" -> COLOUR_JOKER; else -> "SHDC".indexOf(s[0]) * 13 + RANKS.indexOf(s.drop(1)) }
private fun cs(s: String) = if (s.isBlank()) emptyList() else s.split(" ").map(::c)
/** A table set by hand: the pile (its last card on top), both hands, who is to move. Every other card is in the deck, all but `out` of them. */
private fun at(pile: String, mine: String, theirs: String, turn: Int = ME, pending: Int = 0, wants: Int? = null, winner: Int = NOBODY, out: Int = 0): Game {
    val p = cs(pile); val a = cs(mine); val b = cs(theirs); val rest = (0 until CARDS).filter { it !in p + a + b }
    return Game("1;5;$turn;$pending;${wants ?: suit(p.last())};0;$winner;-1.-1;" + listOf(rest.drop(out), rest.take(out) + p, a, b).joinToString(";") { it.joinToString(".") }, 1)
}
/** Six cards for the one across the table that none of the hands below holds. */
private const val SEVEN = "D3 D8 DQ S6 C9 CJ"

@Preview(widthDp = 360, heightDp = 760) @Composable fun First() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") })
// Under attack with a way out: the one across laid the black joker, and the colour joker is in my hand.
@Preview(widthDp = 360, heightDp = 760) @Composable fun Attack() = Screen({ at("H5 H2 S2 JB", "S9 HA H9 D7 C5 JC", SEVEN, pending = 9, wants = ANY, out = 6) }, "1;2;3.1.0;1.2.0", told = "여우: 검은 조커")
// Under attack with none.
@Preview(widthDp = 360, heightDp = 760) @Composable fun NoWay() = Screen({ at("H5 HA", "S9 H9 D7 C5 CK", SEVEN, pending = 3, out = 4) }, told = "곰: 하트 A")
// A 7 named another suit; many cards in my hand, one in theirs.
@Preview(widthDp = 360, heightDp = 760) @Composable fun Named() = Screen({ at("H5 H7", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK JB", "D9", wants = 3, out = 12) }, "1;3;5.2.1;4.6.3", told = "부엉이: 하트 7, 다음 무늬 클로버")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Theirs() = Screen({ at("H5 S5", "S9", SEVEN + " C8 H3 HJ", THEM, out = 9) }, told = "나: 스페이드 5")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Joker() = Screen({ at("H5 JC", "S9 H9 D7", SEVEN + " C8 H3 HJ SA", wants = ANY, out = 20) }, told = "곰: 7장 가져감")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Suit() = Screen({ at("H5 D5", "S3 S9 H2 H9 D7 C5 CK", SEVEN) }, open = "suit")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Won() = Screen({ at("H5 H9", "", SEVEN, winner = ME, out = 15) }, "1;2;4.3.0;2.5.0", told = "나: 하트 9")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Lost() = Screen({ at("H5 SA", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK C2 C3 C4 C7", SEVEN, winner = THEM, out = 10) }, "1;3;5.2.1;4.6.3", told = "나: 3장 가져감")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Paused() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") }, open = "pause")
@Preview(widthDp = 360, heightDp = 760) @Composable fun Rules() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") }, open = "rules")
@Preview(widthDp = 800, heightDp = 380) @Composable fun Wide() = Screen({ at("H5 H7", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK JB", "D9", wants = 3, out = 12) }, "1;3;5.2.1;4.6.3", told = "부엉이: 하트 7, 다음 무늬 클로버")
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen({ at("H5 HA", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6", SEVEN, pending = 3, out = 4) }, told = "곰: 하트 A")

/** The screens around the table. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(first: Screen = Screen.Title, page: String = "", record: String = "1;2;12.3.0;4.6.1", offer: Offer = Offer.Closed(Why.NotOnSale), going: Boolean = false, ads: Ads = NoAds) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(lightColorScheme(primary = TEAL, onPrimary = CARD, surface = PANEL, onSurface = INK)) {
        App(remember { if (going) at("H5 S5", "S9", SEVEN) else at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") }, remember { Record(record) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, {}, "0.2.1", first = first, page = page, frozen = true)
    }
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(record = "1;1;0.0.0;0.0.0")
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(going = true, ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", record = "", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(page = "settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(going = true, ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(going = true, ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(ads = Band)
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(ads = Band)

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the three across the table, and the name's cards beside them on the wall. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    val picture = ImageBitmap.imageResource(R.drawable.title)
    Canvas(Modifier.fillMaxSize()) {
        val left = 404; val h = picture.height * 620 / picture.width
        drawImage(picture, IntOffset.Zero, IntSize(2, picture.height), IntOffset(0, -545), IntSize(left + 1, h)); drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height), IntOffset(left, -545), IntSize(620, h))
    }
    Box(Modifier.offset(34.dp, 150.dp)) { Name(122.dp, null, true) }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell()
@Preview(device = PHONE) @Composable fun Store2() = Screen({ at("H5 H2 S2 JB", "S9 HA H9 D7 C5 JC", SEVEN, pending = 9, wants = ANY, out = 6) }, "1;2;3.1.0;1.2.0", told = "여우: 검은 조커")
@Preview(device = PHONE) @Composable fun Store3() = Screen({ at("H5 H7", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK JB", "D9", wants = 3, out = 12) }, "1;3;5.2.1;4.6.3", told = "부엉이: 하트 7, 다음 무늬 클로버")
@Preview(device = PHONE) @Composable fun Store4() = Screen({ at("H5 D5", "S3 S9 H2 H9 D7 C5 CK", SEVEN) }, open = "suit")
@Preview(device = PHONE) @Composable fun Store5() = Shell(page = "how")
