package com.example.augenkarten

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.util.TypedValue
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.TextViewCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

data class Flashcard(
    var kategorie: String = "",
    var begriff: String = "",
    var definition: String = "",
    var diagnose: String = "",
    var therapie: String = "",
    var wissenswertes: String = "",
    var gewusst: Boolean = false,
    var nichtGewusst: Boolean = false,
    var unterkategorie: String = "",
    var favorit: Boolean = false
)

data class MenuItem(val label: String, val kind: Int, val action: () -> Unit)

class MainActivity : AppCompatActivity() {

    private val fileName = "augenkarten_data.json"
    private var allCards = mutableListOf<Flashcard>()
    private var currentDeck = mutableListOf<Flashcard>()
    private var currentIndex = 0

    // Aktueller Lernstapel (für "Menü" und "Nochmal")
    private var learnCat = "ALLE"
    private var learnSub: String? = null

    // 0 = Kategorien, 1 = Unterkategorien, 2 = Lernmodus
    private var screen = 0

    // Obere Navigation: 0 = Wissen (mit Brillenrechner), 1 = Behandlung, 2 = Lernen
    private var mainTab = 0
    private val brillenScreen by lazy { BrillenrechnerScreen(this) }
    private val behandlungScreen by lazy { BehandlungScreen(this) }
    private var brillenOffen = false
    private val wissenScreen by lazy { WissenScreen(this) }
    private var swipeEnabled = false
    private var gestureDetector: GestureDetector? = null

    // Aufgeklappte Kategorien, zusätzlich angelegte (leere) Kategorien/Unterkategorien
    private val expandedCats = mutableSetOf<String>()
    private var extraCats = mutableSetOf<String>()
    private var extraSubs = mutableSetOf<String>()
    private val sep = "\u0001"
    private var subScreenCat = ""
    private var learnFromList = false
    private val reqBackupSave = 4711
    private val reqBackupLoad = 4712

    // Suche, Mehrfachauswahl, Vertiefen
    private var searchQuery = ""
    private var selectionMode = false
    private val selected = mutableListOf<Flashcard>()
    private var selCountView: TextView? = null
    private var catScroll: ScrollView? = null
    private val favKey = "\u0002FAV"

    // Standard-Unterkategorien (für alle Kategorien gleich)
    private val standardSubs = listOf(
        "Krankheitsbilder",
        "Einteilungen & Klassifikationen",
        "Diagnostik",
        "Therapieformen",
        "Anatomie & Grundlagen"
    )

    // Farben (dunkles Blau-Theme)
    private val cBg = Color.parseColor("#0B1220")
    val cSurface = Color.parseColor("#131C2E")
    val cSurface2 = Color.parseColor("#1B2740")
    val cStroke = Color.parseColor("#26365A")
    val cPrimary = Color.parseColor("#3D8BFF")
    private val cPrimaryDark = Color.parseColor("#2563D9")
    val cPrimaryLight = Color.parseColor("#7DB5FF")
    val cText = Color.parseColor("#E8EEF9")
    val cTextSoft = Color.parseColor("#CBD6EA")
    val cTextDim = Color.parseColor("#9FB0CC")
    val cTextFaint = Color.parseColor("#6B7C99")
    private val cGreen = Color.parseColor("#2FA36B")
    val cRed = Color.parseColor("#E0525F")
    private val cRedSoftBg = Color.parseColor("#2E1A26")
    val cGold = Color.parseColor("#FFC83D")
    private val cGoldDark = Color.parseColor("#5C4A1E")

