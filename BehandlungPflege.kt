package com.example.augenkarten

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Pflege der Behandlungsbäume:
// - eigene Ergänzungen (pro Verdachtsdiagnose, mit optionaler Quelle)
// - KI-Prompt "Quelle hinzufügen" (Foto/Text -> knappes Format -> Einfügen in die App)
// - Aktualitätsprüfung (KI schlägt Änderungen vor, du nimmst sie einzeln an oder lehnst sie ab)
// Alles liegt in den SharedPreferences "quackmed_behandlung" und ist damit Teil des Gesamt-Backups.
// Die eingebauten Daten (BehandlungDaten.kt) werden NIE verändert; angenommene Änderungen
// werden beim Anzeigen darübergelegt und lassen sich jederzeit rückgängig machen.

fun Med.mitDosis(d: String): Med =
    Med(name, d, kgMg, gaben, maxTag, schwanger, allergie, niere, asthmaHerz, diabetes, kind)

fun Ergebnis.mit(
    meds: List<Med> = this.meds,
    massnahmen: List<String> = this.massnahmen,
    kontrolle: String = this.kontrolle,
    warnung: String? = this.warnung
): Ergebnis = Ergebnis(diagnose, meds, massnahmen, kontrolle, warnung, kortison, quelle)

// Eigene Änderungen an einer vorgefertigten Empfehlung: ausgeblendet, Reiter (rot/gruen/blau), Anmerkung, Text
class Eigen(
    var hidden: Boolean = false,
    var marker: String = "",
    var note: String = "",
    var edit: String = "",
    var editName: String = "",
    var titel: String = ""
) {
    fun leer(): Boolean = !hidden && marker.isEmpty() && note.isBlank() && edit.isBlank() && editName.isBlank()
}

fun Med.mitNameDosis(n: String, d: String, gewichtBehalten: Boolean): Med =
    Med(n, d, if (gewichtBehalten) kgMg else null, gaben, if (gewichtBehalten) maxTag else null, schwanger, allergie, niere, asthmaHerz, diabetes, kind)

class Ergaenzung(val id: String, var typ: String, var text: String, var quelle: String)

class Aenderung(
    val feld: String,
    val diagnose: String,
    val med: String,
    val alt: String,
    val neu: String,
    val grund: String,
    val quelle: String
) {
    fun schluessel(): String = (feld + "|" + diagnose + "|" + med + "|" + alt + "|" + neu).hashCode().toString()
}

class Angepasst(val erg: Ergebnis, val neuTexte: Set<String>, val quellen: List<String>)

class BehandlungPflege(private val prefs: SharedPreferences) {

    companion object {
        val TYPEN = listOf("Medikament", "Maßnahme", "Kontrolle", "Warnung", "Notiz")
        private const val K_ERG = "ergaenzungen"
        private const val K_AEND = "aenderungen"
        private const val K_ENTSCH = "pruef_entschieden"
        private const val K_DATUM = "pruef_datum"
        private const val K_EIGEN = "eigen"
        private val KEYS = setOf("TYP", "TEXT", "QUELLE", "FELD", "DIAGNOSE", "MED", "ALT", "NEU", "GRUND")
    }

    private fun obj(key: String): JSONObject = try {
        JSONObject(prefs.getString(key, "{}") ?: "{}")
    } catch (e: Exception) {
        JSONObject()
    }

    private fun arr(key: String): JSONArray = try {
        JSONArray(prefs.getString(key, "[]") ?: "[]")
    } catch (e: Exception) {
        JSONArray()
    }

