package com.jeiel85.guseulbyeong.core

import kotlin.random.Random

/** Shelf [number]: jars of mixed beads, and two empty ones, to be sorted a bead at a time. The number seeds it, so it is the same for everyone. */
class Shelf(val number: Int) {
    val colours = (3 + (number - 1) / 3).coerceAtMost(8)
    /** The beads of every jar at the start, bottom first. */
    val start: List<List<Int>>

    init {
        val random = Random(number * 7919L + 23)
        var deal: List<List<Int>>
        // A deal that cannot be sorted, or is nearly sorted already, is dealt again.
        do {
            val beads = List(colours * CAP) { it % colours }.shuffled(random)
            deal = List(colours) { beads.subList(it * CAP, (it + 1) * CAP) } + List(2) { emptyList() }
        } while (deal.sumOf { jar -> jar.zipWithNext().count { (a, b) -> a != b } } < 2 * colours || solve(deal) == null)
        start = deal
    }

    companion object {
        const val CAP = 4

        fun full(jar: List<Int>) = jar.size == CAP && jar.all { it == jar[0] }
        fun done(jars: List<List<Int>>) = jars.all { it.isEmpty() || full(it) }
        /** A bead goes from the top of [from] onto [to] when there is room and it lands on its own colour or on glass. */
        fun legal(jars: List<List<Int>>, from: Int, to: Int) = from != to && from in jars.indices && to in jars.indices && jars[from].isNotEmpty() && jars[to].size < CAP && (jars[to].isEmpty() || jars[to].last() == jars[from].last())

        /** The moves worth trying, best first: not out of a jar that is finished, not a jar of one colour into an empty one, and only into the first of the empty jars. */
        private fun worth(jars: List<List<Int>>): List<Pair<Int, Int>> {
            val empty = jars.indexOfFirst { it.isEmpty() }
            return buildList {
                for (from in jars.indices) {
                    val jar = jars[from]
                    if (jar.isEmpty() || full(jar)) continue
                    val pure = jar.all { it == jar[0] }
                    for (to in jars.indices) if (legal(jars, from, to) && !(jars[to].isEmpty() && (pure || to != empty))) add(from to to)
                }
            }.sortedByDescending { (from, to) -> jars[to].let { if (it.isEmpty()) 0 else 10 + it.size + (if (it.all { b -> b == it[0] }) 5 else 0) } - (if (jars[from].all { it == jars[from][0] }) 3 else 0) }
        }

        /** A way to sort [jars], or null when there is none or it is too hard to find. */
        fun solve(jars: List<List<Int>>, budget: Int = 20_000): List<Pair<Int, Int>>? {
            val state = jars.map { it.toMutableList() }; val seen = HashSet<String>(); val way = ArrayList<Pair<Int, Int>>(); var left = budget
            fun go(): Boolean {
                if (done(state)) return true
                // Which jar stands where makes no difference, so the jars are sorted before the shelf is remembered.
                if (left-- <= 0 || way.size > 150 || !seen.add(state.map { it.joinToString("") }.sorted().joinToString("|"))) return false
                for ((from, to) in worth(state)) {
                    state[to] += state[from].removeAt(state[from].lastIndex); way += from to to
                    if (go()) return true
                    way.removeAt(way.lastIndex); state[from] += state[to].removeAt(state[to].lastIndex)
                }
                return false
            }
            return if (go()) way else null
        }
    }
}
