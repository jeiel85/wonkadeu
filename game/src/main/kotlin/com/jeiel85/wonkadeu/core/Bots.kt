package com.jeiel85.wonkadeu.core

import kotlin.random.Random

/** Plays by itself, to see how hard the tables are and whether a good eye matters. `pace`: seconds until a card is found and touched; `slip`: how often a wrong one is touched; `shout`: seconds until "one card!". */
enum class Bot(val pace: Float, val slip: Float, val shout: Float) { /** Touches any card. */ MASH(.55f, 1f, 1.0f), /** Looks for a card that fits. */ CASUAL(1.55f, .07f, .85f), /** Sees it at once, and which is best. */ SKILLED(1.0f, .03f, .62f) }

/** A hand that plays: told how much time went by, it does something when it is ready. */
class Player(private val bot: Bot, seed: Int) {
    private val rng = Random(seed); private var wait = 1f; private var seen = -1; private var idle = 0f
    fun step(r: Run, dt: Float) {
        if (r.phase != Phase.PLAY) return
        if (r.last >= 0) { if (r.lastFor > bot.shout * (.8f + rng.nextFloat() * .02f)) r.shout(); wait = bot.pace; return }
        // (An attack is noticed at once; a new card on the pile has to be looked at again.)
        val now = r.played * 2 + if (r.bomb > 0) 1 else 0; if (now != seen) { seen = now; wait = maxOf(wait, bot.pace * (if (r.bomb > 0) .75f else .6f)) }
        wait -= dt; if (wait > 0f) return; wait = bot.pace * (.75f + rng.nextFloat() * .5f); val n = minOf(r.open, r.mine.size)
        if (rng.nextFloat() < bot.slip) { r.play(rng.nextInt(n)); return }
        val fit = (0 until n).filter { r.hidden[it] <= 0f && r.can(r.mine[it]) }; if (fit.isEmpty()) { if (r.bomb == 0) { idle += 1; if (idle >= 2) { idle = 0f; r.draw() } }; return }; idle = 0f
        r.play(if (bot != Bot.SKILLED) fit.random(rng) else fit.maxBy { val c = r.mine[it]; val a = Rules.attack(c); val k = Card.rank(c); when { r.bomb > 0 -> if (k == Card.THREE) 1f else 9f - a * .3f; a > 0 -> if (r.his.size <= 4) 12f else 3f + a * .4f; k == Card.JACK -> 5f; k == Card.KING -> 6f; k == Card.THREE -> 1f; k == Card.QUEEN -> 6f; k == Card.SEVEN -> 2f; else -> 5f + (0 until n).count { j -> Card.suit(r.mine[j]) == Card.suit(c) } * .4f } })
    }
}
class Played(val tables: Int, val score: Int, val seconds: Float, val each: List<Float>, val rally: Int, val chain: Int, val buried: Boolean)
fun play(bot: Bot, seed: Int, most: Int = 30): Played {
    val r = Run(seed); val p = Player(bot, seed); val rng = Random(seed + 1); val each = ArrayList<Float>(); var had = 0f
    while (!r.lost && r.stage < most) { when (r.phase) { Phase.READY, Phase.PLAY -> { r.step(1f / 60); p.step(r, 1f / 60) }; Phase.WON -> { each += r.time - had; had = r.time; r.offers().randomOrNull(rng)?.let(r::add); r.next() }; Phase.LOST -> Unit }; r.events.clear(); check(r.time < 3600) { "a table without end: $bot $seed ${r.stage}" } }
    return Played(r.stage, r.score, r.time, each, r.bestRally, r.best, r.mine.size >= Rules.MOST)
}
