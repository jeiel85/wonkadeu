package com.jeiel85.wonkadeu.core

/** What is bought with papers, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** Fewer cards to begin with. */ WRIST(2, 120, 160), /** More time to answer an attack. */ GLOVE(4, 50, 40), /** A wrong touch costs less. */ BALM(4, 40, 40), /** More papers. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** What my cards look like from behind; each but the first brings something it can do. */
enum class Back(val price: Int, val knack: Knack?) { PLAIN(0, null), TIGER(150, Knack.TWOS), SNOW(260, Knack.ICE), DRUM(380, Knack.MARCH), WAVE(500, Knack.PAD), MOON(700, Knack.JOKER) }

/** What is kept between runs. It is written as one line: `2;best score;most tables;runs;papers;gear,…;backs (0 or 1),…;the one in use;people beaten,…`. */
class Save(line: String = "") {
    var best = 0; private set
    var tables = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val backs = IntArray(Back.entries.size) { if (it == 0) 1 else 0 }
    var back = Back.PLAIN; private set
    val foes = IntArray(Foe.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 9 && p[0] == "2") {
            val whole = p.subList(1, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], backs.size) { 1 }; val u = p[7].toIntOrNull() ?: -1; val f = numbers(p[8], foes.size) { 1_000_000_000 }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && f != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; tables = whole[1]; runs = whole[2]; coins = whole[3]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> backs[i] = v }; back = Back.entries[u]; f.forEachIndexed { i, v -> foes[i] = v } }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(b: Back) = backs[b.ordinal] == 1
    val line get() = "2;$best;$tables;$runs;$coins;${gear.joinToString(",")};${backs.joinToString(",")};${back.ordinal};${foes.joinToString(",")}"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(b: Back): Boolean { if (has(b) || coins < b.price) return false; coins -= b.price; backs[b.ordinal] = 1; back = b; return true }
    fun use(b: Back) { if (has(b)) back = b }
    /** Says whether it was the first time. */
    fun beat(f: Foe): Boolean { foes[f.ordinal]++; return foes[f.ordinal] == 1 }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    /** A run is over. Says whether it brought more than any before. */
    fun note(score: Int, beaten: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); tables = maxOf(tables, beaten); return more }
    fun wipe() { best = 0; tables = 0; runs = 0; coins = 0; gear.fill(0); backs.fill(0); backs[0] = 1; back = Back.PLAIN; foes.fill(0) }
}
