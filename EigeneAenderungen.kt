package com.example.augenkarten

import android.content.SharedPreferences
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// Eigene Änderungen an den Therapieempfehlungen (Bereich "Behandlung"):
// - Medikamente und Punkte ändern oder ausblenden (das Original im Code bleibt unverändert),
// - eigene Medikamente und Punkte ergänzen,
// - an jedem Punkt einen farbigen Reiter mit Zusatzinfos anlegen.
// Alles liegt in den SharedPreferences ("quackmed_behandlung", Schlüssel "aend_v1") und ist im Komplett-Backup enthalten.

class AendEintrag(
    var name: String? = null,      // geänderter Name (nur Medikamente)
    var text: String? = null,      // geänderter Text bzw. geänderte Dosis
    var weg: Boolean = false,      // ausgeblendet
    var reiter: Boolean = false,   // Reiter mit Zusatzinfos vorhanden
    var notiz: String = "",
    var notizFarbe: Int = 2
) {
    fun leer(): Boolean = name == null && text == null && !weg && !reiter
}

class EigenPunkt(val id: String, val key: String, val art: String, var name: String, var text: String)

class EigeneAenderungen(private val prefs: SharedPreferences) {

    companion object {
        val NAMEN = listOf("Rot", "Orange", "Gelb", "Grün", "Blau", "Weiß")
        val FARBEN = intArrayOf(
            Color.parseColor("#E0525F"),
            Color.parseColor("#FF9F43"),
            Color.parseColor("#FFC83D"),
            Color.parseColor("#2FA36B"),
            Color.parseColor("#3D8BFF"),
            Color.parseColor("#F2F5FA")
        )

        // Schriftfarbe, die auf der Reiterfarbe gut lesbar ist
        fun textAuf(idx: Int): Int = if (idx == 1 || idx == 2 || idx == 5) Color.parseColor("#10151F") else Color.WHITE

        private const val KEY = "aend_v1"
        private const val SEP = "\u0002"
    }

    var farbeIdx = 1
        private set

    private val eintraege = LinkedHashMap<String, AendEintrag>()
    private val punkte = mutableListOf<EigenPunkt>()

    init {
        laden()
    }

    fun farbe(): Int = FARBEN[farbeIdx.coerceIn(0, FARBEN.size - 1)]

    fun setzeFarbe(i: Int) {
        farbeIdx = i.coerceIn(0, FARBEN.size - 1)
        speichern()
    }

    private fun mk(key: String, el: String) = key + SEP + el

    fun get(key: String, el: String): AendEintrag? = eintraege[mk(key, el)]

    private fun holen(key: String, el: String): AendEintrag = eintraege.getOrPut(mk(key, el)) { AendEintrag() }

    private fun aufraeumen(key: String, el: String) {
        val e = eintraege[mk(key, el)]
        if (e != null && e.leer()) eintraege.remove(mk(key, el))
    }

    fun setzeMed(key: String, el: String, name: String?, dosis: String?) {
        val e = holen(key, el)
        e.name = name
        e.text = dosis
        aufraeumen(key, el)
        speichern()
    }

    fun setzeText(key: String, el: String, text: String?) {
        val e = holen(key, el)
        e.text = text
        aufraeumen(key, el)
        speichern()
    }

    fun setzeOriginal(key: String, el: String) {
        val e = eintraege[mk(key, el)] ?: return
        e.name = null
        e.text = null
        aufraeumen(key, el)
        speichern()
    }

    fun setzeWeg(key: String, el: String, weg: Boolean) {
        val e = holen(key, el)
        e.weg = weg
        aufraeumen(key, el)
        speichern()
    }

    // Blendet alle ausgeblendeten Punkte dieser Empfehlung wieder ein
    fun zeigeAlle(key: String) {
        val it = eintraege.entries.iterator()
        while (it.hasNext()) {
            val en = it.next()
            if (en.key.startsWith(key + SEP) && en.value.weg) {
                en.value.weg = false
                if (en.value.leer()) it.remove()
            }
        }
        speichern()
    }

    fun setzeReiter(key: String, el: String, notiz: String, farbe: Int) {
        val e = holen(key, el)
        e.reiter = true
        e.notiz = notiz
        e.notizFarbe = farbe.coerceIn(0, FARBEN.size - 1)
        speichern()
    }

    fun loescheReiter(key: String, el: String) {
        val e = eintraege[mk(key, el)] ?: return
        e.reiter = false
        e.notiz = ""
        aufraeumen(key, el)
        speichern()
    }

    // ---- Eigene Punkte / Medikamente ----

    fun extras(key: String): List<EigenPunkt> = punkte.filter { it.key == key }

    fun neueId(): String = UUID.randomUUID().toString().substring(0, 8)

    fun speichereExtra(x: EigenPunkt) {
        if (punkte.none { it.id == x.id }) punkte.add(x)
        speichern()
    }

    fun loescheExtra(id: String) {
        val x = punkte.firstOrNull { it.id == id } ?: return
        punkte.remove(x)
        eintraege.remove(mk(x.key, "z|" + id))
        speichern()
    }

    // ---- Speichern / Sichern ----

    fun toJson(): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("farbe", farbeIdx)
        val ea = JSONArray()
        for ((k, e) in eintraege) {
            val o = JSONObject()
            o.put("k", k)
            if (e.name != null) o.put("name", e.name)
            if (e.text != null) o.put("text", e.text)
            o.put("weg", e.weg)
            o.put("reiter", e.reiter)
            o.put("notiz", e.notiz)
            o.put("farbe", e.notizFarbe)
            ea.put(o)
        }
        root.put("eintraege", ea)
        val pa = JSONArray()
        for (x in punkte) {
            val o = JSONObject()
            o.put("id", x.id)
            o.put("key", x.key)
            o.put("art", x.art)
            o.put("name", x.name)
            o.put("text", x.text)
            pa.put(o)
        }
        root.put("extras", pa)
        return root.toString()
    }

    private fun lies(t: String) {
        val root = JSONObject(t)
        val neueE = LinkedHashMap<String, AendEintrag>()
        val neueP = mutableListOf<EigenPunkt>()
        val ea = root.optJSONArray("eintraege")
        if (ea != null) {
            for (i in 0 until ea.length()) {
                val o = ea.getJSONObject(i)
                neueE[o.getString("k")] = AendEintrag(
                    name = if (o.has("name")) o.getString("name") else null,
                    text = if (o.has("text")) o.getString("text") else null,
                    weg = o.optBoolean("weg", false),
                    reiter = o.optBoolean("reiter", false),
                    notiz = o.optString("notiz", ""),
                    notizFarbe = o.optInt("farbe", 2)
                )
            }
        }
        val pa = root.optJSONArray("extras")
        if (pa != null) {
            for (i in 0 until pa.length()) {
                val o = pa.getJSONObject(i)
                neueP.add(EigenPunkt(o.getString("id"), o.getString("key"), o.optString("art", "x"), o.optString("name", ""), o.optString("text", "")))
            }
        }
        farbeIdx = root.optInt("farbe", 1).coerceIn(0, FARBEN.size - 1)
        eintraege.clear()
        eintraege.putAll(neueE)
        punkte.clear()
        punkte.addAll(neueP)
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
            lies(t)
        } catch (e: Exception) {
        }
    }

    // Ersetzt alles exakt durch den Stand aus der Sicherung
    fun ersetzeAlles(text: String): Boolean {
        return try {
            lies(text)
            speichern()
            true
        } catch (e: Exception) {
            false
        }
    }
}
