package com.example.augenkarten

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.IdentityHashMap
import java.util.UUID

// Eigene Ergänzungen zu den Therapiebäumen (Bereich "Behandlung").
// - Eigener Baum: komplett neuer Baum (z. B. "Netzhaut") mit erster Frage.
// - Eigener Ast: hängt an einer beliebigen Frage (auch in vorgefertigten Bäumen) und führt entweder
//   zu einer weiteren Frage oder zu einer Therapieempfehlung.
// Alles liegt in den SharedPreferences ("quackmed_behandlung", Schlüssel "eigen_v1").
// Die vorgefertigten Bäume (Code) werden dadurch nie verändert – Updates lassen sich weiter drüberinstallieren.

class EigenBaum(val id: String, var titel: String, var untertitel: String, var frage: String)

class EigenAst(
    val id: String,
    val parent: String,          // Schlüssel der Frage, an der der Ast hängt
    var text: String,            // Text der Auswahl (was man antippt)
    val ergebnis: Boolean,       // true = Therapieempfehlung, false = weitere Frage
    var frage: String = "",
    var diagnose: String = "",
    var meds: String = "",       // eine Zeile je Medikament: "Name | Dosis"
    var massnahmen: String = "", // eine Zeile je Punkt
    var kontrolle: String = "",
    var warnung: String = "",
    var quelle: String = "",
    var kortison: Boolean = false
)

class EigeneBehandlung(private val prefs: SharedPreferences) {

    companion object {
        const val SEP = "\u0001"
        const val STANDARD_QUELLE = "Eigene Recherche – selbst hinzugefügt (nicht von der App geprüft)."
        private const val KEY = "eigen_v1"
    }

    val baeume = mutableListOf<EigenBaum>()
    val aeste = mutableListOf<EigenAst>()

    private var cache: List<Baum>? = null
    private val ids = IdentityHashMap<Knoten, String>()
    private val keys = IdentityHashMap<Knoten, String>()

    // Alle fest eingebauten Bäume. Fehler in einer Datei dürfen die anderen nicht lahmlegen.
    private val fest: List<Baum> by lazy {
        val out = mutableListOf<Baum>()
        try {
            out.addAll(BehandlungDaten.baeume)
        } catch (e: Throwable) {
        }
        try {
            out.addAll(BehandlungRetina.baeume)
        } catch (e: Throwable) {
        }
        try {
            out.addAll(BehandlungWeitere.baeume)
        } catch (e: Throwable) {
        }
        out
    }

    init {
        laden()
    }

    // ---------------------------------------------------------------
    // Zusammenbau: feste Bäume + eigene Äste + eigene Bäume
    // ---------------------------------------------------------------

    fun alle(): List<Baum> {
        val c = cache
        if (c != null) return c
        ids.clear()
        keys.clear()
        val out = mutableListOf<Baum>()
        for (b in fest) out.add(Baum(b.id, b.titel, b.untertitel, mische(b.start, b.id)))
        for (eb in baeume) {
            val start = Knoten(eb.frage.ifBlank { eb.titel }, wahlenFuer(eb.id), null)
            keys[start] = eb.id
            out.add(Baum(eb.id, eb.titel, eb.untertitel, start))
        }
        cache = out
        return out
    }

    private fun mische(k: Knoten, key: String): Knoten {
        if (k.ergebnis != null) return k
        val w = mutableListOf<Wahl>()
        for (x in k.wahlen) w.add(Wahl(x.text, mische(x.ziel, key + SEP + x.text)))
        w.addAll(wahlenFuer(key))
        val n = Knoten(k.frage, w, null)
        keys[n] = key
        return n
    }

    private fun wahlenFuer(key: String): List<Wahl> {
        val out = mutableListOf<Wahl>()
        for (ast in aeste) {
            if (ast.parent != key) continue
            out.add(Wahl(ast.text, astKnoten(ast, key + SEP + "#" + ast.id)))
        }
        return out
    }

    private fun astKnoten(ast: EigenAst, key: String): Knoten {
        val n: Knoten
        if (ast.ergebnis) {
            val diag = ast.diagnose.ifBlank { ast.text }
            val warn = if (ast.warnung.isBlank()) null else ast.warnung.trim()
            val quelle = if (ast.quelle.isBlank()) STANDARD_QUELLE else ast.quelle.trim()
            val e = Ergebnis(
                diagnose = diag,
                meds = medsLesen(ast.meds),
                massnahmen = zeilen(ast.massnahmen),
                kontrolle = ast.kontrolle.trim(),
                warnung = warn,
                kortison = ast.kortison,
                quelle = quelle
            )
            n = Knoten(diag, emptyList(), e)
        } else {
            n = Knoten(ast.frage.ifBlank { ast.text }, wahlenFuer(key), null)
        }
        ids[n] = ast.id
        keys[n] = key
        return n
    }

    private fun medsLesen(t: String): List<Med> {
        val out = mutableListOf<Med>()
        for (z in t.split("\n")) {
            val s = z.trim()
            if (s.isEmpty()) continue
            val i = s.indexOf("|")
            if (i >= 0) {
                out.add(Med(s.substring(0, i).trim(), s.substring(i + 1).trim()))
            } else {
                out.add(Med(s, ""))
            }
        }
        return out
    }

    private fun zeilen(t: String): List<String> =
        t.split("\n").map { it.trim().removePrefix("-").removePrefix("•").trim() }.filter { it.isNotEmpty() }

