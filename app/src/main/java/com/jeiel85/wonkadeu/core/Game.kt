package com.jeiel85.wonkadeu.core

import kotlin.random.Random

/*
 * One Card, for two: get rid of your hand first.
 * A card goes onto the pile if it has the pile's suit or the rank of the card on top. Who cannot (or will not) play takes a card from the deck.
 * 2, A and the jokers make the other take cards (2, 3, 5 and 7); under such an attack the only way out is an attack card that fits and is not weaker, which passes
 * the whole count back. J, Q and K give another turn. A 7 names the suit to follow. A hand of LIMIT cards has lost.
 *
 * Cards are numbers: 0..51 are suit * 13 + rank (suits: spade, heart, diamond, club; ranks: A, 2..10, J, Q, K), 52 the black joker, 53 the colour joker.
 */
const val CARDS = 54
const val BLACK_JOKER = 52
const val COLOUR_JOKER = 53
const val HAND = 7
const val LIMIT = 16
const val ME = 0
const val THEM = 1
const val NOBODY = -1
/** "Any suit": what the pile asks for after a joker. */
const val ANY = -1
val SUITS = listOf("스페이드", "하트", "다이아몬드", "클로버")
val RANKS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")

fun joker(card: Int) = card >= BLACK_JOKER
fun suit(card: Int) = if (joker(card)) ANY else card / 13
fun rank(card: Int) = if (joker(card)) -1 else card % 13
/** How many cards a card makes the other take; 0 for a card that does not attack. */
fun attack(card: Int) = when { card == COLOUR_JOKER -> 7; card == BLACK_JOKER -> 5; rank(card) == 0 -> 3; rank(card) == 1 -> 2; else -> 0 }
/** Whether a card gives who played it another turn. */
fun again(card: Int) = !joker(card) && rank(card) >= 10
/** Whether a card names the suit to follow. */
fun names(card: Int) = !joker(card) && rank(card) == 6
fun name(card: Int) = when (card) { BLACK_JOKER -> "검은 조커"; COLOUR_JOKER -> "색 조커"; else -> "${SUITS[suit(card)]} ${RANKS[rank(card)]}" }

class Game(saved: String = "", seed: Int = Random.nextInt(1, 1_000_000)) {
    var seed = seed; private set
    /** The deck (its last card is the next to be taken), the pile (its last card is on top), and the two hands. */
    val deck = ArrayList<Int>()
    val pile = ArrayList<Int>()
    val hands = listOf(ArrayList<Int>(), ArrayList<Int>())
    var turn = ME; private set
    /** How many cards who is to move must take unless they pass the attack on; 0 when there is none. */
    var pending = 0; private set
    /** The suit the pile asks for: the suit of the card on top, the suit a 7 named, or ANY after a joker. */
    var wants = ANY; private set
    /** How often the pile has been turned over into a new deck. */
    var turned = 0; private set
    var winner = NOBODY; private set
    /** The suit each side last could not follow (they took a card instead of playing), or ANY: something everyone at the table has seen. */
    val lacks = intArrayOf(ANY, ANY)
    val top get() = pile.last()
    val over get() = winner != NOBODY
    /** Whether something was played since the cards were dealt, and the game is not over: such a one can be gone on with. */
    val under get() = !over && (pile.size > 1 || turned > 0 || hands.any { it.size != HAND })

    init { if (!read(saved)) deal() }

    private fun deal() {
        deck.clear(); pile.clear(); hands.forEach { it.clear() }
        val r = Random(seed); deck.addAll((0 until CARDS).shuffled(r))
        repeat(HAND) { for (h in hands) h.add(deck.removeAt(deck.lastIndex)) }
        // The first card of the pile is a plain one: the first to come off the deck that does nothing special.
        val first = deck.last { attack(it) == 0 && !again(it) && !names(it) }; deck.remove(first); pile.add(first)
        wants = suit(first); turn = if (r.nextBoolean()) ME else THEM; pending = 0; turned = 0; winner = NOBODY; lacks.fill(ANY)
        hands.forEach { it.sort() }
    }

