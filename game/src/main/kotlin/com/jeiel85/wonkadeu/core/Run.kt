package com.jeiel85.wonkadeu.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Phase { /** Cards are dealt; nobody may play yet. */ READY, PLAY, /** I have no card left. */ WON, LOST }
const val ME = 0
const val FOE = 1

sealed class Event {
    class Start : Event()
    /** A card was slammed on the pile, from which open place it came, and which of my chain it is. */
    class Slam(val who: Int, val card: Int, val slot: Int, val chain: Int, /** One that a king took along. */ val along: Boolean = false) : Event()
    class Wrong(val slot: Int) : Event()
    /** An attack grew: against whom, how large it is now, how often it went to and fro. */
    class Fuse(val on: Int, val size: Int, val rally: Int) : Event()
    class Stopped(val who: Int, val size: Int) : Event()
    /** A queen sent a card over. */
    class Sent(val who: Int, val card: Int) : Event()
    /** So many cards for somebody. */
    class Drew(val who: Int, val cards: Int, val why: Why) : Event()
    class Froze(val who: Int, val seconds: Float) : Event()
    class Wild : Event()
    /** A new card was turned because nobody could go on. */
    class Turned(val card: Int) : Event()
    /** Somebody holds one card: who shouts first? */
    class Last(val who: Int) : Event()
    class Shouted(val who: Int, val owner: Int) : Event()
    class Tricked(val trick: Trick, val slot: Int) : Event()
    class Won(val points: Int, /** The other held too many cards. */ val buried: Boolean) : Event()
    class Lost(val buried: Boolean) : Event()
}
enum class Why { DECK, /** For a card that did not fit. */ WRONG, ATTACK, SHOUT, FLAME, SLIP }

/** One run: table after table, one person at each. Both play at the same time. Nothing here is drawn or heard: what happens is put into `events`. */
class Run(val seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), val back: Back = Back.PLAIN) {
    private var rng = Random(seed)
    private val knacks = IntArray(Knack.entries.size)
    operator fun get(k: Knack) = knacks[k.ordinal]
    private fun g(x: Gear) = gear[x.ordinal]
    val events = ArrayList<Event>()
    var stage = 0; private set
    val foe get() = Foe.entries[stage % Foe.entries.size]
    val lap get() = stage / Foe.entries.size
    /** The rule of a table: always the same for the same run, never the same twice running. */
    fun rule(at: Int): Rule = drawn(at).takeIf { it == Rule.PLAIN || it != drawn(at - 1) } ?: Rule.PLAIN
    private fun drawn(at: Int) = if (at < Rules.ODD) Rule.PLAIN else when (Random(seed * 53 + at).nextInt(5)) { 0 -> Rule.STAIRS; 1 -> Rule.HOT; 2 -> Rule.SHORT; else -> Rule.PLAIN }
    val rule get() = rule(stage)
    private val near get() = this[Knack.NEAR] > 0 || rule == Rule.STAIRS
    var phase = Phase.READY; private set
    /** The cards of both; the first of them lie open. (The other's are only seen from behind.) */
    val hands = arrayOf(ArrayList<Int>(), ArrayList<Int>())
    /** How many of mine lie open now. */
    var open = Rules.OPEN; private set
    private val deck = ArrayList<Int>(); private val pile = ArrayList<Int>()
    val top get() = pile.last()
    /** Anything may be laid on the pile: a seven lies there, or a joker. */
    var wild = false; private set
    private var before = -1; private var beforeWild = false; private var since = 9f
    /** An attack that is on its way: how large, against whom, and how long until it goes off. */
    var bomb = 0; private set
    var on = -1; private set
    var fuse = 0f; private set
    var whole = 1f; private set
    var rally = 0; private set
    val ice = FloatArray(2)
    /** My hand cannot play for so long, after a wrong touch. */
    var lock = 0f; private set
    /** Who holds one card and has not been shouted for (-1: nobody), and since when. */
    var last = -1; private set
    var lastFor = 0f; private set
    private var foeShout = 1f
    /** Open places of mine that lie face down, and for how long. */
    val hidden = FloatArray(Rules.WIDEST)
    /** The pile is talked over for so long. */
    var covered = 0f; private set
    var asleep = 0f; private set
    private var tricked = 0f; private var think = 0f; private var stall = 0f; private var dry = 0; var wait = Rules.READY; private set
    var chain = 0; private set
    var chainFor = 0f; private set
    var best = 0; private set
    var bestRally = 0; private set
    var score = 0; private set
    var time = 0f; private set
    var played = 0; private set
    val lost get() = phase == Phase.LOST
    val mine get() = hands[ME]
    val his get() = hands[FOE]
    private val pace get() = foe.pace * .72f.pow(lap)
    private fun Float.pow(n: Int): Float { var r = 1f; repeat(n) { r *= this }; return r }

