package com.jeiel85.wonkadeu

import com.jeiel85.wonkadeu.core.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    /** A table that has begun, with certain cards on both sides and on the pile (a plain card of spades, 9). */
    private fun table(mine: List<Int>, his: List<Int> = List(6) { Card.of(1, 4) }, seed: Int = 1, pile: Int = Card.of(0, 8)): Run {
        val r = Run(seed); while (r.phase == Phase.READY) r.step(.1f); r.mine.clear(); r.mine += mine; r.his.clear(); r.his += his; top(r, pile); r.events.clear(); return r
    }
    private fun top(r: Run, c: Int) { val f = Run::class.java.getDeclaredField("pile"); f.isAccessible = true; @Suppress("UNCHECKED_CAST") (f.get(r) as ArrayList<Int>).add(c) }
    private fun c(suit: Int, number: Int) = Card.of(suit, number - 1)
    private val plain get() = listOf(c(0, 5), c(1, 6), c(2, 8), c(3, 4), c(1, 10), c(2, 5), c(3, 6), c(0, 4))

    /** How far each of three hands gets: a good eye gets further, and the first table can be won by anybody who looks. */
    @Test fun balance() {
        val won = Bot.entries.associateWith { b ->
            val all = (1..80).map { play(b, it) }.sortedBy { it.tables }; val n = all.size
            println("bal $b tables ${all[n / 4].tables}/${all[n / 2].tables}/${all[n * 3 / 4].tables} seconds ${(all.sumOf { it.seconds.toDouble() } / n).toInt()} by table " + (0 until all.maxOf { it.each.size.coerceAtLeast(0) }).filter { d -> all.any { it.each.size > d } }.joinToString(" ") { d -> val m = all.mapNotNull { it.each.getOrNull(d) }.sorted(); "${d + 1}:${m[m.size / 2].toInt()}(${m.size})" } + " score ${all.map { it.score }.sorted()[n / 2]} rally ${all.map { it.rally }.sorted()[n / 2]} chain ${all.map { it.chain }.sorted()[n / 2]} buried ${all.count { it.buried }}")
            all[n / 2].tables
        }
        assertTrue("$won", won[Bot.MASH]!! <= 2 && won[Bot.CASUAL]!! in 3..6 && won[Bot.SKILLED]!! in 8..16)
    }
    @Test fun `a suit or a number fits, nothing else, and a wrong touch costs a moment`() {
        val r = table(plain); assertTrue(r.can(c(0, 2)) && r.can(c(3, 9)) && r.can(Card.BLACK)); assertFalse(r.can(c(1, 6))); assertFalse(r.play(1)); assertTrue(r.lock > 0f); assertFalse("the hand is numb", r.play(0)); assertTrue(r.events.any { it is Event.Wrong }); assertEquals("and a card", 9, r.mine.size)
        repeat(40) { r.step(1f / 60) }; r.events.clear(); assertTrue(r.play(0)); assertEquals(c(0, 5), r.top); assertEquals(8, r.mine.size)
    }
    @Test fun `the next card comes to the place that became free`() { val r = table(plain); r.play(0); assertEquals(listOf(c(2, 5), c(1, 6), c(2, 8), c(3, 4), c(1, 10)), r.mine.take(5)) }
    @Test fun `an attack goes to and fro and grows`() {
        val r = table(listOf(c(0, 2), Card.RED, c(1, 1), c(3, 4), c(1, 10), c(1, 12)), List(6) { Card.BLACK }); r.play(0); assertEquals(2, r.bomb); assertEquals(FOE, r.on); assertFalse("not mine to answer", r.can(c(1, 1)))
        var n = 0; while (r.on == FOE && r.bomb > 0 && n++ < 200) r.step(1f / 60)
        if (r.bomb > 0) { assertEquals(7, r.bomb); assertEquals(ME, r.on); assertFalse("an ace is weaker than a joker", r.can(c(1, 1))); assertTrue(r.play(r.mine.indexOf(Card.RED))); assertEquals(14, r.bomb); assertEquals(3, r.rally) } else assertTrue(r.his.size > 6)
    }
    @Test fun `an attack that is not answered is taken`() { val r = table(listOf(c(0, 2)) + plain); r.play(0); repeat(300) { if (r.bomb > 0) r.step(1f / 60) }; assertEquals(8, r.his.size); assertEquals(Why.ATTACK, r.events.filterIsInstance<Event.Drew>().single().why) }
    @Test fun `a three stops it`() {
        fun struck(answer: Int): Run {
            for (seed in 1..60) { val r = table(listOf(answer) + plain, List(6) { Card.RED }, seed); var n = 0; while (r.bomb == 0 && n++ < 600) r.step(1f / 60); if (r.on == ME && r.bomb == 7) return r }
            error("no attack came") }
        struck(c(2, 3)).let { val had = it.mine.size; assertTrue(it.play(it.mine.indexOf(c(2, 3)))); assertEquals(0, it.bomb); assertEquals(had - 1, it.mine.size) }
    }
    @Test fun `jack, seven, queen and king do what they say`() {
        table(listOf(c(0, 12)) + plain).let { it.play(0); assertEquals(7, it.mine.size); assertEquals(7, it.his.size) }
        table(listOf(c(0, 11)) + plain).let { it.play(0); assertTrue(it.ice[FOE] > 1f); val h = it.his.size; repeat(60) { _ -> it.step(1f / 60) }; assertEquals(h, it.his.size) }
        table(listOf(c(0, 7)) + plain).let { it.play(0); assertTrue(it.wild && it.can(c(1, 6))) }
        table(listOf(c(0, 13), c(0, 5), c(1, 6), c(0, 8), c(0, 9), c(0, 10), c(2, 4))).let { it.play(0); assertEquals("the king and two more", 4, it.mine.size) }
    }
    @Test fun `whoever holds one card has to shout before the other does`() {
        table(listOf(c(0, 5), c(1, 6))).let { it.play(0); assertEquals(ME, it.last); assertFalse("first the shout", it.play(0)); assertTrue(it.shout()); assertEquals(1, it.mine.size) }
        table(listOf(c(0, 5), c(1, 6))).let { it.play(0); repeat(240) { _ -> if (it.last >= 0) it.step(1f / 60) }; assertEquals("too late", 1 + Rules.SHOUT, it.mine.size) }
        table(plain, listOf(c(0, 5), c(0, 6))).let { var n = 0; while (it.last < 0 && n++ < 900) it.step(1f / 60); assertEquals(FOE, it.last); it.shout(); assertEquals(1 + Rules.SHOUT_FOE, it.his.size) }
    }
    @Test fun `a card that fitted a blink ago is still taken`() { val r = table(plain, listOf(c(3, 9)) + List(5) { c(1, 5) }, pile = c(0, 9)); var n = 0; while (r.top == c(0, 9) && n++ < 900) r.step(1f / 60); assertEquals(c(3, 9), r.top); assertTrue("spades lay there just now", r.play(0)) }
    @Test fun `whoever is buried in cards has lost`() { val r = table(listOf(Card.RED, Card.BLACK) + plain, List(14) { c(1, 5) }); r.play(0); var n = 0; while (r.phase == Phase.PLAY && n++ < 400) r.step(1f / 60); assertEquals(Phase.WON, r.phase); assertTrue(r.events.filterIsInstance<Event.Won>().single().buried) }
    @Test fun `when nobody can go on a card is turned`() { val r = table(List(5) { c(1, 5) }, List(6) { c(2, 6) }); repeat(120) { r.step(1f / 60) }; assertTrue(r.events.any { it is Event.Turned }) }
    @Test fun `what was learned makes a difference`() {
        fun with(k: Knack, mine: List<Int>, his: List<Int> = List(6) { c(1, 5) }): Run { val r = table(mine, his); r.add(k); return r }
        assertTrue(with(Knack.NEAR, plain).can(c(1, 8))); assertEquals(3, with(Knack.TWOS, listOf(c(0, 2)) + plain).also { it.play(0) }.bomb); assertEquals(5, with(Knack.ACES, listOf(c(0, 1)) + plain).also { it.play(0) }.bomb)
        assertTrue(with(Knack.ICE, listOf(c(0, 11)) + plain).also { it.play(0) }.ice[FOE] > Rules.ICE); with(Knack.CALM, plain).let { it.play(1); assertEquals(0f, it.lock) }
        with(Knack.FLAME, List(8) { c(0, 5) }).let { r -> val h = r.his.size; repeat(5) { r.play(0) }; assertEquals(h + 1, r.his.size) }
    }
    @Test fun `whatever is done, no card is lost or made`() {
        for (seed in 1..60) { val rng = Random(seed); val r = Run(seed); if (seed % 2 == 0) r.skip(seed % 24)
            fun all(): Int {
                fun f(n: String) = Run::class.java.getDeclaredField(n).let { it.isAccessible = true; (it.get(r) as ArrayList<*>).size }
            return f("deck") + f("pile") + r.mine.size + r.his.size
            }
            repeat(9000) { r.step(1f / 60); if (rng.nextInt(20) == 0) r.play(rng.nextInt(7)); if (rng.nextInt(200) == 0) r.draw(); if (r.last >= 0 && rng.nextInt(60) == 0) r.shout()
                if (r.phase == Phase.WON) { r.offers().let { o -> if (o.isNotEmpty()) r.add(o.random(rng)) }; r.next() }; if (r.lost) r.revive(); assertEquals("seed $seed", 54, all()); assertTrue(r.open in Rules.OPEN..Rules.WIDEST && (r.open == Rules.OPEN || r.mine.size >= r.open)); r.events.clear() } }
    }
    @Test fun `after a loss one goes on with half of the cards`() { val r = table(plain, listOf(c(0, 5))); var n = 0; while (!r.lost && n++ < 3000) r.step(1f / 60); assertTrue(r.lost); r.revive(); assertEquals(Phase.READY, r.phase); assertTrue(r.mine.size in 2..5 && r.his.size == 3) }
    @Test fun `the same seed and the same hand give the same run`() {
        fun one() = play(Bot.CASUAL, 9).let { listOf(it.tables, it.score, it.seconds) }
        assertEquals(one(), one())
    }
}