    /** `1;seed;turn;pending;wants;turned;winner;lacks;deck;pile;mine;theirs`, cards as numbers with dots between: taken only if it is a whole game, every card there once. */
    private fun read(saved: String): Boolean {
        val p = saved.split(";"); if (p.size != 12 || p[0] != "1") return false
        val n = p.subList(1, 7).map { it.toIntOrNull() ?: return false }
        fun cards(s: String): List<Int>? = if (s.isEmpty()) emptyList() else s.split(".").map { it.toIntOrNull() ?: return null }
        val lack = cards(p[7]) ?: return false; val d = cards(p[8]) ?: return false; val pl = cards(p[9]) ?: return false; val a = cards(p[10]) ?: return false; val b = cards(p[11]) ?: return false
        if ((d + pl + a + b).sorted() != (0 until CARDS).toList() || pl.isEmpty() || lack.size != 2 || lack.any { it !in ANY..3 }) return false
        val (seed, turn, pending, wants, turned) = n; val winner = n[5]
        if (seed < 1 || turn !in ME..THEM || pending !in 0..60 || wants !in ANY..3 || turned < 0 || winner !in NOBODY..THEM) return false
        // What the pile asks for goes with the card on top; an attack is only pending on an attack card; a game that is over has a reason to be.
        val top = pl.last()
        if (joker(top) != (wants == ANY) || (!joker(top) && !names(top) && wants != suit(top)) || (pending > 0 && attack(top) == 0)) return false
        if (winner == NOBODY && (a.isEmpty() || b.isEmpty() || a.size >= LIMIT || b.size >= LIMIT)) return false
        if (winner != NOBODY && listOf(a, b)[winner].isNotEmpty() && listOf(a, b)[1 - winner].size < LIMIT) return false
        this.seed = seed; this.turn = turn; this.pending = pending; this.wants = wants; this.turned = turned; this.winner = winner
        lacks[0] = lack[0]; lacks[1] = lack[1]; deck.addAll(d); pile.addAll(pl); hands[ME].addAll(a); hands[THEM].addAll(b)
        return true
    }
    val log get() = "1;$seed;$turn;$pending;$wants;$turned;$winner;${lacks.joinToString(".")};" + listOf(deck, pile, hands[ME], hands[THEM]).joinToString(";") { it.joinToString(".") }

    /** Whether a card may go onto the pile now. */
    fun fits(card: Int): Boolean {
        if (over) return false
        // Under attack: only an attack that is not weaker, and that fits (the same rank, the same suit, or a joker on anything; on a joker, only a joker).
        if (pending > 0) return attack(card) >= attack(top) && (joker(card) || (!joker(top) && (rank(card) == rank(top) || suit(card) == suit(top))))
        return joker(card) || wants == ANY || suit(card) == wants || rank(card) == rank(top)
    }
    /** The cards of the hand to move that may be played. */
    val playable get() = if (over) emptyList() else hands[turn].filter { fits(it) }
    /** How many cards who is to move takes if they take: the attack's count, or one. */
    val toTake get() = if (pending > 0) pending else 1

    /**
     * Who is to move plays a card from their hand; a 7 comes with the suit it names (without one, its own). Gives whether it was played.
     * The last card played wins, whatever it is.
     */
    fun play(card: Int, named: Int = ANY): Boolean {
        if (over || card !in hands[turn] || !fits(card) || (named != ANY && (!names(card) || named !in 0..3))) return false
        hands[turn].remove(card); pile.add(card)
        wants = if (joker(card)) ANY else if (names(card) && named != ANY) named else suit(card)
        pending += attack(card)
        if (hands[turn].isEmpty()) { winner = turn; pending = 0; return true }
        if (!again(card)) turn = 1 - turn
        return true
    }

    /** Who is to move takes cards from the deck: all an attack counts, or one. Their turn is over. A hand grown to LIMIT has lost. Gives how many were taken. */
    fun take(): Int {
        if (over) return 0
        // Taking one card of their own will, they show that they do not have the suit the pile asks for (or would not play it).
        if (pending == 0) lacks[turn] = wants
        var taken = 0
        repeat(toTake) {
            if (deck.isEmpty()) turnOver()
            if (deck.isNotEmpty()) { hands[turn].add(deck.removeAt(deck.lastIndex)); taken++ }
        }
        hands[turn].sort(); pending = 0
        if (hands[turn].size >= LIMIT) winner = 1 - turn else turn = 1 - turn
        return taken
    }

    /** The deck is used up: the pile, all but its top card, is shuffled into a new deck. */
    private fun turnOver() {
        if (pile.size < 2) return
        val under = pile.subList(0, pile.size - 1); deck.addAll(under.shuffled(Random(seed * 31L + ++turned))); under.clear()
    }

    /** A new game at the same table: other cards. */
    fun again() { seed = seed % 1_000_000 + 1; deal() }
}