    init { back.knack?.let { knacks[it.ordinal] = 1 }; table() }
    /** Goes on to the next table. */
    fun next() { check(phase == Phase.WON); stage++; table() }
    /** (For tests and pictures.) */
    fun skip(to: Int) { stage = to; table() }
    private fun table() {
        deck.clear(); deck += (0 until 54).shuffled(rng); pile.clear(); hands.forEach { it.clear() }
        fun take(rank: Int, side: Int) { val c = deck.firstOrNull { if (rank == 13) Card.joker(it) else Card.rank(it) == rank } ?: return; deck.remove(c); hands[side].add(min(hands[side].size, rng.nextInt(4)), c) }
        val few = if (rule == Rule.SHORT) Rules.FEW else 99; repeat(min(few, max(4, Rules.CARDS + 4 * lap - this[Knack.LIGHT] - g(Gear.WRIST)))) { mine += deck.removeAt(0) }; repeat(min(few, foe.cards)) { his += deck.removeAt(0) }
        repeat(this[Knack.JOKER]) { take(13, ME); if (mine.size > 5) deck += mine.removeAt(mine.lastIndex) }; for (b in foe.bring) { take(b, FOE); deck += his.removeAt(his.lastIndex) }
        // The first card is a plain one.
        val f = deck.indexOfFirst { Card.rank(it) in 3..9 && Card.rank(it) != Card.SEVEN }; pile += deck.removeAt(f)
        open = Rules.OPEN; wild = false; before = -1; since = 9f; bomb = 0; on = -1; rally = 0; ice.fill(0f); lock = 0f; last = -1; hidden.fill(0f); covered = 0f; asleep = 0f; tricked = foe.every * .7f; think = pace * 1.2f; stall = 0f; wait = Rules.READY + if (rule == Rule.PLAIN) 0f else Rules.READ; chain = 0; chainFor = 0f; phase = Phase.READY
    }

    // ---- What fits
    private fun fits(c: Int, on: Int, wild: Boolean, near: Boolean) = Card.joker(c) || wild || Card.suit(c) == Card.suit(on) || Card.rank(c) == Card.rank(on) || near && !Card.joker(on) && (Card.rank(c) - Card.rank(on)).let { it == 1 || it == -1 || it == 12 || it == -12 }
    /** An attack is answered by a card that is as strong as the last one or stronger, or stopped by a three. */
    private fun answers(c: Int) = Card.rank(c) == Card.THREE || Rules.attack(c) >= Rules.attack(top)
    /** Whether this card of mine may be laid now. */
    fun can(c: Int) = if (bomb > 0) on == ME && answers(c) else fits(c, top, wild, near) || since < Rules.BLINK && before >= 0 && fits(c, before, beforeWild, near)
    private fun foeCan(c: Int) = if (bomb > 0) on == FOE && answers(c) else fits(c, top, wild, foe.trick == Trick.COUNT || rule == Rule.STAIRS)
    private fun shown(side: Int) = hands[side].take(if (side == ME) open else Rules.OPEN)
    /** Whether I can do anything now but take a card. */
    val stuck get() = bomb == 0 && last < 0 && shown(ME).none(::can)

