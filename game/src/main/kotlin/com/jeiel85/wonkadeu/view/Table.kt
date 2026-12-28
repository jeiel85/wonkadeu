package com.jeiel85.wonkadeu.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.wonkadeu.core.Card
import com.jeiel85.wonkadeu.core.Event
import com.jeiel85.wonkadeu.core.FOE
import com.jeiel85.wonkadeu.core.Foe
import com.jeiel85.wonkadeu.core.Knack
import com.jeiel85.wonkadeu.core.ME
import com.jeiel85.wonkadeu.core.Phase
import com.jeiel85.wonkadeu.core.Rule
import com.jeiel85.wonkadeu.core.Rules
import com.jeiel85.wonkadeu.core.Run
import com.jeiel85.wonkadeu.core.Trick
import com.jeiel85.wonkadeu.core.Why
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** A table as it is seen, heard and felt: who sits there, the pile, my hand, cards that fly, and the hands that slam them. */
class Table(private val kit: Kit, private val ui: Ui, private val feel: Feel, val run: Run) {
    private val bits = Bits(kit); private val dice = Random(4)
    var time = 0f; private set
    /** Since the table was over. */
    var done = 0f; private set
    private var over = 0f; private var shake = 0f; private var stop = 0f; private var slow = 0f
    /** A card that lies on the pile, a little askew. */
    private class Lying(val card: Int, val x: Float, val y: Float, val turn: Float)
    private val pile = ArrayList<Lying>()
    /** A card on its way: from, to, how long it takes, what it does when it is there. */
    private class Fly(val card: Int, val x0: Float, val y0: Float, val t0: Float, val x1: Float, val y1: Float, val t1: Float, val long: Float, val size0: Float, val size1: Float, val late: Float, val hand: Int, val shown: Boolean, val then: () -> Unit) { var age = 0f }
    private val flies = ArrayList<Fly>()
    /** Where each of my open cards is now, so that they glide to their new places. */
    private class Held(val card: Int, var x: Float, var y: Float, var turn: Float) { var shake = 0f; var up = 0f }
    private val held = ArrayList<Held>()
    private var slap = FloatArray(2); private var slapX = FloatArray(2); private var slapY = FloatArray(2)
    private var hit = 0f; private var lean = 0f; private var bombPop = 0f; private var chainPop = 0f; private var shownScore = 0f; private var countPop = FloatArray(2); private var talk = ""; private var talkFor = 0f; private var gone = 0f
    private var cryX = 5f; private var cryY = 9f; private var enter = 0f; private var sign = ""; private var signFor = 0f; private var signColor = Ink.RED
    var taught = true
    private val foe get() = run.foe

    init { meet() }
    fun meet() { pile.clear(); pile += Lying(run.top, 0f, 0f, -6f); flies.clear(); held.clear(); done = 0f; hit = 0f; enter = 0f; talk = ""; talkFor = 0f; slow = 0f; signFor = 0f; slap.fill(0f); feel.sound("deal") }
    fun again() { done = 0f; meet() }

    // ---- Where things are
    private val cw = 2.5f; private val ch = 3.5f
    private val px get() = ui.w / 2; private val py get() = ui.h * .475f
    private val handY get() = ui.low + 2.75f
    private fun slotX(k: Int, n: Int): Float { val wide = min(ui.w - .5f, 10.4f) - cw; val step = min(2.05f, wide / max(1, n - 1)); return ui.w / 2 + (k - (n - 1) / 2f) * step }
    private fun slotY(k: Int, n: Int): Float { val d = k - (n - 1) / 2f; return handY - d * d * .05f }
    private fun slotTurn(k: Int, n: Int) = -(k - (n - 1) / 2f) * 2.6f
    private val shown get() = min(run.open, run.mine.size)
    private val deckX get() = px - 3.6f
    private val foeY get() = ui.h * .60f

    /** The finger comes down: on a card of mine, or on the deck. (At once, not when it is lifted: this is a game of speed.) */
    fun point(x: Float, y: Float) {
        if (run.phase != Phase.PLAY || slow > 0f) return
        if (run.last >= 0) return
        val n = shown; for (k in n - 1 downTo 0) if (abs(x - slotX(k, n)) < cw / 2 + .06f && abs(y - slotY(k, n)) < ch / 2 + .25f) { run.play(k); see(); return }
        if (abs(x - deckX) < 1.25f && abs(y - py) < 1.6f) { run.draw(); see() }
    }