    private fun heute(): String = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date())

    // ---------------------------------------------------------------
    // Eigene Ergänzungen
    // ---------------------------------------------------------------

    fun ergaenzungen(diag: String): List<Ergaenzung> {
        val out = mutableListOf<Ergaenzung>()
        try {
            val a = obj(K_ERG).optJSONArray(diag) ?: return out
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Ergaenzung(o.optString("id"), o.optString("typ", "Notiz"), o.optString("text"), o.optString("quelle")))
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun ergAblegen(diag: String, liste: List<Ergaenzung>) {
        try {
            val root = obj(K_ERG)
            if (liste.isEmpty()) {
                root.remove(diag)
            } else {
                val a = JSONArray()
                for (g in liste) {
                    val o = JSONObject()
                    o.put("id", g.id)
                    o.put("typ", g.typ)
                    o.put("text", g.text)
                    o.put("quelle", g.quelle)
                    a.put(o)
                }
                root.put(diag, a)
            }
            prefs.edit().putString(K_ERG, root.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun ergSpeichern(diag: String, id: String?, typ: String, text: String, quelle: String) {
        val liste = ergaenzungen(diag).toMutableList()
        val vorhanden = if (id != null) liste.firstOrNull { it.id == id } else null
        if (vorhanden != null) {
            vorhanden.typ = typ
            vorhanden.text = text
            vorhanden.quelle = quelle
        } else {
            liste.add(Ergaenzung("g" + System.nanoTime(), typ, text, quelle))
        }
        ergAblegen(diag, liste)
    }

    fun ergLoeschen(diag: String, id: String) {
        ergAblegen(diag, ergaenzungen(diag).filter { it.id != id })
    }

    private fun typVon(s: String): String {
        val u = s.uppercase()
        return when {
            u.startsWith("MED") -> "Medikament"
            u.startsWith("MASS") -> "Maßnahme"
            u.startsWith("KONTR") -> "Kontrolle"
            u.startsWith("WARN") -> "Warnung"
            else -> "Notiz"
        }
    }

    // Übernimmt die Antwort der KI (Blöcke mit TYP / TEXT / QUELLE). Gibt die Anzahl neuer Ergänzungen zurück.
    fun ergImport(diag: String, text: String, standardQuelle: String): Int {
        val liste = ergaenzungen(diag).toMutableList()
        var n = 0
        for (b in bloecke(text)) {
            val t = b["TEXT"] ?: continue
            if (liste.any { it.text.trim().equals(t.trim(), ignoreCase = true) }) continue
            val q = (b["QUELLE"] ?: "").ifBlank { standardQuelle }
            liste.add(Ergaenzung("g" + System.nanoTime() + n, typVon(b["TYP"] ?: ""), t.trim(), q.trim()))
            n++
        }
        if (n > 0) ergAblegen(diag, liste)
        return n
    }

    private fun bloecke(text: String): List<Map<String, String>> {
        val out = mutableListOf<Map<String, String>>()
        for (block in text.replace("**", "").replace("`", "").split("---")) {
            val m = LinkedHashMap<String, String>()
            var last: String? = null
            for (line in block.lines()) {
                val t = line.trim()
                if (t.isEmpty()) continue
                val p = t.split(":", limit = 2)
                val k = p[0].trim().uppercase()
                if (p.size == 2 && k in KEYS) {
                    m[k] = p[1].trim()
                    last = k
                } else if (last != null) {
                    m[last] = (m[last] ?: "") + " " + t
                }
            }
            if (m.isNotEmpty()) out.add(m)
        }
        return out
    }

    // ---------------------------------------------------------------
    // Alle Ergebnisse der Bäume
    // ---------------------------------------------------------------

    private fun sammle(k: Knoten, out: MutableList<Ergebnis>) {
        val e = k.ergebnis
        if (e != null) out.add(e)
        for (w in k.wahlen) sammle(w.ziel, out)
    }

    private val alle: List<Ergebnis> by lazy {
        val out = mutableListOf<Ergebnis>()
        for (b in BehandlungDaten.baeume) sammle(b.start, out)
        out
    }

    private fun gleich(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

    fun findeErgebnis(diag: String): Ergebnis? {
        val d = diag.trim()
        if (d.isEmpty()) return null
        val exakt = alle.firstOrNull { gleich(it.diagnose, d) }
        if (exakt != null) return exakt
        if (d.length < 12) return null
        return alle.firstOrNull {
            it.diagnose.lowercase().contains(d.lowercase()) || d.lowercase().contains(it.diagnose.lowercase())
        }
    }

    // ---------------------------------------------------------------
    // Angenommene Änderungen (Aktualitätsprüfung)
    // ---------------------------------------------------------------

    fun angenommene(): List<Aenderung> {
        val out = mutableListOf<Aenderung>()
        try {
            val a = arr(K_AEND)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    Aenderung(
                        o.optString("feld"), o.optString("diagnose"), o.optString("med"), o.optString("alt"),
                        o.optString("neu"), o.optString("grund"), o.optString("quelle")
                    )
                )
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun angenommeneAblegen(liste: List<Aenderung>) {
        val a = JSONArray()
        for (c in liste) {
            val o = JSONObject()
            o.put("feld", c.feld)
            o.put("diagnose", c.diagnose)
            o.put("med", c.med)
            o.put("alt", c.alt)
            o.put("neu", c.neu)
            o.put("grund", c.grund)
            o.put("quelle", c.quelle)
            a.put(o)
        }
        prefs.edit().putString(K_AEND, a.toString()).apply()
    }

    fun entschieden(c: Aenderung): String? {
        val v = obj(K_ENTSCH).optString(c.schluessel(), "")
        return if (v.isEmpty()) null else v
    }

    private fun entscheiden(c: Aenderung, wert: String?) {
        val o = obj(K_ENTSCH)
        if (wert == null) o.remove(c.schluessel()) else o.put(c.schluessel(), wert)
        prefs.edit().putString(K_ENTSCH, o.toString()).apply()
    }

    fun annehmen(c: Aenderung) {
        val liste = angenommene().filter { it.schluessel() != c.schluessel() }.toMutableList()
        liste.add(c)
        angenommeneAblegen(liste)
        entscheiden(c, "ja")
    }

    fun ablehnen(c: Aenderung) {
        entscheiden(c, "nein")
    }

    fun zurueck(c: Aenderung) {
        angenommeneAblegen(angenommene().filter { it.schluessel() != c.schluessel() })
        entscheiden(c, null)
    }

    fun parseAenderungen(text: String): List<Aenderung> {
        val out = mutableListOf<Aenderung>()
        for (b in bloecke(text)) {
            val diag = b["DIAGNOSE"] ?: continue
            val roh = (b["FELD"] ?: continue).uppercase()
            val feld = when {
                roh.startsWith("DOS") -> "DOSIS"
                roh.startsWith("MASS") -> "MASSNAHME"
                roh.startsWith("KONTR") -> "KONTROLLE"
                roh.startsWith("WARN") -> "WARNUNG"
                roh.startsWith("NEU") -> "NEUES_MEDIKAMENT"
                else -> ""
            }
            if (feld.isEmpty()) continue
            val neu = b["NEU"] ?: continue
            val echt = findeErgebnis(diag)?.diagnose ?: diag.trim()
            out.add(Aenderung(feld, echt, b["MED"] ?: "", b["ALT"] ?: "", neu, b["GRUND"] ?: "", b["QUELLE"] ?: ""))
        }
        return out
    }

    private fun istEntfernen(neu: String): Boolean = neu.trim().uppercase().startsWith("ENTFERN")

    private fun idxMass(liste: List<String>, alt: String): Int {
        val a = alt.trim().trimEnd('…', '.', ' ')
        if (a.isEmpty()) return -1
        return liste.indexOfFirst { it.contains(a, ignoreCase = true) }
    }

    private fun idxMed(liste: List<Med>, name: String): Int {
        val n = name.trim()
        if (n.isEmpty()) return -1
        return liste.indexOfFirst { it.name.contains(n, ignoreCase = true) }
    }

    fun feldName(c: Aenderung): String = when (c.feld) {
        "DOSIS" -> "Dosierung"
        "MASSNAHME" -> if (c.alt.isBlank()) "Neue Maßnahme" else if (istEntfernen(c.neu)) "Maßnahme streichen" else "Maßnahme"
        "KONTROLLE" -> "Kontrolle"
        "WARNUNG" -> "Warnhinweis"
        "NEUES_MEDIKAMENT" -> "Neues Medikament"
        else -> c.feld
    }

    // Aktueller Text an der Stelle, die geändert werden soll; zweiter Wert = Stelle gefunden
    fun vorher(e: Ergebnis, c: Aenderung): Pair<String, Boolean> {
        return when (c.feld) {
            "DOSIS" -> {
                val i = idxMed(e.meds, c.med)
                if (i >= 0) Pair(e.meds[i].name + ": " + e.meds[i].dosis, true) else Pair("", false)
            }
            "MASSNAHME" -> {
                if (c.alt.isBlank()) {
                    Pair("", true)
                } else {
                    val i = idxMass(e.massnahmen, c.alt)
                    if (i >= 0) Pair(e.massnahmen[i], true) else Pair("", false)
                }
            }
            "KONTROLLE" -> Pair(e.kontrolle, true)
            "WARNUNG" -> Pair(e.warnung ?: "", true)
            else -> Pair("", true)
        }
    }

    // Legt die angenommenen Änderungen über die eingebaute Empfehlung
    fun anwenden(e: Ergebnis): Angepasst {
        val liste = angenommene().filter { gleich(it.diagnose, e.diagnose) }
        if (liste.isEmpty()) return Angepasst(e, emptySet(), emptyList())
        val meds = e.meds.toMutableList()
        val mass = e.massnahmen.toMutableList()
        var kontrolle = e.kontrolle
        var warnung = e.warnung
        val neu = mutableSetOf<String>()
        val quellen = mutableListOf<String>()
        for (c in liste) {
            when (c.feld) {
                "DOSIS" -> {
                    val i = idxMed(meds, c.med)
                    if (i >= 0) {
                        val m = meds[i]
                        meds[i] = m.mitDosis(c.neu)
                        neu.add("med:" + m.name)
                    } else {
                        val name = c.med.ifBlank { "Medikament" }
                        meds.add(Med(name, c.neu))
                        neu.add("med:" + name)
                    }
                }
                "MASSNAHME" -> {
                    val i = idxMass(mass, c.alt)
                    if (istEntfernen(c.neu)) {
                        if (i >= 0) mass.removeAt(i)
                    } else if (i >= 0) {
                        mass[i] = c.neu
                        neu.add(c.neu)
                    } else {
                        mass.add(c.neu)
                        neu.add(c.neu)
                    }
                }
                "KONTROLLE" -> {
                    kontrolle = c.neu
                    neu.add("kontrolle")
                }
                "WARNUNG" -> {
                    warnung = if (istEntfernen(c.neu)) null else c.neu
                    neu.add("warnung")
                }
                "NEUES_MEDIKAMENT" -> {
                    val p = c.neu.split("|", limit = 2)
                    val name = p[0].trim().ifBlank { "Medikament" }
                    val dosis = if (p.size > 1) p[1].trim() else ""
                    meds.add(Med(name, dosis))
                    neu.add("med:" + name)
                }
            }
            if (c.quelle.isNotBlank()) quellen.add(c.quelle.trim())
        }
        return Angepasst(e.mit(meds, mass, kontrolle, warnung), neu, quellen.distinct())
    }

    // ---------------------------------------------------------------
    // Eigene Änderungen an vorgefertigten Empfehlungen
    // ---------------------------------------------------------------

    fun eigenMap(diag: String): MutableMap<String, Eigen> {
        val out = LinkedHashMap<String, Eigen>()
        try {
            val d = obj(K_EIGEN).optJSONObject(diag) ?: return out
            val ks = d.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val o = d.getJSONObject(k)
                out[k] = Eigen(o.optBoolean("h"), o.optString("m"), o.optString("n"), o.optString("e"), o.optString("en"), o.optString("t"))
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun eigen(diag: String, key: String): Eigen? = eigenMap(diag)[key]

    fun eigenSpeichern(diag: String, key: String, e: Eigen) {
        try {
            val root = obj(K_EIGEN)
            val d = root.optJSONObject(diag) ?: JSONObject()
            if (e.leer()) {
                d.remove(key)
            } else {
                val o = JSONObject()
                o.put("h", e.hidden)
                o.put("m", e.marker)
                o.put("n", e.note)
                o.put("e", e.edit)
                o.put("en", e.editName)
                o.put("t", e.titel)
                d.put(key, o)
            }
            if (d.length() == 0) root.remove(diag) else root.put(diag, d)
            prefs.edit().putString(K_EIGEN, root.toString()).apply()
        } catch (ex: Exception) {
        }
    }

    // ---------------------------------------------------------------
    // Prüfstatus (einmal im Jahr)
    // ---------------------------------------------------------------

    fun pruefStatus(): String {
        val t = prefs.getLong(K_DATUM, 0L)
        if (t == 0L) return "Noch nie geprüft – einmal im Jahr empfohlen"
        val tage = (System.currentTimeMillis() - t) / 86400000L
        val d = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date(t))
        return if (tage >= 365) "⚠ Prüfung fällig – zuletzt $d" else "Zuletzt geprüft: $d"
    }

    fun pruefungErledigt() {
        prefs.edit().putLong(K_DATUM, System.currentTimeMillis()).apply()
    }

    // ---------------------------------------------------------------
    // Prompts
    // ---------------------------------------------------------------

    private fun ergebnisText(e0: Ergebnis): String {
        val e = anwenden(e0).erg
        val sb = StringBuilder()
        sb.append("DIAGNOSE: ").append(e0.diagnose).append("\n")
        for (m in e.meds) sb.append("MEDIKAMENT: ").append(m.name).append(" — ").append(m.dosis).append("\n")
        for (t in e.massnahmen) sb.append("MASSNAHME: ").append(t).append("\n")
        if (e.kontrolle.isNotBlank()) sb.append("KONTROLLE: ").append(e.kontrolle).append("\n")
        val w = e.warnung
        if (w != null) sb.append("WARNUNG: ").append(w).append("\n")
        if (e.quelle.isNotBlank()) sb.append("QUELLE (bisher): ").append(e.quelle).append("\n")
        for (g in ergaenzungen(e0.diagnose)) {
            sb.append("EIGENE ERGÄNZUNG (").append(g.typ).append("): ").append(g.text)
            if (g.quelle.isNotBlank()) sb.append(" [").append(g.quelle).append("]")
            sb.append("\n")
        }
        return sb.toString()
    }

    private fun sammleBaum(b: Baum): List<Ergebnis> {
        val out = mutableListOf<Ergebnis>()
        sammle(b.start, out)
        return out
    }

    fun pruefPrompt(b: Baum): String {
        val eintraege = sammleBaum(b).joinToString("\n=====\n") { ergebnisText(it) }
        return """
Rolle: Du bist ein erfahrener Augenarzt und prüfst die Aktualität der Behandlungsempfehlungen meiner Nachschlage-App für die Facharztprüfung in Deutschland.

Aufgabe: Prüfe die Einträge zum Bereich "${b.titel}" unten gegen den aktuellen Stand (heute: ${heute()}). Nutze die Websuche: aktuelle AWMF-/DOG-/BVA-Leitlinien (Version und Stand prüfen), Fachinformationen (Dosierungen, Zulassungen, Rote-Hand-Briefe), neu zugelassene oder zurückgezogene Medikamente.

Melde NUR echte inhaltliche Änderungen: überholte Dosierungen, neue Leitlinienversion mit anderer Empfehlung, neu zugelassene oder zurückgezogene Wirkstoffe, sachlich falsche Aussagen. Keine stilistischen Änderungen, keine Wünsche nach mehr Ausführlichkeit. Gibt es nichts zu ändern, antworte nur mit "KEINE ÄNDERUNGEN" und nenne die geprüften Leitlinien mit Stand.

Format (strikt, ein Block pro Änderung, Blöcke mit --- trennen):
DIAGNOSE: [exakt wie unten bei DIAGNOSE angegeben]
FELD: [DOSIS | MASSNAHME | KONTROLLE | WARNUNG | NEUES_MEDIKAMENT]
MED: [nur bei DOSIS: Name oder Anfang des Medikaments, exakt wie unten]
ALT: [nur bei MASSNAHME: alter Text bzw. sein Anfang (mind. 30 Zeichen), exakt kopiert; leer lassen, wenn ein Punkt neu hinzukommt]
NEU: [neuer Text, knapp im Stil der vorhandenen Einträge. Bei DOSIS nur die neue Dosierung. Bei MASSNAHME: ENTFERNEN, wenn der Punkt gestrichen werden soll. Bei NEUES_MEDIKAMENT: Name | Dosierung]
GRUND: [ein Satz: was ist überholt]
QUELLE: [Leitlinie bzw. Fachinformation mit Jahr/Version und Link]
---

Regeln:
1. DIAGNOSE, MED und ALT müssen exakt aus dem Text unten kopiert sein.
2. Jede Änderung braucht eine konkrete Quelle mit Version oder Jahr. Findest du keine, melde die Änderung nicht.
3. Keine Änderung allein aus dem Gedächtnis, Dosierungen immer gegen die Quelle prüfen.
4. Ausgabe nur die Blöcke (oder KEINE ÄNDERUNGEN), kein Markdown-Codeblock.

Einträge:
=====
$eintraege
        """.trimIndent()
    }

    fun quellenPrompt(e: Ergebnis, quelle: String): String {
        val q = if (quelle.isBlank()) "(Name steht im Anhang / ergibt sich aus dem Text)" else quelle
        return """
Rolle: Du bist ein erfahrener Ophthalmologe und hilfst mir, meine Nachschlage-App für die Facharztprüfung in Deutschland zu ergänzen.

Kontext: Die App zeigt zur Verdachtsdiagnose "${e.diagnose}" eine knappe Behandlungsempfehlung. Ich will sie um Inhalte aus einer Quelle ergänzen.
Quelle: $q

Ich hänge dir gleich ein Foto, einen Screenshot oder kopierten Text aus dieser Quelle an. Lies ihn und erstelle daraus Ergänzungen, die zur Diagnose passen. Ist das Foto unleserlich oder passt es nicht zur Diagnose, sag es kurz, statt zu raten.

Bisheriger Inhalt der App (nicht wiederholen):
${ergebnisText(e)}
Format (strikt, ein Block pro Ergänzung, Blöcke mit --- trennen):
TYP: [MEDIKAMENT | MASSNAHME | KONTROLLE | WARNUNG]
TEXT: [eine knappe Zeile]
QUELLE: [z. B. Kanski, Clinical Ophthalmology, 9. Aufl., S. 412]
---

Regeln:
1. Nur Inhalte aus der Quelle, nichts dazuerfinden. Zahlen und Dosierungen exakt übernehmen.
2. Knapp im Stil der Einträge oben: ein Satz oder Stichpunkt pro Block, keine Einleitung.
3. MEDIKAMENT: "Wirkstoff (Handelsname, falls bekannt): Dosierung, Dauer".
4. Weicht die Quelle von der bisherigen Empfehlung ab, schreibe TYP MASSNAHME und beginne den Text mit "Abweichend:".
5. Nichts doppeln, was oben schon steht.
6. Ist in der Quelle kein Titel oder keine Seite erkennbar, nutze bei QUELLE meine Angabe oben.
7. Ausgabe nur die Blöcke, kein Markdown-Codeblock.
        """.trimIndent()
    }
}