    // ---- What I do
    /** Lays the card at an open place. False: it does not fit, or now is not the time. */
    fun play(slot: Int): Boolean {
        if (phase != Phase.PLAY || slot !in 0 until min(open, mine.size) || last >= 0 || lock > 0f || ice[ME] > 0f) return false
        val c = mine[slot]; if (!can(c)) { events += Event.Wrong(slot); chain = 0; if (this[Knack.CALM] == 0) { lock = Rules.WRONG * (1 - .15f * g(Gear.BALM)); if (bomb == 0) give(ME, 1, Why.WRONG) }; return false }
        // (Laid on the other's card a blink too late: it counts all the same.)
        chain = if (chainFor > 0f) min(chain + 1, 99) else 1; chainFor = Rules.LINK; best = max(best, chain); lay(ME, slot, c); return true
    }
    /** Takes a card from the deck. */
    fun draw(): Boolean { if (phase != Phase.PLAY || last >= 0 || lock > 0f || ice[ME] > 0f || bomb > 0) return false; chain = 0; give(ME, 1, Why.DECK); return true }
    /** "One card!" */
    fun shout(): Boolean { if (phase != Phase.PLAY || last < 0) return false; shouted(ME); return true }

    private fun shouted(who: Int) {
        val owner = last; last = -1; events += Event.Shouted(who, owner); if (who == ME) score += 100 * (stage + 1)
        if (who != owner) give(owner, if (owner == ME) Rules.SHOUT else Rules.SHOUT_FOE, Why.SHOUT); think = pace * .8f
    }
    /** Lays a card of somebody on the pile, with everything that comes of it. */
    private fun lay(who: Int, slot: Int, c: Int) {
        val hand = hands[who]; hand.removeAt(slot); if (who == ME) { hidden[slot] = 0f; settle(slot) }
        before = top; beforeWild = wild; since = 0f; pile += c; wild = Card.joker(c) || Card.rank(c) == Card.SEVEN; stall = 0f; played++
        if (who == ME) score += 10 * min(chain, Rules.MOST_CHAIN) * (1 + stage / 4)
        events += Event.Slam(who, c, slot, if (who == ME) chain else 0)
        val other = 1 - who; val r = Card.rank(c); val a = Rules.attack(c)
        if (bomb > 0) when {
            r == Card.THREE -> { val n = bomb; bomb = 0; events += Event.Stopped(who, n); if (who == ME) score += n * 20; if (who == ME && this[Knack.THORN] > 0) give(FOE, (n + 1) / 2, Why.ATTACK) }
            else -> aim(other, bomb + a + extra(who, r))
        } else if (a > 0) { rally = 0; aim(other, a + extra(who, r)) }
        else if (r == Card.JACK) { ice[other] = Rules.ICE * if (who == ME) 1 + .35f * this[Knack.ICE] else .8f; events += Event.Froze(other, ice[other]) }
        else if (r == Card.SEVEN) events += Event.Wild()
        else if (r == Card.QUEEN) hand(who)
        else if (r == Card.KING) march(who, Card.suit(c))
        if (phase != Phase.PLAY) return
        if (who == ME && this[Knack.FLAME] > 0 && chain > 0 && chain % 5 == 0) give(FOE, this[Knack.FLAME], Why.FLAME)
        counted(who)
    }
    private fun extra(who: Int, rank: Int) = (if (rule == Rule.HOT) 1 else 0) + if (who != ME) lap else if (rank == Card.TWO) this[Knack.TWOS] else if (rank == Card.ACE) 2 * this[Knack.ACES] else 0
    /** A queen sends another card of the same hand over to the other. (Not the last one.) */
    private fun hand(who: Int) { val from = hands[who]; if (from.size < 2) return; val i = if (from.size > (if (who == ME) open else Rules.OPEN)) from.lastIndex else rng.nextInt(from.size); val c = from.removeAt(i); if (who == ME && i < open) { hidden[i] = 0f; settle(i) }; hands[1 - who] += c; events += Event.Sent(who, c); if (hands[1 - who].size >= Rules.MOST) over(who, true) }
    /** A king takes the next cards of its suit along. */
    private fun march(who: Int, suit: Int) {
        var n = 2 + if (who == ME) this[Knack.MARCH] else 0; val hand = hands[who]
        while (n-- > 0) { val i = hand.take(if (who == ME) open else Rules.OPEN).indexOfFirst { Card.suit(it) == suit && Card.rank(it) in 2..9 }; if (i < 0) return; val c = hand.removeAt(i); if (who == ME) { hidden[i] = 0f; settle(i); score += 10 * min(chain, Rules.MOST_CHAIN) }; pile += c; wild = Card.rank(c) == Card.SEVEN; played++; events += Event.Slam(who, c, i, if (who == ME) chain else 0, true) }
    }
    /** After a card went from an open place: the next that waits comes to it; without any, the open ones move together. */
    private fun settle(slot: Int) {
        if (open > Rules.OPEN) { open--; for (k in slot until Rules.WIDEST - 1) hidden[k] = hidden[k + 1]; hidden[Rules.WIDEST - 1] = 0f }
        else if (mine.size >= open) mine.add(slot, mine.removeAt(open - 1))
        else { for (k in slot until Rules.WIDEST - 1) hidden[k] = hidden[k + 1]; hidden[Rules.WIDEST - 1] = 0f }
    }
    private fun aim(at: Int, size: Int) { bomb = min(size, 20); on = at; rally++; bestRally = max(bestRally, rally); val can = shown(at).any(::answers); whole = if (at == FOE) max(.5f, pace * .62f) else if (can) Rules.FUSE + .25f * g(Gear.GLOVE) else Rules.QUICK; fuse = whole; if (at == FOE) think = whole * (.55f + rng.nextFloat() * .35f); events += Event.Fuse(at, bomb, rally) }
    /** The table is over: somebody has no card left, or the other is buried in cards. */
    private fun over(winner: Int, buried: Boolean) { bomb = 0; on = -1; last = -1; if (winner == ME) { phase = Phase.WON; val p = 300 * (stage + 1) + his.size * 40 * (1 + stage / 4); score += p; events += Event.Won(p, buried) } else { phase = Phase.LOST; events += Event.Lost(buried) } }
    private fun counted(who: Int) {
        if (hands[who].isEmpty()) over(who, false)
        else if (hands[who].size == 1) { last = who; lastFor = 0f; foeShout = foe.shout * .93f.pow(lap) * (if (who == ME) 1.15f else .82f) * (.85f + rng.nextFloat() * .3f) * (1 + .22f * this[Knack.VOICE]); events += Event.Last(who) }
    }
    private fun give(who: Int, n: Int, why: Why) {
        var k = 0; while (k < n && hands[who].size < Rules.MOST) { val c = fresh() ?: break; k++; if (who == ME) { if (open < Rules.WIDEST && mine.size >= open) { mine.add(open, c); open++ } else if (mine.size < open) mine += c else mine += c } else his.add(rng.nextInt(his.size + 1), c) }
        if (last == who && hands[who].size > 1) last = -1; if (k > 0) events += Event.Drew(who, k, why); stall = 0f; if (hands[who].size >= Rules.MOST) over(1 - who, true)
    }
    private fun fresh(): Int? { if (deck.isEmpty()) { val t = pile.removeAt(pile.lastIndex); deck += pile.shuffled(rng); pile.clear(); pile += t }; return if (deck.isEmpty()) null else deck.removeAt(0) }