    // ---------------------------------------------------------------
    // Abfragen
    // ---------------------------------------------------------------

    fun eigenId(k: Knoten): String? = ids[k]

    fun schluessel(k: Knoten): String? = keys[k]

    fun ast(id: String): EigenAst? = aeste.firstOrNull { it.id == id }

    fun eigenerBaum(id: String): EigenBaum? = baeume.firstOrNull { it.id == id }

    // ---------------------------------------------------------------
    // Ändern
    // ---------------------------------------------------------------

    fun neueId(): String = UUID.randomUUID().toString().substring(0, 8)

    fun speichereAst(x: EigenAst) {
        if (aeste.none { it.id == x.id }) aeste.add(x)
        aenderung()
    }

    fun speichereBaum(b: EigenBaum) {
        if (baeume.none { it.id == b.id }) baeume.add(b)
        aenderung()
    }

    // Löscht den Ast samt allen Ästen darunter
    fun loescheAst(id: String) {
        val x = ast(id) ?: return
        val key = x.parent + SEP + "#" + id
        aeste.removeAll { it.id == id || it.parent == key || it.parent.startsWith(key + SEP) }
        aenderung()
    }

    fun loescheBaum(id: String) {
        baeume.removeAll { it.id == id }
        aeste.removeAll { it.parent == id || it.parent.startsWith(id + SEP) }
        aenderung()
    }

    private fun aenderung() {
        cache = null
        speichern()
    }

    // ---------------------------------------------------------------
    // Speichern / Laden / Sichern
    // ---------------------------------------------------------------

    fun toJson(): String {
        val root = JSONObject()
        root.put("app", "QuackMed-Behandlung")
        root.put("version", 1)
        val ba = JSONArray()
        for (b in baeume) {
            val o = JSONObject()
            o.put("id", b.id)
            o.put("titel", b.titel)
            o.put("untertitel", b.untertitel)
            o.put("frage", b.frage)
            ba.put(o)
        }
        root.put("baeume", ba)
        val aa = JSONArray()
        for (x in aeste) {
            val o = JSONObject()
            o.put("id", x.id)
            o.put("parent", x.parent)
            o.put("text", x.text)
            o.put("ergebnis", x.ergebnis)
            o.put("frage", x.frage)
            o.put("diagnose", x.diagnose)
            o.put("meds", x.meds)
            o.put("massnahmen", x.massnahmen)
            o.put("kontrolle", x.kontrolle)
            o.put("warnung", x.warnung)
            o.put("quelle", x.quelle)
            o.put("kortison", x.kortison)
            aa.put(o)
        }
        root.put("aeste", aa)
        return root.toString()
    }

    private fun parse(t: String, leerErlaubt: Boolean = false): Pair<List<EigenBaum>, List<EigenAst>> {
        val root = JSONObject(t.trim())
        val nb = mutableListOf<EigenBaum>()
        val na = mutableListOf<EigenAst>()
        val ba = root.optJSONArray("baeume")
        if (ba != null) {
            for (i in 0 until ba.length()) {
                val o = ba.getJSONObject(i)
                nb.add(EigenBaum(o.getString("id"), o.optString("titel", ""), o.optString("untertitel", ""), o.optString("frage", "")))
            }
        }
        val aa = root.optJSONArray("aeste")
        if (aa != null) {
            for (i in 0 until aa.length()) {
                val o = aa.getJSONObject(i)
                na.add(
                    EigenAst(
                        id = o.getString("id"),
                        parent = o.getString("parent"),
                        text = o.optString("text", ""),
                        ergebnis = o.optBoolean("ergebnis", false),
                        frage = o.optString("frage", ""),
                        diagnose = o.optString("diagnose", ""),
                        meds = o.optString("meds", ""),
                        massnahmen = o.optString("massnahmen", ""),
                        kontrolle = o.optString("kontrolle", ""),
                        warnung = o.optString("warnung", ""),
                        quelle = o.optString("quelle", ""),
                        kortison = o.optBoolean("kortison", false)
                    )
                )
            }
        }
        if (!leerErlaubt && nb.isEmpty() && na.isEmpty()) throw IllegalArgumentException("leer")
        return Pair(nb, na)
    }

    private fun speichern() {
        try {
            prefs.edit().putString(KEY, toJson()).apply()
        } catch (e: Exception) {
            // Komfortfunktion – Fehler dürfen die App nicht stören
        }
    }

    private fun laden() {
        try {
            val t = prefs.getString(KEY, null) ?: return
            val p = parse(t)
            baeume.addAll(p.first)
            aeste.addAll(p.second)
        } catch (e: Exception) {
        }
    }

    // Ersetzt ALLES exakt durch den Stand aus der Sicherung (auch leer). true = geklappt.
    fun ersetzeAlles(text: String): Boolean {
        return try {
            val p = parse(text, true)
            baeume.clear()
            aeste.clear()
            baeume.addAll(p.first)
            aeste.addAll(p.second)
            aenderung()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Fügt eingelesene Inhalte hinzu bzw. ersetzt gleiche IDs. Gibt die Anzahl zurück, -1 bei ungültigem Text.
    fun importiere(text: String): Int {
        return try {
            val p = parse(text)
            for (b in p.first) {
                baeume.removeAll { it.id == b.id }
                baeume.add(b)
            }
            for (x in p.second) {
                aeste.removeAll { it.id == x.id }
                aeste.add(x)
            }
            aenderung()
            p.first.size + p.second.size
        } catch (e: Exception) {
            -1
        }
    }
}
