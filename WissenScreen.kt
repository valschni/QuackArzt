package com.example.augenkarten

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

// Reiter "Wissen": Nachschlagewerk mit Kategorien und Einträgen.
// Alles liegt lokal in der Datei wissen.json (App-Speicher). Beim allerersten Start werden die
// Startdaten aus WissenStartdaten.kt übernommen, danach gilt nur noch, was du in der App änderst.
class WissenScreen(private val a: MainActivity) {

    class Eintrag(val id: String, var titel: String, var text: String)
    class Kategorie(var name: String, val eintraege: MutableList<Eintrag> = mutableListOf())
    private class Treffer(val kat: Kategorie, val eintrag: Eintrag, val auszug: String)

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT

    private val kats = mutableListOf<Kategorie>()
    private val datei = File(a.filesDir, "wissen.json")

    // Zustand der Anzeige: 0 = Übersicht, 1 = Kategorie, 2 = Eintrag lesen
    private var ansicht = 0
    private var aktKat: Kategorie? = null
    private var aktEintrag: Eintrag? = null
    private var suche = ""
    private var auswahlModus = false
    private val auswahl = mutableSetOf<String>()
    private var listeBox: LinearLayout? = null
    private var leiste: LinearLayout? = null

    init {
        laden()
        nachtragEinspielen()
    }

    // ---------------------------------------------------------------
    // Speichern / Laden
    // ---------------------------------------------------------------

    private fun neueId(): String = "e" + UUID.randomUUID().toString().substring(0, 8)

    private fun toast(t: String) {
        Toast.makeText(a, t, Toast.LENGTH_SHORT).show()
    }

    private fun laden() {
        kats.clear()
        try {
            val vorhanden = datei.exists()
            parse(if (vorhanden) datei.readText() else WissenStartdaten.json())
            if (!vorhanden) speichern()
        } catch (e: Exception) {
            // Datei defekt: sichern und mit den Startdaten neu beginnen
            try {
                if (datei.exists()) datei.renameTo(File(a.filesDir, "wissen_defekt.json"))
            } catch (e2: Exception) {
            }
            try {
                kats.clear()
                parse(WissenStartdaten.json())
                speichern()
            } catch (e3: Exception) {
                kats.clear()
            }
        }
    }

