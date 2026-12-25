package com.jeiel85.wonkadeu.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.wonkadeu.core.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nobody moves in any of them. */
@Composable
private fun Screen(game: () -> Game, record: String = "1;1;0.0.0;0.0.0", open: String = "", told: String = "") {
    val sound = remember { object : Sounds { override fun card() {}; override fun take() {}; override fun attack() {}; override fun won() {}; override fun lost() {} } }
    MaterialTheme(lightColorScheme(primary = TEAL, onPrimary = CARD, surface = PANEL, onSurface = INK)) {
        Table(remember { game() }, remember { Record(record) }, sound, true, {}, {}, open = open, told = told, frozen = true)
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

@Preview(name = "first", widthDp = 360, heightDp = 760) @Composable private fun First() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") })
// Under attack with a way out: the one across laid the black joker, and the colour joker is in my hand.
@Preview(name = "attack", widthDp = 360, heightDp = 760) @Composable private fun Attack() = Screen({ at("H5 H2 S2 JB", "S9 HA H9 D7 C5 JC", SEVEN, pending = 9, wants = ANY, out = 6) }, "1;2;3.1.0;1.2.0", told = "여우: 검은 조커")
// Under attack with none.
@Preview(name = "noway", widthDp = 360, heightDp = 760) @Composable private fun NoWay() = Screen({ at("H5 HA", "S9 H9 D7 C5 CK", SEVEN, pending = 3, out = 4) }, told = "곰: 하트 A")
// A 7 named another suit; many cards in my hand, one in theirs.
@Preview(name = "named", widthDp = 360, heightDp = 760) @Composable private fun Named() = Screen({ at("H5 H7", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK JB", "D9", wants = 3, out = 12) }, "1;3;5.2.1;4.6.3", told = "부엉이: 하트 7, 다음 무늬 클로버")
@Preview(name = "theirs", widthDp = 360, heightDp = 760) @Composable private fun Theirs() = Screen({ at("H5 S5", "S9", SEVEN + " C8 H3 HJ", THEM, out = 9) }, told = "나: 스페이드 5")
@Preview(name = "joker", widthDp = 360, heightDp = 760) @Composable private fun Joker() = Screen({ at("H5 JC", "S9 H9 D7", SEVEN + " C8 H3 HJ SA", wants = ANY, out = 20) }, told = "곰: 7장 가져감")
@Preview(name = "suit", widthDp = 360, heightDp = 760) @Composable private fun Suit() = Screen({ at("H5 D5", "S3 S9 H2 H9 D7 C5 CK", SEVEN) }, open = "suit")
@Preview(name = "won", widthDp = 360, heightDp = 760) @Composable private fun Won() = Screen({ at("H5 H9", "", SEVEN, winner = ME, out = 15) }, "1;2;4.3.0;2.5.0", told = "나: 하트 9")
@Preview(name = "lost", widthDp = 360, heightDp = 760) @Composable private fun Lost() = Screen({ at("H5 SA", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK C2 C3 C4 C7", SEVEN, winner = THEM, out = 10) }, "1;3;5.2.1;4.6.3", told = "나: 3장 가져감")
@Preview(name = "who", widthDp = 360, heightDp = 760) @Composable private fun Who() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") }, "1;2;12.3.0;4.6.1", open = "who")
@Preview(name = "rules", widthDp = 360, heightDp = 760) @Composable private fun Rules() = Screen({ at("H5", "S3 S9 H2 H9 D7 C5 CK", SEVEN + " C8") }, open = "rules")
@Preview(name = "wide", widthDp = 800, heightDp = 380) @Composable private fun Wide() = Screen({ at("H5 H7", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6 CK JB", "D9", wants = 3, out = 12) }, "1;3;5.2.1;4.6.3", told = "부엉이: 하트 7, 다음 무늬 클로버")
@Preview(name = "small", widthDp = 320, heightDp = 480) @Composable private fun Small() = Screen({ at("H5 HA", "S3 S9 SJ H2 H9 HK D4 D7 D10 C5 C6", SEVEN, pending = 3, out = 4) }, told = "곰: 하트 A")
