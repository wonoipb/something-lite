package com.somethinglite.launcher

import java.text.Normalizer

const val COLS = 4
const val ROWS = 4
const val GRID = COLS * ROWS
/** The grid, then one row for the dock. */
const val SLOTS = GRID + COLS

/** An app's name on Home. Second copies carry their user's number, so both can be placed. */
fun appKey(component: String, twinOf: Long?) = if (twinOf == null) component else "$component#$twinOf"
fun keyIs(key: String, pkg: String, twinOf: Long?) = key.substringBefore('/') == pkg && key.substringAfter('#', "") == (twinOf?.toString() ?: "")

/** Where each app sits on Home: one key per slot, "" when empty. */
object Slots {
    fun read(s: String?): List<String> { val l = s.orEmpty().split('\n'); return List(SLOTS) { l.getOrElse(it) { "" } } }
    fun write(l: List<String>) = l.joinToString("\n")
    fun swap(l: List<String>, a: Int, b: Int) = l.toMutableList().also { it[a] = l[b]; it[b] = l[a] }
    fun remove(l: List<String>, gone: (String) -> Boolean) = l.map { if (it.isNotEmpty() && gone(it)) "" else it }

    /** First free slot, grid before dock; a slot whose app is not installed counts as free. Null when Home is full. */
    fun add(l: List<String>, key: String, installed: (String) -> Boolean): List<String>? {
        if (key in l) return l
        val i = l.indexOfFirst { it.isEmpty() || !installed(it) }
        return if (i < 0) null else l.toMutableList().also { it[i] = key }
    }
}

private val marks = Regex("\\p{M}+")
fun plain(s: String) = marks.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase().trim()

/** Matches at the start of the name first, then at the start of a word, then anywhere. */
fun <T> search(all: List<T>, query: String, name: (T) -> String): List<T> {
    val q = plain(query); if (q.isEmpty()) return all
    fun score(s: String) = when { s.startsWith(q) -> 0; s.contains(" $q") -> 1; s.contains(q) -> 2; else -> 3 }
    return all.map { it to score(plain(name(it))) }.filter { it.second < 3 }.sortedBy { it.second }.map { it.first }
}