    private fun parse(txt: String) {
        val root = JSONObject(txt)
        val arr = root.getJSONArray("kategorien")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val k = Kategorie(o.getString("name"))
            val es = o.getJSONArray("eintraege")
            for (j in 0 until es.length()) {
                val e = es.getJSONObject(j)
                k.eintraege.add(Eintrag(e.optString("id", neueId()), e.getString("titel"), e.optString("text", "")))
            }
            kats.add(k)
        }
    }

    // ---------------------------------------------------------------
    // KI-Prompt, KI-Import, Sicherung, Suche von außen
    // ---------------------------------------------------------------

    private val standardPrompt = """
Rolle: Du bist ein erfahrener Ophthalmologe (deutscher Facharztstandard) und schreibst knappe Nachschlage-Einträge für eine Wissens-App.

Thema: {THEMA}
Kategorie: {KATEGORIE}

Format (strikt einhalten; mehrere Einträge durch eine Zeile mit --- trennen):
KATEGORIE: [Kategorie]
TITEL: [Krankheitsbild / Thema]
TEXT:
## Zwischenüberschrift
- Stichpunkt
  - Unterpunkt (zwei Leerzeichen davor)
|! Spalte A | Spalte B
| Zelle | Zelle
---

Regeln:
1. Knapp und praxisrelevant: Leitbefunde, Diagnostik, Differentialdiagnosen, Therapie mit Wirkstoff und Dosis, Notfallzeichen.
2. Merksätze mit der Bedeutung jedes Buchstabens (z. B. bei Klassifikationen und Risikofaktoren).
3. Deutscher Standard (AWMF, DOG, BVA, Kanski), konkrete Zahlen und Grenzwerte.
4. Keine Duplikate: Diese Einträge gibt es schon: {VORHANDEN}
5. Ausgabe nur die Einträge, ohne Einleitung und ohne Markdown-Codeblock.
""".trimIndent()

    private fun uiPrefs() = a.getSharedPreferences("quackmed_wissen_ui", Context.MODE_PRIVATE)

    private fun kiVorlage(): String = uiPrefs().getString("kiPrompt", null) ?: standardPrompt

    private fun kiPromptDialog() {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        col.addView(a.label("Thema / Krankheitsbilder (Freitext oder Liste mit Kommas)", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 4))
        val eT = a.styledEdit("z. B. AZOOR, MEWDS, APMPPE", "", true)
        eT.minLines = 3
        col.addView(eT, a.lp(mp, wc))
        col.addView(a.label("Kategorie (optional)", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
        val eK = a.styledEdit("leer = KI wählt passend", "", false)
        col.addView(eK, a.lp(mp, wc))
        a.showDialog("KI-Prompt für Wissen", sv, positive = "Kopieren", tall = true) {
            val t = eT.text.toString().trim()
            if (t.isEmpty()) {
                toast("Bitte ein Thema angeben")
                return@showDialog false
            }
            kiPromptKopieren(t, eK.text.toString().trim())
            true
        }
    }

    private fun kiPromptKopieren(thema: String, kat: String) {
        try {
            val vorhanden = kats.flatMap { k -> k.eintraege.map { it.titel } }.distinct().take(250).joinToString("; ")
            val katText = if (kat.isBlank()) {
                "wähle passend, bevorzugt eine vorhandene: " + kats.joinToString(", ") { it.name }
            } else {
                kat
            }
            val p = kiVorlage()
                .replace("{THEMA}", thema)
                .replace("{KATEGORIE}", katText)
                .replace("{VORHANDEN}", if (vorhanden.isBlank()) "(noch keine)" else vorhanden)
            val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("KI-Prompt Wissen", p))
            toast("Prompt kopiert – jetzt im Chat einfügen")
        } catch (e: Exception) {
            toast("Kopieren fehlgeschlagen")
        }
    }

    private fun kiPromptEditor() {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        col.addView(
            a.messageView("Platzhalter bleiben stehen: {THEMA}, {KATEGORIE}, {VORHANDEN} – die App ersetzt sie beim Kopieren."),
            a.lp(mp, wc, 0f, 0, 0, 0, 8)
        )
        val et = a.styledEdit("Vorlage", kiVorlage(), true)
        et.minLines = 14
        col.addView(et, a.lp(mp, wc))
        a.showDialog(
            "KI-Prompt-Vorlage bearbeiten", sv,
            positive = "Speichern", negative = "Standard",
            onNegative = {
                uiPrefs().edit().remove("kiPrompt").apply()
                toast("Standardvorlage wiederhergestellt")
            },
            tall = true
        ) {
            val t = et.text.toString()
            if (t.isBlank()) {
                toast("Die Vorlage darf nicht leer sein")
                return@showDialog false
            }
            uiPrefs().edit().putString("kiPrompt", t).apply()
            toast("Vorlage gespeichert")
            true
        }
    }

    private fun kiImportDialog() {
        val et = a.styledEdit("KATEGORIE: Netzhaut\nTITEL: …\nTEXT:\n## …\n- …\n---", "", true)
        et.minLines = 10
        val sv = ScrollView(a)
        sv.addView(et)
        a.showDialog("Einträge aus KI-Text einlesen", sv, positive = "Einlesen", tall = true) {
            val n = kiImportieren(et.text.toString())
            if (n <= 0) {
                toast("Format nicht erkannt (KATEGORIE:, TITEL:, TEXT:)")
                return@showDialog false
            }
            speichern()
            toast("$n Einträge eingelesen")
            zeige()
            true
        }
    }

    // Gleicher Titel in derselben Kategorie wird aktualisiert, sonst neu angelegt
    private fun kiImportieren(t: String): Int {
        var n = 0
        for (block in t.split(Regex("(?m)^\\s*---\\s*\$"))) {
            var kat = ""
            var titel = ""
            var inText = false
            val sb = StringBuilder()
            for (zeile in block.trim().lines()) {
                val u = zeile.trim()
                val up = u.uppercase(Locale.GERMAN)
                if (!inText) {
                    if (up.startsWith("KATEGORIE:")) {
                        kat = u.substring(10).trim()
                    } else if (up.startsWith("TITEL:")) {
                        titel = u.substring(6).trim()
                    } else if (up.startsWith("TEXT:")) {
                        inText = true
                        val r = u.substring(5).trim()
                        if (r.isNotEmpty()) sb.append(r).append("\n")
                    }
                } else {
                    sb.append(zeile.trimEnd()).append("\n")
                }
            }
            if (titel.isBlank()) continue
            val katName = if (kat.isBlank()) "Unsortiert" else kat
            val k = kats.firstOrNull { it.name.equals(katName, ignoreCase = true) }
                ?: Kategorie(katName).also { kats.add(it) }
            val text = sb.toString().trim()
            val vorhanden = k.eintraege.firstOrNull { it.titel.equals(titel, ignoreCase = true) }
            if (vorhanden != null) {
                vorhanden.text = text
            } else {
                k.eintraege.add(Eintrag(neueId(), titel, text))
            }
            n++
        }
        return n
    }

    // Komplett-Backup: der ganze Wissensstand samt Merkliste der eingespielten Nachträge
    fun sicherungDaten(): JSONObject? {
        return try {
            val o = JSONObject()
            if (datei.exists()) o.put("daten", JSONObject(datei.readText()))
            val p = a.getSharedPreferences("quackmed_wissen_nachtrag", Context.MODE_PRIVATE)
            val ids = JSONArray()
            for (x in (p.getStringSet("ids", null) ?: emptySet<String>())) ids.put(x)
            o.put("nachtragIds", ids)
            o
        } catch (e: Exception) {
            null
        }
    }

    fun sicherungEinspielen(o: JSONObject) {
        try {
            val d = o.optJSONObject("daten")
            if (d != null) datei.writeText(d.toString())
            val ids = o.optJSONArray("nachtragIds")
            if (ids != null) {
                val set = mutableSetOf<String>()
                for (i in 0 until ids.length()) set.add(ids.getString(i))
                a.getSharedPreferences("quackmed_wissen_nachtrag", Context.MODE_PRIVATE)
                    .edit().putStringSet("ids", set).apply()
            }
            laden()
            nachtragEinspielen()
        } catch (e: Exception) {
            toast("Wissen konnte nicht wiederhergestellt werden")
        }
        aktKat = null
        aktEintrag = null
        ansicht = 0
        suche = ""
    }

    fun anzahlTreffer(q: String): Int = suchen(q).size

    fun suchOeffnen(q: String) {
        aktKat = null
        aktEintrag = null
        ansicht = 0
        suche = q
    }

    // Spielt neue Einträge aus WissenNachtrag genau einmal ein (gemerkt über die ID), damit Löschen/Ändern bleibt
    private fun nachtragEinspielen() {
        try {
            val p = a.getSharedPreferences("quackmed_wissen_nachtrag", Context.MODE_PRIVATE)
            val schon = (p.getStringSet("ids", null) ?: emptySet<String>()).toMutableSet()
            var neu = false
            for (n in WissenNachtrag.liste) {
                if (schon.contains(n.id)) continue
                val k = kats.firstOrNull { it.name.equals(n.kat, ignoreCase = true) }
                    ?: Kategorie(n.kat).also { kats.add(it) }
                if (k.eintraege.none { it.id == n.id }) k.eintraege.add(Eintrag(n.id, n.titel, n.text))
                schon.add(n.id)
                neu = true
            }
            if (neu) {
                speichern()
                p.edit().putStringSet("ids", schon.toSet()).apply()
            }
        } catch (e: Exception) {
            // Nachträge sind Komfort – Fehler dürfen die App nicht stören
        }
    }

    private fun speichern() {
        try {
            val root = JSONObject()
            root.put("version", 1)
            val arr = JSONArray()
            for (k in kats) {
                val o = JSONObject()
                o.put("name", k.name)
                val es = JSONArray()
                for (e in k.eintraege) {
                    val eo = JSONObject()
                    eo.put("id", e.id)
                    eo.put("titel", e.titel)
                    eo.put("text", e.text)
                    es.put(eo)
                }
                o.put("eintraege", es)
                arr.put(o)
            }
            root.put("kategorien", arr)
            val inhalt = root.toString()
            val tmp = File(a.filesDir, "wissen.json.tmp")
            tmp.writeText(inhalt)
            if (!tmp.renameTo(datei)) {
                datei.writeText(inhalt)
                tmp.delete()
            }
        } catch (e: Exception) {
            toast("Speichern fehlgeschlagen: ${e.message}")
        }
    }

    // ---------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------

    fun build(): View {
        val k0 = aktKat
        if (k0 != null && !kats.contains(k0)) {
            aktKat = null
            aktEintrag = null
            ansicht = 0
        }
        val k = aktKat
        var e = aktEintrag
        if (k != null && e != null && !k.eintraege.contains(e)) {
            aktEintrag = null
            e = null
            if (ansicht == 2) ansicht = 1
        }
        return when {
            ansicht == 1 && k != null -> bauKategorie(k)
            ansicht == 2 && k != null && e != null -> bauEintrag(k, e)
            else -> {
                ansicht = 0
                bauUebersicht()
            }
        }
    }

    private fun tastaturZu() {
        try {
            val v = a.currentFocus ?: return
            val imm = a.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
        } catch (e: Exception) {
        }
    }

    private fun zeige() {
        tastaturZu()
        a.setContentView(build())
    }

    // Gibt true zurück, wenn der Zurück-Knopf hier schon behandelt wurde
    fun onBack(): Boolean {
        if (ansicht == 2) {
            aktEintrag = null
            ansicht = 1
            zeige()
            return true
        }
        if (ansicht == 1) {
            if (auswahlModus) {
                auswahlModus = false
                auswahl.clear()
            } else {
                aktKat = null
                ansicht = 0
            }
            zeige()
            return true
        }
        if (suche.isNotEmpty()) {
            suche = ""
            zeige()
            return true
        }
        return false
    }

    private fun oeffneKategorie(k: Kategorie) {
        aktKat = k
        aktEintrag = null
        ansicht = 1
        auswahlModus = false
        auswahl.clear()
        zeige()
    }

    private fun oeffneEintrag(k: Kategorie, e: Eintrag) {
        aktKat = k
        aktEintrag = e
        ansicht = 2
        zeige()
    }

    private fun zurUebersicht() {
        aktKat = null
        aktEintrag = null
        ansicht = 0
        auswahlModus = false
        auswahl.clear()
        zeige()
    }

    private fun kategorieVon(e: Eintrag?): Kategorie? {
        if (e == null) return null
        return kats.firstOrNull { k -> k.eintraege.any { it.id == e.id } }
    }

    // ---------------------------------------------------------------
    // Hilfen für Anzeige und Suche
    // ---------------------------------------------------------------

    private fun watcher(f: (String) -> Unit): TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            f(s?.toString() ?: "")
        }
    }

    // Text ohne Formatierungszeichen, in eine Zeile
    private fun klartext(s: String, max: Int): String {
        val sb = StringBuilder()
        for (zeile in s.split("\n")) {
            var t = zeile.trim()
            if (t.startsWith("##")) {
                t = t.removePrefix("##").trim()
            } else if (t.startsWith("|!")) {
                t = t.removePrefix("|!").replace("|", " · ").trim()
            } else if (t.startsWith("|")) {
                t = t.removePrefix("|").replace("|", " · ").trim()
            } else if (t.startsWith("-")) {
                t = t.removePrefix("-").trim()
            }
            if (t.isEmpty()) continue
            if (sb.isNotEmpty()) sb.append(" · ")
            sb.append(t)
            if (sb.length > max) break
        }
        return sb.toString()
    }

    private fun auszug(text: String, token: String): String {
        val kl = klartext(text, Int.MAX_VALUE)
        val i = kl.lowercase(Locale.GERMAN).indexOf(token)
        if (i < 0 || i > kl.length) return kl.take(110)
        val von = maxOf(0, i - 30)
        val bis = minOf(kl.length, i + 90)
        return (if (von > 0) "…" else "") + kl.substring(von, bis) + (if (bis < kl.length) "…" else "")
    }

    private fun suchen(q: String): List<Treffer> {
        val tokens = q.lowercase(Locale.GERMAN).split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val imTitel = mutableListOf<Treffer>()
        val imText = mutableListOf<Treffer>()
        for (k in kats) {
            for (e in k.eintraege) {
                val t = e.titel.lowercase(Locale.GERMAN)
                val x = e.text.lowercase(Locale.GERMAN)
                if (!tokens.all { t.contains(it) || x.contains(it) }) continue
                if (tokens.all { t.contains(it) }) {
                    imTitel.add(Treffer(k, e, klartext(e.text, 110).take(110)))
                } else {
                    val tok = tokens.firstOrNull { x.contains(it) } ?: tokens[0]
                    imText.add(Treffer(k, e, auszug(e.text, tok)))
                }
            }
        }
        return (imTitel + imText).take(80)
    }

    private fun zeile(
        titel: String,
        untertitel: String,
        onClick: () -> Unit,
        onLong: (() -> Unit)? = null,
        praefix: String? = null
    ): LinearLayout {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(a.dp(16), a.dp(14), a.dp(12), a.dp(14))
        row.background = a.ripple(a.rounded(a.cSurface, 16, a.cStroke, 1), 16)
        row.isClickable = true
        row.isFocusable = true
        if (praefix != null) {
            val p = a.label(praefix, 20f, a.cPrimaryLight, true)
            p.setPadding(0, 0, a.dp(12), 0)
            row.addView(p)
        }
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.addView(a.label(titel, 16f, a.cText, true))
        if (untertitel.isNotBlank()) {
            val s = a.label(untertitel, 12.5f, a.cTextDim)
            s.maxLines = 2
            s.ellipsize = TextUtils.TruncateAt.END
            s.setPadding(0, a.dp(3), 0, 0)
            col.addView(s)
        }
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))
        if (praefix == null) row.addView(a.label("›", 24f, a.cPrimaryLight))
        row.setOnClickListener { onClick() }
        if (onLong != null) {
            row.setOnLongClickListener {
                onLong()
                true
            }
        }
        return row
    }

    // ---------------------------------------------------------------
    // Übersicht (Kategorien + Suche)
    // ---------------------------------------------------------------

    private fun bauUebersicht(): View {
        auswahlModus = false
        auswahl.clear()
        val root = a.newRoot()
        a.addTopNav(root)

        val gesamt = kats.sumOf { it.eintraege.size }
        root.addView(a.label("Wissen", 24f, a.cText, true), a.lp(mp, wc, 0f, 0, 12, 0, 2))
        root.addView(a.label("$gesamt Einträge in ${kats.size} Kategorien", 13f, a.cTextDim), a.lp(mp, wc, 0f, 0, 0, 0, 12))

        root.addView(
            a.makeButton("Brillenrechner  ›", a.kPrimary) { a.openBrillenrechner() },
            a.lp(mp, wc, 0f, 0, 0, 0, 12)
        )

        val sf = a.styledEdit("Suchen in allen Einträgen …", suche, false)
        sf.inputType = InputType.TYPE_CLASS_TEXT
        root.addView(sf, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        val btns = LinearLayout(a)
        btns.orientation = LinearLayout.HORIZONTAL
        btns.addView(a.makeButton("+ Info", a.kPrimary) { eintragDialog(null, null) }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        btns.addView(a.makeButton("+ Kategorie", a.kSecondary) { kategorieNeuDialog { zeige() } }, a.lp(0, wc, 1f, 6, 0, 0, 0))
        root.addView(btns, a.lp(mp, wc, 0f, 0, 0, 0, 8))

        val btns2 = LinearLayout(a)
        btns2.orientation = LinearLayout.HORIZONTAL
        val kiBtn = a.makeButton("KI-Prompt", a.kSecondary, true) { kiPromptDialog() }
        kiBtn.setOnLongClickListener {
            kiPromptEditor()
            true
        }
        btns2.addView(kiBtn, a.lp(0, wc, 1f, 0, 0, 4, 0))
        btns2.addView(a.makeButton("KI-Import", a.kSecondary, true) { kiImportDialog() }, a.lp(0, wc, 1f, 4, 0, 4, 0))
        btns2.addView(a.makeButton("Backup", a.kSecondary, true) { a.showBackupMenu() }, a.lp(0, wc, 1f, 4, 0, 0, 0))
        root.addView(btns2, a.lp(mp, wc, 0f, 0, 0, 0, 4))
        root.addView(
            a.label("KI-Prompt lange drücken: Vorlage bearbeiten", 11.5f, a.cTextFaint),
            a.lp(mp, wc, 0f, 4, 0, 0, 10)
        )

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val liste = LinearLayout(a)
        liste.orientation = LinearLayout.VERTICAL
        scroll.addView(liste)
        root.addView(scroll, a.lp(mp, 0, 1f))
        listeBox = liste
        fuelleUebersicht()

        sf.addTextChangedListener(watcher { s ->
            suche = s
            fuelleUebersicht()
        })
        return root
    }

    private fun fuelleUebersicht() {
        val box = listeBox ?: return
        box.removeAllViews()
        if (suche.isBlank()) {
            if (kats.isEmpty()) {
                box.addView(a.messageView("Noch keine Kategorien. Lege oben mit „+ Kategorie“ die erste an."))
            }
            for (k in kats) {
                box.addView(
                    zeile(k.name, "${k.eintraege.size} Einträge", { oeffneKategorie(k) }, { kategorieMenue(k) }),
                    a.lp(mp, wc, 0f, 0, 0, 0, 10)
                )
            }
            if (kats.isNotEmpty()) {
                box.addView(a.label("Kategorie lange drücken: umbenennen oder löschen", 11.5f, a.cTextFaint), a.lp(mp, wc, 0f, 4, 2, 0, 16))
            }
        } else {
            val treffer = suchen(suche)
            if (treffer.isEmpty()) {
                box.addView(a.messageView("Keine Treffer für „${suche.trim()}“."))
            } else {
                box.addView(a.label("${treffer.size} Treffer", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))
            }
            for (t in treffer) {
                box.addView(
                    zeile(t.eintrag.titel, t.kat.name + " · " + t.auszug, { oeffneEintrag(t.kat, t.eintrag) }),
                    a.lp(mp, wc, 0f, 0, 0, 0, 10)
                )
            }
        }
    }

    // ---------------------------------------------------------------
    // Kategorie (Einträge, Mehrfachauswahl)
    // ---------------------------------------------------------------

    private fun bauKategorie(k: Kategorie): View {
        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.addView(a.makeButton("‹ Wissen", a.kGhost, true) { zurUebersicht() })
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))

        root.addView(a.label(k.name, 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 2))
        root.addView(a.label("${k.eintraege.size} Einträge", 13f, a.cTextDim), a.lp(mp, wc, 0f, 2, 0, 0, 10))

        val btns = LinearLayout(a)
        btns.orientation = LinearLayout.HORIZONTAL
        btns.addView(a.makeButton("+ Info", a.kPrimary) { eintragDialog(null, k) }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        btns.addView(
            a.makeButton(if (auswahlModus) "Fertig" else "Auswählen", a.kSecondary) {
                auswahlModus = !auswahlModus
                auswahl.clear()
                zeige()
            },
            a.lp(0, wc, 1f, 6, 0, 0, 0)
        )
        root.addView(btns, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val liste = LinearLayout(a)
        liste.orientation = LinearLayout.VERTICAL
        scroll.addView(liste)
        root.addView(scroll, a.lp(mp, 0, 1f))
        listeBox = liste

        val l = LinearLayout(a)
        l.orientation = LinearLayout.VERTICAL
        leiste = l
        root.addView(l, a.lp(mp, wc, 0f, 0, 8, 0, 0))

        fuelleKategorie(k)
        return root
    }

    private fun fuelleKategorie(k: Kategorie) {
        val box = listeBox ?: return
        box.removeAllViews()
        if (k.eintraege.isEmpty()) {
            box.addView(a.messageView("Diese Kategorie ist noch leer. Lege mit „+ Info“ den ersten Eintrag an."))
        }
        for (e in k.eintraege) {
            val markiert = auswahl.contains(e.id)
            box.addView(
                zeile(
                    e.titel,
                    klartext(e.text, 120).take(120),
                    onClick = {
                        if (auswahlModus) {
                            if (auswahl.contains(e.id)) auswahl.remove(e.id) else auswahl.add(e.id)
                            fuelleKategorie(k)
                        } else {
                            oeffneEintrag(k, e)
                        }
                    },
                    onLong = {
                        if (!auswahlModus) {
                            auswahlModus = true
                            auswahl.clear()
                            auswahl.add(e.id)
                            zeige()
                        }
                    },
                    praefix = if (auswahlModus) (if (markiert) "☑" else "☐") else null
                ),
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        aktualisiereLeiste(k)
    }

    private fun aktualisiereLeiste(k: Kategorie) {
        val l = leiste ?: return
        l.removeAllViews()
        if (!auswahlModus) {
            l.visibility = View.GONE
            return
        }
        l.visibility = View.VISIBLE
        l.addView(a.label("${auswahl.size} ausgewählt", 12.5f, a.cTextDim, true), a.lp(mp, wc, 0f, 4, 0, 0, 6))
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val alleDa = k.eintraege.isNotEmpty() && auswahl.size == k.eintraege.size
        row.addView(
            a.makeButton(if (alleDa) "Keine" else "Alle", a.kSecondary, true) {
                auswahl.clear()
                if (!alleDa) for (e in k.eintraege) auswahl.add(e.id)
                fuelleKategorie(k)
            },
            a.lp(0, wc, 1f, 0, 0, 6, 0)
        )
        row.addView(
            a.makeButton("Verschieben", a.kPrimary, true) { auswahlVerschieben(k) },
            a.lp(0, wc, 1.4f, 0, 0, 6, 0)
        )
        row.addView(
            a.makeButton("Löschen", a.kDangerSoft, true) { auswahlLoeschen(k) },
            a.lp(0, wc, 1f)
        )
        l.addView(row, a.lp(mp, wc))
    }

    private fun auswahlVerschieben(k: Kategorie) {
        if (auswahl.isEmpty()) {
            toast("Nichts ausgewählt")
            return
        }
        val anzahl = auswahl.size
        kategorieWaehlen("$anzahl ${if (anzahl == 1) "Eintrag" else "Einträge"} verschieben nach …", k) { ziel ->
            verschiebe(auswahl.toSet(), ziel)
            auswahl.clear()
            auswahlModus = false
            speichern()
            zeige()
            toast("Verschoben nach ${ziel.name}")
        }
    }

    private fun auswahlLoeschen(k: Kategorie) {
        if (auswahl.isEmpty()) {
            toast("Nichts ausgewählt")
            return
        }
        val anzahl = auswahl.size
        a.showDialog(
            "Löschen",
            a.messageView("$anzahl ${if (anzahl == 1) "Eintrag wird" else "Einträge werden"} endgültig gelöscht."),
            positive = "Löschen",
            positiveDanger = true
        ) {
            k.eintraege.removeAll { auswahl.contains(it.id) }
            auswahl.clear()
            auswahlModus = false
            speichern()
            zeige()
            true
        }
    }

    private fun verschiebe(ids: Set<String>, ziel: Kategorie) {
        val bewegt = mutableListOf<Eintrag>()
        for (k in kats) {
            val iter = k.eintraege.iterator()
            while (iter.hasNext()) {
                val e = iter.next()
                if (ids.contains(e.id)) {
                    bewegt.add(e)
                    iter.remove()
                }
            }
        }
        ziel.eintraege.addAll(bewegt)
    }

    // ---------------------------------------------------------------
    // Eintrag lesen
    // ---------------------------------------------------------------

    private fun bauEintrag(k: Kategorie, e: Eintrag): View {
        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.addView(a.makeButton("‹ ${k.name}", a.kGhost, true) {
            aktEintrag = null
            ansicht = 1
            zeige()
        })
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))

        root.addView(a.label(e.titel, 21f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))

        val btns = LinearLayout(a)
        btns.orientation = LinearLayout.HORIZONTAL
        btns.addView(a.makeButton("Bearbeiten", a.kSecondary, true) { eintragDialog(e, k) }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        btns.addView(a.makeButton("Verschieben", a.kSecondary, true) {
            kategorieWaehlen("Verschieben nach …", k) { ziel ->
                verschiebe(setOf(e.id), ziel)
                aktKat = ziel
                speichern()
                zeige()
                toast("Verschoben nach ${ziel.name}")
            }
        }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        btns.addView(a.makeButton("Löschen", a.kDangerSoft, true) {
            a.showDialog(
                "Eintrag löschen",
                a.messageView("„${e.titel}“ wird endgültig gelöscht."),
                positive = "Löschen",
                positiveDanger = true
            ) {
                k.eintraege.remove(e)
                aktEintrag = null
                ansicht = 1
                speichern()
                zeige()
                true
            }
        }, a.lp(0, wc, 1f))
        root.addView(btns, a.lp(mp, wc, 0f, 0, 0, 0, 8))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        inhalt.setPadding(a.dp(2), 0, a.dp(2), a.dp(24))
        scroll.addView(inhalt)
        if (e.text.isBlank()) {
            inhalt.addView(a.messageView("Dieser Eintrag hat noch keinen Text. Tippe auf „Bearbeiten“."))
        } else {
            rendere(inhalt, e.text)
        }
        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    private fun rendere(parent: LinearLayout, text: String) {
        for (roh in text.split("\n")) {
            val z = roh.trimEnd()
            if (z.isBlank()) continue
            val t = z.trimStart()
            val einzug = z.length - t.length
            if (t.startsWith("## ")) {
                val tv = a.label(t.substring(3), 16f, a.cPrimaryLight, true)
                parent.addView(tv, a.lp(mp, wc, 0f, 0, 16, 0, 4))
            } else if (t.startsWith("|")) {
                val kopf = t.startsWith("|!")
                val zellen = t.substring(if (kopf) 2 else 1).split("|").map { it.trim() }
                val row = LinearLayout(a)
                row.orientation = LinearLayout.HORIZONTAL
                row.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8))
                row.background = a.rounded(if (kopf) a.cSurface2 else a.cSurface, 8, a.cStroke, 1)
                for ((i, c) in zellen.withIndex()) {
                    val tv = a.label(c, 12.5f, if (kopf) a.cPrimaryLight else a.cTextSoft, kopf)
                    row.addView(tv, a.lp(0, wc, 1f, if (i == 0) 0 else 6, 0, 0, 0))
                }
                parent.addView(row, a.lp(mp, wc, 0f, 0, 4, 0, 0))
            } else if (t.startsWith("- ")) {
                val ebene = minOf(einzug / 2, 6)
                val row = LinearLayout(a)
                row.orientation = LinearLayout.HORIZONTAL
                val zeichen = when (ebene) {
                    0 -> "•"
                    1 -> "–"
                    else -> "·"
                }
                row.addView(a.label(zeichen, 15f, a.cPrimaryLight, true), LinearLayout.LayoutParams(a.dp(16), wc))
                val tv = a.label(t.substring(2), 14.5f, if (ebene == 0) a.cText else a.cTextSoft)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                row.addView(tv, LinearLayout.LayoutParams(0, wc, 1f))
                parent.addView(row, a.lp(mp, wc, 0f, ebene * 16, 5, 0, 0))
            } else if (t.startsWith("(Hier steht im Word-Dokument")) {
                parent.addView(a.label(t, 12.5f, a.cTextFaint), a.lp(mp, wc, 0f, 0, 8, 0, 2))
            } else {
                val tv = a.label(t, 14.5f, a.cText)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                parent.addView(tv, a.lp(mp, wc, 0f, 0, 6, 0, 0))
            }
        }
    }

    // ---------------------------------------------------------------
    // Dialoge
    // ---------------------------------------------------------------

    private fun eintragDialog(vorhanden: Eintrag?, kat: Kategorie?) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)

        col.addView(a.label("Titel", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 4))
        val eTitel = a.styledEdit("z. B. Uveitis anterior", vorhanden?.titel ?: "", false)
        col.addView(eTitel, a.lp(mp, wc))

        col.addView(a.label("Kategorie", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
        var gewaehlt: Kategorie? = kat ?: kategorieVon(vorhanden) ?: kats.firstOrNull()
        val katAnzeige = arrayOfNulls<TextView>(1)
        val katKnopf = a.makeButton(gewaehlt?.name ?: "Kategorie wählen", a.kSecondary) {
            kategorieWaehlen("Kategorie wählen", null) { k ->
                gewaehlt = k
                katAnzeige[0]?.text = k.name
            }
        }
        katAnzeige[0] = katKnopf
        col.addView(katKnopf, a.lp(mp, wc))

        col.addView(a.label("Text", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
        val eText = a.styledEdit("Inhalt …", vorhanden?.text ?: "", true)
        eText.minLines = 8
        col.addView(eText, a.lp(mp, wc))
        col.addView(
            a.messageView("Formatierung: „## Überschrift“ = Zwischenüberschrift, „- Punkt“ = Aufzählung (zwei Leerzeichen davor = Unterpunkt), „| A | B“ = Tabellenzeile."),
            a.lp(mp, wc, 0f, 0, 8, 0, 0)
        )

        a.showDialog(if (vorhanden == null) "Neue Info" else "Info bearbeiten", sv, positive = "Speichern", tall = true) {
            val titel = eTitel.text.toString().trim()
            if (titel.isEmpty()) {
                toast("Bitte einen Titel eingeben")
                return@showDialog false
            }
            val ziel = gewaehlt ?: run {
                toast("Bitte eine Kategorie wählen")
                return@showDialog false
            }
            val text = eText.text.toString().trim()
            if (vorhanden == null) {
                ziel.eintraege.add(Eintrag(neueId(), titel, text))
            } else {
                vorhanden.titel = titel
                vorhanden.text = text
                if (kategorieVon(vorhanden) !== ziel) {
                    verschiebe(setOf(vorhanden.id), ziel)
                    aktKat = ziel
                }
            }
            speichern()
            zeige()
            true
        }
    }

    // Auswahl einer Kategorie (inkl. "Neue Kategorie …"); "ausser" wird nicht angeboten
    private fun kategorieWaehlen(titel: String, ausser: Kategorie?, onWahl: (Kategorie) -> Unit) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var dlg: Dialog? = null
        for (k in kats) {
            if (k === ausser) continue
            col.addView(
                zeile(k.name, "${k.eintraege.size} Einträge", {
                    dlg?.dismiss()
                    onWahl(k)
                }),
                a.lp(mp, wc, 0f, 0, 0, 0, 8)
            )
        }
        col.addView(a.makeButton("+ Neue Kategorie …", a.kSecondary) {
            kategorieNeuDialog { neu ->
                dlg?.dismiss()
                onWahl(neu)
            }
        }, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        dlg = a.showDialog(titel, sv, negative = "Abbrechen", tall = true)
    }

    private fun kategorieNeuDialog(onFertig: (Kategorie) -> Unit) {
        val feld = a.styledEdit("Name der Kategorie", "", false)
        a.showDialog("Neue Kategorie", feld, positive = "Anlegen") {
            val name = feld.text.toString().trim()
            if (name.isEmpty()) {
                toast("Bitte einen Namen eingeben")
                return@showDialog false
            }
            val k = kats.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Kategorie(name).also { kats.add(it) }
            speichern()
            onFertig(k)
            true
        }
    }

    private fun kategorieMenue(k: Kategorie) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        var dlg: Dialog? = null
        col.addView(a.makeButton("Umbenennen", a.kSecondary) {
            dlg?.dismiss()
            umbenennenDialog(k)
        }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(a.makeButton("Kategorie löschen", a.kDangerSoft) {
            dlg?.dismiss()
            kategorieLoeschen(k)
        }, a.lp(mp, wc))
        dlg = a.showDialog(k.name, col, negative = "Schließen")
    }

    private fun umbenennenDialog(k: Kategorie) {
        val feld = a.styledEdit("Neuer Name", k.name, false)
        a.showDialog("Kategorie umbenennen", feld, positive = "Speichern") {
            val name = feld.text.toString().trim()
            if (name.isEmpty()) {
                toast("Bitte einen Namen eingeben")
                return@showDialog false
            }
            if (kats.any { it !== k && it.name.equals(name, ignoreCase = true) }) {
                toast("Diese Kategorie gibt es schon")
                return@showDialog false
            }
            k.name = name
            speichern()
            zeige()
            true
        }
    }

    private fun kategorieLoeschen(k: Kategorie) {
        val n = k.eintraege.size
        val text = if (n == 0) {
            "Die leere Kategorie „${k.name}“ wird gelöscht."
        } else {
            "„${k.name}“ wird gelöscht. Die $n Einträge werden nach „Unsortiert“ verschoben."
        }
        a.showDialog("Kategorie löschen", a.messageView(text), positive = "Löschen", positiveDanger = true) {
            if (n > 0) {
                val unsortiert = kats.firstOrNull { it.name == "Unsortiert" && it !== k } ?: Kategorie("Unsortiert").also { kats.add(it) }
                unsortiert.eintraege.addAll(k.eintraege)
            }
            kats.remove(k)
            speichern()
            zeige()
            true
        }
    }
}