    // ---- Time
    fun step(dt: Float) {
        if (phase == Phase.READY) { wait -= dt; if (wait <= 0f) { phase = Phase.PLAY; events += Event.Start() }; return }
        if (phase != Phase.PLAY) return
        time += dt; since += dt; lock = max(0f, lock - dt); covered = max(0f, covered - dt); for (k in hidden.indices) hidden[k] = max(0f, hidden[k] - dt)
        // While somebody has to shout everything else stands still.
        if (last >= 0) { lastFor += dt; if (lastFor >= foeShout) shouted(FOE); return }
        for (k in 0..1) ice[k] = max(0f, ice[k] - dt); if (chainFor > 0f && bomb == 0) { chainFor -= dt; if (chainFor <= 0f) chain = 0 }; asleep = max(0f, asleep - dt)
        if (bomb > 0) { fuse -= dt; if (on == FOE) answer(dt); if (bomb > 0 && fuse <= 0f) burst(); return }
        think(dt); if (phase != Phase.PLAY || bomb > 0 || last >= 0) return
        if (shown(ME).none(::can) && shown(FOE).none(::foeCan)) { stall += dt; if (stall >= Rules.STALL) { stall = 0f; fresh()?.let { before = top; beforeWild = wild; since = 0f; pile += it; wild = Card.joker(it) || Card.rank(it) == Card.SEVEN; events += Event.Turned(it); think = max(think, pace * .6f) } } } else stall = 0f
        trick(dt)
    }
    private fun burst() { val n = bomb; val who = on; bomb = 0; on = -1; val real = if (who == ME) max(1, n - this[Knack.PAD]) else n; if (who == FOE) score += n * 25 * (1 + stage / 4); if (who == ME) { chain = 0; chainFor = 0f } else chainFor = Rules.LINK; give(who, real, Why.ATTACK); think = pace * if (who == FOE) 1.1f else .8f; rally = 0 }
    /** The other tries to answer an attack. */
    private fun answer(dt: Float) {
        if (ice[FOE] > 0f || asleep > 0f) return; think -= dt; if (think > 0f) return; think = 9f
        val c = shown(FOE).withIndex().filter { answers(it.value) }; if (c.isEmpty() || rng.nextFloat() > .30f + .6f * foe.wit) return
        // (Whoever is clever sends it back or adds to it, and stops it only if there is nothing else.)
        val best = c.maxBy { (_, v) -> if (rng.nextFloat() > foe.wit) rng.nextFloat() else if (Card.rank(v) == Card.THREE) .5f else 9f - Rules.attack(v) }; lay(FOE, best.index, best.value)
    }
    private fun think(dt: Float) {
        if (ice[FOE] > 0f || asleep > 0f) return; think -= dt; if (think > 0f) return
        think = pace * (.75f + rng.nextFloat() * .5f); val fit = shown(FOE).withIndex().filter { foeCan(it.value) }
        if (fit.isEmpty()) { if (++dry >= 3 && his.size < 14) { dry = 0; give(FOE, 1, Why.DECK) } else think *= .5f; return }; dry = 0
        val best = if (rng.nextFloat() > foe.wit) fit.random(rng) else fit.maxBy { (_, v) -> worth(v) }; lay(FOE, best.index, best.value)
    }
    /** How much the other would like to lay this card now. */
    private fun worth(c: Int): Float { val r = Card.rank(c); val a = Rules.attack(c); return when { a > 0 -> if (mine.size <= 4) 9f + a else 2f + a * .2f; r == Card.JACK -> if (mine.size <= 5) 8f else 4f; r == Card.KING -> 3f + his.take(Rules.OPEN).count { Card.suit(it) == Card.suit(c) }; r == Card.THREE -> 1f; r == Card.QUEEN -> 5f; r == Card.SEVEN -> if (his.size <= 3) 5f else 2.5f; else -> 3f + his.take(Rules.OPEN).count { Card.suit(it) == Card.suit(c) } * .5f } }
    private fun trick(dt: Float) {
        if (foe.every <= 0f) return; tricked -= dt; if (tricked > 0f) return; tricked = foe.every * (.8f + rng.nextFloat() * .4f); val n = min(open, mine.size); if (n == 0) return; var slot = -1
        when (foe.trick) {
            Trick.NAP -> asleep = 3.2f; Trick.CHAT -> covered = 1.5f; Trick.CHOP -> { ice[ME] = max(ice[ME], 1.1f) }
            Trick.HIDE -> { slot = (0 until n).filter { hidden[it] <= 0f }.randomOrNull(rng) ?: return; hidden[slot] = 3.5f }
            Trick.SLIP -> { if (mine.size >= Rules.MOST - 1 || his.size < 3) return; val c = his.removeAt(his.lastIndex); mine += c; if (last == ME) last = -1 }
            Trick.PAW -> { if (his.size < 2 || mine.size < 2) return; slot = (0 until n).maxBy { val c = mine[it]; if (Card.joker(c)) 9f else if (can(c)) 5f else if (answers(c)) 3f else rng.nextFloat() }; val i = his.lastIndex; val c = mine[slot]; mine[slot] = his[i]; his[i] = c; hidden[slot] = 0f }
            Trick.NONE, Trick.COUNT -> return
        }
        events += Event.Tricked(foe.trick, slot)
    }

