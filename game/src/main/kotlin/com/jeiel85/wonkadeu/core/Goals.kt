package com.jeiel85.wonkadeu.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Cards laid. */ CARD_20(Sort.ALL, 20, 30), /** One card quickly after another. */ CHAIN_4(Sort.ONCE, 4, 30), /** Cards the other had to take. */ FEED_5(Sort.ALL, 5, 30),
    /** People beaten in one run. */ WIN_1(Sort.RUN, 1, 30), /** "One card!" before the other says it. */ SHOUT_1(Sort.ALL, 1, 40), /** Jacks. */ FREEZE_3(Sort.ALL, 3, 40),
    WIN_2(Sort.RUN, 2, 40), /** Attacks stopped with a three. */ BLOCK_2(Sort.ALL, 2, 40), /** Tables won without a wrong card. */ CLEAN_1(Sort.ALL, 1, 50),
    CHAIN_7(Sort.ONCE, 7, 50), /** Jokers. */ JOKER_2(Sort.ALL, 2, 50), SCORE_3(Sort.RUN, 3_000, 50),
    /** An attack that goes to and fro. */ RALLY_3(Sort.ONCE, 3, 60), WIN_4(Sort.RUN, 4, 60), /** Queens. */ SEND_5(Sort.ALL, 5, 60),
    FEED_40(Sort.ALL, 40, 70), /** Tables won quickly. */ QUICK_1(Sort.ALL, 1, 70), /** Tables with a rule of their own. */ RULE_2(Sort.ALL, 2, 70),
    /** Cards for the other at once. */ BIG_7(Sort.ONCE, 7, 80), CHAIN_12(Sort.ONCE, 12, 80), WIN_6(Sort.RUN, 6, 80), /** Cards that a king took along. */ MARCH_15(Sort.ALL, 15, 90),
    /** Backs of cards. */ BACKS_3(Sort.ONCE, 3, 90), SHOUT_5(Sort.RUN, 5, 90), CLEAN_3(Sort.RUN, 3, 100), /** Different people beaten. */ MET_8(Sort.ONCE, 8, 100),
    RALLY_5(Sort.ONCE, 5, 110), WIN_8(Sort.RUN, 8, 120), BIG_12(Sort.ONCE, 12, 150), WIN_12(Sort.RUN, 12, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. */
class Watch(private val goals: Goals, private val run: Run) {
    private var at = -1; private var wrong = false; private var began = 0f
    fun see(e: Event) {
        when (e) {
            is Event.Start -> if (run.stage != at) { at = run.stage; wrong = false; began = run.time }
            is Event.Wrong -> wrong = true
            is Event.Slam -> if (e.who == ME) { goals.add(Goal.CARD_20); for (g in listOf(Goal.CHAIN_4, Goal.CHAIN_7, Goal.CHAIN_12)) goals.top(g, e.chain); if (Card.joker(e.card)) goals.add(Goal.JOKER_2); if (e.along) goals.add(Goal.MARCH_15); goals.top(Goal.SCORE_3, run.score) }
            is Event.Drew -> if (e.who == FOE && e.why == Why.ATTACK) { goals.add(Goal.FEED_5, e.cards); goals.add(Goal.FEED_40, e.cards); goals.top(Goal.BIG_7, e.cards); goals.top(Goal.BIG_12, e.cards) }
            is Event.Fuse -> { goals.top(Goal.RALLY_3, e.rally); goals.top(Goal.RALLY_5, e.rally) }
            is Event.Stopped -> if (e.who == ME) goals.add(Goal.BLOCK_2)
            is Event.Froze -> if (e.who == FOE) goals.add(Goal.FREEZE_3)
            is Event.Sent -> if (e.who == ME) goals.add(Goal.SEND_5)
            is Event.Shouted -> if (e.who == ME && e.owner == FOE) { goals.add(Goal.SHOUT_1); goals.add(Goal.SHOUT_5) }
            is Event.Won -> {
                for (g in listOf(Goal.WIN_1, Goal.WIN_2, Goal.WIN_4, Goal.WIN_6, Goal.WIN_8, Goal.WIN_12)) goals.top(g, run.stage + 1); goals.top(Goal.SCORE_3, run.score)
                if (!wrong) { goals.add(Goal.CLEAN_1); goals.add(Goal.CLEAN_3) }; if (run.time - began < SOON) goals.add(Goal.QUICK_1); if (run.rule != Rule.PLAIN) goals.add(Goal.RULE_2)
            }
            else -> Unit
        }
    }
    companion object { /** A table that took less than this was won quickly. */ const val SOON = 20f }
}
