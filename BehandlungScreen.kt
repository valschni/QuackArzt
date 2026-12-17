package com.example.augenkarten

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

// Bereich "Behandlung" (Wissen → Behandlung): Entscheidungsbäume mit Therapieempfehlung,
// Anpassungen (Gewicht, Schwangerschaft, Allergien ...) und Tablettenrechner.
// Beide haben ein Gedächtnis der letzten 6 Fälle (Dropdown "Letzte Fälle").
class BehandlungScreen(private val a: MainActivity) {

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT
    private val prefs = a.getSharedPreferences("quackmed_behandlung", Context.MODE_PRIVATE)
    private val gruen = Color.parseColor("#2FA36B")
    private val handler = Handler(Looper.getMainLooper())
    private val pflege = BehandlungPflege(prefs)
    private val violett = Color.parseColor("#B28DFF")   // eigene Ergänzungen
    private val tuerkis = Color.parseColor("#2EC4B6")   // nach Aktualitätsprüfung geändert

    private val presets = mapOf(
        "Prednisolon" to listOf(1.0, 5.0, 10.0, 20.0, 50.0),
        "Prednison" to listOf(1.0, 5.0, 20.0, 50.0),
        "Methylprednisolon" to listOf(4.0, 8.0, 16.0, 32.0)
    )

    // ---- Zustand ----

    private class Anp {
        var gewicht = ""
        var alter = ""
        var schwanger = false
        var niere = false
        var asthma = false
        var diabetes = false
        val allergien = mutableSetOf<String>()

        fun zuruecksetzen() {
            gewicht = ""
            alter = ""
            schwanger = false
            niere = false
            asthma = false
            diabetes = false
            allergien.clear()
        }

        fun aktiv(): Boolean =
            gewicht.isNotBlank() || alter.isNotBlank() || schwanger || niere || asthma || diabetes || allergien.isNotEmpty()
    }

    private class TabZustand {
        var name = ""
        var wirkstoff = "Prednisolon"
        val staerken = mutableSetOf<Double>()
        var halbieren = false
        var modus = "Automatisch"
        var start = ""
        var schritt = ""
        var tage = ""
        var ziel = "0"
        var eigen = ""
        var eigeneStaerken = ""
        var packs = "20, 50, 100"
    }

    private class Zeile(val stufe: Int, val text: String)

    private var ansicht = 0 // 0 = Menü, 1 = Baum, 2 = Ergebnis, 3 = Tablettenrechner, 4 = Aktualitätsprüfung, 5 = Änderungen durchsehen
    private var baum: Baum? = null
    private val pfad = mutableListOf<Int>()
    private val anp = Anp()
    private val tab = TabZustand()
    private var tabVonErgebnis = false
    private var tabSid = System.currentTimeMillis().toString()
    private var tabBox: LinearLayout? = null
    private var speicherJob: Runnable? = null
    private var aenderungen = mutableListOf<Aenderung>()
    private var aenderIdx = 0
    private var aenderAngenommen = 0
    private var aenderAbgelehnt = 0

    init {
        tab.staerken.addAll(presets["Prednisolon"] ?: emptyList())
    }

    // ---------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------

    fun build(): View = when (ansicht) {
        1 -> bauBaum()
        2 -> bauErgebnis()
        3 -> bauTabletten()
        4 -> bauPruefung()
        5 -> bauPatch()
        else -> bauMenue()
    }

    private fun zeige() {
        a.setContentView(build())
    }

    private fun toast(t: String) {
        Toast.makeText(a, t, Toast.LENGTH_SHORT).show()
    }

    // true = Zurück wurde hier behandelt; false = wir sind im Menü, der Aufrufer geht weiter zurück
    fun onBack(): Boolean {
        when (ansicht) {
            5 -> {
                ansicht = 4
                zeige()
                return true
            }
            4 -> {
                ansicht = 0
                zeige()
                return true
            }
            3 -> {
                ansicht = if (tabVonErgebnis && baum != null) 2 else 0
                tabVonErgebnis = false
                zeige()
                return true
            }
            2, 1 -> {
                if (pfad.isNotEmpty()) {
                    pfad.removeAt(pfad.size - 1)
                    ansicht = 1
                } else {
                    baum = null
                    ansicht = 0
                }
                zeige()
                return true
            }
        }
        return false
    }

    // Nach Wiederherstellung eines Backups: alles auf Anfang
    fun alleZuruecksetzen() {
        zuruecksetzen()
    }

    private fun zuruecksetzen() {
        ansicht = 0
        baum = null
        pfad.clear()
        anp.zuruecksetzen()
        tabVonErgebnis = false
    }

    private fun knotenFuer(b: Baum, p: List<Int>): Knoten? {
        var k = b.start
        for (i in p) {
            if (i < 0 || i >= k.wahlen.size) return null
            k = k.wahlen[i].ziel
        }
        return k
    }

    // ---------------------------------------------------------------
    // Gedächtnis (letzte 6 Fälle)
    // ---------------------------------------------------------------