    /** The run as it stands, as one line: what is left of it when the system closes the game. The cards lie as they lay; what only lasts a moment (ice, a chain, cards turned down) is not in it. */
    val line: String get() = (listOf(1, seed, back.ordinal, stage, phase.ordinal, open, if (wild) 1 else 0, bomb, on, rally, last, best, bestRally, score, played, (time * 10).roundToInt(), (whole * 1000).roundToInt(), (foeShout * 1000).roundToInt()) + listOf(knacks.toList(), gear.toList(), mine, his, deck, pile).map { it.joinToString(",") }).joinToString(";")

    // ---- Between the tables
    fun offers(): List<Knack> = Knack.entries.filter { this[it] < it.most }.shuffled(rng).take(Rules.OFFERS)
    fun add(k: Knack) { check(this[k] < k.most); knacks[k.ordinal]++ }
    /** Lost, and going on all the same: half of my cards are gone, and the other takes three. */
    fun revive() { check(lost); val n = max(2, mine.size / 2); while (mine.size > n) deck += mine.removeAt(mine.lastIndex); open = Rules.OPEN; hidden.fill(0f); repeat(3) { fresh()?.let { his += it } }; bomb = 0; on = -1; last = -1; ice.fill(0f); lock = 0f; chain = 0; covered = 0f; asleep = 0f; wait = Rules.READY; think = pace * 1.2f; phase = Phase.READY }

