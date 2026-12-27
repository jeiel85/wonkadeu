package com.jeiel85.wonkadeu

import com.jeiel85.wonkadeu.core.*
import com.jeiel85.wonkadeu.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read again`() {
        val s = Save(); s.earn(500); assertTrue(s.buy(Gear.GLOVE)); assertTrue(s.buy(Back.TIGER)); assertTrue(s.beat(Foe.KID)); assertFalse(s.beat(Foe.KID)); assertFalse("the first run is no record", s.note(900, 2)); assertTrue(s.note(1500, 1)); assertFalse(s.note(1000, 5))
        val r = Save(s.line); assertEquals(s.line, r.line); assertEquals(1500, r.best); assertEquals(5, r.tables); assertEquals(3, r.runs); assertEquals(1, r[Gear.GLOVE]); assertTrue(r.has(Back.TIGER)); assertEquals("what is bought is used", Back.TIGER, r.back); assertFalse(r.has(Back.SNOW)); assertEquals(2, r.foes[0]); assertEquals(500 - 50 - 150, r.coins)
    }
    @Test fun `a line that makes no sense is not believed`() {
        val good = Save().also { it.earn(9); it.note(300, 3) }.line; assertEquals(9, Save(good).coins)
        for (bad in listOf("", "x", "1;2;3", good.replace("2;", "3;"), good.dropLast(1) + "-1", good + ";1", good.replaceFirst("0,0", "99,0"), good.replace(";9;", ";-9;"), good.replace(";0;0,", ";3;0,"), good.replace("1,0,0,0,0,0", "0,0,0,0,0,0"))) { val s = Save(bad); assertEquals(bad, 0, s.coins); assertEquals(bad, 0, s.best); assertEquals(bad, Back.PLAIN, s.back) }
    }
    @Test fun `nothing is bought without papers or beyond its limit`() { val s = Save(); assertFalse(s.buy(Gear.BALM)); assertFalse(s.buy(Back.MOON)); s.earn(9_000); var n = 0; while (s.buy(Gear.BALM)) n++; assertEquals(Gear.BALM.most, n); assertTrue(s.buy(Back.MOON)); val c = s.coins; assertFalse(s.buy(Back.MOON)); assertEquals(c, s.coins); s.use(Back.WAVE); assertEquals(Back.MOON, s.back) }
    @Test fun `what is bought makes a difference`() { val g = IntArray(Gear.entries.size) { 1 }; val r = Run(3, g); val p = Run(3); assertEquals(p.mine.size - 1, r.mine.size); assertTrue(Rules.coins(5, 9000, 1) > Rules.coins(5, 9000, 0)); for (b in Back.entries) Run(3, IntArray(Gear.entries.size), b).let { b.knack?.let { k -> assertEquals(1, it[k]) } } ; assertTrue(Run(3, IntArray(Gear.entries.size), Back.MOON).mine.take(5).any(Card::joker)) }
    @Test fun `wiping leaves the beginning`() { val s = Save(); s.earn(999); s.buy(Gear.PURSE); s.buy(Back.DRUM); s.beat(Foe.CAT); s.note(7, 1); s.wipe(); assertEquals(Save().line, s.line) }
    @Test fun `everything has words of its own`() {
        for (said in listOf(Foe.entries.map { Words.name(it) }, Foe.entries.map { Words.trick(it) }, Knack.entries.map { Words.name(it) }, Knack.entries.map { Words.effect(it) }, Gear.entries.map { Words.name(it) }, Gear.entries.map { Words.effect(it, 1) }, Back.entries.map { Words.name(it) }, Back.entries.map { Words.effect(it) })) { assertEquals(said.size, said.toSet().size); assertTrue(said.none { it.isBlank() }) }
        for (f in Foe.entries) assertEquals("$f: says something when it does something", f.every > 0f, Words.act(f).isNotEmpty())
    }
    @Test fun `no ad before the second run is over nor soon after another`() { val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180)) }
}