    private fun ladeVerlauf(key: String): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        try {
            val arr = JSONArray(prefs.getString(key, "[]"))
            for (i in 0 until arr.length()) out.add(arr.getJSONObject(i))
        } catch (e: Exception) {
            // Gedächtnis ist nur Komfort – Fehler dürfen die App nicht stören
        }
        return out
    }

    private fun speichereVerlauf(key: String, eintrag: JSONObject) {
        try {
            val name = eintrag.optString("name")
            val sid = eintrag.optString("sid")
            val liste = ladeVerlauf(key).filter {
                it.optString("name") != name && (sid.isEmpty() || it.optString("sid") != sid)
            }.toMutableList()
            liste.add(0, eintrag)
            val arr = JSONArray()
            for (o in liste.take(6)) arr.put(o)
            prefs.edit().putString(key, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    private fun verlaufMenue(anker: View, key: String, onWahl: (JSONObject) -> Unit) {
        val eintraege = ladeVerlauf(key)
        if (eintraege.isEmpty()) {
            toast("Noch keine gespeicherten Fälle")
            return
        }
        val pm = PopupMenu(a, anker)
        for ((i, o) in eintraege.withIndex()) {
            pm.menu.add(0, i, i, o.optString("name", "?"))
        }
        pm.setOnMenuItemClickListener { item ->
            val idx = item.itemId
            if (idx >= 0 && idx < eintraege.size) onWahl(eintraege[idx])
            true
        }
        pm.show()
    }

    // ---------------------------------------------------------------
    // Bausteine
    // ---------------------------------------------------------------

    private fun abschnitt(parent: LinearLayout, titel: String, hinweis: String? = null): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = a.rounded(a.cSurface, 16, a.cStroke, 1)
        box.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(14))
        val t = a.label(titel.uppercase(), 11f, a.cPrimaryLight, true)
        t.letterSpacing = 0.06f
        box.addView(t)
        if (hinweis != null) {
            val h = a.label(hinweis, 12f, a.cTextFaint)
            h.setPadding(0, a.dp(2), 0, 0)
            box.addView(h)
        }
        parent.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        return box
    }

    private fun kartenBox(rand: Int = a.cStroke): LinearLayout {
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.background = a.rounded(a.cSurface, 16, rand, 1)
        card.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12))
        return card
    }

    private fun kleinTitel(text: String): TextView {
        val t = a.label(text, 11f, a.cPrimaryLight, true)
        t.letterSpacing = 0.06f
        return t
    }

    private fun zeilenRow(titel: String, untertitel: String, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(a.dp(16), a.dp(14), a.dp(12), a.dp(14))
        row.background = a.ripple(a.rounded(a.cSurface, 16, a.cStroke, 1), 16)
        row.isClickable = true
        row.isFocusable = true
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.addView(a.label(titel, 15.5f, a.cText, true))
        if (untertitel.isNotBlank()) {
            val s = a.label(untertitel, 12.5f, a.cTextDim)
            s.setPadding(0, a.dp(3), 0, 0)
            col.addView(s)
        }
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))
        row.addView(a.label("›", 24f, a.cPrimaryLight))
        row.setOnClickListener { onClick() }
        return row
    }

    private fun chips(
        parent: LinearLayout,
        options: List<String>,
        perRow: Int,
        getOn: (String) -> Boolean,
        onTap: (String) -> Unit
    ) {
        val views = mutableListOf<TextView>()
        fun restyle() {
            for ((i, tv) in views.withIndex()) {
                val on = getOn(options[i])
                tv.setTextColor(if (on) Color.WHITE else a.cTextDim)
                tv.background = a.rounded(if (on) a.cPrimary else a.cSurface2, 10, a.cStroke, 1)
            }
        }
        for (rowOpts in options.chunked(perRow)) {
            val row = LinearLayout(a)
            row.orientation = LinearLayout.HORIZONTAL
            for ((j, o) in rowOpts.withIndex()) {
                val tv = TextView(a)
                tv.text = o
                tv.gravity = Gravity.CENTER
                tv.textSize = 13f
                tv.setTypeface(null, Typeface.BOLD)
                tv.setPadding(a.dp(6), a.dp(10), a.dp(6), a.dp(10))
                tv.isClickable = true
                views.add(tv)
                tv.setOnClickListener {
                    onTap(o)
                    restyle()
                }
                row.addView(tv, a.lp(0, wc, 1f, if (j == 0) 0 else 3, 0, 0, 0))
            }
            for (k in rowOpts.size until perRow) {
                row.addView(View(a), a.lp(0, wc, 1f, 3, 0, 0, 0))
            }
            parent.addView(row, a.lp(mp, wc, 0f, 0, 0, 0, 6))
        }
        restyle()
    }

    // art: 0 = Text, 1 = Zahl (Dezimal), 2 = mehrzeilig
    private fun feld(parent: LinearLayout, titel: String, hint: String, wert: String, art: Int, onText: (String) -> Unit) {
        parent.addView(a.label(titel, 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
        val et: EditText = a.styledEdit(hint, wert, art == 2)
        if (art == 1) {
            et.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            et.gravity = Gravity.CENTER
        }
        if (art == 2) et.minLines = 4
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                onText(s?.toString() ?: "")
            }
        })
        parent.addView(et, a.lp(mp, wc))
    }

    private fun hinweisLabel(stufe: Int, text: String): TextView {
        val symbol = when (stufe) {
            2 -> "❗ "
            1 -> "⚠ "
            else -> "ℹ "
        }
        val farbe = when (stufe) {
            2 -> a.cRed
            1 -> a.cGold
            else -> a.cTextDim
        }
        val tv = a.label(symbol + text, 13f, farbe)
        tv.setLineSpacing(a.dp(2).toFloat(), 1f)
        return tv
    }

    // ---------------------------------------------------------------
    // Menü
    // ---------------------------------------------------------------

    private fun bauMenue(): View {
        val root = a.newRoot()
        a.addTopNav(root)

        root.addView(a.label("Behandlung", 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 12, 0, 2))
        root.addView(
            a.label("Entscheidungsbäume mit Therapieempfehlung und Tablettenrechner", 13f, a.cTextDim),
            a.lp(mp, wc, 0f, 2, 0, 0, 10)
        )

        val btns = LinearLayout(a)
        btns.orientation = LinearLayout.HORIZONTAL
        var anker: View? = null
        val verlaufBtn = a.makeButton("Letzte Fälle ▾", a.kSecondary) {
            anker?.let { v -> verlaufMenue(v, "baum") { o -> ladeBaumEintrag(o) } }
        }
        anker = verlaufBtn
        btns.addView(verlaufBtn, a.lp(0, wc, 1f, 0, 0, 6, 0))
        btns.addView(a.makeButton("Backup", a.kSecondary) { a.showBackupMenu() }, a.lp(0, wc, 1f, 6, 0, 0, 0))
        root.addView(btns, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val liste = LinearLayout(a)
        liste.orientation = LinearLayout.VERTICAL
        scroll.addView(liste)

        liste.addView(kleinTitel("THERAPIEBÄUME"), a.lp(mp, wc, 0f, 2, 2, 0, 8))
        for (b in BehandlungDaten.baeume) {
            liste.addView(zeilenRow(b.titel, b.untertitel) { starteBaum(b) }, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }
        liste.addView(kleinTitel("WERKZEUGE"), a.lp(mp, wc, 0f, 2, 6, 0, 8))
        liste.addView(
            zeilenRow("Tablettenrechner", "Ausschleichen: Tabletten pro Tag und Packungsgrößen") {
                tabVonErgebnis = false
                tabSid = System.currentTimeMillis().toString()
                ansicht = 3
                zeige()
            },
            a.lp(mp, wc, 0f, 0, 0, 0, 10)
        )
        liste.addView(
            zeilenRow("Aktualitätsprüfung", pflege.pruefStatus()) {
                ansicht = 4
                zeige()
            },
            a.lp(mp, wc, 0f, 0, 0, 0, 10)
        )
        val fuss = a.label(
            "Grundlage: aktuelle AWMF-/DOG-/BVA-Leitlinien und Fachinformationen; die Quelle steht bei jedem Ergebnis. " +
                "Ersetzt nicht die ärztliche Beurteilung – Dosen vor Anwendung abgleichen.",
            11.5f, a.cTextFaint
        )
        fuss.setLineSpacing(a.dp(2).toFloat(), 1f)
        liste.addView(fuss, a.lp(mp, wc, 0f, 2, 6, 2, 20))
        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    private fun starteBaum(b: Baum) {
        baum = b
        pfad.clear()
        anp.zuruecksetzen()
        ansicht = 1
        zeige()
    }

    // ---------------------------------------------------------------
    // Baum (Fragen)
    // ---------------------------------------------------------------

    private fun bauBaum(): View {
        val b = baum
        val k = if (b != null) knotenFuer(b, pfad) else null
        if (b == null || k == null) {
            ansicht = 0
            return bauMenue()
        }
        if (k.ergebnis != null) {
            ansicht = 2
            return bauErgebnis()
        }

        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.gravity = Gravity.CENTER_VERTICAL
        kopf.addView(a.makeButton("‹ Zurück", a.kGhost, true) { onBack() })
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))
        root.addView(a.label(b.titel, 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        scroll.addView(inhalt)

        var n = b.start
        for (i in pfad) {
            val w = n.wahlen[i]
            val tv = a.label("✓ " + w.text, 12.5f, a.cTextFaint)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            inhalt.addView(tv, a.lp(mp, wc, 0f, 2, 0, 0, 4))
            n = w.ziel
        }

        inhalt.addView(a.label(k.frage, 19f, a.cText, true), a.lp(mp, wc, 0f, 2, 12, 0, 12))
        for ((i, w) in k.wahlen.withIndex()) {
            inhalt.addView(
                zeilenRow(w.text, "") {
                    pfad.add(i)
                    if (w.ziel.ergebnis != null) {
                        ansicht = 2
                        baumSpeichern()
                    } else {
                        ansicht = 1
                    }
                    zeige()
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    // ---------------------------------------------------------------
    // Ergebnis mit Anpassungen
    // ---------------------------------------------------------------

    private fun markerFarbe(m: String): Int = when (m) {
        "rot" -> a.cRed
        "gruen" -> gruen
        else -> a.cPrimary
    }

    private fun farbKnopf(text: String, farbe: Int, onClick: () -> Unit): TextView {
        val tv = TextView(a)
        tv.text = text
        tv.gravity = Gravity.CENTER
        tv.isClickable = true
        tv.isFocusable = true
        tv.setTypeface(null, Typeface.BOLD)
        tv.textSize = 15f
        tv.setTextColor(Color.WHITE)
        tv.setPadding(a.dp(18), a.dp(14), a.dp(18), a.dp(14))
        tv.background = a.ripple(a.rounded(farbe, 14), 14)
        tv.setOnClickListener { onClick() }
        return tv
    }

    private fun bauErgebnis(): View {
        val b = baum
        val k = if (b != null) knotenFuer(b, pfad) else null
        val erg0 = k?.ergebnis
        if (b == null || erg0 == null) {
            ansicht = 0
            return bauMenue()
        }
        baumSpeichern()
        val ang = pflege.anwenden(erg0)
        val erg = ang.erg
        val diag = erg0.diagnose
        val ergs = pflege.ergaenzungen(diag)
        val eig = pflege.eigenMap(diag)
        val versteckt = mutableListOf<Pair<String, Eigen>>()
        fun istWeg(key: String): Boolean {
            val eg = eig[key]
            if (eg != null && eg.hidden) {
                versteckt.add(Pair(key, eg))
                return true
            }
            return false
        }
        fun text(key: String, orig: String): String {
            val e = eig[key]?.edit ?: ""
            return if (e.isNotBlank()) e else orig
        }

        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.gravity = Gravity.CENTER_VERTICAL
        kopf.addView(a.makeButton("‹ Zurück", a.kGhost, true) { onBack() })
        kopf.addView(View(a), LinearLayout.LayoutParams(0, a.dp(1), 1f))
        kopf.addView(a.makeButton("Menü", a.kGhost, true) {
            baum = null
            pfad.clear()
            ansicht = 0
            zeige()
        })
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        inhalt.setPadding(a.dp(2), 0, a.dp(2), a.dp(24))
        scroll.addView(inhalt)

        inhalt.addView(kleinTitel("VERDACHTSDIAGNOSE"), a.lp(mp, wc, 0f, 2, 6, 0, 4))
        inhalt.addView(a.label(erg.diagnose, 20f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 6))

        if (anp.aktiv()) {
            val s = a.label("Angepasst für: " + anpText(), 12.5f, a.cPrimaryLight, true)
            inhalt.addView(s, a.lp(mp, wc, 0f, 2, 0, 0, 8))
        }

        val ergWarn = ergs.filter { it.typ == "Warnung" }
        val warnOrig = erg.warnung ?: ""
        val warnZeigen = erg.warnung != null && !istWeg("warnung")
        if (warnZeigen || ergWarn.isNotEmpty()) {
            val w = kartenBox(a.cRed)
            if (warnZeigen) {
                val wt = text("warnung", warnOrig)
                w.addView(rahmen(hinweisLabel(2, wt), diag, "warnung", warnOrig, wt, null, null, eig["warnung"]))
            }
            for (e in ergWarn) {
                w.addView(ergZeile(diag, e), a.lp(mp, wc, 0f, 0, if (w.childCount == 0) 0 else 6, 0, 0))
            }
            inhalt.addView(w, a.lp(mp, wc, 0f, 0, 4, 0, 10))
        }

        val ergMeds = ergs.filter { it.typ == "Medikament" }
        inhalt.addView(kleinTitel("THERAPIEEMPFEHLUNG"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
        val sichtMeds = mutableListOf<Med>()
        for (m in erg.meds) {
            val key = "med:" + m.name
            if (istWeg(key)) continue
            val eg = eig[key]
            val en = eg?.editName ?: ""
            val ed = eg?.edit ?: ""
            val m2 = if (en.isNotBlank() || ed.isNotBlank()) m.mitNameDosis(en.ifBlank { m.name }, ed.ifBlank { m.dosis }, ed.isBlank()) else m
            sichtMeds.add(m2)
            inhalt.addView(
                rahmen(medKarte(m2, ang.neuTexte.contains("med:" + m.name)), diag, key, m.dosis, m2.dosis, m.name, m2.name, eg),
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        for (e in ergMeds) inhalt.addView(ergMedKarte(diag, e), a.lp(mp, wc, 0f, 0, 0, 0, 10))
        if (sichtMeds.isEmpty() && ergMeds.isEmpty()) {
            val msg = if (erg.meds.isEmpty()) "Keine Medikamentengabe vorgesehen – siehe Maßnahmen." else "Alle vorgefertigten Medikamente sind gelöscht – unten wiederherstellbar."
            inhalt.addView(a.messageView(msg), a.lp(mp, wc, 0f, 0, 0, 0, 8))
        }

        val ergMass = ergs.filter { it.typ == "Maßnahme" || it.typ == "Notiz" }
        val sichtMass = mutableListOf<Triple<String, String, String>>()
        for (t in erg.massnahmen) {
            val key = "mass:" + t.hashCode()
            if (istWeg(key)) continue
            sichtMass.add(Triple(key, t, text(key, t)))
        }
        if (sichtMass.isNotEmpty() || ergMass.isNotEmpty()) {
            inhalt.addView(kleinTitel("MASSNAHMEN & HINTERGRUND"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val box = kartenBox()
            var n = 0
            for ((key, t0, t) in sichtMass) {
                val neu = ang.neuTexte.contains(t0)
                val tv = a.label((if (neu) "↻ " else "• ") + t, 13.5f, if (neu) tuerkis else a.cTextSoft)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                box.addView(rahmen(tv, diag, key, t0, t, null, null, eig[key]), a.lp(mp, wc, 0f, 0, if (n == 0) 0 else 6, 0, 0))
                n++
            }
            for (e in ergMass) {
                box.addView(ergZeile(diag, e), a.lp(mp, wc, 0f, 0, if (n == 0) 0 else 6, 0, 0))
                n++
            }
            inhalt.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        val ergKon = ergs.filter { it.typ == "Kontrolle" }
        val konZeigen = erg.kontrolle.isNotBlank() && !istWeg("kontrolle")
        if (konZeigen || ergKon.isNotEmpty()) {
            inhalt.addView(kleinTitel("KONTROLLE"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val box = kartenBox()
            if (konZeigen) {
                val neu = ang.neuTexte.contains("kontrolle")
                val kt = text("kontrolle", erg.kontrolle)
                val tv = a.label((if (neu) "↻ " else "") + kt, 13.5f, if (neu) tuerkis else a.cTextSoft)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                box.addView(rahmen(tv, diag, "kontrolle", erg.kontrolle, kt, null, null, eig["kontrolle"]))
            }
            for (e in ergKon) {
                box.addView(ergZeile(diag, e), a.lp(mp, wc, 0f, 0, if (box.childCount == 0) 0 else 6, 0, 0))
            }
            inhalt.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        val ergQuellen = ergs.map { it.quelle.trim() }.filter { it.isNotEmpty() }.distinct()
        if (erg.quelle.isNotBlank() || ergQuellen.isNotEmpty() || ang.quellen.isNotEmpty()) {
            inhalt.addView(kleinTitel("QUELLE"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val qBox = kartenBox()
            if (erg.quelle.isNotBlank()) {
                val qv = a.label(erg.quelle, 12.5f, a.cTextDim)
                qv.setLineSpacing(a.dp(2).toFloat(), 1f)
                qBox.addView(qv)
            }
            if (ergQuellen.isNotEmpty()) {
                val qv = a.label("✎ Ergänzt aus: " + ergQuellen.joinToString("; "), 12.5f, violett)
                qv.setLineSpacing(a.dp(2).toFloat(), 1f)
                qBox.addView(qv, a.lp(mp, wc, 0f, 0, if (qBox.childCount == 0) 0 else 6, 0, 0))
            }
            if (ang.quellen.isNotEmpty()) {
                val qv = a.label("↻ Aktualisiert nach: " + ang.quellen.joinToString("; "), 12.5f, tuerkis)
                qv.setLineSpacing(a.dp(2).toFloat(), 1f)
                qBox.addView(qv, a.lp(mp, wc, 0f, 0, if (qBox.childCount == 0) 0 else 6, 0, 0))
            }
            inhalt.addView(qBox, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        inhalt.addView(
            a.makeButton("Anpassungen (Gewicht, Allergien …)", a.kPrimary) { anpDialog(erg.mit(meds = sichtMeds)) },
            a.lp(mp, wc, 0f, 0, 6, 0, 10)
        )
        val zeileErg = LinearLayout(a)
        zeileErg.orientation = LinearLayout.HORIZONTAL
        zeileErg.addView(a.makeButton("+ Ergänzung", a.kSecondary) { ergDialog(diag, null) }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        zeileErg.addView(a.makeButton("+ Quelle (KI)", a.kSecondary) { quellenDialog(erg) }, a.lp(0, wc, 1f, 6, 0, 0, 0))
        inhalt.addView(zeileErg, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        if (versteckt.isNotEmpty()) {
            inhalt.addView(
                a.makeButton("Gelöschte Empfehlungen (${versteckt.size}) wiederherstellen", a.kSecondary) { wiederherstellenDialog(diag, versteckt) },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        if (erg.kortison) {
            inhalt.addView(
                a.makeButton("Ausschleichen / Tabletten berechnen →", a.kSecondary) {
                    tabVonErgebnis = true
                    tab.name = erg.diagnose
                    tabSid = System.currentTimeMillis().toString()
                    ansicht = 3
                    zeige()
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        val leg = a.label(
            "Lange auf eine Empfehlung drücken: roten/grünen/blauen Reiter mit Anmerkung setzen, bearbeiten oder löschen.  ·  ✎ violett = eigene Ergänzung  ·  ↻ türkis = nach Aktualitätsprüfung geändert",
            11.5f, a.cTextDim
        )
        leg.setLineSpacing(a.dp(2).toFloat(), 1f)
        inhalt.addView(leg, a.lp(mp, wc, 0f, 2, 0, 2, 8))
        val fuss = a.label(
            "Ärztlicher Entscheidungsvorschlag – ersetzt nicht die klinische Beurteilung. Dosen vor Anwendung prüfen (Fachinformation, aktuelle Leitlinie). Eigene Ergänzungen und selbst geänderte Dosierungen werden von den Anpassungen nicht umgerechnet.",
            11.5f, a.cTextFaint
        )
        fuss.setLineSpacing(a.dp(2).toFloat(), 1f)
        inhalt.addView(fuss, a.lp(mp, wc, 0f, 2, 4, 2, 0))

        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    // ---------------------------------------------------------------
    // Reiter, Anmerkungen, Bearbeiten und Löschen der vorgefertigten Empfehlungen
    // ---------------------------------------------------------------

    // Packt eine Empfehlung in einen Rahmen: Reiter links (falls gesetzt), Anmerkung darunter, Langdruck-Menü
    private fun rahmen(
        inner: View, diag: String, key: String, orig: String, aktuell: String,
        name0: String?, nameAkt: String?, eg: Eigen?
    ): View {
        val titel = (name0 ?: orig).take(80)
        val marker = eg?.marker ?: ""
        val note = eg?.note ?: ""
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val lang = View.OnLongClickListener {
            postenMenue(diag, key, orig, aktuell, name0, nameAkt, titel)
            true
        }
        if (marker.isNotEmpty()) {
            val tab = TextView(a)
            tab.text = if (note.isNotBlank()) "✎" else "●"
            tab.setTextColor(Color.WHITE)
            tab.textSize = 13f
            tab.gravity = Gravity.CENTER
            tab.background = a.rounded(markerFarbe(marker), 8)
            tab.isClickable = true
            tab.setOnClickListener { notizDialog(diag, key, titel) }
            tab.setOnLongClickListener(lang)
            row.addView(tab, a.lp(a.dp(26), mp, 0f, 0, 0, 6, 0))
        }
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.addView(inner)
        if (marker.isNotEmpty() && note.isNotBlank()) {
            val nv = a.label("✎ " + note, 12.5f, markerFarbe(marker))
            nv.setLineSpacing(a.dp(2).toFloat(), 1f)
            nv.setOnClickListener { notizDialog(diag, key, titel) }
            nv.setOnLongClickListener(lang)
            col.addView(nv, a.lp(mp, wc, 0f, 4, 3, 0, 0))
        }
        col.setOnLongClickListener(lang)
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))
        return row
    }

    private fun postenMenue(
        diag: String, key: String, orig: String, aktuell: String,
        name0: String?, nameAkt: String?, titel: String
    ) {
        val eg = pflege.eigen(diag, key)
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var dlg: Dialog? = null
        fun setze(m: String) {
            dlg?.dismiss()
            val n = pflege.eigen(diag, key) ?: Eigen()
            n.marker = m
            n.titel = titel
            pflege.eigenSpeichern(diag, key, n)
            zeige()
            notizDialog(diag, key, titel)
        }
        col.addView(farbKnopf("Roter Reiter", a.cRed) { setze("rot") }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(farbKnopf("Grüner Reiter", gruen) { setze("gruen") }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(farbKnopf("Blauer Reiter", a.cPrimary) { setze("blau") }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        if (eg != null && eg.marker.isNotEmpty()) {
            col.addView(a.makeButton("Anmerkung öffnen", a.kSecondary) {
                dlg?.dismiss()
                notizDialog(diag, key, titel)
            }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
            col.addView(a.makeButton("Reiter entfernen", a.kSecondary) {
                dlg?.dismiss()
                val n = pflege.eigen(diag, key)
                if (n != null) {
                    n.marker = ""
                    n.note = ""
                    pflege.eigenSpeichern(diag, key, n)
                }
                zeige()
            }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        }
        col.addView(a.makeButton("Text bearbeiten", a.kSecondary) {
            dlg?.dismiss()
            bearbeitenDialog(diag, key, orig, aktuell, name0, nameAkt)
        }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(a.makeButton("Löschen", a.kDangerSoft) {
            dlg?.dismiss()
            a.showDialog(
                "Empfehlung löschen",
                a.messageView("„$titel“ wird ausgeblendet. Über „Gelöschte Empfehlungen wiederherstellen“ am Ende der Seite holst du sie zurück."),
                positive = "Löschen",
                positiveDanger = true
            ) {
                val n = pflege.eigen(diag, key) ?: Eigen()
                n.hidden = true
                n.titel = titel
                pflege.eigenSpeichern(diag, key, n)
                zeige()
                true
            }
        }, a.lp(mp, wc))
        dlg = a.showDialog(titel, sv, negative = "Schließen")
    }

    // Fenster hinter dem Reiter: Farbe wählen und eigene Anmerkung direkt bearbeiten
    private fun notizDialog(diag: String, key: String, titel: String) {
        val eg = pflege.eigen(diag, key) ?: Eigen()
        var marker = if (eg.marker.isEmpty()) "blau" else eg.marker
        var note = eg.note
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        col.addView(a.label("Reiter", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 4))
        val namen = listOf("Rot", "Grün", "Blau")
        val codes = listOf("rot", "gruen", "blau")
        chips(col, namen, 3, { o -> marker == codes[namen.indexOf(o)] }, { o -> marker = codes[namen.indexOf(o)] })
        feld(col, "Anmerkung", "Eigene Notiz zu dieser Empfehlung …", note, 2) { note = it }
        a.showDialog(
            titel, sv,
            positive = "Speichern",
            negative = "Reiter entfernen",
            onNegative = {
                val n = pflege.eigen(diag, key)
                if (n != null) {
                    n.marker = ""
                    n.note = ""
                    pflege.eigenSpeichern(diag, key, n)
                }
                zeige()
            },
            tall = true
        ) {
            val n = pflege.eigen(diag, key) ?: Eigen()
            n.marker = marker
            n.note = note.trim()
            n.titel = titel
            pflege.eigenSpeichern(diag, key, n)
            zeige()
            true
        }
    }

    private fun bearbeitenDialog(
        diag: String, key: String, orig: String, aktuell: String, name0: String?, nameAkt: String?
    ) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var name = nameAkt ?: ""
        var text = aktuell
        if (name0 != null) feld(col, "Name", "", name, 0) { name = it }
        feld(col, if (name0 != null) "Dosierung / Hinweis" else "Text", "", text, 2) { text = it }
        if (name0 != null) {
            col.addView(
                a.messageView("Hinweis: Eine geänderte Dosierung wird nicht mehr nach Gewicht umgerechnet."),
                a.lp(mp, wc, 0f, 0, 8, 0, 0)
            )
        }
        a.showDialog(
            "Empfehlung bearbeiten", sv,
            positive = "Speichern",
            negative = "Original",
            onNegative = {
                val n = pflege.eigen(diag, key)
                if (n != null) {
                    n.edit = ""
                    n.editName = ""
                    pflege.eigenSpeichern(diag, key, n)
                }
                zeige()
            },
            tall = true
        ) {
            val t = text.trim()
            if (t.isEmpty()) {
                toast("Bitte einen Text eingeben")
                return@showDialog false
            }
            val n = pflege.eigen(diag, key) ?: Eigen()
            n.edit = if (t == orig.trim()) "" else t
            n.editName = if (name0 != null && name.isNotBlank() && name.trim() != name0.trim()) name.trim() else ""
            n.titel = (name0 ?: orig).take(80)
            pflege.eigenSpeichern(diag, key, n)
            zeige()
            true
        }
    }

    private fun wiederherstellenDialog(diag: String, liste: List<Pair<String, Eigen>>) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var dlg: Dialog? = null
        for ((key, eg) in liste) {
            col.addView(
                zeilenRow(eg.titel.ifBlank { "(ohne Titel)" }, "Antippen zum Wiederherstellen") {
                    dlg?.dismiss()
                    val n = pflege.eigen(diag, key)
                    if (n != null) {
                        n.hidden = false
                        pflege.eigenSpeichern(diag, key, n)
                    }
                    zeige()
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 8)
            )
        }
        dlg = a.showDialog("Gelöschte Empfehlungen", sv, negative = "Schließen", tall = true)
    }

    // ---------------------------------------------------------------
    // Eigene Ergänzungen und Quellen
    // ---------------------------------------------------------------

    private fun ergZeile(diag: String, e: Ergaenzung): TextView {
        val zusatz = if (e.quelle.isNotBlank()) "  (" + e.quelle + ")" else ""
        val tv = a.label("✎ " + e.text + zusatz, 13.5f, violett)
        tv.setLineSpacing(a.dp(2).toFloat(), 1f)
        tv.isClickable = true
        tv.setOnClickListener { ergDialog(diag, e) }
        return tv
    }

    private fun ergMedKarte(diag: String, e: Ergaenzung): LinearLayout {
        val card = kartenBox(violett)
        val t = a.label("✎ EIGENE ERGÄNZUNG · MEDIKAMENT", 10.5f, violett, true)
        t.letterSpacing = 0.05f
        card.addView(t)
        val tv = a.label(e.text, 14f, a.cTextSoft)
        tv.setLineSpacing(a.dp(2).toFloat(), 1f)
        card.addView(tv, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        if (e.quelle.isNotBlank()) {
            card.addView(a.label("Quelle: " + e.quelle, 12f, a.cTextDim), a.lp(mp, wc, 0f, 0, 4, 0, 0))
        }
        card.isClickable = true
        card.setOnClickListener { ergDialog(diag, e) }
        return card
    }

    private fun ergDialog(diag: String, vorhanden: Ergaenzung?) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)

        var typ = vorhanden?.typ ?: "Maßnahme"
        var text = vorhanden?.text ?: ""
        var quelle = vorhanden?.quelle ?: ""
        col.addView(a.label("Art", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 4))
        chips(col, BehandlungPflege.TYPEN, 3, { o -> typ == o }, { o -> typ = o })
        feld(col, "Text", "z. B. Methotrexat 15 mg/Woche + Folsäure", text, 2) { text = it }
        feld(col, "Quelle (optional)", "z. B. Kanski, 9. Aufl., S. 412", quelle, 0) { quelle = it }

        a.showDialog(
            if (vorhanden == null) "Neue Ergänzung" else "Ergänzung bearbeiten", sv,
            positive = "Speichern",
            negative = if (vorhanden == null) "Abbrechen" else "Löschen",
            onNegative = {
                if (vorhanden != null) {
                    a.showDialog(
                        "Ergänzung löschen",
                        a.messageView("Diese Ergänzung wird endgültig gelöscht."),
                        positive = "Löschen",
                        positiveDanger = true
                    ) {
                        pflege.ergLoeschen(diag, vorhanden.id)
                        zeige()
                        true
                    }
                }
            },
            tall = true
        ) {
            val t = text.trim()
            if (t.isEmpty()) {
                toast("Bitte einen Text eingeben")
                return@showDialog false
            }
            pflege.ergSpeichern(diag, vorhanden?.id, typ, t, quelle.trim())
            zeige()
            true
        }
    }

    private fun kopiere(titel: String, text: String, hinweis: String) {
        val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(titel, text))
        Toast.makeText(a, hinweis, Toast.LENGTH_LONG).show()
    }

    private fun quellenDialog(erg: Ergebnis) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var quelle = ""
        col.addView(
            a.messageView(
                "1. „Prompt kopieren“ und im KI-Chat einfügen.\n" +
                    "2. Dort Foto, Screenshot oder kopierten Text aus der Quelle (z. B. Kanski) anhängen.\n" +
                    "3. Antwort der KI kopieren, hier „Antwort einfügen“ wählen – sie erscheint als Ergänzung mit Quelle."
            )
        )
        feld(col, "Quelle (optional, erscheint unten im Ergebnis)", "z. B. Kanski, 9. Aufl., S. 412", quelle, 0) { quelle = it }
        a.showDialog(
            "Quelle hinzufügen", sv,
            positive = "Prompt kopieren",
            negative = "Antwort einfügen",
            onNegative = { antwortDialog(erg.diagnose, quelle) }
        ) {
            kopiere("Quellen-Prompt", pflege.quellenPrompt(erg, quelle.trim()), "Prompt kopiert!\nFüge ihn im KI-Chat ein und hänge die Quelle an.")
            true
        }
    }

    private fun antwortDialog(diag: String, quelle: String) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var txt = ""
        col.addView(a.messageView("Füge hier die Antwort der KI ein (Blöcke mit TYP / TEXT / QUELLE, getrennt durch ---)."))
        feld(col, "Antwort", "TYP: MEDIKAMENT\nTEXT: ...\nQUELLE: ...\n---", "", 2) { txt = it }
        a.showDialog("Antwort einfügen", sv, positive = "Übernehmen", tall = true) {
            val n = pflege.ergImport(diag, txt, quelle.trim())
            if (n == 0) {
                toast("Nichts erkannt – Format prüfen (TYP / TEXT / QUELLE, getrennt durch ---)")
                return@showDialog false
            }
            toast("$n Ergänzung(en) übernommen")
            zeige()
            true
        }
    }

    private fun anpText(): String {
        val teile = mutableListOf<String>()
        if (anp.gewicht.isNotBlank()) teile.add(anp.gewicht.trim() + " kg")
        if (anp.alter.isNotBlank()) teile.add(anp.alter.trim() + " Jahre")
        if (anp.schwanger) teile.add("Schwangerschaft/Stillzeit")
        if (anp.niere) teile.add("Niereninsuffizienz")
        if (anp.asthma) teile.add("Asthma/Herz")
        if (anp.diabetes) teile.add("Diabetes")
        for (al in anp.allergien) teile.add("Allergie $al")
        return teile.joinToString(" · ")
    }

    private fun fmtDosis(x: Double): String {
        val r = Math.round(x)
        if (Math.abs(x - r.toDouble()) < 0.05) return r.toString()
        return String.format(java.util.Locale.GERMANY, "%.1f", x)
    }

    private fun bewerte(m: Med): List<Zeile> {
        val z = mutableListOf<Zeile>()
        fun regel(t: String?) {
            if (t == null) return
            if (t.startsWith("!")) z.add(Zeile(2, t.substring(1))) else z.add(Zeile(1, t))
        }
        if (anp.schwanger) regel(m.schwanger)
        for (al in anp.allergien) {
            if (al.startsWith(sonstPraefix)) {
                val w = al.removePrefix(sonstPraefix).trim()
                if (w.length >= 3 && m.name.contains(w, ignoreCase = true)) {
                    z.add(Zeile(2, "Angegebene Allergie ($w) – Wirkstoff nicht geeignet → Alternative aus anderer Wirkstoffklasse ärztlich wählen."))
                }
            } else {
                regel(m.allergie[al])
            }
        }
        if (anp.niere) regel(m.niere)
        if (anp.asthma) regel(m.asthmaHerz)
        if (anp.diabetes) regel(m.diabetes)
        val alter = RxMath.zahl(anp.alter)
        if (alter != null && alter < 18.0) regel(m.kind)
        return z
    }

    private fun medKarte(m: Med, neu: Boolean = false): LinearLayout {
        val regeln = bewerte(m)
        val ungeeignet = regeln.any { it.stufe == 2 }
        val card = kartenBox(if (ungeeignet) a.cRed else if (neu) tuerkis else a.cStroke)

        val nameText = if (ungeeignet) "❗ " + m.name else if (neu) "↻ " + m.name else m.name
        card.addView(a.label(nameText, 15f, if (ungeeignet) a.cRed else if (neu) tuerkis else a.cText, true))

        val kg = RxMath.zahl(anp.gewicht)
        val kgMg = m.kgMg
        if (kgMg != null && kg != null && kg > 0.0) {
            var tag = kg * kgMg
            var gedeckelt = false
            val mx = m.maxTag
            if (mx != null && tag > mx) {
                tag = mx
                gedeckelt = true
            }
            val pro = tag / m.gaben
            var zeile = "Berechnet für ${fmtDosis(kg)} kg: ${fmtDosis(pro)} mg pro Gabe, ${m.gaben}× täglich (= ${fmtDosis(tag)} mg/d"
            if (gedeckelt) zeile += ", Höchstdosis"
            zeile += ")"
            if (pro >= 20.0) {
                val gerundet = Math.round(pro / 5.0) * 5
                zeile += " – praktisch ca. $gerundet mg pro Gabe"
            }
            val tv = a.label(zeile, 14f, gruen, true)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            card.addView(tv, a.lp(mp, wc, 0f, 0, 4, 0, 0))
            val std = a.label("Standard: ${m.dosis}", 12.5f, a.cTextDim)
            std.setLineSpacing(a.dp(2).toFloat(), 1f)
            card.addView(std, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        } else {
            val tv = a.label(m.dosis, 14f, a.cTextSoft)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            card.addView(tv, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        }
        for (r in regeln.sortedByDescending { it.stufe }) {
            val teile = r.text.split("→", limit = 2)
            card.addView(hinweisLabel(r.stufe, teile[0].trim()), a.lp(mp, wc, 0f, 0, 6, 0, 0))
            if (teile.size > 1 && teile[1].isNotBlank()) {
                val alt = a.label("➜ Alternative: " + teile[1].trim(), 13f, gruen, true)
                alt.setLineSpacing(a.dp(2).toFloat(), 1f)
                card.addView(alt, a.lp(mp, wc, 0f, 0, 2, 0, 0))
            }
        }
        return card
    }

    private val allergieListe = listOf(BehandlungDaten.BL, BehandlungDaten.SULF, BehandlungDaten.FQ, BehandlungDaten.AG)
    private val sonstPraefix = "Sonstige: "

    // Allergien werden immer angeboten; die übrigen Felder nur, wenn sie für diese Empfehlung etwas ändern
    private fun anpDialog(erg: Ergebnis) {
        val needGewicht = erg.meds.any { it.kgMg != null }
        val needAlter = erg.meds.any { it.kind != null }
        val needSchwanger = erg.meds.any { it.schwanger != null }
        val needNiere = erg.meds.any { it.niere != null }
        val needAsthma = erg.meds.any { it.asthmaHerz != null }
        val needDiabetes = erg.meds.any { it.diabetes != null }
        val betroffen = erg.meds.flatMap { it.allergie.keys }.distinct()

        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)

        val lokal = Anp()
        lokal.gewicht = anp.gewicht
        lokal.alter = anp.alter
        lokal.schwanger = anp.schwanger
        lokal.niere = anp.niere
        lokal.asthma = anp.asthma
        lokal.diabetes = anp.diabetes
        lokal.allergien.addAll(anp.allergien)
        var sonst = lokal.allergien.firstOrNull { it.startsWith(sonstPraefix) }?.removePrefix(sonstPraefix) ?: ""
        lokal.allergien.removeAll { it.startsWith(sonstPraefix) }

        col.addView(a.messageView("Leer lassen, was nicht zutrifft. Allergien sind immer wählbar; die übrigen Felder erscheinen nur, wenn sie für diese Empfehlung etwas ändern."))
        if (needGewicht) feld(col, "Gewicht (kg)", "z. B. 70", lokal.gewicht, 1) { lokal.gewicht = it }
        if (needAlter) feld(col, "Alter (Jahre)", "z. B. 8", lokal.alter, 1) { lokal.alter = it }

        if (needSchwanger || needNiere || needAsthma || needDiabetes) {
            col.addView(a.label("Zutreffendes antippen", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 12, 0, 4))
            val opt = mutableListOf<String>()
            if (needSchwanger) opt.add("Schwangerschaft/Stillzeit")
            if (needNiere) opt.add("Niereninsuffizienz (GFR < 30)")
            if (needAsthma) opt.add("Asthma/COPD, Bradykardie, AV-Block")
            if (needDiabetes) opt.add("Diabetes mellitus")
            chips(
                col, opt, 1,
                { o ->
                    when (o) {
                        "Schwangerschaft/Stillzeit" -> lokal.schwanger
                        "Niereninsuffizienz (GFR < 30)" -> lokal.niere
                        "Asthma/COPD, Bradykardie, AV-Block" -> lokal.asthma
                        else -> lokal.diabetes
                    }
                },
                { o ->
                    when (o) {
                        "Schwangerschaft/Stillzeit" -> lokal.schwanger = !lokal.schwanger
                        "Niereninsuffizienz (GFR < 30)" -> lokal.niere = !lokal.niere
                        "Asthma/COPD, Bradykardie, AV-Block" -> lokal.asthma = !lokal.asthma
                        else -> lokal.diabetes = !lokal.diabetes
                    }
                    Unit
                }
            )
        }

        col.addView(a.label("Allergien", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 12, 0, 4))
        chips(
            col, allergieListe, 1,
            { o -> lokal.allergien.contains(o) },
            { o -> if (!lokal.allergien.remove(o)) lokal.allergien.add(o) }
        )
        val info = if (betroffen.isEmpty()) {
            "In dieser Empfehlung ist kein Medikament von diesen Allergien betroffen."
        } else {
            "Betrifft diese Empfehlung: " + betroffen.joinToString(", ") + ". Bei Allergie erscheint am Medikament die Alternative."
        }
        col.addView(a.label(info, 12f, a.cTextFaint), a.lp(mp, wc, 0f, 2, 2, 0, 0))
        feld(col, "Andere Allergie (Wirkstoff)", "z. B. Clindamycin", sonst, 0) { sonst = it }

        a.showDialog(
            "Anpassungen",
            sv,
            positive = "Übernehmen",
            negative = "Zurücksetzen",
            onNegative = {
                anp.zuruecksetzen()
                baumSpeichern()
                zeige()
            },
            tall = true
        ) {
            anp.gewicht = lokal.gewicht
            anp.alter = lokal.alter
            anp.schwanger = lokal.schwanger
            anp.niere = lokal.niere
            anp.asthma = lokal.asthma
            anp.diabetes = lokal.diabetes
            anp.allergien.clear()
            anp.allergien.addAll(lokal.allergien)
            if (sonst.isNotBlank()) anp.allergien.add(sonstPraefix + sonst.trim())
            baumSpeichern()
            zeige()
            true
        }
    }

    // ---- Gedächtnis Baum ----

    private fun baumSpeichern() {
        try {
            val b = baum ?: return
            val k = knotenFuer(b, pfad) ?: return
            val e = k.ergebnis ?: return
            val o = JSONObject()
            o.put("name", e.diagnose)
            o.put("baum", b.id)
            val p = JSONArray()
            for (i in pfad) p.put(i)
            o.put("pfad", p)
            o.put("gewicht", anp.gewicht)
            o.put("alter", anp.alter)
            o.put("schwanger", anp.schwanger)
            o.put("niere", anp.niere)
            o.put("asthma", anp.asthma)
            o.put("diabetes", anp.diabetes)
            val al = JSONArray()
            for (x in anp.allergien) al.put(x)
            o.put("allergien", al)
            speichereVerlauf("baum", o)
        } catch (e: Exception) {
        }
    }

    private fun ladeBaumEintrag(o: JSONObject) {
        val b = BehandlungDaten.baeume.firstOrNull { it.id == o.optString("baum") }
        if (b == null) {
            toast("Dieser Baum existiert nicht mehr")
            return
        }
        val p = mutableListOf<Int>()
        val arr = o.optJSONArray("pfad")
        if (arr != null) {
            for (i in 0 until arr.length()) p.add(arr.getInt(i))
        }
        val k = knotenFuer(b, p)
        if (k == null || k.ergebnis == null) {
            toast("Fall konnte nicht geladen werden")
            return
        }
        baum = b
        pfad.clear()
        pfad.addAll(p)
        anp.zuruecksetzen()
        anp.gewicht = o.optString("gewicht", "")
        anp.alter = o.optString("alter", "")
        anp.schwanger = o.optBoolean("schwanger", false)
        anp.niere = o.optBoolean("niere", false)
        anp.asthma = o.optBoolean("asthma", false)
        anp.diabetes = o.optBoolean("diabetes", false)
        val al = o.optJSONArray("allergien")
        if (al != null) {
            for (i in 0 until al.length()) anp.allergien.add(al.getString(i))
        }
        ansicht = 2
        zeige()
    }

    // ---------------------------------------------------------------
    // Aktualitätsprüfung
    // ---------------------------------------------------------------

    private fun bauPruefung(): View {
        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.addView(a.makeButton("‹ Behandlung", a.kGhost, true) { onBack() })
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))
        root.addView(a.label("Aktualitätsprüfung", 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 2))
        root.addView(a.label(pflege.pruefStatus(), 13f, a.cTextDim), a.lp(mp, wc, 0f, 2, 0, 0, 10))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        scroll.addView(inhalt)

        inhalt.addView(
            a.messageView("Die KI prüft die Einträge mit Websuche gegen den aktuellen Stand und schlägt Änderungen mit Quelle vor. Du siehst jede Änderung einzeln (alt / neu / Quelle) und nimmst sie an oder lehnst sie ab. Die eingebauten Daten bleiben unverändert; angenommene Änderungen lassen sich rückgängig machen."),
            a.lp(mp, wc, 0f, 0, 0, 0, 12)
        )

        inhalt.addView(kleinTitel("① PROMPT KOPIEREN (PRO BEREICH)"), a.lp(mp, wc, 0f, 2, 2, 0, 8))
        for (b in BehandlungDaten.baeume) {
            inhalt.addView(
                zeilenRow(b.titel, "Prompt für alle Einträge dieses Bereichs kopieren") {
                    kopiere("Prüf-Prompt", pflege.pruefPrompt(b), "Prompt für „${b.titel}“ kopiert.\nFüge ihn im KI-Chat ein (Websuche aktivieren).")
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }

        inhalt.addView(kleinTitel("② ANTWORT EINFÜGEN"), a.lp(mp, wc, 0f, 2, 6, 0, 8))
        inhalt.addView(
            a.makeButton("Änderungsvorschläge einfügen", a.kPrimary) { aenderungenEinfuegen() },
            a.lp(mp, wc, 0f, 0, 0, 0, 10)
        )
        val nAng = pflege.angenommene().size
        inhalt.addView(
            a.makeButton("Angenommene Änderungen ($nAng)", a.kSecondary) { angenommeneDialog() },
            a.lp(mp, wc, 0f, 0, 0, 0, 10)
        )

        inhalt.addView(kleinTitel("③ ABSCHLUSS"), a.lp(mp, wc, 0f, 2, 6, 0, 8))
        inhalt.addView(
            a.makeButton("Prüfung heute als erledigt markieren", a.kSecondary) {
                pflege.pruefungErledigt()
                toast("Eingetragen")
                zeige()
            },
            a.lp(mp, wc, 0f, 0, 0, 0, 24)
        )
        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    private fun aenderungenEinfuegen() {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var txt = ""
        col.addView(a.messageView("Füge hier die komplette Antwort der KI ein (Blöcke mit DIAGNOSE / FELD / NEU / QUELLE, getrennt durch ---)."))
        feld(col, "Antwort", "DIAGNOSE: ...\nFELD: DOSIS\nMED: ...\nNEU: ...\nQUELLE: ...\n---", "", 2) { txt = it }
        a.showDialog("Änderungsvorschläge einfügen", sv, positive = "Prüfen", tall = true) {
            val alle = pflege.parseAenderungen(txt)
            if (alle.isEmpty()) {
                val u = txt.uppercase()
                if (u.contains("KEINE ÄNDERUNG") || u.contains("KEINE AENDERUNG")) {
                    toast("Keine Änderungen vorgeschlagen.")
                    return@showDialog true
                }
                toast("Nichts erkannt – Format prüfen.")
                return@showDialog false
            }
            val neue = alle.filter { pflege.entschieden(it) == null }
            if (neue.isEmpty()) {
                toast("Alle ${alle.size} Vorschläge wurden schon entschieden.")
                return@showDialog true
            }
            aenderungen = neue.toMutableList()
            aenderIdx = 0
            aenderAngenommen = 0
            aenderAbgelehnt = 0
            ansicht = 5
            zeige()
            true
        }
    }

    private fun angenommeneDialog() {
        val liste = pflege.angenommene()
        if (liste.isEmpty()) {
            toast("Noch keine Änderungen angenommen")
            return
        }
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        var dlg: Dialog? = null
        for (c in liste) {
            col.addView(
                zeilenRow(c.diagnose, pflege.feldName(c) + ": " + c.neu.take(80)) {
                    dlg?.dismiss()
                    a.showDialog(
                        "Änderung rückgängig machen?",
                        a.messageView("„${c.diagnose}“ – ${pflege.feldName(c)} wird auf den ursprünglichen Inhalt zurückgesetzt."),
                        positive = "Rückgängig",
                        positiveDanger = true
                    ) {
                        pflege.zurueck(c)
                        zeige()
                        true
                    }
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 8)
            )
        }
        dlg = a.showDialog("Angenommene Änderungen", sv, negative = "Schließen", tall = true)
    }

    // Änderungen nacheinander durchsehen (wie Patchnotes)
    private fun bauPatch(): View {
        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.gravity = Gravity.CENTER_VERTICAL
        kopf.addView(a.makeButton("‹ Übersicht", a.kGhost, true) {
            ansicht = 4
            zeige()
        })
        kopf.addView(View(a), LinearLayout.LayoutParams(0, a.dp(1), 1f))
        if (aenderIdx > 0 && aenderIdx < aenderungen.size) {
            kopf.addView(a.makeButton("‹ Vorherige", a.kGhost, true) {
                aenderIdx--
                zeige()
            })
        }
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))

        if (aenderIdx >= aenderungen.size) {
            val offen = aenderungen.size - aenderAngenommen - aenderAbgelehnt
            root.addView(a.label("Durchgesehen", 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            root.addView(
                a.messageView("$aenderAngenommen angenommen · $aenderAbgelehnt abgelehnt · $offen zurückgestellt (erscheinen beim erneuten Einfügen wieder)."),
                a.lp(mp, wc, 0f, 0, 0, 0, 14)
            )
            root.addView(a.makeButton("Fertig", a.kPrimary) {
                ansicht = 4
                zeige()
            }, a.lp(mp, wc))
            return root
        }

        val c = aenderungen[aenderIdx]
        val e = pflege.findeErgebnis(c.diagnose)
        val v = if (e != null) pflege.vorher(pflege.anwenden(e).erg, c) else Pair("", false)

        root.addView(
            a.label("Änderung ${aenderIdx + 1} von ${aenderungen.size}", 12.5f, a.cTextDim, true),
            a.lp(mp, wc, 0f, 2, 0, 0, 6)
        )

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        scroll.addView(inhalt)

        inhalt.addView(a.label(c.diagnose, 18f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 2))
        inhalt.addView(kleinTitel(pflege.feldName(c).uppercase()), a.lp(mp, wc, 0f, 2, 0, 0, 8))
        if (e == null) {
            inhalt.addView(hinweisLabel(2, "Diagnose im Baum nicht gefunden – Änderung kann nicht übernommen werden."), a.lp(mp, wc, 0f, 2, 0, 0, 8))
        } else if (!v.second) {
            inhalt.addView(hinweisLabel(1, "Alte Stelle nicht gefunden – bei „Annehmen“ wird der neue Text als neuer Eintrag angefügt."), a.lp(mp, wc, 0f, 2, 0, 0, 8))
        }

        val alt = kartenBox(a.cRed)
        alt.addView(a.label("AKTUELL", 10.5f, a.cRed, true))
        val altTv = a.label(if (v.first.isBlank()) "—" else v.first, 14f, a.cTextSoft)
        altTv.setLineSpacing(a.dp(2).toFloat(), 1f)
        alt.addView(altTv, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        inhalt.addView(alt, a.lp(mp, wc, 0f, 0, 0, 0, 8))

        val neuBox = kartenBox(gruen)
        neuBox.addView(a.label("NEU", 10.5f, gruen, true))
        val neuTv = a.label(c.neu, 14f, a.cText, true)
        neuTv.setLineSpacing(a.dp(2).toFloat(), 1f)
        neuBox.addView(neuTv, a.lp(mp, wc, 0f, 0, 4, 0, 0))
        inhalt.addView(neuBox, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        if (c.grund.isNotBlank()) {
            inhalt.addView(kleinTitel("GRUND"), a.lp(mp, wc, 0f, 2, 4, 0, 4))
            val g = a.label(c.grund, 13.5f, a.cTextSoft)
            g.setLineSpacing(a.dp(2).toFloat(), 1f)
            inhalt.addView(g, a.lp(mp, wc, 0f, 2, 0, 0, 8))
        }
        inhalt.addView(kleinTitel("QUELLE"), a.lp(mp, wc, 0f, 2, 4, 0, 4))
        val q = a.label(if (c.quelle.isBlank()) "Keine Quelle genannt – mit Vorsicht behandeln" else c.quelle, 13f, a.cTextDim)
        q.setLineSpacing(a.dp(2).toFloat(), 1f)
        inhalt.addView(q, a.lp(mp, wc, 0f, 2, 0, 0, 16))
        root.addView(scroll, a.lp(mp, 0, 1f))

        val knoepfe = LinearLayout(a)
        knoepfe.orientation = LinearLayout.HORIZONTAL
        knoepfe.addView(a.makeButton("Ablehnen", a.kDangerSoft) {
            pflege.ablehnen(c)
            aenderAbgelehnt++
            aenderIdx++
            zeige()
        }, a.lp(0, wc, 1f, 0, 0, 5, 0))
        knoepfe.addView(a.makeButton("Später", a.kSecondary) {
            aenderIdx++
            zeige()
        }, a.lp(0, wc, 1f, 5, 0, 5, 0))
        if (e != null) {
            knoepfe.addView(a.makeButton("Annehmen", a.kPrimary) {
                pflege.annehmen(c)
                aenderAngenommen++
                aenderIdx++
                zeige()
            }, a.lp(0, wc, 1.2f, 5, 0, 0, 0))
        }
        root.addView(knoepfe, a.lp(mp, wc, 0f, 0, 8, 0, 0))
        return root
    }

    // ---------------------------------------------------------------
    // Tablettenrechner
    // ---------------------------------------------------------------

    private fun bauTabletten(): View {
        val root = a.newRoot()
        a.addTopNav(root)

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        kopf.gravity = Gravity.CENTER_VERTICAL
        kopf.addView(a.makeButton(if (tabVonErgebnis) "‹ Empfehlung" else "‹ Behandlung", a.kGhost, true) { onBack() })
        kopf.addView(View(a), LinearLayout.LayoutParams(0, a.dp(1), 1f))
        kopf.addView(a.makeButton("Neu", a.kSecondary, true) {
            val keep = tab.name
            tabNeu()
            tab.name = if (tabVonErgebnis) keep else ""
            zeige()
        }, a.lp(wc, wc, 0f, 0, 0, 6, 0))
        var anker: View? = null
        val verlaufBtn = a.makeButton("Letzte Fälle ▾", a.kSecondary, true) {
            anker?.let { v -> verlaufMenue(v, "tab") { o -> ladeTabEintrag(o) } }
        }
        anker = verlaufBtn
        kopf.addView(verlaufBtn)
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))
        root.addView(a.label("Tablettenrechner", 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val inhalt = LinearLayout(a)
        inhalt.orientation = LinearLayout.VERTICAL
        scroll.addView(inhalt)

        val s1 = abschnitt(inhalt, "Fall", "Der Name erscheint in der Liste „Letzte Fälle“.")
        feld(s1, "Verdachtsdiagnose / Name", "z. B. Arteriitis temporalis", tab.name, 0) {
            tab.name = it
            renderTab()
        }

        val s2 = abschnitt(inhalt, "Wirkstoff & Tabletten", "Stärken so an-/abwählen, wie sie bei dir lieferbar sind.")
        chips(
            s2, listOf("Prednisolon", "Prednison", "Methylprednisolon", "Sonstiges"), 2,
            { o -> tab.wirkstoff == o },
            { o ->
                if (tab.wirkstoff != o) {
                    tab.wirkstoff = o
                    tab.staerken.clear()
                    tab.staerken.addAll(presets[o] ?: emptyList())
                    zeige()
                }
            }
        )
        val liste = presets[tab.wirkstoff]
        if (liste == null) {
            feld(s2, "Tablettenstärken in mg (mit Leerzeichen trennen)", "z. B. 2,5 10 20", tab.eigeneStaerken, 0) {
                tab.eigeneStaerken = it
                renderTab()
            }
        } else {
            s2.addView(a.label("Verfügbare Stärken", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
            val labels = liste.map { TablettenRechner.mg(it) + " mg" }
            chips(
                s2, labels, 3,
                { l ->
                    val idx = labels.indexOf(l)
                    idx >= 0 && tab.staerken.contains(liste[idx])
                },
                { l ->
                    val idx = labels.indexOf(l)
                    if (idx >= 0) {
                        val st = liste[idx]
                        if (!tab.staerken.remove(st)) tab.staerken.add(st)
                        renderTab()
                    }
                }
            )
        }
        s2.addView(a.label("Teilen", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
        chips(
            s2, listOf("Tabletten dürfen halbiert werden"), 1,
            { tab.halbieren },
            {
                tab.halbieren = !tab.halbieren
                renderTab()
            }
        )

        val s3 = abschnitt(inhalt, "Dosisschema", "Einmalgabe pro Tag (morgens) wird angenommen.")
        chips(
            s3, listOf("Automatisch", "Eigenes Schema"), 2,
            { o -> tab.modus == o },
            { o ->
                if (tab.modus != o) {
                    tab.modus = o
                    zeige()
                }
            }
        )
        if (tab.modus == "Automatisch") {
            feld(s3, "Startdosis (mg pro Tag)", "z. B. 60", tab.start, 1) {
                tab.start = it
                renderTab()
            }
            feld(s3, "Reduktion pro Stufe (mg)", "z. B. 10", tab.schritt, 1) {
                tab.schritt = it
                renderTab()
            }
            feld(s3, "Tage pro Stufe", "z. B. 7", tab.tage, 1) {
                tab.tage = it
                renderTab()
            }
            feld(s3, "Letzte Dosis (mg, 0 = bis zum Stopp)", "0", tab.ziel, 1) {
                tab.ziel = it
                renderTab()
            }
        } else {
            feld(
                s3, "Eine Zeile pro Stufe: Dosis, dann Dauer",
                "60 mg 7 Tage\n50 1 Woche\n40 5", tab.eigen, 2
            ) {
                tab.eigen = it
                renderTab()
            }
            s3.addView(
                a.label("Dauer in Tagen; steht „Wo“/„Woche“ in der Zeile, zählt die Zahl als Wochen.", 11.5f, a.cTextFaint),
                a.lp(mp, wc, 0f, 2, 4, 0, 0)
            )
        }

        val s4 = abschnitt(inhalt, "Packungen", "Übliche Packungsgrößen (Stück), mit Komma getrennt.")
        feld(s4, "Packungsgrößen", "20, 50, 100", tab.packs, 0) {
            tab.packs = it
            renderTab()
        }

        val rb = LinearLayout(a)
        rb.orientation = LinearLayout.VERTICAL
        tabBox = rb
        inhalt.addView(rb, a.lp(mp, wc, 0f, 0, 4, 0, 24))
        root.addView(scroll, a.lp(mp, 0, 1f))

        renderTab()
        return root
    }

    private fun tabNeu() {
        tab.name = ""
        tab.wirkstoff = "Prednisolon"
        tab.staerken.clear()
        tab.staerken.addAll(presets["Prednisolon"] ?: emptyList())
        tab.halbieren = false
        tab.modus = "Automatisch"
        tab.start = ""
        tab.schritt = ""
        tab.tage = ""
        tab.ziel = "0"
        tab.eigen = ""
        tab.eigeneStaerken = ""
        tab.packs = "20, 50, 100"
        tabSid = System.currentTimeMillis().toString()
    }

    private fun aktiveStaerken(): List<Double> {
        if (presets[tab.wirkstoff] == null) {
            return tab.eigeneStaerken.split(";", " ").mapNotNull { RxMath.zahl(it) }.filter { it > 0.0 }.distinct().sorted()
        }
        return tab.staerken.toList().sorted()
    }

    private fun packGroessen(): List<Int> =
        tab.packs.split(",", ";", " ").mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }

    private fun schemaLesen(warn: MutableList<String>): List<TablettenRechner.Schritt> {
        val out = mutableListOf<TablettenRechner.Schritt>()
        if (tab.modus == "Eigenes Schema") {
            val re = Regex("[0-9]+(?:[.,][0-9]+)?")
            for (zeile in tab.eigen.split("\n")) {
                val t = zeile.trim()
                if (t.isEmpty()) continue
                val zahlen = re.findAll(t).map { it.value }.toList()
                if (zahlen.size < 2) {
                    warn.add("Zeile „$t“: bitte Dosis und Dauer angeben.")
                    continue
                }
                val d = RxMath.zahl(zahlen[0])
                val tg0 = RxMath.zahl(zahlen[1])
                if (d == null || tg0 == null || d <= 0.0 || tg0 < 1.0) {
                    warn.add("Zeile „$t“ konnte nicht gelesen werden.")
                    continue
                }
                if (d > 2000.0) {
                    warn.add("Zeile „$t“: Dosis über 2000 mg ignoriert.")
                    continue
                }
                val tage = if (t.lowercase().contains("wo")) tg0 * 7.0 else tg0
                out.add(TablettenRechner.Schritt(d, Math.round(tage).toInt()))
            }
            return out
        }
        val s = RxMath.zahl(tab.start)
        val r = RxMath.zahl(tab.schritt)
        val tg = RxMath.zahl(tab.tage)
        val ziel = RxMath.zahl(tab.ziel) ?: 0.0
        if (s == null || s <= 0.0) return out
        if (s > 2000.0) {
            warn.add("Startdosis über 2000 mg – bitte prüfen.")
            return out
        }
        if (r == null || r <= 0.0 || tg == null || tg < 1.0) return out
        val tage = Math.round(tg).toInt()
        var d: Double = s
        var n = 0
        while (d > 0.0001 && d >= ziel - 1e-9 && n < 200) {
            out.add(TablettenRechner.Schritt(d, tage))
            d = Math.round((d - r) * 100.0) / 100.0
            n++
        }
        return out
    }

    private fun renderTab() {
        val rb = tabBox ?: return
        rb.removeAllViews()

        val titel = kleinTitel("ERGEBNIS · aktualisiert sich bei jeder Eingabe")
        rb.addView(titel, a.lp(mp, wc, 0f, 2, 4, 0, 8))

        val staerken = aktiveStaerken()
        val warn = mutableListOf<String>()
        val schritte = schemaLesen(warn)
        for (w in warn) rb.addView(hinweisLabel(1, w), a.lp(mp, wc, 0f, 0, 0, 0, 6))

        if (staerken.isEmpty()) {
            rb.addView(a.messageView("Bitte mindestens eine Tablettenstärke wählen."))
            return
        }
        if (schritte.isEmpty()) {
            rb.addView(a.messageView("Trage Startdosis, Reduktion und Tage pro Stufe ein (oder ein eigenes Schema) – das Ergebnis erscheint sofort."))
            return
        }

        val plan = TablettenRechner.berechne(schritte, staerken, tab.halbieren, packGroessen())

        // Einnahmeplan
        val karte = kartenBox()
        karte.addView(a.label("Einnahmeplan (morgens)", 13f, a.cTextDim, true))
        for (pz in plan.zeilen) {
            val tage = if (pz.vonTag == pz.bisTag) "Tag ${pz.vonTag}" else "Tag ${pz.vonTag}–${pz.bisTag}"
            if (!pz.machbar) {
                karte.addView(
                    hinweisLabel(2, "$tage · ${TablettenRechner.mg(pz.soll)} mg: mit den gewählten Stärken nicht darstellbar."),
                    a.lp(mp, wc, 0f, 0, 8, 0, 0)
                )
                continue
            }
            karte.addView(
                a.label("$tage · ${TablettenRechner.mg(pz.ist)} mg", 14.5f, a.cText, true),
                a.lp(mp, wc, 0f, 0, 8, 0, 0)
            )
            val teile = pz.teile.joinToString(" + ") { p ->
                if (p.first.halb) "${p.second}× ½ Tbl. à ${TablettenRechner.mg(p.first.mg)} mg"
                else "${p.second}× ${TablettenRechner.mg(p.first.mg)} mg"
            }
            val tv = a.label("$teile  (${pz.stueckProTag} Stück/Tag)", 13.5f, a.cTextSoft)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            karte.addView(tv, a.lp(mp, wc, 0f, 0, 1, 0, 0))
            if (!pz.exakt) {
                karte.addView(
                    hinweisLabel(1, "Soll ${TablettenRechner.mg(pz.soll)} mg ist nicht exakt darstellbar – nächstmögliche Dosis ${TablettenRechner.mg(pz.ist)} mg."),
                    a.lp(mp, wc, 0f, 0, 2, 0, 0)
                )
            }
        }
        rb.addView(karte, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        // Rezept
        val rez = kartenBox()
        rez.addView(a.label("Rezept-Vorschlag", 13f, a.cTextDim, true))
        val einheit = if (presets[tab.wirkstoff] == null) "" else tab.wirkstoff + " "
        for (p in plan.packungen) {
            rez.addView(
                a.label("$einheit${TablettenRechner.mg(p.mg)} mg · Bedarf ${p.bedarf} Tabletten", 14f, a.cText, true),
                a.lp(mp, wc, 0f, 0, 8, 0, 0)
            )
            if (p.groessen.isEmpty()) {
                rez.addView(hinweisLabel(1, "Packungsgrößen fehlen oder sind nicht lesbar."), a.lp(mp, wc, 0f, 0, 1, 0, 0))
            } else {
                val txt = p.groessen.joinToString(" + ") { g -> "${g.second}× ${g.first} Stück" }
                val uebrig = p.gesamt - p.bedarf
                val tv = a.label("→ $txt = ${p.gesamt} Stück" + (if (uebrig > 0) " ($uebrig übrig)" else " (passt genau)"), 13.5f, gruen, true)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                rez.addView(tv, a.lp(mp, wc, 0f, 0, 1, 0, 0))
            }
        }
        rb.addView(rez, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        val summe = a.label(
            "Gesamtdauer ${plan.tage} Tage · Gesamtmenge ${TablettenRechner.mg(plan.gesamtMg)} mg",
            12.5f, a.cTextDim, true
        )
        rb.addView(summe, a.lp(mp, wc, 0f, 2, 0, 0, 6))
        val fuss = a.label(
            "Rechenhilfe, kein Ersatz für die ärztliche Festlegung von Dosis und Schema. Stärken und Packungsgrößen sind herstellerabhängig – bitte prüfen.",
            11.5f, a.cTextFaint
        )
        fuss.setLineSpacing(a.dp(2).toFloat(), 1f)
        rb.addView(fuss, a.lp(mp, wc, 0f, 2, 2, 2, 0))

        tabSpeicherPlanen()
    }

    // ---- Gedächtnis Tablettenrechner ----

    private fun tabSpeicherPlanen() {
        speicherJob?.let { handler.removeCallbacks(it) }
        val job = Runnable { tabSpeichern() }
        speicherJob = job
        handler.postDelayed(job, 1500)
    }

    private fun tabSpeichern() {
        try {
            val o = JSONObject()
            val anzeige = if (tab.name.isNotBlank()) {
                tab.name.trim()
            } else if (tab.modus == "Automatisch") {
                tab.wirkstoff + " " + tab.start.trim() + " mg"
            } else {
                tab.wirkstoff + " (eigenes Schema)"
            }
            o.put("name", anzeige)
            o.put("sid", tabSid)
            o.put("nameFeld", tab.name)
            o.put("wirkstoff", tab.wirkstoff)
            val st = JSONArray()
            for (x in tab.staerken) st.put(x)
            o.put("staerken", st)
            o.put("halbieren", tab.halbieren)
            o.put("modus", tab.modus)
            o.put("start", tab.start)
            o.put("schritt", tab.schritt)
            o.put("tage", tab.tage)
            o.put("ziel", tab.ziel)
            o.put("eigen", tab.eigen)
            o.put("eigeneStaerken", tab.eigeneStaerken)
            o.put("packs", tab.packs)
            speichereVerlauf("tab", o)
        } catch (e: Exception) {
        }
    }

    private fun ladeTabEintrag(o: JSONObject) {
        tab.name = o.optString("nameFeld", "")
        tab.wirkstoff = o.optString("wirkstoff", "Prednisolon")
        tab.staerken.clear()
        val st = o.optJSONArray("staerken")
        if (st != null) {
            for (i in 0 until st.length()) tab.staerken.add(st.getDouble(i))
        }
        tab.halbieren = o.optBoolean("halbieren", false)
        tab.modus = o.optString("modus", "Automatisch")
        tab.start = o.optString("start", "")
        tab.schritt = o.optString("schritt", "")
        tab.tage = o.optString("tage", "")
        tab.ziel = o.optString("ziel", "0")
        tab.eigen = o.optString("eigen", "")
        tab.eigeneStaerken = o.optString("eigeneStaerken", "")
        tab.packs = o.optString("packs", "20, 50, 100")
        tabSid = o.optString("sid", System.currentTimeMillis().toString())
        tabVonErgebnis = false
        ansicht = 3
        zeige()
    }
}
