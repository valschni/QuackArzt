package com.example.augenkarten

import java.util.Locale
import kotlin.math.abs

// Tablettenrechner: Aus einem Dosisschema (mg pro Tag) wird berechnet,
// - mit welchen Tabletten die Tagesdosis mit möglichst wenigen Stücken erreicht wird,
// - wie viele Tabletten je Stärke insgesamt gebraucht werden,
// - welche Packungsgrößen dafür am besten verschrieben werden (möglichst wenig Überschuss, dann wenig Packungen).
// Rechenraster: 0,25 mg.
object TablettenRechner {

    class Schritt(val dosis: Double, val tage: Int)

    class Stueck(val mg: Double, val halb: Boolean)

    class PlanZeile(
        val vonTag: Int,
        val bisTag: Int,
        val soll: Double,
        val ist: Double,
        val teile: List<Pair<Stueck, Int>>,
        val stueckProTag: Int,
        val exakt: Boolean,
        val machbar: Boolean
    )

    class Packung(val mg: Double, val bedarf: Int, val groessen: List<Pair<Int, Int>>, val gesamt: Int)

    class Plan(val zeilen: List<PlanZeile>, val packungen: List<Packung>, val tage: Int, val gesamtMg: Double)

    private class Item(val mg: Double, val halb: Boolean, val einheiten: Int, val kosten: Int)

    // Zahl ohne unnötige Nullen: 20 / 2,5 / 0,25
    fun mg(x: Double): String {
        val r = Math.round(x)
        if (abs(x - r.toDouble()) < 0.005) return r.toString()
        return String.format(Locale.GERMANY, "%.2f", x).trimEnd('0').trimEnd(',')
    }

    fun berechne(
        schritte: List<Schritt>,
        staerken: List<Double>,
        halbieren: Boolean,
        packGroessen: List<Int>
    ): Plan {
        val items = mutableListOf<Item>()
        for (s in staerken.distinct()) {
            val u = Math.round(s * 4.0).toInt()
            if (u > 0) items.add(Item(s, false, u, 10))
            if (halbieren) {
                val h = Math.round(s * 2.0).toInt()
                if (h > 0) items.add(Item(s, true, h, 11))
            }
        }
        items.sortWith(compareByDescending<Item> { it.einheiten }.thenBy { it.kosten })

        var maxDosis = 0.0
        for (s in schritte) if (s.dosis > maxDosis) maxDosis = s.dosis
        var maxItem = 0
        for (t in items) if (t.einheiten > maxItem) maxItem = t.einheiten
        val limit = Math.round(maxDosis * 4.0).toInt() + maxItem

        val inf = Int.MAX_VALUE / 2
        val best = IntArray(limit + 1) { inf }
        val wahl = IntArray(limit + 1) { -1 }
        best[0] = 0
        for (u in 1..limit) {
            for ((i, t) in items.withIndex()) {
                if (t.einheiten <= u && best[u - t.einheiten] < inf) {
                    val c = best[u - t.einheiten] + t.kosten
                    if (c < best[u]) {
                        best[u] = c
                        wahl[u] = i
                    }
                }
            }
        }

        val zeilen = mutableListOf<PlanZeile>()
        val ganz = HashMap<Double, Int>()
        val halbe = HashMap<Double, Int>()
        var tag = 1
        var gesamtMg = 0.0

        for (st in schritte) {
            if (st.dosis <= 0.0 || st.tage < 1) continue
            val u0 = Math.round(st.dosis * 4.0).toInt()
            var u = -1
            if (u0 in 1..limit && best[u0] < inf) {
                u = u0
            } else {
                var d = 1
                while (u < 0 && d <= limit) {
                    val lo = u0 - d
                    val hi = u0 + d
                    if (lo in 1..limit && best[lo] < inf) {
                        u = lo
                    } else if (hi in 1..limit && best[hi] < inf) {
                        u = hi
                    }
                    d++
                }
            }
            val von = tag
            val bis = tag + st.tage - 1
            tag = bis + 1

            if (u < 0) {
                zeilen.add(PlanZeile(von, bis, st.dosis, 0.0, emptyList(), 0, false, false))
                continue
            }

            val anz = LinkedHashMap<Int, Int>()
            var r = u
            while (r > 0) {
                val idx = wahl[r]
                if (idx < 0) break
                anz[idx] = (anz[idx] ?: 0) + 1
                r -= items[idx].einheiten
            }
            val teile = mutableListOf<Pair<Stueck, Int>>()
            var proTag = 0
            for (key in anz.keys.sorted()) {
                val n = anz[key] ?: 0
                val it = items[key]
                teile.add(Pair(Stueck(it.mg, it.halb), n))
                proTag += n
                if (it.halb) {
                    halbe[it.mg] = (halbe[it.mg] ?: 0) + n * st.tage
                } else {
                    ganz[it.mg] = (ganz[it.mg] ?: 0) + n * st.tage
                }
            }
            val ist = u / 4.0
            val exakt = u == u0 && abs(u0 / 4.0 - st.dosis) < 1e-6
            gesamtMg += ist * st.tage
            zeilen.add(PlanZeile(von, bis, st.dosis, ist, teile, proTag, exakt, true))
        }

        val packungen = mutableListOf<Packung>()
        val mgs = (ganz.keys + halbe.keys).distinct().sortedDescending()
        for (m in mgs) {
            val bedarf = (ganz[m] ?: 0) + Math.ceil((halbe[m] ?: 0) / 2.0).toInt()
            if (bedarf <= 0) continue
            val p = packen(bedarf, packGroessen)
            if (p == null) {
                packungen.add(Packung(m, bedarf, emptyList(), 0))
            } else {
                packungen.add(Packung(m, bedarf, p.first, p.second))
            }
        }
        return Plan(zeilen, packungen, tag - 1, gesamtMg)
    }

    // Kleinste Gesamtstückzahl >= Bedarf, die aus den Packungsgrößen zusammensetzbar ist; dabei möglichst wenige Packungen
    private fun packen(bedarf: Int, groessen: List<Int>): Pair<List<Pair<Int, Int>>, Int>? {
        val gs = groessen.filter { it > 0 }.distinct().sortedDescending()
        if (gs.isEmpty() || bedarf <= 0) return null
        val lim = bedarf + gs[0]
        val inf = Int.MAX_VALUE / 2
        val minP = IntArray(lim + 1) { inf }
        val wahl = IntArray(lim + 1)
        minP[0] = 0
        for (t in 1..lim) {
            for (g in gs) {
                if (g <= t && minP[t - g] < inf && minP[t - g] + 1 < minP[t]) {
                    minP[t] = minP[t - g] + 1
                    wahl[t] = g
                }
            }
        }
        var t = bedarf
        while (t <= lim && minP[t] >= inf) t++
        if (t > lim) return null
        val zaehl = LinkedHashMap<Int, Int>()
        var r = t
        while (r > 0) {
            val g = wahl[r]
            if (g <= 0) break
            zaehl[g] = (zaehl[g] ?: 0) + 1
            r -= g
        }
        val liste = mutableListOf<Pair<Int, Int>>()
        for ((g, n) in zaehl) liste.add(Pair(g, n))
        return Pair(liste, t)
    }
}
