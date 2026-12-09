package com.example.augenkarten

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.InputType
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
    var unterkategorie: String = ""
)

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
    private var swipeEnabled = false
    private var gestureDetector: GestureDetector? = null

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
    private val cSurface = Color.parseColor("#131C2E")
    private val cSurface2 = Color.parseColor("#1B2740")
    private val cStroke = Color.parseColor("#26365A")
    private val cPrimary = Color.parseColor("#3D8BFF")
    private val cPrimaryDark = Color.parseColor("#2563D9")
    private val cPrimaryLight = Color.parseColor("#7DB5FF")
    private val cText = Color.parseColor("#E8EEF9")
    private val cTextSoft = Color.parseColor("#CBD6EA")
    private val cTextDim = Color.parseColor("#9FB0CC")
    private val cTextFaint = Color.parseColor("#6B7C99")
    private val cGreen = Color.parseColor("#2FA36B")
    private val cRed = Color.parseColor("#E0525F")
    private val cRedSoftBg = Color.parseColor("#2E1A26")

    private val kPrimary = 0
    private val kSecondary = 1
    private val kSuccess = 2
    private val kDanger = 3
    private val kDangerSoft = 4
    private val kGhost = 5
    private val kGhostRed = 6

    private val mp = ViewGroup.LayoutParams.MATCH_PARENT
    private val wc = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadData()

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
            else -> super.onBackPressed()
        }
    }

    // ---------------------------------------------------------------
    // Hilfsfunktionen
    // ---------------------------------------------------------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    // w und h in Pixel (oder MATCH/WRAP), Abstände in dp
    private fun lp(w: Int, h: Int, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, weight)
        p.setMargins(dp(l), dp(t), dp(r), dp(b))
        return p
    }

    private fun rounded(fill: Int, radiusDp: Int, strokeColor: Int = Color.TRANSPARENT, strokeDp: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radiusDp).toFloat()
        d.setColor(fill)
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor)
        return d
    }

    private fun ripple(base: Drawable, radiusDp: Int): Drawable {
        val mask = rounded(Color.WHITE, radiusDp)
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#30FFFFFF")), base, mask)
    }

    private fun makeButton(label: String, kind: Int, small: Boolean = false, onClick: () -> Unit): TextView {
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

    private fun newRoot(): LinearLayout {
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

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.setTypeface(null, Typeface.BOLD)
        return tv
    }

    private fun listRow(title: String, subtitle: String, dim: Boolean, onClick: () -> Unit): LinearLayout {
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
        val sub = label(subtitle, 13f, cTextDim)
        sub.setPadding(0, dp(3), 0, 0)
        col.addView(sub)
        row.addView(col, LinearLayout.LayoutParams(0, wc, 1f))

        row.addView(label("›", 26f, cPrimaryLight))
        row.setOnClickListener { onClick() }
        return row
    }

    private fun Flashcard.subName(): String = if (unterkategorie.isBlank()) "Allgemein" else unterkategorie

    private fun subsFor(cat: String): List<String> {
        val used = allCards.filter { it.kategorie == cat }.map { it.subName() }.distinct()
        val extra = used.filter { it !in standardSubs }.sorted()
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
            unterkategorie = obj.optString("unterkategorie", "")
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
            jsonArray.put(obj)
        }
        File(filesDir, fileName).writeText(jsonArray.toString())
    }

    // ---------------------------------------------------------------
    // Dialog-Baukasten (dunkel, abgerundet)
    // ---------------------------------------------------------------

    private fun showDialog(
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

    private fun messageView(text: String): TextView {
        val tv = label(text, 15f, cTextSoft)
        tv.setLineSpacing(dp(2).toFloat(), 1f)
        return tv
    }

    private fun styledEdit(hint: String, value: String, multiline: Boolean): EditText {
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

    private fun showCategoryScreen() {
        screen = 0
        swipeEnabled = false
        val root = newRoot()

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
        root.addView(header, lp(mp, wc, 0f, 0, 0, 0, 18))

        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        row1.addView(makeButton("Zufall (Alle)", kPrimary) { startLearning("ALLE", null) }, lp(0, wc, 1f, 0, 0, 6, 0))
        row1.addView(makeButton("KI-Prompt", kSecondary) { showPromptGenerator() }, lp(0, wc, 1f, 6, 0, 0, 0))
        root.addView(row1, lp(mp, wc, 0f, 0, 0, 0, 16))

        val categories = allCards.map { it.kategorie }.distinct().sorted()
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        scroll.addView(list)

        if (categories.isEmpty()) {
            list.addView(messageView("Noch keine Karten vorhanden. Importiere Karten oder erstelle mit dem KI-Prompt neue."))
        }
        for (cat in categories) {
            val cards = allCards.filter { it.kategorie == cat }
            val known = cards.count { it.gewusst }
            list.addView(
                listRow(cat, "${cards.size} Karten · $known gewusst", false) { showSubScreen(cat) },
                lp(mp, wc, 0f, 0, 0, 0, 10)
            )
        }
        root.addView(scroll, lp(mp, 0, 1f))

        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.addView(makeButton("Importieren", kSecondary) { showImportDialog() }, lp(0, wc, 1f, 0, 0, 5, 0))
        bottom.addView(makeButton("Export", kSecondary) { exportCards() }, lp(0, wc, 1f, 5, 0, 5, 0))
        bottom.addView(makeButton("Verwalten", kDangerSoft) { showManageDialog() }, lp(0, wc, 1f, 5, 0, 0, 0))
        root.addView(bottom, lp(mp, wc, 0f, 0, 12, 0, 0))

        setContentView(root)
    }

    // ---------------------------------------------------------------
    // Unterkategorien einer Kategorie
    // ---------------------------------------------------------------

    private fun showSubScreen(cat: String) {
        screen = 1
        swipeEnabled = false
        val root = newRoot()

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.addView(makeButton("‹ Menü", kGhost, true) { showCategoryScreen() })
        root.addView(top, lp(mp, wc, 0f, 0, 0, 0, 6))

        root.addView(label(cat, 28f, cText, true))
        val subHint = label("Wähle eine Unterkategorie", 13f, cTextDim)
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
                listRow(s, subtitle, n == 0) {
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
        currentDeck = allCards.filter {
            (category == "ALLE" || it.kategorie == category) && (sub == null || it.subName() == sub)
        }.shuffled().toMutableList()

        if (currentDeck.isEmpty()) {
            Toast.makeText(this, "Keine Karten vorhanden.", Toast.LENGTH_SHORT).show()
            return
        }
        currentIndex = 0
        showLearningScreen(0, false)
    }

    private fun leaveLearning() {
        if (learnCat == "ALLE" || allCards.none { it.kategorie == learnCat }) {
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
        topBar.addView(makeButton("Bearbeiten", kGhost, true) { showEditDialog(card) })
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
        backContent.addView(label("${card.kategorie}  ›  ${card.subName()}", 12f, cPrimaryLight, true))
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
                startLearning(learnCat, learnSub)
                true
            }
        )
    }

    // ---------------------------------------------------------------
    // Karte bearbeiten / löschen
    // ---------------------------------------------------------------

    private fun showEditDialog(card: Flashcard) {
        val form = LinearLayout(this)
        form.orientation = LinearLayout.VERTICAL
        val fKat = addField(form, "Kategorie", card.kategorie, false)
        val fSub = addField(form, "Unterkategorie", card.unterkategorie, false, "z.B. Therapieformen")
        val fBeg = addField(form, "Begriff (Vorderseite)", card.begriff, false)
        val fDef = addField(form, "Definition", card.definition, true)
        val fDia = addField(form, "Diagnosekriterien", card.diagnose, true)
        val fThe = addField(form, "Therapie", card.therapie, true)
        val fWis = addField(form, "Wissenswertes", card.wissenswertes, true)
        val scroll = ScrollView(this)
        scroll.addView(form)

        showDialog(
            title = "Karte bearbeiten",
            content = scroll,
            positive = "Speichern",
            tall = true,
            onPositive = {
                val kat = fKat.text.toString().trim()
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
                    saveData()
                    showLearningScreen(0, true)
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
        val inputTopic = addField(form, "Thema / Kategorie", "", false, "z.B. Glaukom, Netzhaut, Optik")
        val inputSub = addField(form, "Unterkategorie (optional)", "", false, "leer = KI wählt, z.B. Einteilungen & Klassifikationen")
        val inputCount = addField(form, "Anzahl", "", false, "10")
        inputCount.inputType = InputType.TYPE_CLASS_NUMBER
        val scroll = ScrollView(this)
        scroll.addView(form)

        showDialog(
            title = "KI-Prompt kopieren",
            content = scroll,
            positive = "Kopieren",
            tall = true,
            onPositive = {
                val topic = inputTopic.text.toString().trim().ifBlank { "Augenheilkunde" }
                val sub = inputSub.text.toString().trim()
                val count = inputCount.text.toString().trim().ifBlank { "10" }
                copyPromptToClipboard(topic, sub, count)
                true
            }
        )
    }

    private fun copyPromptToClipboard(topic: String, sub: String, count: String) {
        val subList = standardSubs.joinToString(" | ")
        val subFormat = if (sub.isBlank()) "[genau eine aus: $subList]" else sub
        val subRule = if (sub.isBlank()) {
            "8. Unterkategorie: Ordne jede Karte genau einer Unterkategorie zu und schreibe sie exakt so wie oben angegeben. Einteilungen und Klassifikationen (z.B. nach Shaffer, van Herick) gehören in \"Einteilungen & Klassifikationen\", Behandlungsverfahren in \"Therapieformen\", Untersuchungsmethoden in \"Diagnostik\"."
        } else {
            "8. Unterkategorie: Alle Karten gehören in die Unterkategorie \"$sub\". Schreibe sie exakt so."
        }
        val countLine = if (sub.isBlank()) "$count Karten zum Thema $topic." else "$count Karten zum Thema $topic, Unterkategorie $sub."

        val promptText = """
Rolle: Du bist ein erfahrener Ophthalmologe und Prüfer für die deutsche Facharztprüfung Augenheilkunde. Deine Aufgabe ist es, hochwertige, prüfungsrelevante Lernkarten zu erstellen.

Kontext: Ich lerne für die deutsche Facharztprüfung. Meine App importiert Textblöcke im unten stehenden Format. Bitte liefere die Karten im exakten Format, damit der Import fehlerfrei funktioniert.

Format (strikt einhalten):
KATEGORIE: $topic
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
6. Kartenanzahl: $countLine
7. Keine Duplikate: Ich habe bereits Karten zu diesem Thema. Bitte erstelle nur neue, bisher unbekannte Karten.
$subRule

Ausgabe: Antworte ausschließlich mit dem Codeblock der Karten. Keine Einleitung, keine Erklärung, keine Formatierung mit Markdown-Codeblöcken (```), damit ich direkt kopieren kann.
        """.trimIndent()

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("KI-Prompt", promptText))
        Toast.makeText(this, "Prompt in Zwischenablage kopiert!\nFüge ihn jetzt im Chat ein.", Toast.LENGTH_LONG).show()
    }

    // ---------------------------------------------------------------
    // Verwalten (Löschen) und Export
    // ---------------------------------------------------------------

    private fun showManageDialog() {
        val categories = allCards.map { it.kategorie }.distinct().sorted()
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        var manageDialog: Dialog? = null

        if (categories.isEmpty()) {
            container.addView(messageView("Keine Karten vorhanden."))
        } else {
            container.addView(messageView("Tippe auf einen Eintrag, um ihn zu löschen:"), lp(mp, wc, 0f, 0, 0, 0, 10))
        }
        for (cat in categories) {
            val catCards = allCards.filter { it.kategorie == cat }
            container.addView(
                makeButton("$cat · alle ${catCards.size} Karten", kDangerSoft) {
                    manageDialog?.dismiss()
                    confirmDeleteGroup(cat, null)
                },
                lp(mp, wc, 0f, 0, 6, 0, 4)
            )
            for (s in catCards.map { it.subName() }.distinct().sorted()) {
                val n = catCards.count { it.subName() == s }
                container.addView(
                    makeButton("› $s ($n)", kGhostRed, true) {
                        manageDialog?.dismiss()
                        confirmDeleteGroup(cat, s)
                    },
                    lp(mp, wc, 0f, 16, 0, 0, 2)
                )
            }
        }
        val scroll = ScrollView(this)
        scroll.addView(container)

        manageDialog = showDialog(
            title = "Karten löschen",
            content = scroll,
            negative = "Schließen",
            tall = true
        )
    }

    private fun confirmDeleteGroup(cat: String, sub: String?) {
        val what = if (sub == null) "ALLE Karten der Kategorie „$cat“" else "alle Karten der Unterkategorie „$sub“ in „$cat“"
        showDialog(
            title = "Löschen bestätigen",
            content = messageView("Möchtest du wirklich $what löschen? Das kann nicht rückgängig gemacht werden."),
            positive = "Ja, löschen",
            positiveDanger = true,
            onPositive = {
                allCards.removeAll { it.kategorie == cat && (sub == null || it.subName() == sub) }
                saveData()
                Toast.makeText(this, "Gelöscht.", Toast.LENGTH_SHORT).show()
                showCategoryScreen()
                true
            }
        )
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
                val normSub = normalizeSub(kat, sub)
                val existing = allCards.find { it.begriff == beg && it.kategorie == kat }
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