    val kPrimary = 0
    val kSecondary = 1
    private val kSuccess = 2
    private val kDanger = 3
    val kDangerSoft = 4
    val kGhost = 5
    private val kGhostRed = 6

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadData()
        loadMeta()

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (!swipeEnabled || screen != 2 || e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > dp(60) && abs(dx) > abs(dy) * 1.5f && abs(velocityX) > 250f) {
                    if (dx < 0) {
                        goNext()
                    } else {
                        goPrev()
                    }
                    return true
                }
                return false
            }
        })

        mainTab = getSharedPreferences("quackmed_ui", MODE_PRIVATE).getInt("tab", 0).coerceIn(0, 2)
        showCategoryScreen()
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev != null && swipeEnabled && screen == 2) {
            gestureDetector?.onTouchEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (screen) {
            2 -> leaveLearning()
            1 -> showCategoryScreen()
            0 -> {
                if (brillenOffen) {
                    brillenOffen = false
                    showCategoryScreen()
                } else if (mainTab == 1 && behandlungScreen.onBack()) {
                    // vom Reiter "Behandlung" selbst behandelt
                } else if (mainTab == 0 && wissenScreen.onBack()) {
                    // vom Reiter "Wissen" selbst behandelt
                } else if (selectionMode) {
                    exitSelection()
                } else if (mainTab != 0) {
                    mainTab = 0
                    showCategoryScreen()
                } else {
                    super.onBackPressed()
                }
            }
            else -> super.onBackPressed()
        }
    }

    // ---------------------------------------------------------------
    // Hilfsfunktionen
    // ---------------------------------------------------------------

    fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    // w und h in Pixel (oder MATCH/WRAP), Abstände in dp
    fun lp(w: Int, h: Int, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, weight)
        p.setMargins(dp(l), dp(t), dp(r), dp(b))
        return p
    }

    fun rounded(fill: Int, radiusDp: Int, strokeColor: Int = Color.TRANSPARENT, strokeDp: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radiusDp).toFloat()
        d.setColor(fill)
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor)
        return d
    }

    fun ripple(base: Drawable, radiusDp: Int): Drawable {
        val mask = rounded(Color.WHITE, radiusDp)
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#30FFFFFF")), base, mask)
    }

    fun makeButton(label: String, kind: Int, small: Boolean = false, onClick: () -> Unit): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.isClickable = true
        tv.isFocusable = true
        tv.setTypeface(null, Typeface.BOLD)
        tv.textSize = if (small) 13f else 15f
        val hp = if (small) 12 else 18
        val vp = if (small) 8 else 14
        tv.setPadding(dp(hp), dp(vp), dp(hp), dp(vp))

        var bg: Drawable = rounded(cSurface2, 14, cStroke, 1)
        var textColor = cText
        when (kind) {
            kPrimary -> {
                val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(cPrimary, cPrimaryDark))
                g.cornerRadius = dp(14).toFloat()
                bg = g
                textColor = Color.WHITE
            }
            kSecondary -> {
                bg = rounded(cSurface2, 14, cStroke, 1)
                textColor = cText
            }
            kSuccess -> {
                bg = rounded(cGreen, 14)
                textColor = Color.WHITE
            }
            kDanger -> {
                bg = rounded(cRed, 14)
                textColor = Color.WHITE
            }
            kDangerSoft -> {
                bg = rounded(cRedSoftBg, 14, Color.parseColor("#4A2634"), 1)
                textColor = Color.parseColor("#FF8C97")
            }
            kGhost -> {
                bg = rounded(Color.TRANSPARENT, 14)
                textColor = cTextDim
            }
            kGhostRed -> {
                bg = rounded(Color.TRANSPARENT, 14)
                textColor = Color.parseColor("#FF8C97")
            }
        }
        tv.setTextColor(textColor)
        tv.background = ripple(bg, 14)
        tv.setOnClickListener { onClick() }
        return tv
    }

    fun newRoot(): LinearLayout {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(cBg)
        root.setPadding(dp(20), dp(16), dp(20), dp(16))
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(dp(20) + bars.left, dp(16) + bars.top, dp(20) + bars.right, dp(16) + bars.bottom)
            insets
        }
        return root
    }

    fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.setTypeface(null, Typeface.BOLD)
        return tv
    }

    private fun listRow(title: String, subtitle: String, dim: Boolean, onLong: (() -> Unit)? = null, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(18), dp(16), dp(14), dp(16))
        row.background = ripple(rounded(cSurface, 16, cStroke, 1), 16)
        row.isClickable = true
        row.isFocusable = true
        if (dim) row.alpha = 0.55f

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(label(title, 17f, cText, true))
        val subtitleView = label(subtitle, 13f, cTextDim)
        subtitleView.setPadding(0, dp(3), 0, 0)
        col.addView(subtitleView)
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))

        row.addView(label("›", 26f, cPrimaryLight))
        row.setOnClickListener { onClick() }
        if (onLong != null) {
            row.setOnLongClickListener {
                onLong.invoke()
                true
            }
        }
        return row
    }

    private fun Flashcard.subName(): String = if (unterkategorie.isBlank()) "Allgemein" else unterkategorie

    private fun allCategories(): List<String> {
        return (allCards.map { it.kategorie } + extraCats).filter { it.isNotBlank() }.distinct().sorted()
    }

    private fun normalizeCategory(cat: String): String {
        val c = cat.trim()
        return allCategories().firstOrNull { it.equals(c, ignoreCase = true) } ?: c
    }

    private fun subsFor(cat: String): List<String> {
        val used = allCards.filter { it.kategorie == cat }.map { it.subName() }
        val added = extraSubs.filter { it.startsWith(cat + sep) }.map { it.substringAfter(sep) }
        val extra = (used + added).distinct().filter { it !in standardSubs }.sorted()
        return standardSubs + extra
    }

    private fun normalizeSub(cat: String, sub: String): String {
        val s = sub.trim()
        if (s.isEmpty()) return ""
        val aliases = mapOf(
            "therapie" to "Therapieformen",
            "therapien" to "Therapieformen",
            "therapieform" to "Therapieformen",
            "einteilung" to "Einteilungen & Klassifikationen",
            "einteilungen" to "Einteilungen & Klassifikationen",
            "klassifikation" to "Einteilungen & Klassifikationen",
            "klassifikationen" to "Einteilungen & Klassifikationen",
            "diagnose" to "Diagnostik",
            "krankheitsbild" to "Krankheitsbilder",
            "erkrankungen" to "Krankheitsbilder",
            "anatomie" to "Anatomie & Grundlagen",
            "grundlagen" to "Anatomie & Grundlagen"
        )
        val alias = aliases[s.lowercase()]
        if (alias != null) return alias
        val known = subsFor(cat)
        return known.firstOrNull { it.equals(s, ignoreCase = true) } ?: s
    }

    // ---------------------------------------------------------------
    // Daten laden / speichern
    // ---------------------------------------------------------------

    private fun loadMeta() {
        val prefs = getSharedPreferences("quackmed_meta", Context.MODE_PRIVATE)
        extraCats = (prefs.getStringSet("extraCats", null) ?: emptySet<String>()).toMutableSet()
        extraSubs = (prefs.getStringSet("extraSubs", null) ?: emptySet<String>()).toMutableSet()
    }

    private fun saveMeta() {
        val prefs = getSharedPreferences("quackmed_meta", Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("extraCats", extraCats.toSet())
            .putStringSet("extraSubs", extraSubs.toSet())
            .apply()
    }

    private fun cardFromJson(obj: JSONObject, withProgress: Boolean): Flashcard {
        return Flashcard(
            kategorie = obj.optString("kategorie", ""),
            begriff = obj.optString("begriff", ""),
            definition = obj.optString("definition", ""),
            diagnose = obj.optString("diagnose", ""),
            therapie = obj.optString("therapie", ""),
            wissenswertes = obj.optString("wissenswertes", ""),
            gewusst = if (withProgress) obj.optBoolean("gewusst", false) else false,
            nichtGewusst = if (withProgress) obj.optBoolean("nichtGewusst", false) else false,
            unterkategorie = obj.optString("unterkategorie", ""),
            favorit = obj.optBoolean("favorit", false)
        )
    }

    private fun loadData() {
        val file = File(filesDir, fileName)
        if (file.exists()) {
            try {
                val jsonArray = JSONArray(file.readText())
                for (i in 0 until jsonArray.length()) {
                    allCards.add(cardFromJson(jsonArray.getJSONObject(i), true))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                allCards.clear()
                loadDefaultData()
            }
        } else {
            loadDefaultData()
        }
    }

    private fun loadDefaultData() {
        try {
            val jsonStr = assets.open("cards.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                allCards.add(cardFromJson(jsonArray.getJSONObject(i), false))
            }
            saveData()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Fehler beim Laden der Startkarten.", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveData() {
        val jsonArray = JSONArray()
        for (card in allCards) {
            val obj = JSONObject()
            obj.put("kategorie", card.kategorie)
            obj.put("unterkategorie", card.unterkategorie)
            obj.put("begriff", card.begriff)
            obj.put("definition", card.definition)
            obj.put("diagnose", card.diagnose)
            obj.put("therapie", card.therapie)
            obj.put("wissenswertes", card.wissenswertes)
            obj.put("gewusst", card.gewusst)
            obj.put("nichtGewusst", card.nichtGewusst)
            obj.put("favorit", card.favorit)
            jsonArray.put(obj)
        }
        File(filesDir, fileName).writeText(jsonArray.toString())
    }

    // ---------------------------------------------------------------
    // Dialog-Baukasten (dunkel, abgerundet)
    // ---------------------------------------------------------------

    fun showDialog(
        title: String,
        content: View,
        positive: String? = null,
        positiveDanger: Boolean = false,
        negative: String? = "Abbrechen",
        onNegative: (() -> Unit)? = null,
        tall: Boolean = false,
        onPositive: (() -> Boolean)? = null
    ): Dialog {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = rounded(cSurface, 22, cStroke, 1)
        root.setPadding(dp(20), dp(20), dp(20), dp(14))

        val titleView = label(title, 19f, cText, true)
        titleView.setPadding(0, 0, 0, dp(12))
        root.addView(titleView)

        if (tall) {
            root.addView(content, LinearLayout.LayoutParams(mp, 0, 1f))
        } else {
            root.addView(content, LinearLayout.LayoutParams(mp, wc))
        }

        val btnRow = LinearLayout(this)
        btnRow.orientation = LinearLayout.HORIZONTAL
        btnRow.gravity = Gravity.END
        if (negative != null) {
            btnRow.addView(makeButton(negative, kGhost) {
                dialog.dismiss()
                onNegative?.invoke()
            }, lp(wc, wc, 0f, 0, 0, 6, 0))
        }
        if (positive != null) {
            val kind = if (positiveDanger) kDanger else kPrimary
            btnRow.addView(makeButton(positive, kind) {
                val ok = onPositive?.invoke() ?: true
                if (ok) dialog.dismiss()
            }, lp(wc, wc))
        }
        root.addView(btnRow, lp(mp, wc, 0f, 0, 14, 0, 0))

        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()

        val w = (resources.displayMetrics.widthPixels * 0.92f).toInt()
        val h = if (tall) (resources.displayMetrics.heightPixels * 0.80f).toInt() else ViewGroup.LayoutParams.WRAP_CONTENT
        dialog.window?.setLayout(w, h)
        return dialog
    }

    fun messageView(text: String): TextView {
        val tv = label(text, 15f, cTextSoft)
        tv.setLineSpacing(dp(2).toFloat(), 1f)
        return tv
    }

    fun styledEdit(hint: String, value: String, multiline: Boolean): EditText {
        val et = EditText(this)
        et.setText(value)
        et.hint = hint
        et.setTextColor(cText)
        et.setHintTextColor(cTextFaint)
        et.textSize = 15f
        et.background = rounded(cSurface2, 12, cStroke, 1)
        et.setPadding(dp(12), dp(10), dp(12), dp(10))
        if (multiline) {
            et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            et.minLines = 2
            et.gravity = Gravity.TOP or Gravity.START
        } else {
            et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        return et
    }

    private fun addField(parent: LinearLayout, labelText: String, value: String, multiline: Boolean, hint: String = ""): EditText {
        val tv = label(labelText, 12f, cTextDim, true)
        parent.addView(tv, lp(mp, wc, 0f, 2, 10, 0, 4))
        val et = styledEdit(hint, value, multiline)
        parent.addView(et, lp(mp, wc))
        return et
    }

    // ---------------------------------------------------------------
    // Startbildschirm: Kategorien
    // ---------------------------------------------------------------

    // Zeigt den zuletzt gewählten Reiter (Wissen / Brillenrechner / Lernen)
    private fun showCategoryScreen() {
        when (mainTab) {
            1 -> showBehandlungTab()
            2 -> showLernenScreen()
            else -> showWissenTab()
        }
    }

    private fun switchTab(i: Int) {
        if (i == mainTab) {
            if (brillenOffen) {
                brillenOffen = false
                showCategoryScreen()
            }
            return
        }
        brillenOffen = false
        selectionMode = false
        selected.clear()
        mainTab = i
        getSharedPreferences("quackmed_ui", MODE_PRIVATE).edit().putInt("tab", i).apply()
        showCategoryScreen()
    }

    // Obere Navigation mit den drei Reitern
    fun addTopNav(root: LinearLayout) {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.background = rounded(cSurface, 16, cStroke, 1)
        bar.setPadding(dp(4), dp(4), dp(4), dp(4))
        val names = listOf("Wissen", "Behandlung", "Lernen")
        for ((i, n) in names.withIndex()) {
            val on = i == mainTab
            val tv = TextView(this)
            tv.text = n
            tv.gravity = Gravity.CENTER
            tv.maxLines = 1
            tv.setTypeface(null, Typeface.BOLD)
            tv.setPadding(dp(4), dp(10), dp(4), dp(10))
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(tv, 11, 15, 1, TypedValue.COMPLEX_UNIT_SP)
            tv.setTextColor(if (on) Color.WHITE else cTextDim)
            tv.background = if (on) ripple(rounded(cPrimary, 12), 12) else ripple(rounded(Color.TRANSPARENT, 12), 12)
            tv.isClickable = true
            tv.isFocusable = true
            tv.setOnClickListener { switchTab(i) }
            bar.addView(tv, lp(0, wc, 1f, if (i == 0) 0 else 3, 0, 0, 0))
        }
        root.addView(bar, lp(mp, wc, 0f, 0, 0, 0, 4))
    }

    private fun showBehandlungTab() {
        screen = 0
        swipeEnabled = false
        selectionMode = false
        selected.clear()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContentView(behandlungScreen.build())
    }

    // Brillenrechner: wird im Reiter "Wissen" per Button geöffnet
    fun openBrillenrechner() {
        brillenOffen = true
        screen = 0
        swipeEnabled = false
        selectionMode = false
        selected.clear()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContentView(brillenScreen.build())
    }

    // Reiter "Wissen": Nachschlagewerk (eigene Klasse WissenScreen)
    private fun showWissenTab() {
        screen = 0
        swipeEnabled = false
        selectionMode = false
        selected.clear()
        setContentView(wissenScreen.build())
    }

    // Reiter "Lernen": der bisherige Startbildschirm (Zufall, Nicht gewusst, Suche, Kategorien, Import, Backup)
    private fun showLernenScreen() {
        screen = 0
        swipeEnabled = false
        val root = newRoot()
        addTopNav(root)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.quackmed_icon)
        logo.scaleType = ImageView.ScaleType.FIT_CENTER
        header.addView(logo, lp(dp(54), dp(54), 0f, 0, 0, 14, 0))
        val titleCol = LinearLayout(this)
        titleCol.orientation = LinearLayout.VERTICAL
        titleCol.addView(label("QuackMed", 28f, cText, true))
        titleCol.addView(label("Augenheilkunde · Lernkarten", 13f, cTextDim))
        header.addView(titleCol)
        root.addView(header, lp(mp, wc, 0f, 0, 12, 0, 16))

        val ngCount = allCards.count { it.nichtGewusst }
        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        row1.addView(makeButton("Zufall (Alle)", kPrimary) { startLearning("ALLE", null) }, lp(0, wc, 1f, 0, 0, 6, 0))
        row1.addView(makeButton("Nicht gewusst ($ngCount)", kSecondary) { startLearning("NG", null) }, lp(0, wc, 1f, 6, 0, 0, 0))
        root.addView(row1, lp(mp, wc, 0f, 0, 0, 0, 10))

        val searchRow = LinearLayout(this)
        searchRow.orientation = LinearLayout.HORIZONTAL
        searchRow.gravity = Gravity.CENTER_VERTICAL
        val searchEdit = styledEdit("Suchen: Frage oder Stichwort", searchQuery, false)
        searchEdit.inputType = InputType.TYPE_CLASS_TEXT
        searchRow.addView(searchEdit, LinearLayout.LayoutParams(0, wc, 1f))
        searchRow.addView(makeButton("✕", kGhost, true) { searchEdit.setText("") }, lp(wc, wc, 0f, 2, 0, 2, 0))
        searchRow.addView(makeButton("KI-Prompt", kSecondary) { showPromptGenerator() }, lp(wc, wc, 0f, 4, 0, 0, 0))
        root.addView(searchRow, lp(mp, wc, 0f, 0, 0, 0, 8))

        val hintText = if (selectionMode) "Auswahlmodus: Fragen antippen zum Markieren" else "Lange drücken: bearbeiten  ·  ›  zeigt die Fragen"
        val hint = label(hintText, 12f, if (selectionMode) cPrimaryLight else cTextFaint)
        hint.setPadding(dp(2), 0, 0, dp(8))
        root.addView(hint)

        val categories = allCategories()
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        catScroll = scroll
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        scroll.addView(list)

        fun renderList() {
            list.removeAllViews()
            val q = searchQuery.trim()
            if (q.isNotEmpty()) {
                val results = searchCards(q)
                val info = if (results.isEmpty()) "Keine Treffer für „$q“" else "${results.size} Treffer"
                list.addView(label(info, 13f, cTextDim), lp(mp, wc, 0f, 2, 0, 0, 8))
                for (c in results) {
                    list.addView(questionRow(c, true, results), lp(mp, wc, 0f, 0, 0, 0, 6))
                }
                return
            }
            list.addView(favoritesBlock(), lp(mp, wc, 0f, 0, 0, 0, 10))
            if (categories.isEmpty()) {
                list.addView(messageView("Noch keine Karten vorhanden. Importiere Karten, erstelle mit dem KI-Prompt neue oder lege mit + Neu etwas an."))
            }
            for (cat in categories) {
                list.addView(categoryBlock(cat), lp(mp, wc, 0f, 0, 0, 0, 10))
            }
        }
        searchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString() ?: ""
                renderList()
            }
        })
        renderList()
        root.addView(scroll, lp(mp, 0, 1f))

        if (selectionMode) {
            root.addView(selectionBar(), lp(mp, wc, 0f, 0, 10, 0, 0))
        } else {
            val bottom = LinearLayout(this)
            bottom.orientation = LinearLayout.HORIZONTAL
            bottom.addView(makeButton("Import", kSecondary) { showImportDialog() }, lp(0, wc, 1f, 0, 0, 5, 0))
            bottom.addView(makeButton("Backup", kSecondary) { showBackupMenu() }, lp(0, wc, 1f, 5, 0, 5, 0))
            bottom.addView(makeButton("+ Neu", kSecondary) { showNewMenu() }, lp(0, wc, 1f, 5, 0, 0, 0))
            root.addView(bottom, lp(mp, wc, 0f, 0, 12, 0, 0))
        }

        setContentView(root)
    }

    // ---- Suche ----

    private fun searchCards(query: String): List<Flashcard> {
        val tokens = query.lowercase().split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val scored = mutableListOf<Pair<Int, Flashcard>>()
        for (c in allCards) {
            val title = c.begriff.lowercase()
            val hay = (c.begriff + " " + c.kategorie + " " + c.subName() + " " + c.definition + " " + c.diagnose + " " + c.therapie + " " + c.wissenswertes).lowercase()
            if (tokens.all { hay.contains(it) }) {
                val score = if (tokens.all { title.contains(it) }) 0 else 1
                scored.add(Pair(score, c))
            }
        }
        return scored.sortedBy { it.first }.map { it.second }.take(100)
    }

    // ---- Aufklappbare Blöcke ----

    private fun expandableBlock(
        key: String,
        title: String,
        gold: Boolean,
        subtitle: String,
        onOpen: () -> Unit,
        onLong: () -> Unit,
        fill: (LinearLayout) -> Unit
    ): LinearLayout {
        val block = LinearLayout(this)
        block.orientation = LinearLayout.VERTICAL
        block.background = rounded(cSurface, 16, if (gold) cGoldDark else cStroke, 1)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val left = LinearLayout(this)
        left.orientation = LinearLayout.VERTICAL
        left.setPadding(dp(18), dp(16), dp(8), dp(16))
        left.background = ripple(rounded(Color.TRANSPARENT, 16), 16)
        left.isClickable = true
        left.isFocusable = true
        val titleRow = LinearLayout(this)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL
        if (gold) {
            val star = label("★", 20f, cGold, true)
            star.setPadding(0, 0, dp(8), 0)
            titleRow.addView(star)
        }
        titleRow.addView(label(title, 17f, cText, true))
        left.addView(titleRow)
        val subtitleView = label(subtitle, 13f, cTextDim)
        subtitleView.setPadding(0, dp(3), 0, 0)
        left.addView(subtitleView)
        left.setOnClickListener { onOpen() }
        left.setOnLongClickListener {
            onLong()
            true
        }
        header.addView(left, LinearLayout.LayoutParams(0, wc, 1f))

        // Großer Aufklapp-Knopf
        val chevBox = FrameLayout(this)
        chevBox.isClickable = true
        chevBox.isFocusable = true
        chevBox.background = ripple(rounded(cSurface2, 14, cStroke, 1), 14)
        val chevText = label("›", 32f, cPrimaryLight, true)
        chevText.gravity = Gravity.CENTER
        chevBox.addView(chevText, FrameLayout.LayoutParams(wc, wc, Gravity.CENTER))
        header.addView(chevBox, lp(dp(64), dp(56), 0f, 0, 8, 10, 8))
        block.addView(header)

        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(dp(12), 0, dp(12), dp(10))
        block.addView(panel)

        fun setExpanded(expanded: Boolean, animate: Boolean) {
            if (expanded) {
                if (panel.childCount == 0) fill(panel)
                panel.visibility = View.VISIBLE
            } else {
                panel.visibility = View.GONE
            }
            val target = if (expanded) 90f else 0f
            if (animate) {
                chevText.animate().rotation(target).setDuration(150).start()
            } else {
                chevText.rotation = target
            }
        }
        chevBox.setOnClickListener {
            val nowExpanded = !expandedCats.contains(key)
            if (nowExpanded) {
                expandedCats.add(key)
            } else {
                expandedCats.remove(key)
            }
            setExpanded(nowExpanded, true)
        }
        setExpanded(expandedCats.contains(key), false)
        return block
    }



    private fun categoryBlock(cat: String): LinearLayout {
        val cards = allCards.filter { it.kategorie == cat }
        val known = cards.count { it.gewusst }
        return expandableBlock(
            cat, cat, false, "${cards.size} Karten · $known gewusst",
            { showSubScreen(cat) },
            { showCategoryMenu(cat) }
        ) { panel -> fillQuestionPanel(panel, cat) }
    }

    private fun fillQuestionPanel(panel: LinearLayout, cat: String) {
        val cards = allCards.filter { it.kategorie == cat }
        if (cards.isEmpty()) {
            panel.addView(label("Noch keine Fragen in dieser Kategorie.", 13f, cTextFaint), lp(mp, wc, 0f, 6, 0, 0, 4))
            return
        }
        val ordered = mutableListOf<Flashcard>()
        for (s in subsFor(cat)) {
            ordered.addAll(cards.filter { it.subName() == s })
        }
        for (s in subsFor(cat)) {
            val inSub = cards.filter { it.subName() == s }
            if (inSub.isEmpty()) continue
            val h = label(s.uppercase(), 11f, cPrimaryLight, true)
            h.letterSpacing = 0.06f
            panel.addView(h, lp(mp, wc, 0f, 6, 10, 0, 4))
            for (c in inSub) {
                panel.addView(questionRow(c, false, ordered), lp(mp, wc, 0f, 0, 0, 0, 6))
            }
        }
    }

    private fun questionRow(card: Flashcard, showPath: Boolean, deck: List<Flashcard>): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(12), dp(4), dp(4), dp(4))
        row.background = ripple(rounded(cSurface2, 12), 12)
        row.isClickable = true
        row.isFocusable = true

        val check = TextView(this)
        check.gravity = Gravity.CENTER
        check.textSize = 14f
        check.setTextColor(Color.WHITE)
        check.setTypeface(null, Typeface.BOLD)
        if (selectionMode) {
            styleCheck(check, isSelected(card))
            row.addView(check, lp(dp(22), dp(22), 0f, 0, 0, 12, 0))
        } else {
            val dot = View(this)
            val dotColor = if (card.gewusst) cGreen else if (card.nichtGewusst) cRed else cTextFaint
            dot.background = rounded(dotColor, 4)
            row.addView(dot, lp(dp(8), dp(8), 0f, 0, 0, 10, 0))
        }

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(0, dp(7), 0, dp(7))
        col.addView(label(card.begriff, 15f, cTextSoft))
        if (showPath) {
            col.addView(label("${card.kategorie} › ${card.subName()}", 12f, cTextFaint))
        }
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))

        if (!selectionMode) {
            val star = label(if (card.favorit) "★" else "☆", 24f, if (card.favorit) cGold else cTextFaint)
            star.gravity = Gravity.CENTER
            star.setPadding(dp(14), dp(8), dp(14), dp(8))
            star.isClickable = true
            star.setOnClickListener {
                card.favorit = !card.favorit
                saveData()
                refreshKeepScroll()
            }
            row.addView(star)
        }

        row.setOnClickListener {
            if (selectionMode) {
                toggleSelected(card)
                styleCheck(check, isSelected(card))
                updateSelCount()
            } else {
                startLearningInList(deck, card)
            }
        }
        row.setOnLongClickListener {
            if (selectionMode) {
                toggleSelected(card)
                styleCheck(check, isSelected(card))
                updateSelCount()
            } else {
                showQuestionMenu(card)
            }
            true
        }
        return row
    }

    private fun favoritesBlock(): LinearLayout {
        val favs = allCards.filter { it.favorit }
        val subtitle = if (favs.isEmpty()) "Noch nichts markiert · ☆ bei einer Karte antippen" else "${favs.size} markiert"
        return expandableBlock(
            favKey, "Vertiefen", true, subtitle,
            { startLearning("FAV", null) },
            { showFavMenu() }
        ) { panel -> fillFavPanel(panel) }
    }

    private fun fillFavPanel(panel: LinearLayout) {
        val favs = allCards.filter { it.favorit }
        if (favs.isEmpty()) {
            panel.addView(label("Tippe bei einer Karte auf ☆, um sie hier zu sammeln.", 13f, cTextFaint), lp(mp, wc, 0f, 6, 0, 0, 4))
            return
        }
        val ordered = mutableListOf<Flashcard>()
        for (cat in favs.map { it.kategorie }.distinct().sorted()) {
            ordered.addAll(favs.filter { it.kategorie == cat })
        }
        for (cat in favs.map { it.kategorie }.distinct().sorted()) {
            val h = label(cat.uppercase(), 11f, cPrimaryLight, true)
            h.letterSpacing = 0.06f
            panel.addView(h, lp(mp, wc, 0f, 6, 10, 0, 4))
            for (c in favs.filter { it.kategorie == cat }) {
                panel.addView(questionRow(c, false, ordered), lp(mp, wc, 0f, 0, 0, 0, 6))
            }
        }
    }



    private fun styleCheck(v: TextView, on: Boolean) {
        v.text = if (on) "✓" else ""
        v.background = if (on) rounded(cPrimary, 6) else rounded(Color.TRANSPARENT, 6, cTextFaint, 2)
    }



    private fun isSelected(card: Flashcard): Boolean = selected.any { it === card }

    private fun toggleSelected(card: Flashcard) {
        val idx = selected.indexOfFirst { it === card }
        if (idx >= 0) {
            selected.removeAt(idx)
        } else {
            selected.add(card)
        }
    }

    private fun updateSelCount() {
        selCountView?.text = "${selected.size} ausgewählt"
    }

    private fun refreshKeepScroll() {
        val y = catScroll?.scrollY ?: 0
        refreshScreen()
        catScroll?.post { catScroll?.scrollTo(0, y) }
    }

    private fun enterSelection(first: List<Flashcard>) {
        selectionMode = true
        selected.clear()
        selected.addAll(first)
        refreshKeepScroll()
    }

    private fun exitSelection() {
        selectionMode = false
        selected.clear()
        refreshKeepScroll()
    }

    private fun selectionBar(): LinearLayout {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.VERTICAL
        bar.background = rounded(cSurface2, 18, cStroke, 1)
        bar.setPadding(dp(14), dp(10), dp(14), dp(12))

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val count = label("${selected.size} ausgewählt", 15f, cText, true)
        selCountView = count
        top.addView(count, LinearLayout.LayoutParams(0, wc, 1f))
        top.addView(makeButton("Fertig", kGhost, true) { exitSelection() })
        bar.addView(top, lp(mp, wc, 0f, 0, 0, 0, 8))

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.addView(makeButton("Verschieben", kPrimary) { moveSelected() }, lp(0, wc, 2f, 0, 0, 6, 0))
        actions.addView(makeButton("★", kSecondary) { starSelected() }, lp(0, wc, 1f, 0, 0, 6, 0))
        actions.addView(makeButton("Löschen", kDangerSoft) { deleteSelected() }, lp(0, wc, 1.4f, 0, 0, 0, 0))
        bar.addView(actions)
        return bar
    }

    private fun moveSelected() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "Nichts ausgewählt.", Toast.LENGTH_SHORT).show()
            return
        }
        showMoveDialog(selected.toList()) {
            selectionMode = false
            selected.clear()
            refreshKeepScroll()
        }
    }

    private fun starSelected() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "Nichts ausgewählt.", Toast.LENGTH_SHORT).show()
            return
        }
        val allFav = selected.all { it.favorit }
        for (c in selected) {
            c.favorit = !allFav
        }
        saveData()
        Toast.makeText(this, if (allFav) "Markierung entfernt." else "Zu „Vertiefen“ hinzugefügt.", Toast.LENGTH_SHORT).show()
        exitSelection()
    }

    private fun deleteSelected() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "Nichts ausgewählt.", Toast.LENGTH_SHORT).show()
            return
        }
        val toDelete = selected.toList()
        showDialog(
            title = "${toDelete.size} Karten löschen?",
            content = messageView("Die ausgewählten Karten werden endgültig gelöscht."),
            positive = "Löschen",
            positiveDanger = true,
            onPositive = {
                allCards.removeAll { c -> toDelete.any { it === c } }
                saveData()
                selectionMode = false
                selected.clear()
                refreshKeepScroll()
                true
            }
        )
    }

    private fun showFavMenu() {
        val favs = allCards.filter { it.favorit }
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem("Alle Fragen auswählen", kSecondary) {
            expandedCats.add(favKey)
            enterSelection(favs)
        })
        items.add(MenuItem("Alle Markierungen entfernen", kDangerSoft) {
            showDialog(
                title = "Markierungen entfernen?",
                content = messageView("Bei allen ${favs.size} Karten wird der Stern entfernt. Die Karten selbst bleiben erhalten."),
                positive = "Entfernen",
                positiveDanger = true,
                onPositive = {
                    for (c in favs) {
                        c.favorit = false
                    }
                    saveData()
                    refreshKeepScroll()
                    true
                }
            )
        })
        showMenuDialog("Vertiefen", items)
    }

    private fun refreshScreen() {
        when (screen) {
            1 -> if (allCategories().contains(subScreenCat)) showSubScreen(subScreenCat) else showCategoryScreen()
            else -> showCategoryScreen()
        }
    }

    // ---- Menüs (langes Drücken) ----

    private fun showMenuDialog(title: String, items: List<MenuItem>) {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        var dlg: Dialog? = null
        for (item in items) {
            container.addView(makeButton(item.label, item.kind) {
                dlg?.dismiss()
                item.action()
            }, lp(mp, wc, 0f, 0, 0, 0, 8))
        }
        val scroll = ScrollView(this)
        scroll.addView(container)
        dlg = showDialog(title = title, content = scroll, negative = "Schließen", tall = items.size > 6)
    }

    private fun promptText(title: String, hint: String, initial: String, onOk: (String) -> Unit) {
        val et = styledEdit(hint, initial, false)
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.addView(et, lp(mp, wc))
        showDialog(
            title = title,
            content = wrap,
            positive = "OK",
            onPositive = {
                val v = et.text.toString().trim()
                if (v.isEmpty()) {
                    Toast.makeText(this, "Bitte einen Namen eingeben.", Toast.LENGTH_SHORT).show()
                    false
                } else {
                    onOk(v)
                    true
                }
            }
        )
    }

    private fun showNewMenu() {
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem("Neue Kategorie", kPrimary) {
            promptText("Neue Kategorie", "Name", "") { name -> addCategory(name) }
        })
        items.add(MenuItem("Neue Karte", kSecondary) {
            showEditDialog(Flashcard(), true) { refreshScreen() }
        })
        showMenuDialog("Neu anlegen", items)
    }

    private fun showCategoryMenu(cat: String) {
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem("Alle Fragen auswählen", kSecondary) {
            expandedCats.add(cat)
            enterSelection(allCards.filter { it.kategorie == cat })
        })
        items.add(MenuItem("Kategorie umbenennen", kSecondary) {
            promptText("Kategorie umbenennen", "Neuer Name", cat) { newName -> renameCategory(cat, newName) }
        })
        items.add(MenuItem("Unterkategorie hinzufügen", kSecondary) {
            promptText("Neue Unterkategorie in $cat", "Name", "") { name -> addSub(cat, name) }
        })
        items.add(MenuItem("Neue Karte in dieser Kategorie", kSecondary) {
            showEditDialog(Flashcard(kategorie = cat), true) { refreshScreen() }
        })
        items.add(MenuItem("Neue Kategorie anlegen", kSecondary) {
            promptText("Neue Kategorie", "Name", "") { name -> addCategory(name) }
        })
        items.add(MenuItem("Kategorie löschen", kDangerSoft) {
            confirmDeleteGroup(cat, null)
        })
        showMenuDialog(cat, items)
    }

    private fun showSubMenu(cat: String, sub: String) {
        val n = allCards.count { it.kategorie == cat && it.subName() == sub }
        val isStandardEmpty = n == 0 && sub in standardSubs
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem("Unterkategorie umbenennen", kSecondary) {
            if (isStandardEmpty) {
                Toast.makeText(this, "Standard-Unterkategorien ohne Karten lassen sich nicht umbenennen.", Toast.LENGTH_LONG).show()
            } else {
                promptText("Unterkategorie umbenennen", "Neuer Name", sub) { newName -> renameSub(cat, sub, newName) }
            }
        })
        items.add(MenuItem("Neue Karte hier anlegen", kSecondary) {
            val subValue = if (sub == "Allgemein") "" else sub
            showEditDialog(Flashcard(kategorie = cat, unterkategorie = subValue), true) { refreshScreen() }
        })
        items.add(MenuItem("Unterkategorie löschen", kDangerSoft) {
            if (isStandardEmpty) {
                Toast.makeText(this, "Standard-Unterkategorien lassen sich nicht löschen.", Toast.LENGTH_LONG).show()
            } else {
                confirmDeleteGroup(cat, sub)
            }
        })
        showMenuDialog("$cat › $sub", items)
    }

    private fun showQuestionMenu(card: Flashcard) {
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem(if (card.favorit) "★ Aus „Vertiefen“ entfernen" else "☆ Zu „Vertiefen“ hinzufügen", kSecondary) {
            card.favorit = !card.favorit
            saveData()
            refreshKeepScroll()
        })
        items.add(MenuItem("Mehrere auswählen", kSecondary) {
            enterSelection(listOf(card))
        })
        items.add(MenuItem("Bearbeiten", kSecondary) {
            showEditDialog(card, false) { refreshKeepScroll() }
        })
        items.add(MenuItem("Anderer Kategorie / Unterkategorie zuordnen", kPrimary) {
            showMoveDialog(listOf(card)) { refreshKeepScroll() }
        })
        items.add(MenuItem("Löschen", kDangerSoft) {
            confirmDeleteSimple(card) { refreshKeepScroll() }
        })
        showMenuDialog(card.begriff, items)
    }

    private fun showMoveDialog(cards: List<Flashcard>, onDone: () -> Unit) {
        val items = mutableListOf<MenuItem>()
        val cats = cards.map { it.kategorie }.distinct()
        val currentCat: String? = if (cats.size == 1) cats[0] else null
        for (cat in allCategories()) {
            val isCurrent = cat == currentCat
            val text = if (isCurrent) "$cat  (aktuell)" else cat
            items.add(MenuItem(text, if (isCurrent) kPrimary else kSecondary) {
                pickSubFor(cards, cat, onDone)
            })
        }
        items.add(MenuItem("+ Neue Kategorie …", kGhost) {
            promptText("Neue Kategorie", "Name", "") { name -> pickSubFor(cards, name, onDone) }
        })
        val title = if (cards.size == 1) "Zu welcher Kategorie?" else "${cards.size} Karten: zu welcher Kategorie?"
        showMenuDialog(title, items)
    }

    private fun pickSubFor(cards: List<Flashcard>, cat: String, onDone: () -> Unit) {
        val items = mutableListOf<MenuItem>()
        val allSameCat = cards.all { it.kategorie == cat }
        val subsOfCards = cards.map { it.subName() }.distinct()
        for (s in subsFor(cat)) {
            val isCurrent = allSameCat && subsOfCards.size == 1 && subsOfCards[0] == s
            val text = if (isCurrent) "$s  (aktuell)" else s
            items.add(MenuItem(text, if (isCurrent) kPrimary else kSecondary) {
                moveCards(cards, cat, s, onDone)
            })
        }
        items.add(MenuItem("+ Neue Unterkategorie …", kGhost) {
            promptText("Neue Unterkategorie", "Name", "") { name -> moveCards(cards, cat, normalizeSub(cat, name), onDone) }
        })
        showMenuDialog("Unterkategorie in $cat", items)
    }

    private fun moveCards(cards: List<Flashcard>, cat: String, sub: String, onDone: () -> Unit) {
        val subValue = if (sub == "Allgemein") "" else sub
        for (c in cards) {
            c.kategorie = cat
            c.unterkategorie = subValue
        }
        saveData()
        Toast.makeText(this, "${cards.size} Karte(n) verschoben nach $cat › $sub", Toast.LENGTH_SHORT).show()
        onDone()
    }

    private fun confirmDeleteSimple(card: Flashcard, onDone: () -> Unit) {
        showDialog(
            title = "Karte löschen?",
            content = messageView("„${card.begriff}“ wird endgültig gelöscht."),
            positive = "Löschen",
            positiveDanger = true,
            onPositive = {
                allCards.removeAll { it === card }
                saveData()
                onDone()
                true
            }
        )
    }

    // ---- Kategorien / Unterkategorien verwalten ----

    private fun addCategory(name: String) {
        if (allCategories().any { it.equals(name, ignoreCase = true) }) {
            Toast.makeText(this, "Diese Kategorie gibt es schon.", Toast.LENGTH_SHORT).show()
            return
        }
        extraCats.add(name)
        saveMeta()
        Toast.makeText(this, "Kategorie angelegt.", Toast.LENGTH_SHORT).show()
        refreshScreen()
    }

    private fun addSub(cat: String, name: String) {
        val n = normalizeSub(cat, name)
        if (subsFor(cat).any { it.equals(n, ignoreCase = true) }) {
            Toast.makeText(this, "Diese Unterkategorie gibt es schon.", Toast.LENGTH_SHORT).show()
            return
        }
        extraSubs.add(cat + sep + n)
        saveMeta()
        Toast.makeText(this, "Unterkategorie angelegt.", Toast.LENGTH_SHORT).show()
        refreshScreen()
    }

    private fun renameCategory(old: String, newName: String) {
        if (newName == old) return
        for (c in allCards) {
            if (c.kategorie == old) c.kategorie = newName
        }
        if (extraCats.remove(old)) extraCats.add(newName)
        val oldKeys = extraSubs.filter { it.startsWith(old + sep) }
        for (k in oldKeys) {
            extraSubs.remove(k)
            extraSubs.add(newName + sep + k.substringAfter(sep))
        }
        if (expandedCats.remove(old)) expandedCats.add(newName)
        saveData()
        saveMeta()
        refreshScreen()
    }

    private fun renameSub(cat: String, old: String, newName: String) {
        val target = normalizeSub(cat, newName)
        if (target.isEmpty() || target == old) return
        for (c in allCards) {
            if (c.kategorie == cat && c.subName() == old) c.unterkategorie = target
        }
        if (extraSubs.remove(cat + sep + old)) extraSubs.add(cat + sep + target)
        saveData()
        saveMeta()
        refreshScreen()
    }

    // ---------------------------------------------------------------
    // Unterkategorien einer Kategorie
    // ---------------------------------------------------------------

    private fun showSubScreen(cat: String) {
        screen = 1
        subScreenCat = cat
        selectionMode = false
        selected.clear()
        swipeEnabled = false
        val root = newRoot()

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.addView(makeButton("‹ Menü", kGhost, true) { showCategoryScreen() })
        root.addView(top, lp(mp, wc, 0f, 0, 0, 0, 6))

        root.addView(label(cat, 28f, cText, true))
        val subHint = label("Unterkategorie wählen  ·  lange drücken zum Bearbeiten", 13f, cTextDim)
        subHint.setPadding(0, dp(2), 0, dp(16))
        root.addView(subHint)

        val cards = allCards.filter { it.kategorie == cat }
        root.addView(
            makeButton("Alle Karten · ${cards.size}", kPrimary) { startLearning(cat, null) },
            lp(mp, wc, 0f, 0, 0, 0, 14)
        )

        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        scroll.addView(list)

        for (s in subsFor(cat)) {
            val n = cards.count { it.subName() == s }
            val known = cards.count { it.subName() == s && it.gewusst }
            val subtitle = if (n == 0) "Noch keine Karten" else "$n Karten · $known gewusst"
            list.addView(
                listRow(s, subtitle, n == 0, { showSubMenu(cat, s) }) {
                    if (n == 0) {
                        Toast.makeText(this, "Noch keine Karten. Importiere welche oder nutze den KI-Prompt.", Toast.LENGTH_LONG).show()
                    } else {
                        startLearning(cat, s)
                    }
                },
                lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        root.addView(scroll, lp(mp, 0, 1f))
        setContentView(root)
    }

    // ---------------------------------------------------------------
    // Lernmodus
    // ---------------------------------------------------------------

    private fun startLearning(category: String, sub: String?) {
        learnCat = category
        learnSub = sub
        learnFromList = false
        selectionMode = false
        selected.clear()
        currentDeck = allCards.filter {
            when (category) {
                "ALLE" -> true
                "FAV" -> it.favorit
                "NG" -> it.nichtGewusst
                else -> it.kategorie == category && (sub == null || it.subName() == sub)
            }
        }.shuffled().toMutableList()

        if (currentDeck.isEmpty()) {
            val msg = when (category) {
                "NG" -> "Keine nicht gewussten Karten vorhanden."
                "FAV" -> "Noch keine Karten markiert. Tippe bei einer Karte auf ☆."
                else -> "Keine Karten vorhanden."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }
        currentIndex = 0
        showLearningScreen(0, false)
    }

    private fun startLearningInList(deck: List<Flashcard>, card: Flashcard) {
        currentDeck = deck.toMutableList()
        currentIndex = currentDeck.indexOfFirst { it === card }.coerceAtLeast(0)
        learnCat = card.kategorie
        learnSub = null
        learnFromList = true
        selectionMode = false
        selected.clear()
        showLearningScreen(0, false)
    }

    private fun leaveLearning() {
        if (learnFromList) {
            learnFromList = false
            showCategoryScreen()
            return
        }
        if (learnCat == "ALLE" || learnCat == "FAV" || learnCat == "NG" || !allCategories().contains(learnCat)) {
            showCategoryScreen()
        } else {
            showSubScreen(learnCat)
        }
    }

    private fun goNext() {
        if (currentIndex < currentDeck.size - 1) {
            currentIndex++
            showLearningScreen(1, false)
        } else {
            showFinishedDialog()
        }
    }

    private fun goPrev() {
        if (currentIndex > 0) {
            currentIndex--
            showLearningScreen(-1, false)
        }
    }

    private fun rate(card: Flashcard, known: Boolean) {
        card.gewusst = known
        card.nichtGewusst = !known
        saveData()
        goNext()
    }

    private fun showLearningScreen(animDir: Int, keepFlipped: Boolean) {
        screen = 2
        swipeEnabled = true
        val card = currentDeck[currentIndex]
        val root = newRoot()

        // Obere Leiste
        val topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.addView(makeButton("‹ Menü", kGhost, true) { leaveLearning() })
        val progress = label("${currentIndex + 1} / ${currentDeck.size}", 14f, cTextDim)
        progress.gravity = Gravity.CENTER
        topBar.addView(progress, LinearLayout.LayoutParams(0, wc, 1f))
        topBar.addView(makeButton("Bearbeiten", kGhost, true) { showEditDialog(card, false) { showLearningScreen(0, true) } })
        topBar.addView(makeButton("Löschen", kGhostRed, true) { confirmDeleteCard(card) })
        root.addView(topBar, lp(mp, wc, 0f, 0, 0, 0, 8))

        // Fortschrittsbalken
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.background = rounded(cSurface2, 3)
        val done = View(this)
        done.background = rounded(cPrimary, 3)
        val rest = View(this)
        bar.addView(done, LinearLayout.LayoutParams(0, mp, (currentIndex + 1).toFloat()))
        bar.addView(rest, LinearLayout.LayoutParams(0, mp, (currentDeck.size - currentIndex - 1).toFloat()))
        root.addView(bar, lp(mp, dp(6), 0f, 0, 0, 0, 10))

        // Karte
        val cardContainer = FrameLayout(this)

        val front = LinearLayout(this)
        front.orientation = LinearLayout.VERTICAL
        front.gravity = Gravity.CENTER
        front.background = rounded(cSurface, 24, cStroke, 1)
        front.setPadding(dp(24), dp(24), dp(24), dp(24))
        val chip = label("${card.kategorie}  ›  ${card.subName()}", 13f, cPrimaryLight, true)
        chip.gravity = Gravity.CENTER
        front.addView(chip)
        val term = label(card.begriff, 28f, cText, true)
        term.gravity = Gravity.CENTER
        term.setPadding(0, dp(24), 0, dp(24))
        front.addView(term)
        if (card.gewusst) {
            val st = label("Zuletzt: gewusst", 13f, cGreen, true)
            st.gravity = Gravity.CENTER
            front.addView(st)
        } else if (card.nichtGewusst) {
            val st = label("Zuletzt: nicht gewusst", 13f, cRed, true)
            st.gravity = Gravity.CENTER
            front.addView(st)
        }
        val tapHint = label("Tippen für Auflösung", 13f, cTextFaint)
        tapHint.gravity = Gravity.CENTER
        tapHint.setPadding(0, dp(14), 0, 0)
        front.addView(tapHint)

        val back = LinearLayout(this)
        back.orientation = LinearLayout.VERTICAL
        back.background = rounded(cSurface, 24, cStroke, 1)
        back.setPadding(dp(22), dp(20), dp(22), dp(20))
        back.visibility = View.GONE
        val scrollBack = ScrollView(this)
        scrollBack.isVerticalScrollBarEnabled = false
        val backContent = LinearLayout(this)
        backContent.orientation = LinearLayout.VERTICAL
        val backChip = label("${card.kategorie}  ›  ${card.subName()}", 12f, cPrimaryLight, true)
        backChip.setPadding(0, 0, dp(48), 0)
        backContent.addView(backChip)
        val backTerm = label(card.begriff, 21f, cText, true)
        backTerm.setPadding(0, dp(4), 0, dp(4))
        backContent.addView(backTerm)
        addSection(backContent, "Definition", card.definition)
        addSection(backContent, "Diagnosekriterien", card.diagnose)
        addSection(backContent, "Therapie", card.therapie)
        addSection(backContent, "Wissenswertes", card.wissenswertes)
        scrollBack.addView(backContent)
        back.addView(scrollBack, LinearLayout.LayoutParams(mp, mp))

        cardContainer.addView(front, FrameLayout.LayoutParams(mp, mp))
        cardContainer.addView(back, FrameLayout.LayoutParams(mp, mp))

        val starBtn = TextView(this)
        starBtn.textSize = 30f
        starBtn.gravity = Gravity.CENTER
        starBtn.setPadding(dp(14), dp(8), dp(14), dp(8))
        fun updateStar() {
            starBtn.text = if (card.favorit) "★" else "☆"
            starBtn.setTextColor(if (card.favorit) cGold else cTextFaint)
        }
        updateStar()
        starBtn.setOnClickListener {
            card.favorit = !card.favorit
            saveData()
            updateStar()
        }
        cardContainer.addView(starBtn, FrameLayout.LayoutParams(wc, wc, Gravity.TOP or Gravity.END))
        root.addView(cardContainer, lp(mp, 0, 1f, 0, 0, 0, 12))

        // Unten: Hinweis (Vorderseite) oder Bewertung (Rückseite)
        val swipeHint = label("←  nächste Karte    ·    vorherige Karte  →", 12f, cTextFaint)
        swipeHint.gravity = Gravity.CENTER
        swipeHint.setPadding(0, dp(8), 0, dp(8))
        root.addView(swipeHint)

        val ratingRow = LinearLayout(this)
        ratingRow.orientation = LinearLayout.HORIZONTAL
        ratingRow.visibility = View.GONE
        ratingRow.addView(makeButton("Nicht gewusst", kDanger) { rate(card, false) }, lp(0, wc, 1f, 0, 0, 6, 0))
        ratingRow.addView(makeButton("Gewusst", kSuccess) { rate(card, true) }, lp(0, wc, 1f, 6, 0, 0, 0))
        root.addView(ratingRow)

        fun flip() {
            front.visibility = View.GONE
            back.visibility = View.VISIBLE
            swipeHint.visibility = View.GONE
            ratingRow.visibility = View.VISIBLE
        }
        front.setOnClickListener { flip() }
        if (keepFlipped) flip()

        setContentView(root)

        if (animDir != 0) {
            val w = resources.displayMetrics.widthPixels.toFloat()
            cardContainer.translationX = w * animDir
            cardContainer.alpha = 0f
            cardContainer.animate().translationX(0f).alpha(1f).setDuration(220).start()
        }
    }

    private fun addSection(container: LinearLayout, title: String, content: String) {
        if (content.isBlank()) return
        val t = label(title.uppercase(), 12f, cPrimaryLight, true)
        t.letterSpacing = 0.08f
        t.setPadding(0, dp(18), 0, dp(4))
        container.addView(t)
        val c = label(content, 16f, cTextSoft)
        c.setLineSpacing(dp(3).toFloat(), 1f)
        container.addView(c)
    }

    private fun showFinishedDialog() {
        showDialog(
            title = "Durchgang beendet",
            content = messageView("Du hast alle Karten dieses Stapels durchgesehen."),
            positive = "Nochmal mischen",
            negative = "Zum Menü",
            onNegative = { leaveLearning() },
            onPositive = {
                if (learnFromList) {
                    currentDeck.shuffle()
                    currentIndex = 0
                    showLearningScreen(0, false)
                } else {
                    startLearning(learnCat, learnSub)
                }
                true
            }
        )
    }

    // ---------------------------------------------------------------
    // Karte bearbeiten / löschen
    // ---------------------------------------------------------------

    private fun showEditDialog(card: Flashcard, isNew: Boolean, onDone: () -> Unit) {
        val form = LinearLayout(this)
        form.orientation = LinearLayout.VERTICAL
        val fKat = addField(form, "Kategorie", card.kategorie, false, "z.B. Glaukom")
        val fSub = addField(form, "Unterkategorie", card.unterkategorie, false, "z.B. Therapieformen")
        val fBeg = addField(form, "Begriff (Vorderseite)", card.begriff, false)
        val fDef = addField(form, "Definition", card.definition, true)
        val fDia = addField(form, "Diagnosekriterien", card.diagnose, true)
        val fThe = addField(form, "Therapie", card.therapie, true)
        val fWis = addField(form, "Wissenswertes", card.wissenswertes, true)
        val scroll = ScrollView(this)
        scroll.addView(form)

        showDialog(
            title = if (isNew) "Neue Karte" else "Karte bearbeiten",
            content = scroll,
            positive = "Speichern",
            tall = true,
            onPositive = {
                val kat = normalizeCategory(fKat.text.toString())
                val beg = fBeg.text.toString().trim()
                if (kat.isEmpty() || beg.isEmpty()) {
                    Toast.makeText(this, "Kategorie und Begriff dürfen nicht leer sein.", Toast.LENGTH_SHORT).show()
                    false
                } else {
                    card.kategorie = kat
                    card.unterkategorie = normalizeSub(kat, fSub.text.toString())
                    card.begriff = beg
                    card.definition = fDef.text.toString().trim()
                    card.diagnose = fDia.text.toString().trim()
                    card.therapie = fThe.text.toString().trim()
                    card.wissenswertes = fWis.text.toString().trim()
                    if (isNew) allCards.add(card)
                    saveData()
                    onDone()
                    true
                }
            }
        )
    }

    private fun confirmDeleteCard(card: Flashcard) {
        showDialog(
            title = "Karte löschen?",
            content = messageView("„${card.begriff}“ wird endgültig gelöscht."),
            positive = "Löschen",
            positiveDanger = true,
            onPositive = {
                deleteCard(card)
                true
            }
        )
    }

    private fun deleteCard(card: Flashcard) {
        allCards.removeAll { it === card }
        currentDeck.removeAll { it === card }
        saveData()
        if (currentDeck.isEmpty()) {
            Toast.makeText(this, "Keine Karten mehr in diesem Stapel.", Toast.LENGTH_SHORT).show()
            leaveLearning()
            return
        }
        if (currentIndex >= currentDeck.size) currentIndex = currentDeck.size - 1
        showLearningScreen(0, false)
    }

    // ---------------------------------------------------------------
    // KI-Prompt
    // ---------------------------------------------------------------

    private fun showPromptGenerator() {
        val form = LinearLayout(this)
        form.orientation = LinearLayout.VERTICAL
        val inputDis = addField(form, "Einzelne Krankheitsbilder (kommagetrennt, je eine eigene Karte)", "", true, "z. B. AZOOR, MEWDS, Birdshot-Chorioretinopathie")
        inputDis.minLines = 2
        var mitDd = true
        lateinit var ddBtn: TextView
        ddBtn = makeButton("Differentialdiagnosen mitliefern: Ja", kPrimary, true) {
            mitDd = !mitDd
            ddBtn.text = "Differentialdiagnosen mitliefern: " + (if (mitDd) "Ja" else "Nein")
            ddBtn.alpha = if (mitDd) 1f else 0.6f
        }
        form.addView(ddBtn, lp(mp, wc, 0f, 0, 10, 0, 0))
        val inputFree = addField(form, "Thema / Wunsch (Freitext oder Stichwortliste)", "", true, "z.B. Glaukom, Uveitis, Keratokonus, Amotio (Liste mit Kommas) oder: Prüfungsfragen zu Klassifikationen beim Glaukom")
        inputFree.minLines = 3
        val inputTopic = addField(form, "Kategorie (optional)", "", false, "leer = KI ordnet selbst zu")
        val inputSub = addField(form, "Unterkategorie (optional)", "", false, "leer = KI wählt passende")
        val inputCount = addField(form, "Anzahl (optional)", "", false, "leer = zu jedem Punkt mindestens eine Karte")
        inputCount.inputType = InputType.TYPE_CLASS_NUMBER
        val scroll = ScrollView(this)
        scroll.addView(form)

        showDialog(
            title = "KI-Prompt kopieren",
            content = scroll,
            positive = "Kopieren",
            tall = true,
            onPositive = {
                val free = inputFree.text.toString().trim()
                val dis = inputDis.text.toString().trim()
                val topic = inputTopic.text.toString().trim()
                val sub = inputSub.text.toString().trim()
                val count = inputCount.text.toString().trim()
                if (free.isEmpty() && topic.isEmpty() && dis.isEmpty()) {
                    Toast.makeText(this, "Bitte Krankheitsbild, Freitext oder Kategorie angeben.", Toast.LENGTH_SHORT).show()
                    false
                } else {
                    copyPromptToClipboard(free, topic, sub, count, dis, mitDd)
                    true
                }
            }
        )
    }

    private fun copyPromptToClipboard(free: String, topic: String, sub: String, count: String, dis: String, mitDd: Boolean) {
        val subList = standardSubs.joinToString(" | ")
        val existing = allCategories().joinToString(", ")

        val katFormat = if (topic.isBlank()) {
            if (existing.isBlank()) {
                "[passende Kategorie wählen, z.B. Glaukom, Netzhaut, Hornhaut, Linse, Uvea, Neuroophthalmologie, Strabismus, Optik & Refraktion]"
            } else {
                "[passende Kategorie wählen, möglichst eine der vorhandenen: $existing]"
            }
        } else {
            topic
        }
        val subFormat = if (sub.isBlank()) "[genau eine aus: $subList]" else sub

        val katRule = if (topic.isBlank()) {
            val existingPart = if (existing.isBlank()) "" else " ($existing)"
            "9. Kategorie: Ordne jede Karte selbst der inhaltlich passendsten Kategorie zu. Verwende bevorzugt die vorhandenen Kategorien$existingPart und schreibe gleiche Kategorien immer exakt gleich. Nur wenn keine passt, vergib eine neue kurze Kategorie (1-3 Wörter). Meine Wünsche dürfen sich auf mehrere Kategorien verteilen."
        } else {
            "9. Kategorie: Alle Karten gehören in die Kategorie \"$topic\"."
        }
        val subRule = if (sub.isBlank()) {
            "8. Unterkategorie: Ordne jede Karte genau einer Unterkategorie zu und schreibe sie exakt so wie oben angegeben. Einteilungen und Klassifikationen (z.B. nach Shaffer, van Herick) gehören in \"Einteilungen & Klassifikationen\", Behandlungsverfahren in \"Therapieformen\", Untersuchungsmethoden in \"Diagnostik\"."
        } else {
            "8. Unterkategorie: Alle Karten gehören in die Unterkategorie \"$sub\". Schreibe sie exakt so."
        }

        val countEff = if (count.isBlank() && free.isBlank() && dis.isBlank()) "10" else count
        val wishBlock = if (free.isBlank()) "" else "Meine Wünsche zu den Karten (Freitext): $free\nDas ist die wichtigste inhaltliche Vorgabe. Erstelle die Karten passend dazu. Ist mein Freitext eine Liste von Stichwörtern (durch Kommas getrennt), dann ist jeder Eintrag ein eigenes Thema: Erstelle zu jedem Eintrag mindestens eine Karte.\n"
        val countText = if (countEff.isBlank()) {
            "Erstelle zu jedem Punkt aus meinen Wünschen mindestens eine Karte. Bei umfangreichen Punkten erstelle mehrere Karten (z.B. getrennt nach Krankheitsbild, Einteilung, Diagnostik, Therapie). Keine Füllkarten."
        } else {
            "$countEff Karten" +
                (if (topic.isNotBlank()) " zum Thema $topic" else "") +
                (if (sub.isNotBlank()) ", Unterkategorie $sub" else "") +
                (if (free.isNotBlank()) ", passend zu meinen Wünschen oben" else "") +
                "."
        }
        val knownTerms = allCards.map { it.begriff }.distinct().take(400).joinToString("; ")
        val dupRule = if (knownTerms.isBlank()) {
            "7. Keine Duplikate: Erstelle jede Karte nur einmal."
        } else {
            "7. Keine Duplikate: Diese Karten habe ich schon, erstelle sie nicht noch einmal: $knownTerms"
        }

        val disBlock = if (dis.isBlank()) "" else "Einzelne Krankheitsbilder (jedes bekommt eine EIGENE Karte; BEGRIFF = ausgeschriebener Name mit gängiger Abkürzung, z.B. \"Acute zonal occult outer retinopathy (AZOOR)\"): $dis\n"
        val ddRule = if (mitDd) {
            "10. Differentialdiagnosen: Nenne die wichtigsten DD jeder Karte im Feld WISSENSWERTES in einer Zeile \"DD: ...\" mit je 3-5 Wörtern Abgrenzungsmerkmal. Für wichtige DD, die in meiner Liste vorhandener Karten NICHT vorkommen, erstelle zusätzlich je eine eigene Karte in derselben Kategorie. Für DD, die schon vorhanden sind oder in dieser Antwort bereits eine Karte haben, erstelle KEINE zweite Karte, sondern nenne sie nur im DD-Feld. Jeder BEGRIFF darf in der gesamten Antwort nur einmal vorkommen."
        } else {
            "10. Differentialdiagnosen: Keine zusätzlichen Karten dafür anlegen; nur kurz in WISSENSWERTES erwähnen."
        }
        val promptText = """
Rolle: Du bist ein erfahrener Ophthalmologe und Prüfer für die deutsche Facharztprüfung Augenheilkunde. Deine Aufgabe ist es, hochwertige, prüfungsrelevante Lernkarten zu erstellen.

Kontext: Ich lerne für die deutsche Facharztprüfung. Meine App importiert Textblöcke im unten stehenden Format. Bitte liefere die Karten im exakten Format, damit der Import fehlerfrei funktioniert.

$wishBlock$disBlock
Format (strikt einhalten):
KATEGORIE: $katFormat
UNTERKATEGORIE: $subFormat
BEGRIFF: [Krankheitsbild / Thema / Fachbegriff]
DEFINITION: [Präzise, 1-2 Sätze. Was ist es?]
DIAGNOSE: [Klinik, wegweisende Befunde, apparative Diagnostik. Was ist der Goldstandard?]
THERAPIE: [Stufentherapie, Medikamente mit Wirkstoffnamen, OP-Verfahren. Was ist 1. Wahl?]
WISSENSWERTES: [Prüfungsklassiker, typische Fallstricke, Assoziationen, DD, Zahlen/Fakten]
---

Regeln für die Inhalte (sehr wichtig):
1. Deutscher Standard: Orientierung an AWMF-Leitlinien, DOG-Empfehlungen und dem Kanski. Keine US-spezifischen Dosierungen oder nicht in Deutschland zugelassenen Medikamente.
2. Prüfungsfokus: Schreibe keine langen Romane. Jeder Stichpunkt soll sofort hängen bleiben. Nutze Signalwörter ("1. Wahl", "Goldstandard", "Notfall", "Kontraindiziert").
3. Keine Füllwörter: Weglassen von Floskeln wie "Es ist wichtig zu wissen, dass...". Direkt auf den Punkt.
4. Relevante Felder: Bei Themen, bei denen ein Feld keinen Sinn macht (z.B. Diagnose/Therapie bei Anatomie oder Optik), lass das Feld einfach weg oder fülle es kreativ sinnvoll.
5. Zahlen & Fakten: Nenne konkrete Zahlen (z.B. "IOD-Ziel: 20-30% Senkung", "CDR > 0.5"), da diese oft geprüft werden.
6. Kartenanzahl: $countText
$dupRule
$subRule
$katRule
$ddRule

Ausgabe: Antworte ausschließlich mit dem Codeblock der Karten. Keine Einleitung, keine Erklärung, keine Formatierung mit Markdown-Codeblöcken (```), damit ich direkt kopieren kann.
        """.trimIndent()

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("KI-Prompt", promptText))
        Toast.makeText(this, "Prompt in Zwischenablage kopiert!\nFüge ihn jetzt im Chat ein.", Toast.LENGTH_LONG).show()
    }

    // ---------------------------------------------------------------
    // Verwalten (Löschen) und Export
    // ---------------------------------------------------------------

    private fun confirmDeleteGroup(cat: String, sub: String?) {
        val what = if (sub == null) "ALLE Karten der Kategorie „$cat“" else "alle Karten der Unterkategorie „$sub“ in „$cat“"
        showDialog(
            title = "Löschen bestätigen",
            content = messageView("Möchtest du wirklich $what löschen? Das kann nicht rückgängig gemacht werden."),
            positive = "Ja, löschen",
            positiveDanger = true,
            onPositive = {
                allCards.removeAll { it.kategorie == cat && (sub == null || it.subName() == sub) }
                if (sub == null) {
                    extraCats.remove(cat)
                    extraSubs.removeAll { it.startsWith(cat + sep) }
                    expandedCats.remove(cat)
                } else {
                    extraSubs.remove(cat + sep + sub)
                }
                saveData()
                saveMeta()
                Toast.makeText(this, "Gelöscht.", Toast.LENGTH_SHORT).show()
                refreshScreen()
                true
            }
        )
    }

    private fun cardToJson(card: Flashcard): JSONObject {
        val obj = JSONObject()
        obj.put("kategorie", card.kategorie)
        obj.put("unterkategorie", card.unterkategorie)
        obj.put("begriff", card.begriff)
        obj.put("definition", card.definition)
        obj.put("diagnose", card.diagnose)
        obj.put("therapie", card.therapie)
        obj.put("wissenswertes", card.wissenswertes)
        obj.put("gewusst", card.gewusst)
        obj.put("nichtGewusst", card.nichtGewusst)
            obj.put("favorit", card.favorit)
        return obj
    }

    fun showBackupMenu() {
        val items = mutableListOf<MenuItem>()
        items.add(MenuItem("Gesamt-Backup speichern (alle Inhalte)", kPrimary) { startBackupSave() })
        items.add(MenuItem("Aus Backup-Datei wiederherstellen (alle Inhalte)", kSecondary) { startBackupLoad() })
        items.add(MenuItem("Alle Karten als Text kopieren", kSecondary) { exportCards() })
        showMenuDialog("Backup & Export", items)
    }

    private fun startBackupSave() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "application/json"
        intent.putExtra(Intent.EXTRA_TITLE, "QuackMed-Backup.json")
        startActivityForResult(intent, reqBackupSave)
    }

    private fun startBackupLoad() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        startActivityForResult(intent, reqBackupLoad)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != android.app.Activity.RESULT_OK || data == null) return
        val uri = data.data ?: return
        if (requestCode == reqBackupSave) {
            writeBackup(uri)
        } else if (requestCode == reqBackupLoad) {
            readBackup(uri)
        }
    }

    private fun writeBackup(uri: Uri) {
        try {
            val root = JSONObject()
            root.put("app", "QuackMed")
            root.put("version", 2)
            val arr = JSONArray()
            for (card in allCards) arr.put(cardToJson(card))
            root.put("cards", arr)
            root.put("extraCats", JSONArray(extraCats.toList()))
            root.put("extraSubs", JSONArray(extraSubs.toList()))
            root.put("wissen", wissenScreen.exportJson())
            root.put("behandlung", behandlungExport())
            val out = contentResolver.openOutputStream(uri, "wt")
            if (out == null) {
                Toast.makeText(this, "Datei konnte nicht geschrieben werden.", Toast.LENGTH_LONG).show()
                return
            }
            out.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }
            Toast.makeText(this, "Gesamt-Backup gespeichert (Karten, Wissen, Behandlung).", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Backup fehlgeschlagen.", Toast.LENGTH_LONG).show()
        }
    }

    private fun readBackup(uri: Uri) {
        try {
            val input = contentResolver.openInputStream(uri)
            if (input == null) {
                Toast.makeText(this, "Datei konnte nicht gelesen werden.", Toast.LENGTH_LONG).show()
                return
            }
            val text = input.bufferedReader().use { it.readText() }.trim()
            val loaded = mutableListOf<Flashcard>()
            val newCats = mutableSetOf<String>()
            val newSubs = mutableSetOf<String>()
            var wissenTmp: JSONObject? = null
            var behTmp: JSONObject? = null
            val cardsArray: JSONArray
            if (text.startsWith("[")) {
                cardsArray = JSONArray(text)
            } else {
                val obj = JSONObject(text)
                cardsArray = obj.getJSONArray("cards")
                wissenTmp = obj.optJSONObject("wissen")
                behTmp = obj.optJSONObject("behandlung")
                val ca = obj.optJSONArray("extraCats")
                if (ca != null) {
                    for (i in 0 until ca.length()) newCats.add(ca.getString(i))
                }
                val sa = obj.optJSONArray("extraSubs")
                if (sa != null) {
                    for (i in 0 until sa.length()) newSubs.add(sa.getString(i))
                }
            }
            for (i in 0 until cardsArray.length()) {
                loaded.add(cardFromJson(cardsArray.getJSONObject(i), true))
            }
            val wObj = wissenTmp
            val bObj = behTmp
            if (loaded.isEmpty()) {
                Toast.makeText(this, "Keine Karten in der Datei gefunden.", Toast.LENGTH_LONG).show()
                return
            }
            showDialog(
                title = "Backup wiederherstellen?",
                content = messageView("Die Datei enthält ${loaded.size} Karten" + (if (wObj != null || bObj != null) " sowie Wissen und Behandlung (Ergänzungen, Prüfungen, letzte Fälle)" else "") + ". Deine aktuellen Inhalte in diesen Bereichen werden dadurch ersetzt."),
                positive = "Wiederherstellen",
                onPositive = {
                    allCards = loaded
                    extraCats = newCats
                    extraSubs = newSubs
                    if (wObj != null) wissenScreen.importJson(wObj)
                    if (bObj != null) behandlungImport(bObj)
                    saveData()
                    saveMeta()
                    Toast.makeText(this, "${loaded.size} Karten wiederhergestellt.", Toast.LENGTH_LONG).show()
                    showCategoryScreen()
                    true
                }
            )
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Das ist keine gültige Backup-Datei.", Toast.LENGTH_LONG).show()
        }
    }

    private fun behandlungExport(): JSONObject {
        val o = JSONObject()
        for ((k, v) in getSharedPreferences("quackmed_behandlung", MODE_PRIVATE).all) {
            if (v is String) o.put(k, v) else if (v is Long) o.put(k, v)
        }
        return o
    }

    private fun behandlungImport(o: JSONObject) {
        val ed = getSharedPreferences("quackmed_behandlung", MODE_PRIVATE).edit().clear()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = o.get(k)
            if (v is String) ed.putString(k, v) else if (v is Number) ed.putLong(k, v.toLong())
        }
        ed.apply()
        behandlungScreen.alleZuruecksetzen()
    }

    private fun exportCards() {
        if (allCards.isEmpty()) {
            Toast.makeText(this, "Keine Karten zum Exportieren.", Toast.LENGTH_SHORT).show()
            return
        }
        fun one(s: String): String = s.replace("\n", " ").trim()
        val sb = StringBuilder()
        for (c in allCards) {
            sb.append("KATEGORIE: ").append(one(c.kategorie)).append("\n")
            sb.append("UNTERKATEGORIE: ").append(one(c.subName())).append("\n")
            sb.append("BEGRIFF: ").append(one(c.begriff)).append("\n")
            sb.append("DEFINITION: ").append(one(c.definition)).append("\n")
            sb.append("DIAGNOSE: ").append(one(c.diagnose)).append("\n")
            sb.append("THERAPIE: ").append(one(c.therapie)).append("\n")
            sb.append("WISSENSWERTES: ").append(one(c.wissenswertes)).append("\n")
            sb.append("---\n")
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("QuackMed Karten", sb.toString()))
        Toast.makeText(this, "${allCards.size} Karten in die Zwischenablage kopiert (Importformat).", Toast.LENGTH_LONG).show()
    }

    // ---------------------------------------------------------------
    // Import
    // ---------------------------------------------------------------

    private fun showImportDialog() {
        val input = styledEdit("KATEGORIE: Glaukom\nUNTERKATEGORIE: Therapieformen\nBEGRIFF: ...\nDEFINITION: ...\n---", "", true)
        input.minLines = 10
        input.setHintTextColor(cTextFaint)
        val scroll = ScrollView(this)
        scroll.addView(input)

        showDialog(
            title = "Karten importieren",
            content = scroll,
            positive = "Importieren",
            tall = true,
            onPositive = {
                val text = input.text.toString()
                if (text.isNotBlank()) {
                    parseAndSaveImport(text)
                }
                true
            }
        )
    }

    private fun parseAndSaveImport(text: String) {
        val blocks = text.split("---")
        var added = 0
        var updated = 0
        for (block in blocks) {
            var kat = ""
            var sub = ""
            var beg = ""
            var def = ""
            var diag = ""
            var ther = ""
            var wiss = ""

            for (line in block.trim().lines()) {
                val parts = line.split(":", limit = 2)
                if (parts.size == 2) {
                    val key = parts[0].trim().uppercase()
                    val value = parts[1].trim()
                    when (key) {
                        "KATEGORIE" -> kat = value
                        "UNTERKATEGORIE" -> sub = value
                        "BEGRIFF" -> beg = value
                        "DEFINITION" -> def = value
                        "DIAGNOSE" -> diag = value
                        "THERAPIE" -> ther = value
                        "WISSENSWERTES" -> wiss = value
                    }
                }
            }

            if (kat.isNotBlank() && beg.isNotBlank()) {
                kat = normalizeCategory(kat)
                val normSub = normalizeSub(kat, sub)
                val existing = allCards.find { it.begriff.trim().equals(beg.trim(), ignoreCase = true) && it.kategorie == kat }
                if (existing != null) {
                    existing.definition = def
                    existing.diagnose = diag
                    existing.therapie = ther
                    existing.wissenswertes = wiss
                    if (normSub.isNotBlank()) existing.unterkategorie = normSub
                    updated++
                } else {
                    allCards.add(
                        Flashcard(
                            kategorie = kat,
                            begriff = beg,
                            definition = def,
                            diagnose = diag,
                            therapie = ther,
                            wissenswertes = wiss,
                            unterkategorie = normSub
                        )
                    )
                    added++
                }
            }
        }
        if (added > 0 || updated > 0) {
            saveData()
            Toast.makeText(this, "$added neu, $updated aktualisiert", Toast.LENGTH_LONG).show()
            showCategoryScreen()
        } else {
            Toast.makeText(this, "Format nicht erkannt. Prüfe die Schlüsselwörter.", Toast.LENGTH_LONG).show()
        }
    }
}