    fun step(dt: Float) {
        time += dt; enter = min(1f, enter + dt * 2.2f); if (stop > 0f) { stop -= dt; return }
        val pace = if (slow > 0f) { slow -= dt; .3f } else 1f; val d = dt * pace
        bits.step(d); shake = max(0f, shake - d * (1.4f + shake * 4f)); hit = max(0f, hit - d); bombPop = max(0f, bombPop - d * 4f); chainPop = max(0f, chainPop - d * 5f); for (k in 0..1) { countPop[k] = max(0f, countPop[k] - d * 4f); slap[k] = max(0f, slap[k] - d * 4.2f) }; talkFor = max(0f, talkFor - d); signFor = max(0f, signFor - d); shownScore += (run.score - shownScore) * min(1f, d * 9f)
        var i = 0; while (i < flies.size) { val f = flies[i]; f.age += d; if (f.age >= f.long + f.late) { flies.removeAt(i); f.then() } else i++ }
        val tick = run.wait; over += d; var n = 0; while (over >= 1f / 60 && n < 5) { over -= 1f / 60; n++; run.step(1f / 60); see() }; if (n == 5) over = 0f
        if (run.phase == Phase.READY && tick.toInt() != run.wait.toInt()) feel.sound("tick")
        // My cards glide to their places.
        val m = shown; for (k in 0 until m) { if (k >= held.size) held += Held(run.mine[k], ui.w + 2f, handY, 0f) ; if (held[k].card != run.mine[k]) { val j = (k + 1 until held.size).firstOrNull { held[it].card == run.mine[k] }; if (j != null) held.add(k, held.removeAt(j)) else held.add(k, Held(run.mine[k], ui.w / 2 + 3.6f, ui.low + .2f, -20f)) }; val h = held[k]; val g = min(1f, d * 20f); h.x += (slotX(k, m) - h.x) * g; h.y += (slotY(k, m) - h.y) * g; h.turn += (slotTurn(k, m) - h.turn) * g; h.shake = max(0f, h.shake - d * 3f); val fit = run.bomb > 0 && run.on == ME && run.can(h.card); h.up += ((if (fit) .45f else 0f) - h.up) * g }; while (held.size > m) held.removeAt(held.lastIndex)
        if (run.phase == Phase.WON || run.phase == Phase.LOST) { if (flies.isEmpty() || done > 0f) done += dt; gone += d }; lean = MathUtils.lerp(lean, if (run.asleep > 0f) -1f else 0f, min(1f, d * 6f))
    }

