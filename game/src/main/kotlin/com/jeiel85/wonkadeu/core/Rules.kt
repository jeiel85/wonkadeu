package com.jeiel85.wonkadeu.core

/** A card is a number: suit * 13 + rank (0 is the ace, 10 the jack, 12 the king), then the two jokers. */
object Card {
    const val BLACK = 52
    const val RED = 53
    const val ACE = 0; const val TWO = 1; const val THREE = 2; const val SEVEN = 6; const val JACK = 10; const val QUEEN = 11; const val KING = 12
    fun joker(c: Int) = c >= BLACK
    fun suit(c: Int) = if (joker(c)) -1 else c / 13
    fun rank(c: Int) = if (joker(c)) -1 else c % 13
    fun of(suit: Int, rank: Int) = suit * 13 + rank
}

/** Every number that decides how a table goes. */
object Rules {
    /** So many cards of a hand are open; the others wait below them. After an attack a few more can lie open. */
    const val OPEN = 5
    const val WIDEST = 7
    const val CARDS = 8
    /** Whoever holds so many cards is buried in them and has lost. */
    const val MOST = 20
    /** Who touches a card that does not fit cannot play for so long. */
    const val WRONG = .5f
    /** A card that fitted what lay there so shortly ago is still taken: the other was only a blink faster. */
    const val BLINK = .28f
    /** Until an attack goes off: when there is something to answer it with, and when there is not. */
    const val FUSE = 2.1f
    const val QUICK = .75f
    const val ICE = 1.5f
    /** One card after another within so many seconds is a chain. */
    const val LINK = 1.9f
    const val MOST_CHAIN = 10
    /** When neither has a card that fits, a new one is turned after so long. */
    const val STALL = .9f
    const val READY = 1.6f
    /** From this table on (0 is the first) some have a rule of their own; so much longer it is read. */
    const val ODD = 3
    const val READ = .9f
    const val FEW = 5
    /** For having forgotten to shout: so many cards. */
    const val SHOUT = 2
    const val SHOUT_FOE = 3
    const val OFFERS = 3
    /** What a card gives the other. */
    fun attack(c: Int) = when { c == Card.RED -> 7; c == Card.BLACK -> 5; Card.rank(c) == Card.ACE -> 3; Card.rank(c) == Card.TWO -> 2; else -> 0 }
    /** Papers (the coins of this game) for a run. */
    fun coins(beaten: Int, score: Int, purse: Int) = ((beaten * 8 + score / 260) * (1 + .2f * purse)).toInt()
}

/** What the hand has learned: one is chosen after every table. */
enum class Knack(val most: Int) {
    /** A number one higher or lower fits too. */ NEAR(1),
    /** Twos give more. */ TWOS(3),
    /** Aces give more. */ ACES(2),
    /** The other stays frozen longer. */ ICE(3),
    /** A king takes more along. */ MARCH(2),
    /** Attacks on me are smaller. */ PAD(3),
    /** The other is slower to shout. */ VOICE(2),
    /** Every fifth card of a chain gives the other one. */ FLAME(2),
    /** Fewer cards to begin with. */ LIGHT(3),
    /** Begins with a joker in the hand. */ JOKER(2),
    /** A three throws half of the attack back. */ THORN(1),
    /** A wrong touch costs nothing. */ CALM(1);
}

/** What is special about a table, from the fourth on, for both: numbers beside each other fit, attacks give one more, few cards to begin with. */
enum class Rule { PLAIN, STAIRS, HOT, SHORT }

/** What a person at the table does besides playing. */
enum class Trick { NONE, /** Nods off now and then. */ NAP, /** Talks, and what is said covers the pile for a moment. */ CHAT, /** Breaks a board: my hand is numb for a moment. */ CHOP, /** Turns one of my cards over for a while. */ HIDE, /** Slips a card into my hand. */ SLIP, /** Numbers beside each other fit for this one. */ COUNT, /** Swaps the best of my cards for one of its own. */ PAW }
/**
 * Who sits at the tables, in this order; after the last they come again, faster. `pace`: seconds for a card. `wit`: how seldom the best card is overlooked. `shout`: seconds until "one card!".
 * `every`: seconds between two tricks. `bring`: ranks in the hand from the beginning (13 is a joker).
 */
enum class Foe(val cards: Int, val pace: Float, val wit: Float, val shout: Float, val trick: Trick = Trick.NONE, val every: Float = 0f, vararg val bring: Int) {
    KID(7, 2.0f, .35f, 1.7f), GUARD(7, 1.35f, .50f, 1.3f, Trick.NAP, 7f), CURLS(7, 1.24f, .58f, 1.12f, Trick.CHAT, 6f), READER(7, 1.15f, .65f, 1.02f, Trick.HIDE, 7f, Card.SEVEN), BAKER(7, 1.08f, .70f, 0.94f, Trick.SLIP, 7f, Card.TWO),
    MASTER(7, 1.02f, .74f, 0.88f, Trick.CHOP, 7f, Card.JACK, Card.JACK), RIDER(7, 0.78f, .62f, 0.82f), FISH(7, 0.92f, .80f, 0.79f, Trick.SLIP, 5f, Card.TWO, Card.TWO, Card.ACE), TEACHER(7, 0.86f, .97f, 0.75f, Trick.COUNT, 0f, Card.THREE, Card.QUEEN),
    AGENT(7, 0.82f, .88f, 0.72f, Trick.CHAT, 4.5f, Card.KING, Card.ACE), CAT(7, 0.74f, .85f, 0.67f, Trick.PAW, 5f), GRANNY(7, 0.66f, .98f, 0.6f, Trick.HIDE, 5f, 13, Card.ACE, Card.THREE);
}
