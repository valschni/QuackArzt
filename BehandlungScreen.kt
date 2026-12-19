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
class BehandlungScreen(private val a: MainActivity, private val onExit: () -> Unit) {

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT
    private val prefs = a.getSharedPreferences("quackmed_behandlung", Context.MODE_PRIVATE)
    private val gruen = Color.parseColor("#2FA36B")
    private val handler = Handler(Looper.getMainLooper())
    private val eig = EigeneBehandlung(prefs)
    private var fundCache: List<Fund>? = null
    private var suchText = ""
    private var notfallModus = false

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

    private class Fund(val b: Baum, val p: List<Int>, val e: Ergebnis, val heu: String)

    private var ansicht = 0 // 0 = Menü, 1 = Baum, 2 = Ergebnis, 3 = Tablettenrechner
    private var baum: Baum? = null
    private val pfad = mutableListOf<Int>()
    private val anp = Anp()
    private val tab = TabZustand()
    private var tabVonErgebnis = false
    private var tabSid = System.currentTimeMillis().toString()
    private var tabBox: LinearLayout? = null
    private var speicherJob: Runnable? = null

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

    private fun zeilenRow(
        titel: String,
        untertitel: String,
        onLong: (() -> Unit)? = null,
        eigen: Boolean = false,
        notfall: Boolean = false,
        onClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(a.dp(16), a.dp(14), a.dp(12), a.dp(14))
        row.background = a.ripple(a.rounded(a.cSurface, 16, a.cStroke, 1), 16)
        row.isClickable = true
        row.isFocusable = true
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.addView(a.label(titel, 15.5f, if (notfall) a.cRed else if (eigen) a.cGold else a.cText, true))
        if (untertitel.isNotBlank()) {
            val s = a.label(untertitel, 12.5f, a.cTextDim)
            s.setPadding(0, a.dp(3), 0, 0)
            col.addView(s)
        }
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))
        row.addView(a.label("›", 24f, a.cPrimaryLight))
        row.setOnClickListener { onClick() }
        if (onLong != null) {
            row.setOnLongClickListener {
                onLong()
                true
            }
        }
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

        val kopf = LinearLayout(a)
        kopf.orientation = LinearLayout.HORIZONTAL
        root.addView(kopf, a.lp(mp, wc, 0f, 0, 10, 0, 4))

        root.addView(a.label("Behandlung", 22f, a.cText, true), a.lp(mp, wc, 0f, 2, 0, 0, 2))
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
        btns.addView(verlaufBtn, a.lp(mp, wc, 1f))
        root.addView(btns, a.lp(mp, wc, 0f, 0, 0, 0, 10))

        val scroll = ScrollView(a)
        scroll.isVerticalScrollBarEnabled = false
        val aussen = LinearLayout(a)
        aussen.orientation = LinearLayout.VERTICAL
        scroll.addView(aussen)
        val suchBox = LinearLayout(a)
        suchBox.orientation = LinearLayout.VERTICAL
        suchBox.visibility = View.GONE
        aussen.addView(suchBox)
        val liste = LinearLayout(a)
        liste.orientation = LinearLayout.VERTICAL
        aussen.addView(liste)

        val suchFeld = a.styledEdit("Suche: Symptom, Diagnose, Medikament …", suchText, false)
        suchFeld.inputType = InputType.TYPE_CLASS_TEXT
        root.addView(suchFeld, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        fun suchen(q: String) {
            suchText = q
            if (notfallModus) {
                liste.visibility = View.GONE
                suchBox.visibility = View.VISIBLE
                fuelleNotfall(suchBox)
            } else if (q.isBlank()) {
                suchBox.visibility = View.GONE
                liste.visibility = View.VISIBLE
            } else {
                liste.visibility = View.GONE
                suchBox.visibility = View.VISIBLE
                fuelleSuche(suchBox, q)
            }
        }
        suchFeld.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                notfallModus = false
                suchen(s?.toString() ?: "")
            }
        })
        suchen(suchText)

        val nNotfall = funde().count { istNotfall(it.e) }
        liste.addView(
            zeilenRow("❗ Notfälle – Übersicht", "$nNotfall Notfallbilder aus allen Bäumen", null, false, true) {
                notfallModus = true
                suchen(suchText)
            },
            a.lp(mp, wc, 0f, 0, 2, 0, 12)
        )
        liste.addView(kleinTitel("THERAPIEBÄUME"), a.lp(mp, wc, 0f, 2, 2, 0, 8))
        for (b in eig.alle()) {
            val eb = eig.eigenerBaum(b.id)
            liste.addView(
                zeilenRow(
                    if (eb != null) "✎ " + b.titel else b.titel,
                    b.untertitel,
                    if (eb != null) ({ baumMenue(eb) }) else null,
                    eb != null
                ) { starteBaum(b) },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        liste.addView(a.makeButton("+ Neuer Therapiebaum", a.kSecondary) { baumDialog(null) }, a.lp(mp, wc, 0f, 0, 0, 0, 4))
        liste.addView(
            a.label("Gelb mit ✎ = selbst angelegt (lange drücken: bearbeiten/löschen). Äste ergänzt du in jedem Baum mit „+ Ast ergänzen“.", 11.5f, a.cTextFaint),
            a.lp(mp, wc, 0f, 2, 0, 2, 10)
        )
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
        liste.addView(kleinTitel("EIGENE INHALTE SICHERN"), a.lp(mp, wc, 0f, 2, 6, 0, 8))
        val bk = LinearLayout(a)
        bk.orientation = LinearLayout.HORIZONTAL
        bk.addView(a.makeButton("Kopieren", a.kSecondary, true) { eigenKopieren() }, a.lp(0, wc, 1f, 0, 0, 6, 0))
        bk.addView(a.makeButton("Einfügen", a.kSecondary, true) { eigenEinfuegen() }, a.lp(0, wc, 1f, 6, 0, 0, 0))
        liste.addView(bk, a.lp(mp, wc, 0f, 0, 0, 0, 6))
        liste.addView(a.makeButton("Komplett-Backup (Datei) …", a.kSecondary, true) { a.showBackupMenu() }, a.lp(mp, wc, 0f, 0, 0, 0, 6))
        liste.addView(
            a.label("„Kopieren/Einfügen“ sichert nur deine Bäume und Äste als Text. Das Komplett-Backup sichert zusätzlich Karten und Wissen und stellt alles exakt wieder her.", 11.5f, a.cTextFaint),
            a.lp(mp, wc, 0f, 2, 0, 2, 10)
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
        // Notfälle zuerst (Anzeige-Reihenfolge); der Pfad nutzt weiter den echten Index i
        val reihenfolge = k.wahlen.indices.sortedBy { idx ->
            val z = k.wahlen[idx].ziel
            val ze = z.ergebnis
            if (ze != null) { if (istNotfall(ze)) 0 else 2 } else { if (hatNotfall(z)) 1 else 2 }
        }
        for (i in reihenfolge) {
            val w = k.wahlen[i]
            val eid = eig.eigenId(w.ziel)
            val ze = w.ziel.ergebnis
            val leafNotfall = ze != null && istNotfall(ze)
            val astNotfall = ze == null && hatNotfall(w.ziel)
            inhalt.addView(
                zeilenRow(
                    (if (leafNotfall) "❗ " else "") + (if (eid != null) "✎ " else "") + w.text,
                    if (astNotfall) "enthält Notfälle ❗" else "",
                    if (eid != null) ({ astMenue(w.ziel) }) else null,
                    eid != null,
                    leafNotfall
                ) {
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
        if (k.wahlen.isEmpty()) {
            inhalt.addView(
                a.messageView("Hier gibt es noch keine Äste. Lege mit „+ Ast ergänzen“ den ersten an."),
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        inhalt.addView(
            a.makeButton("+ Ast ergänzen", a.kSecondary) {
                val key = eig.schluessel(k)
                if (key == null) toast("Hier kann kein Ast ergänzt werden") else astDialog(key, null)
            },
            a.lp(mp, wc, 0f, 0, 6, 0, 24)
        )
        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
    }

    // ---------------------------------------------------------------
    // Ergebnis mit Anpassungen
    // ---------------------------------------------------------------

    private fun bauErgebnis(): View {
        val b = baum
        val k = if (b != null) knotenFuer(b, pfad) else null
        val erg = k?.ergebnis
        if (b == null || erg == null) {
            ansicht = 0
            return bauMenue()
        }
        baumSpeichern()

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
        if (istNotfall(erg)) {
            inhalt.addView(a.label("❗ NOTFALL – nicht vertrösten", 13f, a.cRed, true), a.lp(mp, wc, 0f, 2, 0, 0, 6))
        }
        val eid = if (k != null) eig.eigenId(k) else null
        if (eid != null) {
            inhalt.addView(a.label("✎ Eigener Eintrag (selbst ergänzt)", 12.5f, a.cGold, true), a.lp(mp, wc, 0f, 2, 0, 0, 6))
        }

        if (anp.aktiv()) {
            val s = a.label("Angepasst für: " + anpText(), 12.5f, a.cPrimaryLight, true)
            inhalt.addView(s, a.lp(mp, wc, 0f, 2, 0, 0, 8))
        }

        if (erg.warnung != null) {
            val w = kartenBox(a.cRed)
            w.addView(hinweisLabel(2, erg.warnung))
            inhalt.addView(w, a.lp(mp, wc, 0f, 0, 4, 0, 10))
        }

        inhalt.addView(kleinTitel("THERAPIEEMPFEHLUNG"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
        if (erg.meds.isEmpty()) {
            inhalt.addView(a.messageView("Keine Medikamentengabe vorgesehen – siehe Maßnahmen."), a.lp(mp, wc, 0f, 0, 0, 0, 8))
        }
        for (m in erg.meds) inhalt.addView(medKarte(m), a.lp(mp, wc, 0f, 0, 0, 0, 10))

        if (erg.massnahmen.isNotEmpty()) {
            inhalt.addView(kleinTitel("MASSNAHMEN & HINTERGRUND"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val box = kartenBox()
            for ((i, t) in erg.massnahmen.withIndex()) {
                val tv = a.label("• $t", 13.5f, a.cTextSoft)
                tv.setLineSpacing(a.dp(2).toFloat(), 1f)
                box.addView(tv, a.lp(mp, wc, 0f, 0, if (i == 0) 0 else 6, 0, 0))
            }
            inhalt.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }
        if (erg.kontrolle.isNotBlank()) {
            inhalt.addView(kleinTitel("KONTROLLE"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val box = kartenBox()
            val tv = a.label(erg.kontrolle, 13.5f, a.cTextSoft)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            box.addView(tv)
            inhalt.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        if (erg.quelle.isNotBlank()) {
            inhalt.addView(kleinTitel("QUELLE"), a.lp(mp, wc, 0f, 2, 8, 0, 8))
            val qBox = kartenBox()
            val qv = a.label(erg.quelle, 12.5f, a.cTextDim)
            qv.setLineSpacing(a.dp(2).toFloat(), 1f)
            qBox.addView(qv)
            inhalt.addView(qBox, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        inhalt.addView(
            a.makeButton("Anpassungen (Gewicht, Allergien …)", a.kPrimary) { anpDialog(erg) },
            a.lp(mp, wc, 0f, 0, 6, 0, 10)
        )
        val wq = wissenQuery(erg.diagnose)
        if (wq != null) {
            inhalt.addView(
                a.makeButton("Im Wissen nachschlagen →", a.kSecondary) { a.wissenOeffnen(wq) },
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
        if (eid != null) {
            inhalt.addView(
                a.makeButton("Ast bearbeiten", a.kSecondary) { eig.ast(eid)?.let { x -> astDialog(x.parent, x) } },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
            inhalt.addView(
                a.makeButton("Ast löschen", a.kDangerSoft) { eig.ast(eid)?.let { x -> astLoeschen(x, true) } },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        val fuss = a.label(
            "Ärztlicher Entscheidungsvorschlag – ersetzt nicht die klinische Beurteilung. Dosen vor Anwendung prüfen (Fachinformation, aktuelle Leitlinie).",
            11.5f, a.cTextFaint
        )
        fuss.setLineSpacing(a.dp(2).toFloat(), 1f)
        inhalt.addView(fuss, a.lp(mp, wc, 0f, 2, 4, 2, 0))

        root.addView(scroll, a.lp(mp, 0, 1f))
        return root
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
        for (al in anp.allergien) regel(m.allergie[al])
        if (anp.niere) regel(m.niere)
        if (anp.asthma) regel(m.asthmaHerz)
        if (anp.diabetes) regel(m.diabetes)
        val alter = RxMath.zahl(anp.alter)
        if (alter != null && alter < 18.0) regel(m.kind)
        return z
    }

    private fun medKarte(m: Med): LinearLayout {
        val regeln = bewerte(m)
        val ungeeignet = regeln.any { it.stufe == 2 }
        val card = kartenBox(if (ungeeignet) a.cRed else a.cStroke)

        val nameText = if (ungeeignet) "❗ " + m.name else m.name
        card.addView(a.label(nameText, 15f, if (ungeeignet) a.cRed else a.cText, true))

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
            card.addView(hinweisLabel(r.stufe, r.text), a.lp(mp, wc, 0f, 0, 6, 0, 0))
        }
        return card
    }

    // Nur Felder anbieten, die für diese Empfehlung etwas ändern
    private fun anpDialog(erg: Ergebnis) {
        val needGewicht = erg.meds.any { it.kgMg != null }
        val needAlter = erg.meds.any { it.kind != null }
        val needSchwanger = erg.meds.any { it.schwanger != null }
        val needNiere = erg.meds.any { it.niere != null }
        val needAsthma = erg.meds.any { it.asthmaHerz != null }
        val needDiabetes = erg.meds.any { it.diabetes != null }
        val allergien = erg.meds.flatMap { it.allergie.keys }.distinct()

        if (!needGewicht && !needAlter && !needSchwanger && !needNiere && !needAsthma && !needDiabetes && allergien.isEmpty()) {
            a.showDialog(
                "Anpassungen",
                a.messageView("Für diese Empfehlung gibt es keine Anpassungsfelder – Gewicht, Schwangerschaft oder Allergien würden hier nichts ändern."),
                negative = "Schließen"
            )
            return
        }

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

        col.addView(a.messageView("Es werden nur Felder angezeigt, die für diese Empfehlung etwas ändern. Leer lassen, was nicht zutrifft."))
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
        if (allergien.isNotEmpty()) {
            col.addView(a.label("Allergien", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 12, 0, 4))
            chips(
                col, allergien, 1,
                { o -> lokal.allergien.contains(o) },
                { o -> if (!lokal.allergien.remove(o)) lokal.allergien.add(o) }
            )
        }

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
            baumSpeichern()
            zeige()
            true
        }
    }

    // ---------------------------------------------------------------
    // Eigene Äste und Bäume, Suche, Sichern
    // ---------------------------------------------------------------

    private fun neuLaden() {
        fundCache = null
        val id = baum?.id
        baum = if (id != null) eig.alle().firstOrNull { it.id == id } else null
    }

    private fun astDialog(parentKey: String, ast: EigenAst?) {
        var txt = ast?.text ?: ""
        var istErg = ast?.ergebnis ?: false
        var fr = ast?.frage ?: ""
        var dia = ast?.diagnose ?: ""
        var med = ast?.meds ?: ""
        var mass = ast?.massnahmen ?: ""
        var kon = ast?.kontrolle ?: ""
        var war = ast?.warnung ?: ""
        var qu = ast?.quelle ?: ""
        var kort = ast?.kortison ?: false

        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)

        feld(col, "Text der Auswahl (das, was man antippt)", "z. B. Makula-on-Ablatio", txt, 0) { txt = it }
        val rest = LinearLayout(a)
        rest.orientation = LinearLayout.VERTICAL

        fun fuelle() {
            rest.removeAllViews()
            if (istErg) {
                feld(rest, "Verdachtsdiagnose (Überschrift)", "leer = Text der Auswahl", dia, 0) { dia = it }
                feld(rest, "Medikamente (eine Zeile je Medikament: Name | Dosis)", "Prednisolon p.o. | 1 mg/kg KG morgens\nAciclovir | 5× 400 mg", med, 2) { med = it }
                feld(rest, "Maßnahmen / Hintergrund (eine Zeile je Punkt)", "", mass, 2) { mass = it }
                feld(rest, "Kontrolle", "z. B. nach 1 Woche", kon, 0) { kon = it }
                feld(rest, "Warnhinweis (optional, wird rot angezeigt)", "", war, 0) { war = it }
                feld(rest, "Quelle (leer = „Eigene Recherche“)", "z. B. Kanski, Kap. 12", qu, 0) { qu = it }
                rest.addView(a.label("Kortison", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
                chips(rest, listOf("Button „Ausschleichen“ anzeigen"), 1, { kort }, { kort = !kort })
            } else {
                feld(rest, "Nächste Frage", "z. B. Ist die Makula betroffen?", fr, 0) { fr = it }
            }
        }

        if (ast == null) {
            col.addView(a.label("Was folgt auf diese Auswahl?", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 12, 0, 4))
            chips(
                col, listOf("Weitere Frage", "Therapieempfehlung"), 2,
                { o -> (o == "Therapieempfehlung") == istErg },
                { o ->
                    istErg = (o == "Therapieempfehlung")
                    fuelle()
                }
            )
        }
        col.addView(rest)
        fuelle()

        a.showDialog(if (ast == null) "Neuer Ast" else "Ast bearbeiten", sv, positive = "Speichern", tall = true) {
            val t = txt.trim()
            if (t.isEmpty()) {
                toast("Bitte den Text der Auswahl eingeben")
                return@showDialog false
            }
            val x = ast ?: EigenAst(eig.neueId(), parentKey, t, istErg)
            x.text = t
            x.frage = fr.trim()
            x.diagnose = dia.trim()
            x.meds = med
            x.massnahmen = mass
            x.kontrolle = kon.trim()
            x.warnung = war.trim()
            x.quelle = qu.trim()
            x.kortison = kort
            eig.speichereAst(x)
            neuLaden()
            zeige()
            true
        }
    }

    private fun astMenue(ziel: Knoten) {
        val id = eig.eigenId(ziel) ?: return
        val x = eig.ast(id) ?: return
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        var dlg: Dialog? = null
        col.addView(a.makeButton("Bearbeiten", a.kSecondary) {
            dlg?.dismiss()
            astDialog(x.parent, x)
        }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(a.makeButton("Löschen", a.kDangerSoft) {
            dlg?.dismiss()
            astLoeschen(x, false)
        }, a.lp(mp, wc))
        dlg = a.showDialog(x.text, col, negative = "Schließen")
    }

    private fun astLoeschen(x: EigenAst, vonErgebnis: Boolean) {
        a.showDialog(
            "Ast löschen",
            a.messageView("„${x.text}“ wird mit allen darunterliegenden Ästen endgültig gelöscht."),
            positive = "Löschen",
            positiveDanger = true
        ) {
            eig.loescheAst(x.id)
            neuLaden()
            if (vonErgebnis) {
                if (pfad.isNotEmpty()) pfad.removeAt(pfad.size - 1)
                ansicht = 1
            }
            zeige()
            true
        }
    }

    private fun baumDialog(vorhanden: EigenBaum?) {
        var titel = vorhanden?.titel ?: ""
        var unter = vorhanden?.untertitel ?: ""
        var fr = vorhanden?.frage ?: ""
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        feld(col, "Name des Baums", "z. B. Glaskörper", titel, 0) { titel = it }
        feld(col, "Untertitel (optional)", "z. B. Blutung, Trübung, Traktion", unter, 0) { unter = it }
        feld(col, "Erste Frage", "z. B. Leitbefund?", fr, 0) { fr = it }
        a.showDialog(if (vorhanden == null) "Neuer Therapiebaum" else "Baum bearbeiten", sv, positive = "Speichern") {
            val t = titel.trim()
            if (t.isEmpty()) {
                toast("Bitte einen Namen eingeben")
                return@showDialog false
            }
            val b = vorhanden ?: EigenBaum("eigen_" + eig.neueId(), t, "", "")
            b.titel = t
            b.untertitel = unter.trim()
            b.frage = fr.trim()
            eig.speichereBaum(b)
            neuLaden()
            zeige()
            true
        }
    }

    private fun baumMenue(eb: EigenBaum) {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        var dlg: Dialog? = null
        col.addView(a.makeButton("Bearbeiten", a.kSecondary) {
            dlg?.dismiss()
            baumDialog(eb)
        }, a.lp(mp, wc, 0f, 0, 0, 0, 8))
        col.addView(a.makeButton("Baum löschen", a.kDangerSoft) {
            dlg?.dismiss()
            a.showDialog(
                "Baum löschen",
                a.messageView("„${eb.titel}“ wird mit allen Ästen endgültig gelöscht."),
                positive = "Löschen",
                positiveDanger = true
            ) {
                eig.loescheBaum(eb.id)
                if (baum?.id == eb.id) {
                    baum = null
                    pfad.clear()
                    ansicht = 0
                }
                neuLaden()
                zeige()
                true
            }
        }, a.lp(mp, wc))
        dlg = a.showDialog(eb.titel, col, negative = "Schließen")
    }

    private fun eigenKopieren() {
        if (eig.baeume.isEmpty() && eig.aeste.isEmpty()) {
            toast("Noch keine eigenen Inhalte")
            return
        }
        try {
            val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("QuackMed Behandlung", eig.toJson()))
            toast("Kopiert – jetzt in eine Notiz einfügen")
        } catch (e: Exception) {
            toast("Kopieren fehlgeschlagen")
        }
    }

    private fun eigenEinfuegen() {
        val et = a.styledEdit("Kopierten Text hier einfügen", "", true)
        et.minLines = 8
        val sv = ScrollView(a)
        sv.addView(et)
        a.showDialog("Eigene Inhalte einlesen", sv, positive = "Einlesen", tall = true) {
            val n = eig.importiere(et.text.toString())
            if (n < 0) {
                toast("Das ist kein gültiger Text")
                return@showDialog false
            }
            neuLaden()
            toast("$n Einträge eingelesen")
            zeige()
            true
        }
    }

    // Suche über alle Bäume: Symptome/Auswahltexte, Diagnose, Medikamente, Maßnahmen
    private fun funde(): List<Fund> {
        val c = fundCache
        if (c != null) return c
        val out = mutableListOf<Fund>()
        fun lauf(b: Baum, k: Knoten, p: List<Int>, text: String) {
            val e = k.ergebnis
            if (e != null) {
                val sb = StringBuilder(text)
                sb.append(' ').append(e.diagnose)
                for (m in e.meds) sb.append(' ').append(m.name)
                for (t in e.massnahmen) sb.append(' ').append(t)
                out.add(Fund(b, p, e, sb.toString().lowercase(java.util.Locale.GERMAN)))
                return
            }
            for ((i, w) in k.wahlen.withIndex()) lauf(b, w.ziel, p + i, text + " " + w.text)
        }
        for (b in eig.alle()) lauf(b, b.start, emptyList(), b.titel)
        fundCache = out
        return out
    }

    private fun fuelleSuche(box: LinearLayout, q: String) {
        box.removeAllViews()
        val tokens = q.lowercase(java.util.Locale.GERMAN).split(" ").filter { it.isNotBlank() }
        val treffer = funde().filter { f -> tokens.all { f.heu.contains(it) } }
        if (treffer.isEmpty()) {
            box.addView(a.messageView("Keine Treffer für „${q.trim()}“."))
            return
        }
        box.addView(a.label("${treffer.size} Treffer – antippen öffnet die Therapieempfehlung", 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))
        val sortiert = treffer.sortedBy { f ->
            if (tokens.all { t -> f.e.diagnose.lowercase(java.util.Locale.GERMAN).contains(t) }) 0 else 1
        }.take(40)
        for (f in sortiert) {
            box.addView(
                zeilenRow(f.e.diagnose, f.b.titel) {
                    baum = f.b
                    pfad.clear()
                    pfad.addAll(f.p)
                    anp.zuruecksetzen()
                    ansicht = 2
                    zeige()
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
    }


    // ---------------------------------------------------------------
    // Notfälle, Wissens-Link, Sicherung
    // ---------------------------------------------------------------

    private fun istNotfall(e: Ergebnis): Boolean {
        val t = (e.diagnose + " " + (e.warnung ?: "")).lowercase(java.util.Locale.GERMAN)
        return t.contains("notfall") || t.contains("lebensbedrohlich") || t.contains("visusbedrohlich") || t.contains("sehbedrohlich")
    }

    private fun hatNotfall(k: Knoten): Boolean {
        val e = k.ergebnis
        if (e != null) return istNotfall(e)
        return k.wahlen.any { hatNotfall(it.ziel) }
    }

    private fun fuelleNotfall(box: LinearLayout) {
        box.removeAllViews()
        box.addView(
            zeilenRow("‹ Zurück zur Liste", "") {
                notfallModus = false
                zeige()
            },
            a.lp(mp, wc, 0f, 0, 0, 0, 10)
        )
        val liste = funde().filter { istNotfall(it.e) }
        box.addView(a.label("${liste.size} Notfallbilder – antippen öffnet die Empfehlung", 12f, a.cRed, true), a.lp(mp, wc, 0f, 2, 0, 0, 8))
        for (f in liste) {
            box.addView(
                zeilenRow("❗ " + f.e.diagnose, f.b.titel, null, false, true) {
                    baum = f.b
                    pfad.clear()
                    pfad.addAll(f.p)
                    anp.zuruecksetzen()
                    ansicht = 2
                    zeige()
                },
                a.lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
    }

    // Suchbegriff im Wissen zu einer Diagnose; null, wenn dort nichts dazu steht
    private fun wissenQuery(diagnose: String): String? {
        val d = diagnose.lowercase(java.util.Locale.GERMAN)
        val karte = listOf(
            "aderhautnävus" to "TFSOM",
            "aderhautmelanom" to "Aderhautmelanom",
            "retinoblastom" to "Retinoblastom",
            "ablatio" to "Lincoff",
            "diabetische retinopathie" to "4-2-1",
            "zentralarterienverschluss" to "Zentralarterienverschluss",
            "frühgeborenenretinopathie" to "Frühgeborenenretinopathie",
            "hydroxychloroquin" to "Hydroxychloroquin",
            "horner" to "Horner",
            "okulomotoriusparese" to "Okulomotoriusparese",
            "trochlearis" to "Parks",
            "abduzensparese" to "Augenmuskelnerven",
            "papillenödem" to "Papillenödem",
            "intrakranielle hypertension" to "Papillenödem",
            "myasthenia" to "Myasthenie",
            "amblyopie" to "Amblyopie",
            "endokrine orbitopathie" to "Clinical Activity Score",
            "dysthyreote" to "Clinical Activity Score"
        )
        for ((k, q) in karte) {
            if (d.contains(k) && a.wissenTreffer(q) > 0) return q
        }
        val wort = diagnose.split(" ", "/", "(", ",", "-").firstOrNull { it.length >= 6 } ?: return null
        return if (a.wissenTreffer(wort) > 0) wort else null
    }

    fun sicherungDaten(): JSONObject {
        val o = JSONObject()
        try {
            o.put("eigen", JSONObject(eig.toJson()))
            o.put("verlaufBaum", prefs.getString("baum", "[]"))
            o.put("verlaufTab", prefs.getString("tab", "[]"))
        } catch (e: Exception) {
        }
        return o
    }

    fun sicherungEinspielen(o: JSONObject) {
        try {
            val e = o.optJSONObject("eigen")
            if (e != null) eig.ersetzeAlles(e.toString())
            prefs.edit()
                .putString("baum", o.optString("verlaufBaum", "[]"))
                .putString("tab", o.optString("verlaufTab", "[]"))
                .apply()
        } catch (e: Exception) {
        }
        fundCache = null
        baum = null
        pfad.clear()
        anp.zuruecksetzen()
        ansicht = 0
        notfallModus = false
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
        val b = eig.alle().firstOrNull { it.id == o.optString("baum") }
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