    // ---- What happens
    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun see() { if (run.events.isEmpty()) return; val all = run.events.toList(); run.events.clear(); for (e in all) { seen(e); show(e) } }
    private fun say(t: String, color: Color, long: Float = 1f) { sign = t; signFor = long; signColor = color }
    private fun send(card: Int, x0: Float, y0: Float, t0: Float, x1: Float, y1: Float, t1: Float, long: Float, late: Float = 0f, hand: Int = -1, face: Boolean = true, s0: Float = 1f, s1: Float = 1f, then: () -> Unit = {}) { flies += Fly(card, x0, y0, t0, x1, y1, t1, long, s0, s1, late, hand, face, then) }
    private fun show(e: Event) {
        when (e) {
            is Event.Start -> { say("시작!", Ink.RED, .7f); feel.sound("shout", .5f, 1.3f) }
            is Event.Slam -> {
                val me = e.who == ME; val late = if (e.along) .07f * (flies.count { it.hand >= 0 } + 1) else 0f; val x = px + dice.nextFloat() * .9f - .45f; val y = py + dice.nextFloat() * .7f - .35f; val turn = (dice.nextFloat() - .5f) * 30f; val from = if (me) held.getOrNull(e.slot) else null
                if (me && from != null && !e.along) held.removeAt(e.slot); val strong = if (me) min(1f, .35f + e.chain * .07f) else .5f; val big = Rules.attack(e.card) > 0
                send(e.card, from?.x ?: if (me) slotX(2, 5) else px + (dice.nextFloat() - .5f) * 3f, from?.y ?: if (me) handY else foeY, from?.turn ?: 0f, x, y, turn, if (me) .085f else .13f, late, e.who, s0 = if (me) 1f else .62f) {
                    pile += Lying(e.card, x - px, y - py, turn); if (pile.size > 16) pile.removeAt(0); slap[e.who] = 1f; slapX[e.who] = x; slapY[e.who] = y; shake = max(shake, strong * if (big) 1.3f else .8f); bits.dust(x, y, if (me) 6 else 4, 3f + 2f * strong, Ink.CREAM, 1.1f); if (big) stop = .045f
                    val pitch = if (me) 1f + .045f * min(e.chain, 12) else .8f; feel.sound(if (e.along) "along" else if (me) "slam" else "slap", .55f + .45f * strong, pitch); feel.knock(if (me) 22 else 12, if (me) .55f + .4f * strong else .3f); if (me && e.chain >= 3 && !e.along) { chainPop = 1f; bits.word(if (e.chain % 5 == 0) "${e.chain}연타!!" else "${e.chain}연타", x + 1.7f, y + 1.7f, .55f + .04f * min(e.chain, 12), if (e.chain >= 8) Ink.RED else Ink.GOLD, .6f) }
                }
            }
            is Event.Wrong -> { held.getOrNull(e.slot)?.shake = 1f; feel.sound("wrong"); feel.knock(70, .6f); shake = max(shake, .2f) }
            is Event.Fuse -> { bombPop = 1f; feel.sound(if (e.rally > 1) "rally" else "fuse", min(1f, .6f + .1f * e.rally), min(1.9f, .9f + .13f * e.rally)); if (e.rally >= 3) { shake = max(shake, .4f + .08f * e.rally); bits.word("되받아치기 ${e.rally - 1}번!", px, py + 3.2f, .6f, Ink.GOLD, .8f) } }
            is Event.Stopped -> { feel.sound("stop"); feel.knock(60, .9f); bits.splinters(px, py, 22, 8f, Ink.BLUE, 1.6f); say(if (e.who == ME) "막았다!" else "막혔어요", if (e.who == ME) Ink.BLUE else Ink.DARK, .8f); shake = max(shake, .5f) }
            is Event.Drew -> drew(e)
            is Event.Froze -> { feel.sound("ice"); val y = if (e.who == ME) handY else foeY + 1.6f; bits.splinters(px, y, 18, 6f, Color.SKY, 1.5f); if (e.who == ME) { say("손이 얼었어요", Ink.BLUE, .8f); feel.knock(80, .8f) } }
            is Event.Wild -> { feel.sound("wild"); bits.strips(px, py, 10, 1.4f, 7f) }
            is Event.Sent -> { val me = e.who == ME; feel.sound("sent"); send(e.card, if (me) slotX(3, 5) else px, if (me) handY else foeY, 0f, if (me) px + 1f else slotX(3, 5), if (me) foeY + .5f else handY, 380f, .28f, face = false, s0 = .8f, s1 = .6f); countPop[1 - e.who] = 1f; bits.word(if (me) "한 장 보냈다" else "한 장 받았다", px, if (me) foeY + 2.6f else handY + 2.6f, .5f, if (me) Ink.GOLD else Ink.PAPER, .7f) }
            is Event.Turned -> { feel.sound("turned"); send(e.card, deckX, py, 0f, px, py, 8f, .16f, face = false) { pile += Lying(e.card, 0f, 0f, (dice.nextFloat() - .5f) * 20f); feel.sound("slap", .4f, 1.2f) } }
            is Event.Last -> { cryX = ui.w * (.27f + dice.nextInt(3) * .23f); cryY = ui.h * (.27f + dice.nextInt(3) * .11f); feel.sound("last"); feel.knock(40, .8f) }
            is Event.Shouted -> { val me = e.who == ME; feel.sound(if (me) "shout" else "late"); feel.knock(if (me) 90 else 60, 1f); shake = max(shake, .5f); if (me) bits.strips(cryX, cryY, 14, .8f, 9f); say(if (me) (if (e.owner == ME) "원카드!" else "원카드! 딱 걸렸어요") else if (e.owner == ME) "먼저 외쳤어요!" else "상대가 외쳤어요", if (me) Ink.RED else Ink.DARK, 1f) }
            is Event.Tricked -> tricked(e)
            is Event.Won -> { slow = .5f; feel.sound("won"); feel.knock(200, 1f); hit = 9f; stop = .12f; shake = 1f; say(if (e.buried) "카드에 파묻었다!" else "손 털었다!", Ink.RED, 2.4f); bits.strips(px, ui.h * .5f, 60, 4.5f, 15f); bits.word("+" + commas(e.points), px, py + 3f, .8f, Ink.GOLD, 1.4f) }
            is Event.Lost -> { feel.sound("lost"); feel.knock(260, .8f); shake = .9f; say(if (e.buried) "카드에 파묻혔어요" else "${Words.name(foe)} 승", Ink.DARK, 2.4f); if (e.buried) repeat(26) { val x = dice.nextFloat() * ui.w; send(0, x, ui.h + 3f, 0f, x, handY + dice.nextFloat() * 6f, dice.nextFloat() * 300f, .5f, it * .03f, face = false) { pile += Lying(-1, x - px, handY + dice.nextFloat() * 5f - py, dice.nextFloat() * 360f) } } }
        }
    }
    private fun drew(e: Event.Drew) {
        val me = e.who == ME; val hard = e.why == Why.ATTACK || e.why == Why.SHOUT; countPop[e.who] = 1f
        repeat(min(e.cards, 14)) { k -> val late = k * if (hard) .055f else .05f; send(0, deckX, py, 0f, if (me) slotX(dice.nextInt(5), 5) else px + (dice.nextFloat() - .5f) * 1.6f, if (me) handY else foeY + 2.6f + dice.nextFloat(), 300f + dice.nextFloat() * 200f, .14f, late, face = false, s0 = .9f, s1 = if (me) 1f else .55f) { feel.sound("card", if (hard) .9f else .5f, .9f + .05f * k); if (hard) { shake = max(shake, .22f + .03f * k); bits.dust(if (me) slotX(k % 5, 5) else px, if (me) handY else foeY + 3f, 3, 3f, Ink.PAPER) } } }
        if (!me && (hard || e.why == Why.FLAME)) hit = .5f + .06f * e.cards; if (hard) { feel.sound("burst"); feel.knock(60 + 12 * e.cards, 1f); if (e.cards >= 5) stop = .07f; bits.word("+${e.cards}", if (me) px + 3.2f else px + 2.8f, if (me) handY + 2.4f else foeY + 3.4f, .9f + .06f * min(e.cards, 14), if (me) Ink.PAPER else Ink.GOLD, 1f) } else if (e.why == Why.FLAME) bits.word("앗 뜨거 +${e.cards}", px, foeY + 3f, .55f, Ink.RED, .7f)
    }
    private fun tricked(e: Event.Tricked) {
        talk = Words.act(foe); talkFor = 1.5f; when (e.trick) {
            Trick.NAP -> { feel.sound("nap"); talkFor = 3f }; Trick.CHAT -> { feel.sound("trick"); talkFor = 0f }; Trick.CHOP -> { feel.sound("chop"); shake = .7f; feel.knock(120, 1f); bits.splinters(px, foeY, 18, 9f, Ink.CARD, 2f); say("손이 저려요", Ink.DARK, .8f) }
            Trick.HIDE -> feel.sound("trick", .8f, 1.2f); Trick.SLIP -> { feel.sound("sent"); send(0, px, foeY, 0f, px + 3.6f, ui.low + .6f, 400f, .35f, face = false, s0 = .6f); countPop[ME] = 1f }
            Trick.PAW -> { feel.sound("trick", 1f, 1.5f); held.getOrNull(e.slot)?.let { h -> send(0, h.x, h.y, 0f, px, foeY, 300f, .25f, face = false, s1 = .6f); send(0, px, foeY, 0f, h.x, h.y, -300f, .25f, face = false, s0 = .6f) } }; Trick.NONE, Trick.COUNT -> Unit
        }
    }

