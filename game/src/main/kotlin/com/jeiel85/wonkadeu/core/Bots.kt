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
fun play(bot: Bot, seed: Int, most: Int = 30, see: (Run, Event) -> Unit = { _, _ -> }): Played {
    val r = Run(seed); val p = Player(bot, seed); val rng = Random(seed + 1); val each = ArrayList<Float>(); var had = 0f
    while (!r.lost && r.stage < most) { when (r.phase) { Phase.READY, Phase.PLAY -> { r.step(1f / 60); p.step(r, 1f / 60) }; Phase.WON -> { each += r.time - had; had = r.time; r.offers().randomOrNull(rng)?.let(r::add); r.next() }; Phase.LOST -> Unit }; r.events.forEach { see(r, it) }; r.events.clear(); check(r.time < 3600) { "a table without end: $bot $seed ${r.stage}" } }
    return Played(r.stage, r.score, r.time, each, r.bestRally, r.best, r.mine.size >= Rules.MOST)
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double { goals.begin(); goals.top(Goal.BACKS_3, 1 + save.runs / 6); var watch: Watch? = null
    val p = play(bot, seed, 14, see = { r, e -> (watch ?: Watch(goals, r).also { watch = it }).see(e); if (e is Event.Won) { save.beat(r.foe); goals.top(Goal.MET_8, Foe.entries.count { save.foes[it.ordinal] > 0 }) } }); save.note(p.score, p.tables); return p.seconds + p.tables * 6.0 + 12 }

/** ./gradlew :game:balance -Pruns=20 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 20
    for (b in Bot.entries) { val p = (1..40).toList().parallelStream().map { play(b, it) }.toList(); println("$b: tables ${p.map { it.tables }.sorted()[20]}, score ${p.map { it.score }.sorted()[20]}, chain ${p.map { it.chain }.sorted()[20]}, rally ${p.map { it.rally }.sorted()[20]}, seconds a table ${p.flatMap { it.each }.sorted().let { l -> if (l.isEmpty()) 0f else l[l.size / 2] }}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
