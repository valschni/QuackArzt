package com.example.augenkarten

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Flashcard(
    var kategorie: String = "",
    var begriff: String = "",
    var definition: String = "",
    var diagnose: String = "",
    var therapie: String = "",
    var wissenswertes: String = "",
    var gewusst: Boolean = false,
    var nichtGewusst: Boolean = false
)

class MainActivity : AppCompatActivity() {

    private val fileName = "augenkarten_data.json"
    private var allCards = mutableListOf<Flashcard>()
    private var currentDeck = mutableListOf<Flashcard>()
    private var currentIndex = 0
    private var isFront = true

    private lateinit var mainLayout: LinearLayout
    private lateinit var learningLayout: LinearLayout
    private lateinit var cardFrontView: LinearLayout
    private lateinit var cardBackView: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadData()
        showCategoryScreen()
    }

    // --- DATEN LADEN / SPEICHERN ---

    private fun loadData() {
        val file = File(filesDir, fileName)
        if (file.exists()) {
            try {
                val jsonStr = file.readText()
                val jsonArray = JSONArray(jsonStr)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    allCards.add(
                        Flashcard(
                            obj.getString("kategorie"),
                            obj.getString("begriff"),
                            obj.getString("definition"),
                            obj.getString("diagnose"),
                            obj.getString("therapie"),
                            obj.getString("wissenswertes"),
                            obj.optBoolean("gewusst", false),
                            obj.optBoolean("nichtGewusst", false)
                        )
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
                loadDefaultData()
            }
        } else {
            loadDefaultData()
        }
    }

    private fun loadDefaultData() {
        try {
            // Liest die mitgelieferte cards.json aus dem assets-Ordner (bzw. Root beim Build)
            val jsonStr = assets.open("cards.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                allCards.add(
                    Flashcard(
                        obj.getString("kategorie"),
                        obj.getString("begriff"),
                        obj.getString("definition"),
                        obj.getString("diagnose"),
                        obj.getString("therapie"),
                        obj.getString("wissenswertes")
                    )
                )
            }
            saveData() // Direkt in den internen Speicher kopieren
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

    // --- UI: STARTBILDSCHIRM (KATEGORIEN) ---

    private fun showCategoryScreen() {
        mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(40, 40, 40, 40)
        }

        val title = TextView(this).apply {
            text = "Kanski Lernkarten"
            setTextColor(Color.WHITE)
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }
        mainLayout.addView(title)

        // Zufallsmodus Button ganz oben
        val btnRandom = Button(this).apply {
            text = "Zufallsmodus (Alle Karten)"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#BB86FC"))
            textSize = 16f
            setOnClickListener { startLearning("ALLE") }
        }
        val lpRandom = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpRandom.setMargins(0, 0, 0, 40)
        mainLayout.addView(btnRandom, lpRandom)

        val categories = allCards.map { it.kategorie }.distinct().sorted()
        val scrollView = ScrollView(this)
        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scrollView.addView(listContainer)

        for (cat in categories) {
            val count = allCards.count { it.kategorie == cat }
            val btn = Button(this).apply {
                text = "$cat ($count)"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1E1E1E"))
                setPadding(30, 40, 30, 40)
                textSize = 16f
                setOnClickListener { startLearning(cat) }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, 15)
            listContainer.addView(btn, lp)
        }
        mainLayout.addView(scrollView)

        val btnImport = Button(this).apply {
            text = "Neue Karten importieren"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#03DAC5"))
            setOnClickListener { showImportDialog() }
        }
        val lpImport = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpImport.setMargins(0, 30, 0, 0)
        mainLayout.addView(btnImport, lpImport)

        setContentView(mainLayout)
    }

    // --- UI: LERNMODUS ---

    private fun startLearning(category: String) {
        currentDeck = if (category == "ALLE") {
            allCards.shuffled().toMutableList()
        } else {
            allCards.filter { it.kategorie == category }.shuffled().toMutableList()
        }

        if (currentDeck.isEmpty()) {
            Toast.makeText(this, "Keine Karten vorhanden.", Toast.LENGTH_SHORT).show()
            return
        }

        currentIndex = 0
        isFront = true
        showLearningScreen()
    }

    private fun showLearningScreen() {
        learningLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(40, 40, 40, 40)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        
        val btnBack = Button(this).apply {
            text = "Zurück"
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.LTGRAY)
            setOnClickListener { showCategoryScreen() }
        }
        topBar.addView(btnBack)
        
        val progress = TextView(this).apply {
            text = "${currentIndex + 1} / ${currentDeck.size}"
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(progress)
        learningLayout.addView(topBar)

        val cardContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(0, 20, 0, 20)
        }

        val currentCard = currentDeck[currentIndex]

        // VORDERSEITE
        cardFrontView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
        }
        val tvKat = TextView(this).apply { text = currentCard.kategorie; setTextColor(Color.parseColor("#BB86FC")); textSize = 14f }
        val tvBegriff = TextView(this).apply { text = currentCard.begriff; setTextColor(Color.WHITE); textSize = 28f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 20, 0, 20) }
        val tvHint = TextView(this).apply { text = "Tippen für Auflösung"; setTextColor(Color.GRAY); textSize = 12f }
        cardFrontView.addView(tvKat)
        cardFrontView.addView(tvBegriff)
        cardFrontView.addView(tvHint)

        // RÜCKSEITE
        cardBackView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(40, 40, 40, 40)
            visibility = View.GONE
        }
        val scrollBack = ScrollView(this)
        val backContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        
        fun addSection(title: String, content: String) {
            if (content.isNotBlank()) {
                val tvTitle = TextView(this).apply { text = title; setTextColor(Color.parseColor("#03DAC5")); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, 20, 0, 5) }
                val tvContent = TextView(this).apply { text = content; setTextColor(Color.LTGRAY); textSize = 16f }
                backContent.addView(tvTitle)
                backContent.addView(tvContent)
            }
        }

        addSection("Definition", currentCard.definition)
        addSection("Diagnosekriterien", currentCard.diagnose)
        addSection("Therapie", currentCard.therapie)
        addSection("Wissenswertes", currentCard.wissenswertes)

        scrollBack.addView(backContent)
        cardBackView.addView(scrollBack)

        cardContainer.addView(cardFrontView)
        cardContainer.addView(cardBackView)
        learningLayout.addView(cardContainer)

        // BOTTOM BUTTONS (Gewusst / Nicht gewusst)
        val bottomLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }

        val btnNichtGewusst = Button(this).apply {
            text = "Nicht gewusst"
            setBackgroundColor(Color.parseColor("#CF6679"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { 
                currentCard.nichtGewusst = true
                currentCard.gewusst = false
                nextCard() 
            }
        }
        val btnGewusst = Button(this).apply {
            text = "Gewusst"
            setBackgroundColor(Color.parseColor("#03DAC5"))
            setTextColor(Color.BLACK)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { 
                currentCard.gewusst = true
                currentCard.nichtGewusst = false
                nextCard() 
            }
        }
        bottomLayout.addView(btnNichtGewusst)
        bottomLayout.addView(btnGewusst)
        learningLayout.addView(bottomLayout)

        cardFrontView.setOnClickListener {
            isFront = false
            cardFrontView.visibility = View.GONE
            cardBackView.visibility = View.VISIBLE
            bottomLayout.visibility = View.VISIBLE
        }

        setContentView(learningLayout)
    }

    private fun nextCard() {
        saveData()
        if (currentIndex < currentDeck.size - 1) {
            currentIndex++
            isFront = true
            showLearningScreen()
        } else {
            AlertDialog.Builder(this)
                .setTitle("Durchgang beendet")
                .setMessage("Du hast alle Karten dieser Kategorie durchgesehen.")
                .setPositiveButton("Zurück zum Menü") { _, _ -> showCategoryScreen() }
                .show()
        }
    }

    // --- UI: IMPORT MODAL ---

    private fun showImportDialog() {
        val input = EditText(this).apply {
            hint = "KATEGORIE: Glaukom\nBEGRIFF: POWG\nDEFINITION: ...\n---"
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 10
            setPadding(20, 20, 20, 20)
        }
        
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 30, 30, 30)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle("Karten importieren")
            .setView(layout)
            .setPositiveButton("Importieren") { _, _ ->
                val text = input.text.toString()
                if (text.isNotBlank()) {
                    parseAndSaveImport(text)
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun parseAndSaveImport(text: String) {
        val blocks = text.split("---")
        var count = 0
        for (block in blocks) {
            val lines = block.trim().lines()
            var kat = ""
            var beg = ""
            var def = ""
            var diag = ""
            var ther = ""
            var wiss = ""

            for (line in lines) {
                val parts = line.split(":", limit = 2)
                if (parts.size == 2) {
                    val key = parts[0].trim().uppercase()
                    val value = parts[1].trim()
                    when (key) {
                        "KATEGORIE" -> kat = value
                        "BEGRIFF" -> beg = value
                        "DEFINITION" -> def = value
                        "DIAGNOSE" -> diag = value
                        "THERAPIE" -> ther = value
                        "WISSENSWERTES" -> wiss = value
                    }
                }
            }

            if (kat.isNotBlank() && beg.isNotBlank()) {
                val existing = allCards.find { it.begriff == beg && it.kategorie == kat }
                if (existing != null) {
                    existing.definition = def
                    existing.diagnose = diag
                    existing.therapie = ther
                    existing.wissenswertes = wiss
                } else {
                    allCards.add(Flashcard(kat, beg, def, diag, ther, wiss))
                }
                count++
            }
        }
        if (count > 0) {
            saveData()
            Toast.makeText(this, "$count Karten importiert/aktualisiert!", Toast.LENGTH_LONG).show()
            showCategoryScreen()
        } else {
            Toast.makeText(this, "Format nicht erkannt. Prüfe die Schlüsselwörter.", Toast.LENGTH_LONG).show()
        }
    }
}