    // ---- What is seen
    fun draw() {
        val j = shake * shake * .32f; val dx = sin(time * 83f) * j; val dy = sin(time * 97f) * j; kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(dx, dy, 0f)
        room(); person(); table(); mine(); for (f in flies) fly(f); hands(); bits.draw(); alarm(); kit.batch.projectionMatrix = kit.batch.projectionMatrix.translate(-dx, -dy, 0f)
        head(); bits.words(ui.px); speech(); cry(); if (signFor > 0f) sign(); if (run.phase == Phase.READY) ready(); if (!taught) teach()
    }
    private fun room() { val p = kit.picture("land${run.stage / 3 % 4}"); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, ui.w / 2, ui.h / 2, p.regionWidth * k, p.regionHeight * k) }
    private fun card(c: Int, x: Float, y: Float, size: Float, turn: Float, face: Boolean, alpha: Float = 1f, dim: Float = 0f, shadow: Float = .10f) {
        val w = cw * size; val h = ch * size; val p = kit.picture(if (face && c >= 0) "card$c" else "back${run.back.ordinal}"); if (shadow > 0f) kit.draw(p, x + shadow, y - shadow * 1.5f, w, h, turn, Color.BLACK, .38f * alpha); kit.draw(p, x, y, w, h, turn, if (dim > 0f) Color(1 - dim, 1 - dim, 1 - dim * .8f, 1f) else Color.WHITE, alpha)
    }
    /** How tall he sits there: on a short screen smaller, so that his head stays under the dark band. */
    private val tall get() = min(6.9f, ui.high - 1.35f - (foeY - .5f))
    private fun person() {
        val struck = hit > 0f; val name = "foe${foe.ordinal}${if (struck) "h" else ""}"; val p = kit.picture(name); val w = tall * p.regionWidth / p.regionHeight; val wob = if (struck && hit < 8f) sin(time * 60f) * .12f else 0f; val breath = 1 + sin(time * 2.2f) * .008f; val come = Interpolation.swingOut.apply(enter); val y = foeY - .5f + tall / 2 * breath - (1 - come) * 6f + lean * .35f + if (struck) .15f else 0f
        kit.draw(p, px + wob, y, w * (if (struck) 1.05f else 1f), tall * breath, lean * 5f + if (struck) sin(time * 23f) * 2f else sin(time * 1.4f) * .7f, if (run.ice[FOE] > 0f) ICED else Color.WHITE)
        if (run.ice[FOE] > 0f) ui.fit("ice", px, y - .4f, tall * .78f, tall * .78f, alpha = min(.72f, run.ice[FOE] * 2f))
        // His cards from behind, as many as there are, in a wide fan that hides where the picture ends.
        val n = run.his.size; val fan = min(n, 14); val wide = min(6.4f, .62f * fan + .6f); for (k in 0 until fan) { val d = if (fan == 1) 0f else k / (fan - 1f) * 2 - 1; card(-1, px + d * wide / 2, foeY + .35f - d * d * .5f - (1 - come) * 5f, .58f, -d * 24f, false, shadow = .05f) }
        badge(px + 3.75f, foeY + .75f, n, FOE)
    }
    /** How many cards somebody holds. */
    private fun badge(x: Float, y: Float, n: Int, who: Int) { val z = 1.25f * (1 + countPop[who] * .4f); val many = n >= Rules.MOST - 5; kit.draw(kit.disc, x + .05f, y - .08f, z + .16f, z + .16f, 0f, Ink.NIGHT); kit.draw(kit.disc, x, y, z, z, 0f, if (n <= 2) Ink.RED else if (many) Ink.BLUE else Ink.PAPER); ui.title("$n", x, y, .74f * z / 1.25f, if (n <= 2 || many) Ink.PAPER else Ink.DARK) }
    private fun table() {
        // The deck, asking to be used when nothing of mine fits.
        val stuck = run.phase == Phase.PLAY && run.stuck; for (k in 0..3) card(-1, deckX - .04f * k, py + .06f * k, .74f, 3f, false, shadow = if (k == 0) .1f else 0f); if (stuck) { val a = .35f + .3f * sin(time * 9f); kit.draw(kit.soft, deckX, py, 4.2f, 5f, 0f, Ink.GOLD, a); ui.title("한 장 먹기", deckX, py - 1.75f, .42f, Ink.GOLD, shade = Ink.NIGHT) }
        for ((k, l) in pile.withIndex()) card(l.card, px + l.x, py + l.y, 1.06f, l.turn, l.card >= 0, shadow = if (k == pile.lastIndex) .13f else .05f)
        if (run.wild && run.bomb == 0 && pile.isNotEmpty() && run.phase == Phase.PLAY) { val l = pile.last(); for (k in 0..3) kit.draw(kit.disc, px + l.x + (k - 1.5f) * .62f, py + l.y - 2.25f + sin(time * 8f + k) * .08f, .42f, .42f, 0f, SUITS[k]) }
        chain(); if (run.bomb > 0) bomb()
        if (run.covered > 0f) { ui.fit("bubble", px, py + .2f, 7.6f, 5.6f, turn = sin(time * 30f) * .6f); ui.words(Words.act(foe), px, py + .3f, .42f, Ink.DARK, within = 5.2f) }
    }
    private fun bomb() {
        val me = run.on == ME; val part = (run.fuse / run.whole).coerceIn(0f, 1f); val z = (2.7f + .07f * run.bomb) * (1 + bombPop * .45f + (1 - part) * .12f * abs(sin(time * 22f))); val x = px + 2.9f; val y = py + if (me) -.5f else .9f; kit.draw(kit.soft, x, y, z * 1.8f, z * 1.8f, 0f, Ink.RED, .5f); ui.fit("bomb", x, y, z, z, turn = sin(time * 31f) * 5f); ui.title("+${run.bomb}", x - .1f, y - .15f, .95f * (1 + bombPop * .3f), Ink.GOLD, shade = Ink.NIGHT)
        kit.box(x - 1.2f, y - z / 2 - .3f, 2.4f, .26f, Ink.NIGHT); kit.box(x - 1.15f, y - z / 2 - .25f, 2.3f * part, .16f, if (part < .35f) Ink.RED else Ink.GOLD)
        for (k in 0..2) kit.draw(kit.puff[dice.nextInt(4)], x + z * .28f + dice.nextFloat() * .2f, y + z * .46f + dice.nextFloat() * .2f, .3f, .3f, dice.nextFloat() * 360, if (k == 0) Ink.PAPER else if (k == 1) Ink.GOLD else Ink.RED)
    }
    private fun chain() { if (run.chain < 2) return; val x = px + 3.7f; val y = py + if (run.bomb > 0) -2.9f else .1f; ui.title("×${min(run.chain, Rules.MOST_CHAIN)}", x, y, .95f * (1 + chainPop * .4f), if (run.chain >= 8) Ink.RED else Ink.GOLD, shade = Ink.NIGHT); kit.box(x - .8f, y - .85f, 1.6f, .18f, Ink.NIGHT); kit.box(x - .8f, y - .85f, 1.6f * (run.chainFor / Rules.LINK).coerceIn(0f, 1f), .18f, Ink.GOLD) }
    private fun mine() {
        val rest = run.mine.size - shown; for (k in 0 until min(rest, 6)) card(-1, ui.w - .55f - k * .05f, ui.low + .75f + k * .07f, .5f, -14f, false, shadow = if (k == 0) .06f else 0f)
        val n = held.size; val numb = run.lock > 0f || run.ice[ME] > 0f; val mustAnswer = run.bomb > 0 && run.on == ME; val waits = run.bomb > 0 && run.on == FOE || run.phase == Phase.READY
        for ((k, h) in held.withIndex()) { val hide = run.hidden[k] > 0f; val dim = if (numb) .45f else if (mustAnswer && !run.can(h.card)) .55f else if (waits) .25f else 0f; card(h.card, h.x + sin(h.shake * 40f) * h.shake * .25f, h.y + h.up + sin(time * 14f) * .06f * (h.up / .45f), 1f, h.turn, !hide, dim = dim, shadow = .08f); if (h.shake > .3f) ui.title("틀림", h.x, h.y + 2.2f, .5f, Ink.RED, shade = Ink.NIGHT) }
        if (run.ice[ME] > 0f) for (k in 0 until n step 2) ui.fit("ice", slotX(k, n) + .6f, handY, 3.6f, 3.6f, alpha = min(.75f, run.ice[ME] * 3f), turn = k * 40f); badge(.95f, handY + 2.35f, run.mine.size, ME)
    }
    private fun fly(f: Fly) { if (f.age < f.late) return; val t = ((f.age - f.late) / f.long).coerceIn(0f, 1f); val e = if (f.hand >= 0) t * t else t; val lift = if (f.hand >= 0) sin(t * MathUtils.PI) * .5f else 0f; card(f.card, MathUtils.lerp(f.x0, f.x1, e), MathUtils.lerp(f.y0, f.y1, e) + lift, MathUtils.lerp(f.size0, f.size1, e) * (1 + lift * .35f), MathUtils.lerp(f.t0, f.t1, e), f.shown, shadow = .16f) }
    /** The hand that slams comes down with the card and is drawn back at once. (It never lies over the corner that says what the card is: that has to be read.) */
    private fun hands() { for (who in 0..1) { val s = slap[who]; if (s <= 0f) continue; val t = 1 - s; val away = if (t < .2f) 0f else Interpolation.pow2In.apply((t - .2f) / .8f); val p = kit.picture("hand$who"); val h = if (who == ME) 5.6f else 5.0f; val w = h * p.regionWidth / p.regionHeight; val y = if (who == ME) slapY[who] - 3.1f - away * 8f else slapY[who] + 2.9f + away * 7f; kit.draw(p, slapX[who] + (if (who == ME) .5f else 1.1f), y, w, h, if (who == ME) 6f else -5f, Color.WHITE, min(1f, s * 3f)) } }
    /** The screen's edge turns red while an attack comes at me. */
    private fun alarm() { if (run.bomb == 0 || run.on != ME) return; val a = .25f + .25f * abs(sin(time * 13f)); for ((x, y, w) in listOf(Triple(0f, ui.h / 2, 90f), Triple(ui.w, ui.h / 2, -90f))) kit.draw(kit.fade, x + if (w > 0) .9f else -.9f, y, ui.h, 1.8f, w + 180f, Ink.RED, a); ui.title(if (run.mine.take(shown).any(run::can)) "받아쳐요!" else "으악!", px, handY + 2.55f, .8f * (1 + .06f * sin(time * 20f)), Ink.RED, shade = Ink.PAPER) }
    private fun head() {
        val y = ui.high - .75f; kit.draw(kit.picture("band"), ui.w / 2, ui.h - (ui.h - ui.high + 1.5f) / 2, ui.w + .6f, ui.h - ui.high + 1.5f, 0f, Ink.NIGHT, .92f); ui.title(commas((shownScore + .5f).toInt()), .45f, y, .74f, Ink.PAPER, Align.left, within = 3f)
        ui.title(Words.name(foe), ui.w / 2, y + .12f, .52f, Ink.GOLD, within = 3.4f); ui.words("${run.stage + 1}번째 자리" + if (run.rule == Rule.PLAIN) "" else " · ${Words.name(run.rule)}", ui.w / 2, y - .42f, .3f, if (run.rule == Rule.PLAIN) Ink.CREAM else Ink.GOLD); val had = Knack.entries.filter { run[it] > 0 }; for ((n, k) in had.withIndex()) if (n < 12) ui.fit("knack${k.ordinal}", .5f + n * .62f, ui.high - 1.95f, .56f, .56f)
    }
    private fun speech() { if (talkFor <= 0f || talk.isEmpty()) return; val a = min(1f, talkFor * 5f); kit.draw(kit.picture("bubble"), px - 3.2f, foeY + tall - 2.05f, -3.3f, 2.6f, 0f, Color.WHITE, a); ui.words(talk, px - 3.2f, foeY + tall - 1.95f, .38f, Ink.DARK, alpha = a, within = 2.3f) }
    /** "One card!": whoever is first. */
    private fun cry() {
        if (run.last < 0 || run.phase != Phase.PLAY) return; val t = run.lastFor; kit.box(0f, 0f, ui.w, ui.h, Ink.NIGHT, .5f); val z = Interpolation.swingOut.apply(min(1f, t * 9f)) * (1 + .05f * sin(time * 26f)); val own = run.last == ME
        ui.spot("원카드", cryX - 2f, cryY - 2f, 4f, 4f) {}; kit.draw(kit.disc, cryX + .08f, cryY - .16f, 4.2f * z, 4.2f * z, 0f, Ink.NIGHT); kit.draw(kit.disc, cryX, cryY, 4f * z, 4f * z, 0f, if (own) Ink.RED else Ink.GOLD); kit.draw(kit.disc, cryX, cryY, 3.6f * z, 3.6f * z, 0f, Ink.PAPER); kit.draw(kit.disc, cryX, cryY, 3.4f * z, 3.4f * z, 0f, if (own) Ink.RED else Ink.GOLD)
        ui.fit("horn", cryX, cryY + .75f * z, 1.5f * z, 1.2f * z, turn = sin(time * 30f) * 8f); ui.title("원카드!", cryX, cryY - .45f * z, .95f * z, if (own) Ink.PAPER else Ink.DARK); ui.title(if (own) "내가 먼저 외쳐요!" else "딱 한 장! 먼저 외쳐요!", px, max(ui.h * .72f, cryY + 3f), .7f, Ink.PAPER, shade = Ink.NIGHT)
    }
    /** The finger on "one card!" counts when it comes down. */
    fun shout(x: Float, y: Float): Boolean { if (run.last < 0 || kotlin.math.hypot(x - cryX, y - cryY) > 2.3f) return false; run.shout(); see(); return true }
    private fun sign() { val y = ui.h * .345f; val a = min(1f, signFor * 5f); val z = Interpolation.swingOut.apply(min(1f, (2.4f - min(2.4f, signFor)) * 4f + .5f)); kit.draw(kit.picture("bar"), px + .1f, y - .16f, 8.4f * z, 1.9f * z, -2f, Ink.NIGHT, .6f * a); kit.draw(kit.picture("bar"), px, y, 8.4f * z, 1.9f * z, -2f, signColor, a); ui.title(sign, px, y, .95f * z, Ink.PAPER, alpha = a, within = 7.4f) }
    private fun ready() { val c = px; ui.panel(c, ui.h * .345f, 8.6f, 2.3f, Ink.CREAM); ui.title(Words.name(foe), c, ui.h * .345f + .45f, .8f, Ink.DARK, within = 7.6f); ui.words(Words.trick(foe), c, ui.h * .345f - .5f, .44f, Ink.RED, within = 7.8f)
        if (run.rule != Rule.PLAIN) { val y = ui.h * .345f - 2.2f; ui.panel(c, y, 8.6f, 1.75f, Ink.GOLD); ui.title(Words.name(run.rule), c, y + .3f, .6f, Ink.DARK); ui.words(Words.effect(run.rule), c, y - .35f, .4f, Ink.DARK, within = 7.8f) } }
    /** What the first table has to say. */
    private fun teach() { if (run.stage > 0 || run.phase != Phase.PLAY || run.last >= 0 || signFor > 0f) return; val t = if (run.bomb > 0) (if (run.on == ME) "공격 카드나 3으로 받아쳐요" else "숫자만큼 카드를 먹여요") else if (run.stuck) "낼 것이 없으면 더미를 눌러 한 장 먹어요" else if (run.time < 9f) "바닥과 무늬나 숫자가 같은 카드를 눌러요" else if (run.time < 17f) "차례는 없어요. 먼저 내는 사람이 임자예요" else return; val y = handY + 2.75f; ui.panel(px + .5f, y, 8.2f, 1.05f, Ink.CREAM); ui.words(t, px + .5f, y, .42f, Ink.DARK, within = 7.4f) }
    /** The middle of what can be seen of a card: its right part lies under the next one. */
    private fun seen(k: Int, n: Int) = if (k == n - 1) slotX(k, n) else (slotX(k, n) - cw / 2 + min(slotX(k, n) + cw / 2, slotX(k + 1, n) - cw / 2)) / 2
    /** For tools/play.py: what lies where, in parts of the screen. */
    val where: String get() { val n = shown; val r = java.util.Locale.ROOT; return "cards " + (0 until n).joinToString(",") { "%d:%.3f:%.3f:%d".format(r, run.mine[it], seen(it, n) / ui.w, 1 - slotY(it, n) / ui.h, if (run.can(run.mine[it])) 1 else 0) } + " deck %.3f:%.3f cry %.3f:%.3f".format(r, deckX / ui.w, 1 - py / ui.h, cryX / ui.w, 1 - cryY / ui.h) }
    private companion object { val ICED: Color = Color.valueOf("9CC4F0"); val SUITS = listOf(Ink.DARK, Ink.RED, Ink.BLUE, Ink.GREEN) }
}
