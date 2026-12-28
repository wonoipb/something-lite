package com.somethinglite.launcher

import org.junit.Assert.*
import org.junit.Test

class ModelTest {
    private val none = Slots.read(null)
    @Test fun readsBackWhatItWrote() { val l = Slots.swap(Slots.add(none, "a", { true })!!, 0, SLOTS - 1); assertEquals(l, Slots.read(Slots.write(l))); assertEquals("a", l.last()) }
    @Test fun alwaysHasEverySlot() { assertEquals(SLOTS, none.size); assertEquals(SLOTS, Slots.read("a\nb").size) }
    @Test fun swapMovesIntoEmptyAndExchanges() { val l = Slots.read("a\nb"); assertEquals(listOf("b", "a"), Slots.swap(l, 0, 1).take(2)); assertEquals(listOf("", "b", "a"), Slots.swap(l, 0, 2).take(3)) }
    @Test fun addSkipsDuplicatesAndReusesMissing() { val l = Slots.read("a\nb"); assertSame(l, Slots.add(l, "a") { true }); assertEquals(listOf("a", "c"), Slots.add(l, "c") { it != "b" }!!.take(2)) }
    @Test fun addRefusesWhenFull() { assertNull(Slots.add(List(SLOTS) { "k$it" }, "x") { true }) }
    @Test fun removeKeepsOthersInPlace() { assertEquals(listOf("", "b"), Slots.remove(Slots.read("a\nb")) { it == "a" }.take(2)) }
    @Test fun secondCopyIsItsOwnApp() { val one = appKey("com.x/.A", null); val two = appKey("com.x/.A", 999); assertNotEquals(one, two); assertTrue(keyIs(one, "com.x", null)); assertFalse(keyIs(two, "com.x", null)); assertTrue(keyIs(two, "com.x", 999)); assertFalse(keyIs(one, "com.x", 999)) }
    @Test fun searchOrdersByWhereItMatches() { val l = listOf("Big Map", "Snapmaps", "Maps", "Chrome"); assertEquals(listOf("Maps", "Big Map", "Snapmaps"), search(l, "MAP") { it }) }
    @Test fun searchIgnoresAccentsAndBlank() { assertEquals(listOf("Café"), search(listOf("Café", "Tea"), "cafe") { it }); assertEquals(2, search(listOf("a", "b"), "  ") { it }.size) }
}
