package com.jeiel85.wonkadeu

import com.jeiel85.wonkadeu.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    /** A card by its letters: suit S, H, D or C and the rank ("H7", "S10", "DK"); "JB" and "JC" are the jokers. */
    private fun c(s: String) = when (s) { "JB" -> BLACK_JOKER; "JC" -> COLOUR_JOKER; else -> "SHDC".indexOf(s[0]) * 13 + RANKS.indexOf(s.drop(1)) }
    private fun cs(s: String) = if (s.isBlank()) emptyList() else s.split(" ").map(::c)
    /** A game set up by hand: the pile (its last card on top), both hands, who is to move; every other card is in the deck, the highest on top. */
    private fun table(pile: String, mine: String, theirs: String, turn: Int = ME, pending: Int = 0, wants: Int? = null, deck: List<Int>? = null): Game {
        val p = cs(pile); val a = cs(mine); val b = cs(theirs); val d = deck ?: (0 until CARDS).filter { it !in p + a + b }
        val g = Game("1;5;$turn;$pending;${wants ?: suit(p.last())};0;$NOBODY;-1.-1;" + listOf(d, p, a, b).joinToString(";") { it.joinToString(".") }, 1)
        assertEquals("the table was set as asked", p.last(), g.top); assertEquals(a.sorted(), g.hands[ME].sorted()); return g
    }
    private fun Game.all() = (deck + pile + hands[ME] + hands[THEM]).sorted()

    @Test fun `the cards`() {
        assertEquals("스페이드 A", name(0)); assertEquals("하트 7", name(c("H7"))); assertEquals("클로버 K", name(51)); assertEquals("검은 조커", name(52)); assertEquals("색 조커", name(53))
        assertEquals(listOf(3, 2, 0, 0, 5, 7), listOf("SA", "D2", "H3", "CK", "JB", "JC").map { attack(c(it)) })
        assertEquals(listOf(true, true, true, false, false, false), listOf("SJ", "HQ", "DK", "C10", "SA", "JB").map { again(c(it)) })
        assertTrue(names(c("H7"))); assertFalse(names(c("H8"))); assertFalse(names(BLACK_JOKER)); assertEquals(ANY, suit(COLOUR_JOKER)); assertEquals(1, suit(c("HK"))); assertEquals(12, rank(c("HK")))
        assertEquals(4, SUITS.size); assertEquals(13, RANKS.size); assertEquals(LEVELS, PLAYERS.size)
    }

    @Test fun `a new game deals seven cards each and turns up a plain card`() {
        val starts = HashSet<Int>()
        for (seed in 1..200) {
            val g = Game(seed = seed); assertEquals((0 until CARDS).toList(), g.all()); assertEquals(HAND, g.hands[ME].size); assertEquals(HAND, g.hands[THEM].size); assertEquals(1, g.pile.size); assertEquals(CARDS - 2 * HAND - 1, g.deck.size)
            assertTrue(attack(g.top) == 0 && !again(g.top) && !names(g.top)); assertEquals(suit(g.top), g.wants); assertEquals(0, g.pending); assertFalse(g.over); assertEquals(g.hands[ME].sorted(), g.hands[ME])
            starts.add(g.turn); assertEquals(g.log, Game(seed = seed).log)
        }
        assertEquals(setOf(ME, THEM), starts); assertNotEquals(Game(seed = 1).log, Game(seed = 2).log)
        // Another game at the same table has other cards.
        val g = Game(seed = 9); val first = g.log; g.again(); assertNotEquals(first, g.log); assertEquals((0 until CARDS).toList(), g.all()); assertEquals(HAND, g.hands[THEM].size)
    }

    @Test fun `a card fits by suit or by rank, a joker always, and anything after a joker`() {
        val g = table("H5", "H9 S5 D8 C5 JB S9", "D3 D4")
        assertEquals(cs("H9 S5 C5 JB").sorted(), g.playable.sorted()); assertFalse(g.fits(c("D8"))); assertFalse(g.play(c("D8"))); assertFalse("a card that is not in the hand", g.play(c("H6")))
        assertTrue(g.play(c("S5"))); assertEquals(c("S5"), g.top); assertEquals(0, g.wants); assertEquals(THEM, g.turn); assertFalse(c("S5") in g.hands[ME]); assertEquals(5, g.hands[ME].size)
        // It is their turn: my cards cannot be played now, theirs only if they fit.
        assertFalse(g.play(c("S9"))); assertFalse(g.play(c("D3"))); assertEquals(1, g.take()); assertEquals(ME, g.turn)
        assertTrue(g.play(BLACK_JOKER)); assertEquals(ANY, g.wants); assertEquals(5, g.pending); assertEquals(THEM, g.turn)
        // They take the five; after that anything may follow the joker.
        assertEquals(5, g.take()); assertEquals(0, g.pending); assertEquals(ME, g.turn); assertEquals(g.hands[ME].sorted(), g.playable.sorted()); assertTrue(g.play(c("D8"))); assertEquals(2, g.wants)
    }

    @Test fun `an attack makes the other take cards unless they pass it on with one that is not weaker`() {
        val g = table("S5", "S2 H9", "H2 HA SA D2 JB JC D9", ME)
        assertTrue(g.play(c("S2"))); assertEquals(2, g.pending); assertEquals(2, g.toTake); assertEquals(THEM, g.turn)
        // Out of an attack: a 2 of any suit, an A of the same suit, a joker. Nothing else, however well it fits otherwise.
        assertEquals(cs("H2 SA D2 JB JC").sorted(), g.playable.sorted()); assertFalse(g.fits(c("HA"))); assertFalse(g.fits(c("D9")))
        assertTrue(g.play(c("SA"))); assertEquals(5, g.pending); assertEquals(ME, g.turn)
        // I have nothing against it: I take all five, the attack is over, and it is their turn.
        assertTrue(g.playable.isEmpty()); assertFalse(g.play(c("H9"))); assertEquals(5, g.take()); assertEquals(6, g.hands[ME].size); assertEquals(0, g.pending); assertEquals(THEM, g.turn); assertEquals(1, g.toTake)
        // On an A a 2 is too weak, even of the same suit; on a black joker only the colour joker goes, and on the colour joker nothing.
        val a = table("SA", "S2 HA JB", "D9", ME, pending = 3); assertEquals(cs("HA JB").sorted(), a.playable.sorted())
        val b = table("JB", "S2 SA JC", "D9", ME, pending = 5, wants = ANY); assertEquals(listOf(COLOUR_JOKER), b.playable); assertTrue(b.play(COLOUR_JOKER)); assertEquals(12, b.pending)
        val j = table("JC", "S2 SA JB", "D9", ME, pending = 7, wants = ANY); assertTrue(j.playable.isEmpty()); assertEquals(7, j.take()); assertEquals(10, j.hands[ME].size)
        // Attacks add up as they are passed: 2, 2, 3, 5, 7.
        val s = table("S5", "S2 HA JC D4", "H2 JB D9", ME); for (card in listOf("S2", "H2", "HA", "JB", "JC")) assertTrue(card, s.play(c(card))); assertEquals(19, s.pending); assertEquals(THEM, s.turn)
        // (Without an attack going, an attack card is played like any other: by suit or rank.)
        val plain = table("D5", "S2 D2 HA", "D9", ME); assertEquals(listOf(c("D2")), plain.playable)
    }

    @Test fun `J, Q and K give another turn, and a 7 names the suit`() {
        val g = table("S5", "SJ HJ HQ HK H3 D7 C4", "D9 D10", ME)
        for (card in listOf("SJ", "HJ", "HQ", "HK")) { assertTrue(g.play(c(card))); assertEquals(card, ME, g.turn) }
        assertTrue(g.play(c("H3"))); assertEquals(THEM, g.turn); assertEquals(1, g.take())
        // A 7 fits by suit or rank like any card, and names any suit; the pile then asks for that suit, though a 7 lies on top.
        assertFalse("a 7 does not fit by itself", g.fits(c("D7"))); assertFalse(g.play(c("D7"), 3))
        val s = table("D5", "D7 C4 S9", "C9 H7 D10", ME)
        assertFalse("a suit there is not", s.play(c("D7"), 4)); assertFalse("only a 7 names a suit", s.play(c("S9"), 1)); assertFalse(s.play(c("C4"), 1))
        assertTrue(s.play(c("D7"), 3)); assertEquals(3, s.wants); assertEquals(THEM, s.turn); assertEquals(cs("C9 H7").sorted(), s.playable.sorted()); assertFalse(s.fits(c("D10")))
        // Named without a suit, a 7 asks for its own.
        assertTrue(s.play(c("H7"))); assertEquals(1, s.wants); assertEquals(ME, s.turn)
    }

    @Test fun `who takes a card ends their turn, and shows what they could not follow`() {
        val g = table("H5", "S9 D8", "D3 H4", ME); assertEquals(listOf(ANY, ANY), g.lacks.toList())
        val next = g.deck.last(); assertEquals(1, g.take()); assertTrue(next in g.hands[ME]); assertEquals(g.hands[ME].sorted(), g.hands[ME]); assertEquals(THEM, g.turn); assertEquals(1, g.lacks[ME]); assertEquals(ANY, g.lacks[THEM])
        // A card may be taken also when one would fit.
        assertTrue(g.playable.isNotEmpty()); assertEquals(1, g.take()); assertEquals(ME, g.turn); assertEquals(1, g.lacks[THEM])
        // Taking under an attack says nothing about suits.
        val a = table("S2", "D8", "D3", ME, pending = 2); a.take(); assertEquals(ANY, a.lacks[ME])
    }

    @Test fun `when the deck runs out the pile is turned over, all but its top card`() {
        // A short deck of two, and an attack of three to take: the third card comes from the pile turned over.
        val p = cs("S3 H3 D3 C3 S4 HA"); val a = cs("S9 D8"); val b = (0 until CARDS).filter { it !in p + a }.take(12); val d = (0 until CARDS).filter { it !in p + a + b }.take(2)
        val more = (0 until CARDS).filter { it !in p + a + b + d }
        val s = Game("1;5;$ME;3;1;0;$NOBODY;-1.-1;" + listOf(d, more + p, a, b).joinToString(";") { it.joinToString(".") }, 1)
        assertEquals(2, s.deck.size); assertEquals(c("HA"), s.top); val under = s.pile.size - 1
        assertEquals(3, s.take()); assertEquals(5, s.hands[ME].size); assertEquals(1, s.turned); assertEquals(listOf(c("HA")), s.pile); assertEquals(under - 1, s.deck.size); assertEquals((0 until CARDS).toList(), s.all())
        // Turned over the same way every time.
        val again = Game("1;5;$ME;3;1;0;$NOBODY;-1.-1;" + listOf(d, more + p, a, b).joinToString(";") { it.joinToString(".") }, 1); again.take(); assertEquals(s.log, again.log)
        // Once more round: the new deck is used up in its turn, and the pile is turned over again.
        // (Both sides keep the game going for it: who holds few cards takes one, who holds more plays a card that attacks nobody.)
        var rounds = 0
        while (s.turned < 2 && !s.over) {
            assertTrue(rounds++ < 2000); val hand = s.hands[s.turn].size; val fit = s.playable.firstOrNull { attack(it) == 0 }
            if (fit != null && hand > 4) s.play(fit, if (names(fit)) 0 else ANY) else s.take()
            assertEquals((0 until CARDS).toList(), s.all()); assertEquals("written down and read back after every move", s.log, Game(s.log, 1).log)
        }
        assertEquals("the pile was turned over a second time before the game ended (after $rounds moves: winner ${s.winner}, hands ${s.hands[ME].size} and ${s.hands[THEM].size}, deck ${s.deck.size}, pile ${s.pile.size})", 2, s.turned); assertFalse(s.over)
    }

    @Test fun `the last card wins, and a hand grown too large loses`() {
        val g = table("H5", "H9", "D3 D4", ME); assertTrue(g.play(c("H9"))); assertTrue(g.over); assertEquals(ME, g.winner); assertTrue(g.playable.isEmpty()); assertFalse(g.play(c("D3"))); assertEquals(0, g.take()); assertFalse(g.fits(c("D3")))
        // Whatever the last card is: an attack, a card that would give another turn, a 7.
        for (last in listOf("H2", "HK", "H7", "JC")) { val w = table("H5", "D3 D4", last, THEM); assertTrue(w.play(c(last))); assertEquals(last, THEM, w.winner); assertEquals(0, w.pending) }
        // Fifteen cards and one more to take: sixteen is too many.
        // (Diamonds and clubs on a heart 5, none of them a 5: nothing fits.)
        val big = (0 until CARDS).filter { suit(it) == 2 || suit(it) == 3 }.filter { rank(it) != rank(c("H5")) }.take(LIMIT - 1)
        val l = Game("1;5;$ME;0;1;0;$NOBODY;-1.-1;" + listOf((0 until CARDS).filter { it !in big && it != c("H5") && it != c("H9") }, listOf(c("H5")), big, listOf(c("H9"))).joinToString(";") { it.joinToString(".") }, 1)
        assertEquals(LIMIT - 1, l.hands[ME].size); assertTrue(l.playable.isEmpty()); assertEquals(1, l.take()); assertTrue(l.over); assertEquals(THEM, l.winner); assertEquals(LIMIT, l.hands[ME].size)
    }

    @Test fun `a game is written down and read back as it was, and nonsense is a new game`() {
        val g = Game(seed = 11); val r = Random(3); repeat(25) { if (!g.over) choose(g, 2, r).let { if (it.takes) g.take() else g.play(it.card, it.named) } }
        val back = Game(g.log, 1); assertEquals(g.log, back.log); assertEquals(g.turn, back.turn); assertEquals(g.top, back.top); assertEquals(g.hands[ME], back.hands[ME])
        // Both go on the same way.
        val r1 = Random(8); val r2 = Random(8)
        repeat(40) { for ((game, rnd) in listOf(g to r1, back to r2)) if (!game.over) choose(game, 3, rnd).let { if (it.takes) game.take() else game.play(it.card, it.named) } }; assertEquals(g.log, back.log)
        val fresh = Game("", 5).log; val good = Game(seed = 11).log.split(";")
        fun bad(at: Int, part: String) = good.toMutableList().also { it[at] = part }.joinToString(";")
        for (wrong in listOf("", "x", "2;" + good.drop(1).joinToString(";"), good.joinToString(";") + ";1", good.dropLast(1).joinToString(";"), bad(1, "0"), bad(2, "2"), bad(3, "-1"), bad(3, "4"), bad(4, "7"), bad(4, "-1"), bad(5, "-1"), bad(6, "2"),
            bad(6, "0"), bad(7, "0"), bad(7, "0.9"), bad(8, good[8].substringAfter(".")), bad(8, good[8] + ".3"), bad(8, good[8].replaceFirst(Regex("^\\d+"), "x")), bad(9, ""), bad(10, good[10] + "." + good[10].substringBefore("."))))
            assertEquals(wrong, fresh, Game(wrong, 5).log)
    }

    @Test fun `the three across the table always play by the rules, and every game comes to an end`() {
        val lengths = ArrayList<Int>(); val ends = IntArray(2)
        for (level in 1..LEVELS) for (seed in 1..150) {
            val g = Game(seed = seed); val r = Random(seed * 7 + level); var moves = 0
            while (!g.over) {
                assertTrue("level $level, game $seed goes on for ever", moves++ < 2000)
                // Both sides are played by the same mind here; each sees only its own hand.
                val m = choose(g, level, r); val who = g.turn; val held = g.hands[who].size
                if (m.takes) { val n = g.toTake; assertEquals(n, g.take()); if (!g.over || g.winner != who) assertEquals(held + n, g.hands[who].size) }
                else { assertTrue("level $level, game $seed: ${name(m.card)} does not fit", g.fits(m.card)); assertTrue(g.play(m.card, m.named)); assertEquals(held - 1, g.hands[who].size); if (names(m.card)) assertTrue(m.named in 0..3) else assertEquals(ANY, m.named) }
                assertEquals((0 until CARDS).toList(), g.all()); assertEquals("level $level, game $seed: written down and read back as it is", g.log, Game(g.log, 1).log); if (!g.over) assertTrue("a hand of $LIMIT or more has lost", g.hands.all { it.size in 1 until LIMIT })
            }
            lengths.add(moves); if (g.hands[g.winner].isEmpty()) ends[0]++ else ends[1]++
        }
        assertTrue("games are neither over at once nor endless: ${lengths.min()}..${lengths.max()}, mostly ${lengths.sorted()[lengths.size / 2]}", lengths.sorted()[lengths.size / 2] in 15..150)
        assertTrue("most games end with an empty hand, some with one too large: ${ends.toList()}", ends[0] > ends[1])
    }

    @Test fun `the fox and the owl win more often than the bear`() {
        /** Games won by the first of two minds over many games, each side beginning as the cards say. */
        fun wins(first: Int, second: Int, games: Int): Int { var won = 0
            for (seed in 1..games) { val g = Game(seed = seed * 13); val r = Random(seed)
                var moves = 0; while (!g.over && moves++ < 3000) choose(g, if (g.turn == ME) first else second, r).let { if (it.takes) g.take() else g.play(it.card, it.named) }
                if (g.winner == ME) won++ }
            return won }
        val games = 600
        val fox = wins(2, 1, games); val bear = wins(1, 2, games); assertTrue("fox against bear: $fox and ${games - bear} of $games", fox > games * .55 && games - bear > games * .55)
        val owl = wins(3, 1, games); assertTrue("owl against bear: $owl of $games", owl > games * .55)
        val even = wins(1, 1, games); assertTrue("bear against bear is even: $even of $games", even in (games * .42).toInt()..(games * .58).toInt())
        // The owl is at least the fox's match.
        val top = wins(3, 2, games); assertTrue("owl against fox: $top of $games", top >= games * .47)
    }

    @Test fun `the record counts games against each of the three`() {
        val r = Record(); assertEquals(1, r.level); assertEquals("1;1;0.0.0;0.0.0", r.log)
        r.note(ME); r.note(ME); r.note(THEM); r.level = 3; r.note(THEM); r.note(NOBODY); r.level = 9; assertEquals(3, r.level); r.level = 0; assertEquals(1, r.level); r.level = 3
        assertEquals("1;3;2.0.0;1.0.1", r.log); val back = Record(r.log); assertEquals(r.log, back.log); assertEquals(3, back.level); assertEquals(2, back.won[0]); assertEquals(1, back.lost[2])
        for (bad in listOf("", "x", "2;1;0.0.0;0.0.0", "1;4;0.0.0;0.0.0", "1;0;0.0.0;0.0.0", "1;1;0.0;0.0.0", "1;1;0.0.0;0.0.-1", "1;1;0.x.0;0.0.0", "1;1;0.0.0;0.0.0;1")) assertEquals(bad, "1;1;0.0.0;0.0.0", Record(bad).log)
    }

    @Test fun `a full-screen ad comes only after two games, and not again for a while`() {
        val b = Breaks(first = 2, apart = 150)
        assertFalse("not when the game is opened", b.due(0)); b.finished(); assertFalse("not after the first game", b.due(60))
        b.finished(); assertTrue("after the second", b.due(120)); assertTrue("asking does not use it up", b.due(121))
        b.shown(121); assertFalse(b.due(122)); b.finished(); assertFalse("not sooner than two and a half minutes after the last", b.due(270)); assertTrue(b.due(271))
        b.shown(271); assertFalse(b.due(300)); assertTrue(b.due(500))
        assertTrue("games count, not asking", Breaks(1, 0).also { it.finished() }.due(0)); assertFalse(Breaks(1, 0).due(999))
    }

    @Test fun `the record can be wiped, and who sits across stays`() {
        val r = Record("1;3;5.2.1;4.6.3"); r.wipe(); assertEquals("1;3;0.0.0;0.0.0", r.log); r.note(ME); assertEquals("1;3;0.0.1;0.0.0", r.log)
    }

    @Test fun `a game can be gone on with once something was played, until it is over`() {
        for (seed in 1..40) {
            val g = Game(seed = seed); assertFalse("just dealt", g.under); val r = Random(seed)
            var moves = 0; while (!g.over && moves++ < 3000) { choose(g, 2, r).let { if (it.takes) g.take() else g.play(it.card, it.named) }; assertEquals("seed $seed, move $moves", !g.over, g.under); assertEquals(g.under, Game(g.log, 1).under) }
            g.again(); assertFalse("dealt anew", g.under)
        }
    }
}