    companion object {
        /** The run that wrote this line; null where the line makes no sense. A table that was being played begins with the moment of getting ready. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 24 || p[0] != "1") return null
            val n = p.subList(0, 18).map { it.toIntOrNull() ?: return null }; val back = Back.entries.getOrNull(n[2]) ?: return null; val phase = Phase.entries.getOrNull(n[4]) ?: return null
            if (n[3] !in 0..9999 || n[5] !in Rules.OPEN..Rules.WIDEST || n[6] !in 0..1 || n[7] !in 0..20 || n[8] !in -1..1 || n[7] > 0 && n[8] < 0 || n[10] !in -1..1 || n.drop(11).any { it < 0 } || n[9] < 0) return null
            fun numbers(s: String): List<Int>? = if (s.isEmpty()) emptyList() else s.split(",").map { it.toIntOrNull() ?: return null }
            val l = p.drop(18).map { numbers(it) ?: return null }; if (l[0].size != Knack.entries.size || Knack.entries.any { l[0][it.ordinal] !in 0..it.most } || l[1].size != Gear.entries.size || Gear.entries.any { l[1][it.ordinal] !in 0..it.most }) return null
            // (Every card is somewhere, and only once.)
            if (l.drop(2).flatten().sorted() != (0 until 54).toList() || l[5].isEmpty() || n[10] >= 0 && l[2 + n[10]].size != 1 || phase.ordinal <= Phase.PLAY.ordinal && (l[2].isEmpty() || l[3].isEmpty())) return null
            // (Dice of its own from here on, the same every time this line is read.)
            val r = Run(n[1], l[1].toIntArray(), back); r.rng = Random(line.hashCode()); r.stage = n[3]; r.table(); l[0].forEachIndexed { i, v -> r.knacks[i] = v }
            r.mine.clear(); r.mine += l[2]; r.his.clear(); r.his += l[3]; r.deck.clear(); r.deck += l[4]; r.pile.clear(); r.pile += l[5]
            r.phase = if (phase == Phase.PLAY) Phase.READY else phase; r.open = n[5]; r.wild = n[6] == 1; r.bomb = n[7]; r.on = n[8]; r.rally = n[9]; r.last = n[10]; r.best = n[11]; r.bestRally = n[12]; r.score = n[13]; r.played = n[14]; r.time = n[15] / 10f; r.whole = n[16] / 1000f; r.fuse = r.whole; r.foeShout = n[17] / 1000f; r.events.clear(); return r
        }
    }
}
