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

    @Test fun `a run goes on just as it stood`() {
        var won = 0; var lost = 0; var bombs = 0; var cries = 0
        for (seed in 1..12) {
            val r = Run(seed, IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }, Back.entries[seed % Back.entries.size]); val hand = Player(if (seed % 3 == 0) Bot.CASUAL else Bot.SKILLED, seed); val dice = kotlin.random.Random(seed); var t = 0; var was = -1
            fun same(): Run {
                val q = Run.read(r.line)!!; assertEquals(r.line.split(";").filterIndexed { i, _ -> i != 4 }, q.line.split(";").filterIndexed { i, _ -> i != 4 }); assertEquals(if (r.phase == Phase.PLAY) Phase.READY else r.phase, q.phase); assertEquals(r.foe, q.foe); assertEquals(r.top, q.top); for (k in Knack.entries) assertEquals(r[k], q[k])
                assertEquals("the same dice every time", q.offers(), Run.read(r.line)!!.offers()); for (k in 0 until minOf(r.open, r.mine.size)) if (r.bomb > 0) assertEquals(r.can(r.mine[k]), q.can(r.mine[k])); return Run.read(r.line)!!
            }
            while (!r.lost && r.stage < 6 && t++ < 60 * 400) {
                if (r.phase == Phase.WON) { won++; same(); r.offers().firstOrNull()?.let(r::add); same(); r.next() }
                r.step(1f / 60); hand.step(r, 1f / 60); r.events.clear(); if (r.played != was || t % 40 == 0) { was = r.played; if (r.bomb > 0) bombs++; if (r.last >= 0) cries++; same() }
            }
            if (r.lost) { lost++; val q = same(); q.revive(); assertEquals(Phase.READY, q.phase); assertTrue(q.mine.isNotEmpty() && q.his.isNotEmpty()) }
            // What was read plays on to an end like any other.
            val q = Run.read(r.line)!!; if (q.phase == Phase.READY) { val h = Player(Bot.SKILLED, seed); var k = 0; while ((q.phase == Phase.READY || q.phase == Phase.PLAY) && k++ < 60 * 300) { q.step(1f / 60); h.step(q, 1f / 60); q.events.clear() }; assertTrue(q.phase == Phase.WON || q.phase == Phase.LOST) }
        }
        assertTrue("won $won", won > 5); assertTrue("lost $lost", lost > 1); assertTrue("bombs $bombs", bombs > 10); assertTrue("cries $cries", cries > 5)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).line; assertNotNull(Run.read(good)); val p = good.split(";")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(2, "99"), with(3, "-1"), with(4, "9"), with(5, "0"), with(5, "99"), with(6, "2"), with(7, "3"), with(7, "99"), with(10, "0"), with(13, "-5"), with(18, "0,0"), with(18, p[18].replaceFirst("0", "9")), with(19, p[19] + ",0"), with(20, ""), with(20, p[20] + ",3"), with(23, ""), with(22, p[22].substringAfter(",")))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }

    @Test fun `every kind of table comes from the fourth on, never twice running, and does what it says`() {
        val met = HashSet<Rule>(); for (seed in 1..60) { val r = Run(seed); var was = Rule.PLAIN; for (s in 0..14) { val d = r.rule(s); if (s < Rules.ODD) assertEquals(Rule.PLAIN, d); if (d != Rule.PLAIN) assertTrue("$d twice", d != was); was = d; met += d } }; assertEquals(Rule.entries.toSet(), met)
        fun on(k: Rule): Run { for (seed in 1..999) { val r = Run(seed); if (r.rule(4) == k) { r.skip(4); assertEquals(k, r.rule); return r } }; error("none") }
        on(Rule.SHORT).let { assertEquals(Rules.FEW, it.mine.size); assertEquals(Rules.FEW, it.his.size) }; on(Rule.PLAIN).let { assertEquals(Rules.CARDS, it.mine.size) }
        fun fits(r: Run) = (0 until 52).count { r.can(it) }
        assertTrue(fits(on(Rule.STAIRS)) > fits(on(Rule.PLAIN)))
    }
}
