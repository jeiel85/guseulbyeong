package com.jeiel85.guseulbyeong.core

/** One shelf being sorted: the moves made so far. [log] is an earlier [Sorting.log]. */
class Sorting(val shelf: Shelf, log: String = "") {
    private val jars = shelf.start.map { it.toMutableList() }
    private val made = ArrayList<Pair<Int, Int>>()
    /** The rest of a way to the end that help has found; it holds only as long as nothing else is moved. */
    private var plan: List<Pair<Int, Int>> = emptyList()

    init {
        // A log is used only when every move in it could have been made.
        val old = log.chunked(2).map { it.getOrNull(0)?.digitToIntOrNull() to it.getOrNull(1)?.digitToIntOrNull() }
        if (!old.all { (from, to) -> from != null && to != null && move(from, to) }) reset()
    }

    val count get() = jars.size
    fun jar(i: Int): List<Int> = jars[i]
    val moves get() = made.size
    val last get() = made.lastOrNull()
    val log get() = made.joinToString("") { "${it.first}${it.second}" }
    val done get() = Shelf.done(jars)

    private fun carry(from: Int, to: Int) { jars[to] += jars[from].removeAt(jars[from].lastIndex) }

    /** Moves the top bead of jar [from] onto jar [to]; false when it may not go there, or the shelf is done. */
    fun move(from: Int, to: Int): Boolean {
        if (done || !Shelf.legal(jars, from, to)) return false
        carry(from, to); made += from to to; plan = emptyList()
        return true
    }

    /** Takes the last move back; false when there is none, or the shelf is done. */
    fun undo(): Boolean {
        if (made.isEmpty() || done) return false
        val (from, to) = made.removeAt(made.lastIndex); carry(to, from); plan = emptyList()
        return true
    }

    fun reset() { for (i in jars.indices) { jars[i].clear(); jars[i] += shelf.start[i] }; made.clear(); plan = emptyList() }

    /** Makes the next move of a way to the end; from a shelf with no way on, takes a move back instead. False when done. */
    fun hint(): Boolean {
        if (done) return false
        if (plan.isEmpty()) plan = Shelf.solve(jars) ?: return undo()
        val (from, to) = plan[0]; val rest = plan.drop(1)
        carry(from, to); made += from to to; plan = rest
        return true
    }
}
