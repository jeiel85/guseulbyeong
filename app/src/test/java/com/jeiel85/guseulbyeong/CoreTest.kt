package com.jeiel85.guseulbyeong

import com.jeiel85.guseulbyeong.core.Shelf
import com.jeiel85.guseulbyeong.core.Shelf.Companion.CAP
import com.jeiel85.guseulbyeong.core.Sorting
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    private val shelves = (1..40).map { Shelf(it) }

    @Test fun `every shelf has four beads of each colour mixed in full jars and two empty jars`() = shelves.forEach { s ->
        assertEquals(s.colours + 2, s.start.size); assertTrue(s.start.take(s.colours).all { it.size == CAP }); assertTrue(s.start.drop(s.colours).all { it.isEmpty() })
        for (c in 0 until s.colours) assertEquals("shelf ${s.number} colour $c", CAP, s.start.flatten().count { it == c })
        assertFalse(Shelf.done(s.start)); assertTrue("shelf ${s.number}", s.start.count { Shelf.full(it) } <= 1)
    }

    @Test fun `a shelf is the same every time and later ones have more colours`() {
        for (n in listOf(1, 8, 30)) assertEquals(Shelf(n).start, Shelf(n).start)
        assertEquals(3, shelves[0].colours); assertEquals(8, shelves.last().colours)
        assertTrue(shelves.zipWithNext().all { (a, b) -> a.colours <= b.colours })
    }

    @Test fun `every shelf can be sorted, and the way found is one of legal moves`() = shelves.forEach { s ->
        val way = Shelf.solve(s.start); assertNotNull("shelf ${s.number}", way)
        val jars = s.start.map { it.toMutableList() }
        for ((from, to) in way!!) { assertTrue("shelf ${s.number} $from to $to", Shelf.legal(jars, from, to)); jars[to] += jars[from].removeAt(jars[from].lastIndex) }
        assertTrue(Shelf.done(jars)); assertTrue("shelf ${s.number} takes ${way.size}", way.size in s.colours * 2..150)
    }

    @Test fun `a bead goes only onto its own colour or into an empty jar with room`() {
        val jars = listOf(listOf(0, 1), listOf(2, 1), listOf(0, 0, 0, 0), emptyList(), listOf(2, 2, 2, 1))
        assertTrue(Shelf.legal(jars, 0, 1)); assertTrue(Shelf.legal(jars, 0, 3)); assertFalse(Shelf.legal(jars, 0, 2)); assertFalse(Shelf.legal(jars, 0, 4)); assertFalse(Shelf.legal(jars, 3, 0))
        assertFalse(Shelf.legal(jars, 0, 0)); assertFalse(Shelf.legal(jars, -1, 0)); assertFalse(Shelf.legal(jars, 0, 5)); assertTrue(Shelf.legal(jars, 2, 3))
        assertTrue(Shelf.full(jars[2])); assertFalse(Shelf.full(jars[4])); assertFalse(Shelf.done(jars)); assertTrue(Shelf.done(listOf(listOf(1, 1, 1, 1), emptyList())))
        // A shelf with no way on is told apart.
        assertNull(Shelf.solve(listOf(listOf(0, 1, 0, 1), listOf(1, 0, 1, 0))))
        val s = Sorting(shelves[0]); val n = shelves[0].colours
        assertTrue(s.move(0, n)); assertEquals(1, s.jar(n).size); assertEquals(3, s.jar(0).size); assertFalse(s.move(1, 2)); assertFalse(s.move(n + 1, 0)); assertEquals(1, s.moves); assertEquals(0 to n, s.last)
    }

    @Test fun `a move can be taken back and the shelf set back to its start`() {
        val shelf = shelves[5]; val s = Sorting(shelf); val n = shelf.colours
        assertFalse(s.undo()); s.move(0, n); s.move(1, n + 1); assertTrue(s.undo()); assertEquals("0$n", s.log); assertEquals(CAP, s.jar(1).size); assertTrue(s.jar(n + 1).isEmpty())
        s.move(2, n + 1); s.reset(); assertEquals("", s.log); assertEquals(shelf.start, List(s.count) { s.jar(it) })
    }

    @Test fun `help sorts any shelf from any moves and then nothing moves`() = shelves.forEach { shelf ->
        val s = Sorting(shelf); val random = Random(shelf.number)
        repeat(random.nextInt(30)) { s.move(random.nextInt(s.count), random.nextInt(s.count)) }
        var asked = 0
        while (!s.done) { assertTrue(s.hint()); asked++; assertTrue("shelf ${shelf.number}", asked <= 400) }
        assertFalse(s.hint()); assertFalse(s.undo()); assertFalse(s.move(0, shelf.colours)); assertTrue(Sorting(shelf, s.log).done)
        assertTrue((0 until s.count).all { s.jar(it).isEmpty() || Shelf.full(s.jar(it)) })
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val shelf = shelves[10]; val s = Sorting(shelf); val n = shelf.colours
        s.move(0, n); s.move(1, n + 1); s.hint()
        val again = Sorting(shelf, s.log); assertEquals(s.log, again.log); assertEquals(List(s.count) { s.jar(it) }, List(again.count) { again.jar(it) })
        for (bad in listOf("x", "0", "00", "0${n}x", "${n}0", "0${n}9")) assertEquals(bad, 0, Sorting(shelf, bad).moves)
        assertEquals(0, Sorting(shelf, "").moves)
    }
}
