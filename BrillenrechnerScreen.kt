package com.example.augenkarten

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

// Brillenrechner: Eingabefelder, Live-Berechnung, Standardwerte.
// Der aktuelle Fall und die Standardwerte bleiben lokal auf dem Handy gespeichert.
class BrillenrechnerScreen(private val a: MainActivity) {

    private val prefs = a.getSharedPreferences("quackmed_refraktion", Context.MODE_PRIVATE)
    private val f = mutableMapOf<String, String>()
    private var cfg = RechnerKonfig()
    private var modus = 0 // 0 = Brillenrezept, 1 = Kontaktlinsen

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT

    private var resultBox: LinearLayout? = null
    private var stickyBox: LinearLayout? = null
    private var scroll: ScrollView? = null

    init {
        loadFall()
        loadCfg()
    }

    // ---------------------------------------------------------------
    // Speichern / Laden
    // ---------------------------------------------------------------

    private fun loadFall() {
        f.clear()
        try {
            val s = prefs.getString("fall", null) ?: return
            val o = JSONObject(s)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optString(k, "")
                if (v.isNotEmpty()) f[k] = v
            }
        } catch (e: Exception) {
            f.clear()
        }
    }

    private fun saveFall() {
        try {
            prefs.edit().putString("fall", JSONObject(f as Map<*, *>).toString()).apply()
        } catch (e: Exception) {
            // Speichern ist nur eine Komfortfunktion – ein Fehler darf die App nicht stören
        }
    }

    private fun loadCfg() {
        val d = RechnerKonfig()
        cfg = RechnerKonfig(
            skiaAbstandM = prefs.getString("cfg_skia", null)?.toDoubleOrNull() ?: d.skiaAbstandM,
            hsaBrilleMm = prefs.getString("cfg_hsa", null)?.toDoubleOrNull() ?: d.hsaBrilleMm,
            pluszylinder = prefs.getBoolean("cfg_plus", d.pluszylinder),
            tonusabzug = prefs.getString("cfg_tonus", null)?.toDoubleOrNull() ?: d.tonusabzug,
            teilkorrAbzug = prefs.getString("cfg_teilabz", null)?.toDoubleOrNull() ?: d.teilkorrAbzug,
            teilkorrSchwelle = prefs.getString("cfg_teilschw", null)?.toDoubleOrNull() ?: d.teilkorrSchwelle
        )
    }

    private fun saveCfg() {
        prefs.edit()
            .putString("cfg_skia", cfg.skiaAbstandM.toString())
            .putString("cfg_hsa", cfg.hsaBrilleMm.toString())
            .putBoolean("cfg_plus", cfg.pluszylinder)
            .putString("cfg_tonus", cfg.tonusabzug.toString())
            .putString("cfg_teilabz", cfg.teilkorrAbzug.toString())
            .putString("cfg_teilschw", cfg.teilkorrSchwelle.toString())
            .apply()
    }

    private fun toast(t: String) {
        Toast.makeText(a, t, Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------
    // Bildschirm
    // ---------------------------------------------------------------

    fun build(): View {
        if (!f.containsKey("alterEinheit")) f["alterEinheit"] = "Jahre"

        val root = a.newRoot()
        a.addTopNav(root)

        val head = LinearLayout(a)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(a.label("Brillenrechner", 22f, a.cText, true), LinearLayout.LayoutParams(0, wc, 1f))
        head.addView(a.makeButton("Neuer Fall", a.kSecondary, true) { confirmNeuerFall() }, a.lp(wc, wc, 0f, 0, 0, 6, 0))
        head.addView(a.makeButton("⚙", a.kSecondary, true) { showSettings() })
        root.addView(head, a.lp(mp, wc, 0f, 0, 12, 0, 8))

        val seg = LinearLayout(a)
        seg.orientation = LinearLayout.HORIZONTAL
        val names = listOf("Brillenrezept", "Kontaktlinsen")
        for ((i, n) in names.withIndex()) {
            val on = i == modus
            val b = a.makeButton(n, if (on) a.kPrimary else a.kSecondary, true) {
                if (modus != i) {
                    modus = i
                    a.setContentView(build())
                }
            }
            seg.addView(b, a.lp(0, wc, 1f, if (i == 0) 0 else 4, 0, if (i == 0) 4 else 0, 0))
        }
        root.addView(seg, a.lp(mp, wc, 0f, 0, 0, 0, 8))

        val sc = ScrollView(a)
        sc.isVerticalScrollBarEnabled = false
        scroll = sc
        val content = LinearLayout(a)
        content.orientation = LinearLayout.VERTICAL
        sc.addView(content)

        if (modus == 0) buildBrilleForm(content) else buildClInfo(content)

        val rb = LinearLayout(a)
        rb.orientation = LinearLayout.VERTICAL
        resultBox = rb
        content.addView(rb, a.lp(mp, wc, 0f, 0, 4, 0, 24))
        root.addView(sc, a.lp(mp, 0, 1f))

        val sticky = LinearLayout(a)
        sticky.orientation = LinearLayout.VERTICAL
        sticky.background = a.rounded(a.cSurface2, 14, a.cPrimary, 1)
        sticky.setPadding(a.dp(14), a.dp(8), a.dp(14), a.dp(8))
        sticky.visibility = View.GONE
        sticky.setOnClickListener { scrollToResult() }
        stickyBox = sticky
        root.addView(sticky, a.lp(mp, wc, 0f, 0, 8, 0, 0))

        render()
        return root
    }

    private fun scrollToResult() {
        val sc = scroll
        val rb = resultBox
        if (sc != null && rb != null) sc.smoothScrollTo(0, rb.top)
    }

    private fun confirmNeuerFall() {
        a.showDialog(
            "Neuer Fall",
            a.messageView("Alle Eingaben dieses Falls werden gelöscht. Deine Standardwerte (⚙) bleiben erhalten."),
            positive = "Löschen",
            positiveDanger = true
        ) {
            f.clear()
            saveFall()
            a.setContentView(build())
            true
        }
    }

    // ---------------------------------------------------------------
    // Eingabe-Bausteine
    // ---------------------------------------------------------------

    private fun section(parent: LinearLayout, title: String, hint: String? = null): LinearLayout {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = a.rounded(a.cSurface, 16, a.cStroke, 1)
        box.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(14))
        val t = a.label(title.uppercase(), 11f, a.cPrimaryLight, true)
        t.letterSpacing = 0.06f
        box.addView(t)
        if (hint != null) {
            val h = a.label(hint, 12f, a.cTextFaint)
            h.setPadding(0, a.dp(2), 0, 0)
            box.addView(h)
        }
        parent.addView(box, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        return box
    }

    private fun cap(parent: LinearLayout, text: String) {
        parent.addView(a.label(text, 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
    }

    private fun numEdit(key: String, hint: String, signed: Boolean, decimal: Boolean): EditText {
        val et = a.styledEdit(hint, f[key] ?: "", false)
        var t = InputType.TYPE_CLASS_NUMBER
        if (decimal) t = t or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (signed) t = t or InputType.TYPE_NUMBER_FLAG_SIGNED
        et.inputType = t
        et.gravity = Gravity.CENTER
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val v = s?.toString() ?: ""
                if (v.isBlank()) f.remove(key) else f[key] = v
                changed()
            }
        })
        return et
    }

    // Auswahl-Chips. Nochmal antippen = Auswahl aufheben (Feld bleibt dann "nicht angegeben").
    private fun chipGrid(
        parent: LinearLayout,
        store: MutableMap<String, String>,
        key: String,
        options: List<String>,
        perRow: Int,
        onChange: () -> Unit
    ) {
        val views = mutableListOf<TextView>()
        fun restyle() {
            for ((i, tv) in views.withIndex()) {
                val on = store[key] == options[i]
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
                    if (store[key] == o) store.remove(key) else store[key] = o
                    restyle()
                    onChange()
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

    private fun spalten(parent: LinearLayout, titel: List<String>, gewichte: List<Float>) {
        val head = LinearLayout(a)
        head.orientation = LinearLayout.HORIZONTAL
        head.addView(View(a), LinearLayout.LayoutParams(a.dp(22), wc))
        for ((i, t) in titel.withIndex()) {
            val tv = a.label(t, 11f, a.cTextFaint, true)
            tv.gravity = Gravity.CENTER
            head.addView(tv, LinearLayout.LayoutParams(0, wc, gewichte[i]))
        }
        parent.addView(head, a.lp(mp, wc, 0f, 0, 8, 0, 2))
    }

    private fun augenZeile(seite: String): LinearLayout {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(a.label(seite, 14f, a.cPrimaryLight, true), LinearLayout.LayoutParams(a.dp(22), wc))
        return row
    }

    // Sph / Zyl / Achse für R und L
    private fun rxBlock(parent: LinearLayout, prefix: String) {
        spalten(parent, listOf("Sph", "Zyl", "Achse °"), listOf(1f, 1f, 0.9f))
        for (seite in listOf("R", "L")) {
            val row = augenZeile(seite)
            row.addView(numEdit("${prefix}S_$seite", "0,00", true, true), a.lp(0, wc, 1f, 0, 0, 4, 0))
            row.addView(numEdit("${prefix}Z_$seite", "0,00", true, true), a.lp(0, wc, 1f, 2, 0, 4, 0))
            row.addView(numEdit("${prefix}A_$seite", "0", false, false), a.lp(0, wc, 0.9f, 2, 0, 0, 0))
            parent.addView(row, a.lp(mp, wc, 0f, 0, 0, 0, 6))
        }
    }

    private fun visusBlock(parent: LinearLayout) {
        spalten(parent, listOf("Visus sc", "Visus cc"), listOf(1f, 1f))
        for (seite in listOf("R", "L")) {
            val row = augenZeile(seite)
            row.addView(numEdit("vSc_$seite", "z. B. 0,5", false, true), a.lp(0, wc, 1f, 0, 0, 4, 0))
            row.addView(numEdit("vCc_$seite", "z. B. 1,0", false, true), a.lp(0, wc, 1f, 2, 0, 0, 0))
            parent.addView(row, a.lp(mp, wc, 0f, 0, 0, 0, 6))
        }
    }

    private fun buildBrilleForm(content: LinearLayout) {
        val zylHinweis = if (cfg.pluszylinder) "Zylinder ohne Vorzeichen = Pluszylinder" else "Zylinder ohne Vorzeichen = Minuszylinder"

        val s1 = section(content, "Patient", "Alle Felder sind optional – leer lassen, was nicht vorliegt.")
        cap(s1, "Alter")
        val ar = LinearLayout(a)
        ar.orientation = LinearLayout.HORIZONTAL
        ar.gravity = Gravity.CENTER_VERTICAL
        ar.addView(numEdit("alter", "z. B. 8", false, true), a.lp(0, wc, 1f, 0, 0, 8, 0))
        val unit = LinearLayout(a)
        unit.orientation = LinearLayout.VERTICAL
        chipGrid(unit, f, "alterEinheit", listOf("Jahre", "Monate"), 2) { changed() }
        ar.addView(unit, a.lp(0, wc, 1.5f))
        s1.addView(ar, a.lp(mp, wc))

        val s2 = section(content, "Messung")
        cap(s2, "Messmethode")
        chipGrid(s2, f, "methode", listOf("Autorefraktor", "Skiaskopie"), 2) { changed() }
        cap(s2, "Skiaskopie-Arbeitsabstand (m)")
        s2.addView(numEdit("skiaAbstand", "Standard ${RxFmt.p(cfg.skiaAbstandM)}", false, true), a.lp(mp, wc))
        cap(s2, "Zykloplegie")
        chipGrid(s2, f, "zyklo", listOf("Ja", "Nein"), 2) { changed() }

        val s3 = section(content, "Objektive Messung", "Bei Skiaskopie die Bruttowerte eintragen. $zylHinweis.")
        rxBlock(s3, "o")

        val s4 = section(content, "Subjektive Refraktion", zylHinweis + ".")
        rxBlock(s4, "s")
        visusBlock(s4)

        val s5 = section(content, "Motilität / Binokularsehen")
        cap(s5, "Befund")
        chipGrid(s5, f, "motil", listOf("Orthophor", "Eso-Phorie", "Exo-Phorie", "Esotropie", "Exotropie", "Andere Tropie"), 3) { changed() }
        cap(s5, "Amblyopie")
        chipGrid(s5, f, "ambly", listOf("Keine", "Rechts", "Links", "Beide"), 4) { changed() }

        val s6 = section(content, "Bestehende Brille")
        rxBlock(s6, "b")
        cap(s6, "Verträglichkeit")
        chipGrid(s6, f, "vertr", listOf("Gut", "Beschwerden"), 2) { changed() }
        cap(s6, "Hornhautscheitelabstand der Brille (mm)")
        s6.addView(numEdit("hsa", "Standard ${cfg.hsaBrilleMm.toInt()}", false, true), a.lp(mp, wc))

        val s7 = section(content, "Nähe / Presbyopie")
        cap(s7, "Addition (dpt)")
        s7.addView(numEdit("add", "z. B. 2,00", false, true), a.lp(mp, wc))
        cap(s7, "Arbeits-/Leseabstand (cm)")
        s7.addView(numEdit("arbeitsabstand", "z. B. 40", false, true), a.lp(mp, wc))
    }

    private fun buildClInfo(content: LinearLayout) {
        val s = section(content, "Kontaktlinsen", "Folgt in der nächsten Lieferung")
        s.addView(
            a.messageView(
                "Hier kommt die Kontaktlinsen-Berechnung: Umrechnung auf die Hornhautebene (HSA), " +
                    "Auswahl sphärisch / torisch / multifokal und der Button „Kontaktlinse aus diesen Werten berechnen“. " +
                    "Deine Eingaben im Reiter „Brillenrezept“ bleiben erhalten und werden dann übernommen."
            ),
            a.lp(mp, wc, 0f, 0, 8, 0, 0)
        )
    }

    // ---------------------------------------------------------------
    // Live-Berechnung und Ausgabe
    // ---------------------------------------------------------------

    private fun changed() {
        saveFall()
        render()
    }

    private fun render() {
        val rb = resultBox ?: return
        val sticky = stickyBox ?: return
        rb.removeAllViews()
        sticky.removeAllViews()
        if (modus != 0) {
            sticky.visibility = View.GONE
            return
        }

        val res: BrillenErgebnis = try {
            RxBrille.berechne(f, cfg)
        } catch (e: Exception) {
            rb.addView(a.messageView("Berechnung nicht möglich: ${e.message}"))
            sticky.visibility = View.GONE
            return
        }

        val titel = a.label("ERGEBNIS · aktualisiert sich bei jeder Eingabe", 11f, a.cPrimaryLight, true)
        titel.letterSpacing = 0.06f
        rb.addView(titel, a.lp(mp, wc, 0f, 2, 4, 0, 8))

        val keinWert = res.rechts?.rx == null && res.links?.rx == null
        if (keinWert) {
            rb.addView(
                a.messageView("Noch keine Refraktionswerte eingegeben. Trage Sphäre, Zylinder und Achse ein (objektiv oder subjektiv) – das Ergebnis erscheint sofort."),
                a.lp(mp, wc, 0f, 0, 0, 0, 8)
            )
        } else {
            eyeCard(rb, "Rechtes Auge", res.rechts)
            eyeCard(rb, "Linkes Auge", res.links)
        }

        val globale = if (keinWert) res.hinweise.filter { it.stufe >= 1 } else res.hinweise
        if (globale.isNotEmpty()) {
            val card = cardBox()
            card.addView(a.label("Hinweise & Plausibilität", 13f, a.cTextDim, true))
            for (h in globale) addHinweis(card, h)
            rb.addView(card, a.lp(mp, wc, 0f, 0, 0, 0, 10))
        }

        val foot = a.label(
            "Ärztlicher Rechen- und Entscheidungsvorschlag – ersetzt nicht die klinische Beurteilung. " +
                "Brillenwerte auf 0,25 dpt gerundet; Vorschlagswerte unter ⚙ einstellbar.",
            11.5f, a.cTextFaint
        )
        foot.setLineSpacing(a.dp(2).toFloat(), 1f)
        rb.addView(foot, a.lp(mp, wc, 0f, 2, 4, 2, 0))

        // Kompakte Live-Zeile, bleibt unten sichtbar
        val rr = res.rechts?.rx
        val ll = res.links?.rx
        if (rr == null && ll == null) {
            sticky.visibility = View.GONE
        } else {
            sticky.addView(a.label("R  " + (if (rr != null) RxFmt.rx(rr, cfg.pluszylinder) else "–"), 14f, a.cText, true))
            sticky.addView(a.label("L  " + (if (ll != null) RxFmt.rx(ll, cfg.pluszylinder) else "–"), 14f, a.cText, true))
            var n = res.hinweise.count { it.stufe >= 1 }
            res.rechts?.let { n += it.hinweise.count { h -> h.stufe >= 1 } }
            res.links?.let { n += it.hinweise.count { h -> h.stufe >= 1 } }
            val unten = if (n > 0) "⚠ $n Hinweis(e) · antippen für Begründung ▾" else "Antippen für Begründung ▾"
            sticky.addView(a.label(unten, 11.5f, a.cTextFaint))
            sticky.visibility = View.VISIBLE
        }
    }

    private fun cardBox(): LinearLayout {
        val card = LinearLayout(a)
        card.orientation = LinearLayout.VERTICAL
        card.background = a.rounded(a.cSurface, 16, a.cStroke, 1)
        card.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12))
        return card
    }

    private fun eyeCard(parent: LinearLayout, titel: String, e: AugeErgebnis?) {
        val card = cardBox()
        card.addView(a.label(titel, 13f, a.cTextDim, true))
        val rx = e?.rx
        if (e == null || rx == null) {
            card.addView(a.label("Keine Werte für dieses Auge", 15f, a.cTextFaint), a.lp(mp, wc, 0f, 0, 6, 0, 0))
            parent.addView(card, a.lp(mp, wc, 0f, 0, 0, 0, 10))
            return
        }
        card.addView(a.label(RxFmt.rx(rx, cfg.pluszylinder), 21f, a.cText, true), a.lp(mp, wc, 0f, 0, 4, 0, 0))
        card.addView(
            a.label("SÄ ${RxFmt.d(RxMath.sae(rx))} dpt · Basis: ${e.basis}", 12.5f, a.cTextDim),
            a.lp(mp, wc, 0f, 0, 2, 0, 6)
        )
        val teil = e.teilanpassung
        if (teil != null) {
            card.addView(
                a.label("Teilanpassung (50 % Richtung Vorbrille): ${RxFmt.rx(teil, cfg.pluszylinder)}", 13f, a.cPrimaryLight, true),
                a.lp(mp, wc, 0f, 0, 2, 0, 4)
            )
        }
        val nah = e.nahteil
        val add = e.addWert
        if (nah != null && add != null) {
            card.addView(
                a.label("Nahteil (Add ${RxFmt.d(add)}): ${RxFmt.rx(nah, cfg.pluszylinder)}", 13f, a.cPrimaryLight, true),
                a.lp(mp, wc, 0f, 0, 2, 0, 4)
            )
        }
        for (t in e.begruendung) {
            val tv = a.label("• $t", 13f, a.cTextSoft)
            tv.setLineSpacing(a.dp(2).toFloat(), 1f)
            card.addView(tv, a.lp(mp, wc, 0f, 0, 3, 0, 0))
        }
        for (h in e.hinweise.sortedByDescending { it.stufe }) addHinweis(card, h)
        parent.addView(card, a.lp(mp, wc, 0f, 0, 0, 0, 10))
    }

    private fun addHinweis(card: LinearLayout, h: Hinweis) {
        val symbol = when (h.stufe) {
            2 -> "❗ "
            1 -> "⚠ "
            else -> "ℹ "
        }
        val farbe = when (h.stufe) {
            2 -> a.cRed
            1 -> a.cGold
            else -> a.cTextDim
        }
        val tv = a.label(symbol + h.text, 13f, farbe)
        tv.setLineSpacing(a.dp(2).toFloat(), 1f)
        card.addView(tv, a.lp(mp, wc, 0f, 0, 6, 0, 0))
    }

    // ---------------------------------------------------------------
    // Standardwerte (⚙)
    // ---------------------------------------------------------------

    private fun showSettings() {
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(a)
        sv.addView(col)
        val lokal = mutableMapOf<String, String>()
        lokal["zyl"] = if (cfg.pluszylinder) "Plus" else "Minus"

        fun feld(titel: String, wert: Double, hint: String): EditText {
            col.addView(a.label(titel, 12f, a.cTextDim, true), a.lp(mp, wc, 0f, 2, 10, 0, 4))
            val et = a.styledEdit(hint, RxFmt.p(wert), false)
            et.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            col.addView(et, a.lp(mp, wc))
            return et
        }

        col.addView(a.messageView("Diese Werte gelten für jeden neuen Fall und bleiben gespeichert. Im Fall selbst kannst du sie jederzeit überschreiben."))
        val eSkia = feld("Skiaskopie-Arbeitsabstand (m)", cfg.skiaAbstandM, "0,67")
        val eHsa = feld("Standard-HSA der Brille (mm)", cfg.hsaBrilleMm, "12")
        cap(col, "Zylinder-Schreibweise (für Zylinder ohne Vorzeichen und für die Ausgabe)")
        chipGrid(col, lokal, "zyl", listOf("Minus", "Plus"), 2) { }
        val eTon = feld("Tonusabzug bei Zykloplegie (dpt, auf die Sphäre)", cfg.tonusabzug, "0,75")
        val eAbz = feld("Hyperopie-Teilkorrektur bei Kindern: Abzug (dpt, 0 = aus)", cfg.teilkorrAbzug, "1,00")
        val eSchw = feld("Teilkorrektur ab sphärischem Äquivalent von (dpt)", cfg.teilkorrSchwelle, "2,00")
        col.addView(
            a.messageView("Tonusabzug und Teilkorrektur sind Vorschlagswerte und keine Leitlinie – bitte nach eigener Praxis anpassen."),
            a.lp(mp, wc, 0f, 0, 12, 0, 0)
        )

        a.showDialog("Standardwerte", sv, positive = "Speichern", tall = true) {
            val v1 = RxMath.zahl(eSkia.text.toString())?.takeIf { it >= 0.2 && it <= 2.0 }
                ?: run { toast("Arbeitsabstand bitte zwischen 0,20 und 2,00 m"); return@showDialog false }
            val v2 = RxMath.zahl(eHsa.text.toString())?.takeIf { it >= 5.0 && it <= 25.0 }
                ?: run { toast("HSA bitte zwischen 5 und 25 mm"); return@showDialog false }
            val v3 = RxMath.zahl(eTon.text.toString())?.takeIf { it >= 0.0 && it <= 3.0 }
                ?: run { toast("Tonusabzug bitte zwischen 0 und 3 dpt"); return@showDialog false }
            val v4 = RxMath.zahl(eAbz.text.toString())?.takeIf { it >= 0.0 && it <= 3.0 }
                ?: run { toast("Teilkorrektur-Abzug bitte zwischen 0 und 3 dpt"); return@showDialog false }
            val v5 = RxMath.zahl(eSchw.text.toString())?.takeIf { it >= 0.0 && it <= 10.0 }
                ?: run { toast("Schwelle bitte zwischen 0 und 10 dpt"); return@showDialog false }
            cfg = RechnerKonfig(
                skiaAbstandM = v1,
                hsaBrilleMm = v2,
                pluszylinder = lokal["zyl"] == "Plus",
                tonusabzug = v3,
                teilkorrAbzug = v4,
                teilkorrSchwelle = v5
            )
            saveCfg()
            a.setContentView(build())
            true
        }
    }
}
