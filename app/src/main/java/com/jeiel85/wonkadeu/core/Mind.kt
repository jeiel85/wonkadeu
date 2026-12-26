package com.jeiel85.wonkadeu.core

import kotlin.random.Random

/** What a player does on their turn: a card onto the pile (a 7 with the suit it names), or cards from the deck. */
class Move(val card: Int, val named: Int = ANY) { val takes get() = card < 0 }
val TAKE = Move(-1)

/** The three who sit across the table, from the one who plays any card that fits to the one who remembers. */
const val LEVELS = 3
val PLAYERS = listOf("곰", "여우", "부엉이")

/**
 * What the one across the table does now. They see what anyone at the table sees: their own hand, the pile, how many cards the other holds, and what the other could not follow.
 *  - The bear plays any card that fits, and names any suit.
 *  - The fox gets out of an attack with the weakest card that does, keeps jokers and 7s for when nothing else fits, attacks when the other is nearly out,
 *    likes a card that gives another turn if it has something to follow it with, and names the suit it holds most of.
 *  - The owl does as the fox, and also leaves the pile asking for the suit the other last could not follow whenever it can.
 */
fun choose(game: Game, level: Int, random: Random): Move {
    val hand = game.hands[game.turn]; val fits = game.playable; val other = game.hands[1 - game.turn].size
    if (fits.isEmpty()) return TAKE
    /** The suit this hand has most of once `card` is gone (spades first among equals). */
    fun most(card: Int) = (0..3).maxByOrNull { s -> hand.count { it != card && suit(it) == s } * 4 - s } ?: 0
    if (level <= 1) return fits[random.nextInt(fits.size)].let { Move(it, if (names(it)) random.nextInt(4) else ANY) }
    val avoid = if (level >= 3) game.lacks[1 - game.turn] else ANY
    fun named(card: Int) = if (!names(card)) ANY else if (avoid != ANY && hand.any { it != card && suit(it) == avoid }) avoid else most(card)
    if (game.pending > 0) return fits.minByOrNull { attack(it) * 100 + it }!!.let { Move(it, named(it)) }
    fun worth(card: Int): Int {
        val left = hand.filter { it != card }
        // The suit the pile would ask for afterwards, and whether this hand could go on from there.
        val then = if (joker(card)) ANY else if (names(card)) named(card) else suit(card)
        val follows = left.count { joker(it) || then == ANY || suit(it) == then || rank(it) == rank(card) }
        var w = 0
        if (left.isEmpty()) return 10_000
        // Precious cards are kept while something plainer fits; near the other's end, attacks come out.
        if (joker(card)) w -= 60 else if (names(card)) w -= 35
        if (attack(card) > 0) w += if (other <= 2) 90 + attack(card) * 5 else if (joker(card)) 0 else 8
        if (again(card)) w += if (follows > 0) 40 else -10
        // Shed the suit there is most of, keep company for what is left.
        w += hand.count { suit(it) == suit(card) } * 3 + follows * 2
        if (avoid != ANY && then == avoid) w += 25
        return w
    }
    val best = fits.maxByOrNull { worth(it) * 100 - it }!!
    return Move(best, named(best))
}

/** Games won and lost against each of the three, and who sits across now. */
class Record(saved: String = "") {
    var level = 1
        set(value) { field = value.coerceIn(1, LEVELS) }
    val won = IntArray(LEVELS)
    val lost = IntArray(LEVELS)

    init {
        // `1;level;won.won.won;lost.lost.lost`
        val p = saved.split(";")
        val w = p.getOrNull(2)?.split(".")?.map { it.toIntOrNull() }; val l = p.getOrNull(3)?.split(".")?.map { it.toIntOrNull() }
        if (p.size == 4 && p[0] == "1" && p[1].toIntOrNull() in 1..LEVELS && w?.size == LEVELS && l?.size == LEVELS && (w + l).all { it != null && it in 0..999_999 }) {
            level = p[1].toInt(); for (i in 0 until LEVELS) { won[i] = w[i]!!; lost[i] = l[i]!! }
        }
    }
    fun note(winner: Int) { if (winner == ME) won[level - 1] = (won[level - 1] + 1).coerceAtMost(999_999) else if (winner == THEM) lost[level - 1] = (lost[level - 1] + 1).coerceAtMost(999_999) }
    /** Forgets every game played; who sits across stays. */
    fun wipe() { won.fill(0); lost.fill(0) }
    val log get() = "1;$level;${won.joinToString(".")};${lost.joinToString(".")}"
}
