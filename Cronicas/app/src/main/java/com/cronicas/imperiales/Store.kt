package com.cronicas.imperiales

import android.content.Context
import com.cronicas.imperiales.core.Card
import com.cronicas.imperiales.core.CardDB
import com.cronicas.imperiales.core.Game
import com.cronicas.imperiales.core.Rarity
import com.cronicas.imperiales.core.Type

/** Colección ilimitada y mazo, guardados en el dispositivo. El Oro Básico es ilimitado (∞). */
class Store(ctx: Context) {
    companion object { const val BASIC = "oro-basico"; const val INF = 99999; const val MAX_COPIES = 3 }
    private val sp = (ctx.applicationContext ?: ctx).getSharedPreferences("cronicas", Context.MODE_PRIVATE)
    private val owned = HashMap<String, Int>()
    private val deck = HashMap<String, Int>()

    var starterGiven: Boolean
        get() = sp.getBoolean("starter", false)
        set(v) { sp.edit().putBoolean("starter", v).apply() }
    var difficulty: Int
        get() = sp.getInt("diff", 1)
        set(v) { sp.edit().putInt("diff", v).apply() }
    var packsOpened: Int
        get() = sp.getInt("packs", 0)
        set(v) { sp.edit().putInt("packs", v).apply() }
    var wins: Int
        get() = sp.getInt("wins", 0)
        set(v) { sp.edit().putInt("wins", v).apply() }

    init { load(owned, "owned"); load(deck, "deck") }

    private fun load(m: HashMap<String, Int>, key: String) {
        val s = sp.getString(key, "") ?: ""
        if (s.isEmpty()) return
        for (p in s.split(";")) { val kv = p.split(":"); if (kv.size == 2) kv[1].toIntOrNull()?.let { m[kv[0]] = it } }
    }
    private fun save() {
        sp.edit().putString("owned", owned.entries.joinToString(";") { "${it.key}:${it.value}" })
            .putString("deck", deck.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
    }

    fun count(id: String): Int = if (id == BASIC) INF else owned[id] ?: 0
    fun add(c: Card, n: Int = 1) { if (c.id != BASIC) owned[c.id] = (owned[c.id] ?: 0) + n; save() }
    fun addAll(cards: List<Card>) { for (c in cards) if (c.id != BASIC) owned[c.id] = (owned[c.id] ?: 0) + 1; save() }
    fun uniqueOwned(): Int = CardDB.ALL.count { it.id != BASIC && (owned[it.id] ?: 0) > 0 }
    fun totalOwned(): Int = owned.values.sum()

    fun inDeck(id: String) = deck[id] ?: 0
    fun deckSize() = deck.values.sum()
    fun canAdd(c: Card): Boolean {
        if (deckSize() >= Game.DECK_SIZE) return false
        if (c.id == BASIC) return true
        return inDeck(c.id) < MAX_COPIES && inDeck(c.id) < (owned[c.id] ?: 0)
    }
    fun addToDeck(c: Card): Boolean { if (!canAdd(c)) return false; deck[c.id] = inDeck(c.id) + 1; save(); return true }
    fun removeFromDeck(c: Card): Boolean {
        val n = inDeck(c.id); if (n <= 0) return false
        if (n == 1) deck.remove(c.id) else deck[c.id] = n - 1
        save(); return true
    }
    fun setDeck(cards: List<Card>) { deck.clear(); for (c in cards) deck[c.id] = (deck[c.id] ?: 0) + 1; save() }
    fun deckCards(): ArrayList<Card> {
        val l = ArrayList<Card>()
        for ((id, n) in deck) { val c = CardDB.BY_ID[id] ?: continue; repeat(n) { l.add(c) } }
        return l
    }

    /** Completa el mazo hasta 40: hasta 14 oros, luego tus mejores cartas, y Oro Básico si falta. */
    fun autoFill() {
        val basic = CardDB.BASIC_GOLD
        fun golds() = deckCards().count { it.type == Type.ORO }
        while (deckSize() < Game.DECK_SIZE && golds() < 14) addToDeck(basic)
        val pool = CardDB.ALL.filter { it.type != Type.ORO && (owned[it.id] ?: 0) > 0 }
            .sortedWith(compareByDescending<Card> { it.rarity.ordinal }.thenBy { it.cost })
        var guard = 0
        while (deckSize() < Game.DECK_SIZE && guard++ < 10) { for (c in pool) { if (deckSize() >= Game.DECK_SIZE) break; addToDeck(c) } }
        while (deckSize() < Game.DECK_SIZE) addToDeck(basic)
    }

    /** Primer inicio: regala un mazo de 40 cartas al azar y lo deja armado. */
    fun giveStarter(rnd: java.util.Random) {
        val d = CardDB.starterDeck(rnd)
        addAll(d); setDeck(d); starterGiven = true
    }
}
