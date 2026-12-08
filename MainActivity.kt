package com.example.augenkarten

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
            setPadding(0, 0, 0, 20)
        }
        mainLayout.addView(title)

        // Buttons-Reihe
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }
        
        val btnRandom = Button(this).apply {
            text = "Zufall (Alle)"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#BB86FC"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { startLearning("ALLE") }
        }
        
        val btnPrompt = Button(this).apply {
            text = "KI-Prompt"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#03DAC5"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showPromptGenerator() }
        }

        btnRow.addView(btnRandom)
        btnRow.addView(btnPrompt)
        
        val lpRow = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpRow.setMargins(0, 0, 0, 30)
        mainLayout.addView(btnRow, lpRow)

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

        // Unterer Bereich: Import & Verwaltung
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }
        
        val btnImport = Button(this).apply {
            text = "Importieren"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#03DAC5"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showImportDialog() }
        }
        
        val btnManage = Button(this).apply {
            text = "Verwalten"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#CF6679"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showManageDialog() }
        }

        bottomRow.addView(btnImport)
        bottomRow.addView(btnManage)
        
        val lpBottom = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpBottom.setMargins(0, 30, 0, 0)
        mainLayout.addView(bottomRow, lpBottom)

        setContentView(mainLayout)
    }

    // --- UI: PROMPT GENERATOR ---

    private fun showPromptGenerator() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 30, 30, 30)
        }

        val inputTopic = EditText(this).apply {
            hint = "Thema (z.B. Glaukom, Netzhaut, Optik)"
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
        }
        val inputCount = EditText(this).apply {
            hint = "Anzahl (z.B. 10)"
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        layout.addView(TextView(this).apply { text = "Thema:"; setTextColor(Color.BLACK) })
        layout.addView(inputTopic)
        layout.addView(TextView(this).apply { text = "\nAnzahl:"; setTextColor(Color.BLACK) })
        layout.addView(inputCount)

        AlertDialog.Builder(this)
            .setTitle("KI-Prompt kopieren")
            .setView(layout)
            .setPositiveButton("Kopieren") { _, _ ->
                val topic = inputTopic.text.toString().ifBlank { "Augenheilkunde" }
                val count = inputCount.text.toString().ifBlank { "10" }
                copyPromptToClipboard(topic, count)
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun copyPromptToClipboard(topic: String, count: String) {
        val promptText = """
Rolle: Du bist ein erfahrener Ophthalmologe und Prüfer für die deutsche Facharztprüfung Augenheilkunde. Deine Aufgabe ist es, hochwertige, prüfungsrelevante Lernkarten zu erstellen.

Kontext: Ich lerne für die deutsche Facharztprüfung. Meine App importiert Textblöcke im unten stehenden Format. Bitte liefere die Karten im exakten Format, damit der Import fehlerfrei funktioniert.

Format (strikt einhalten):
KATEGORIE: $topic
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
6. Kartenanzahl: $count Karten zum Thema $topic.
7. Keine Duplikate: Ich habe bereits Karten zu diesem Thema. Bitte erstelle nur neue, bisher unbekannte Karten.

Ausgabe: Antworte ausschließlich mit dem Codeblock der Karten. Keine Einleitung, keine Erklärung, keine Formatierung mit Markdown-Codeblöcken (```), damit ich direkt kopieren kann.
        """.trimIndent()

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("KI-Prompt", promptText)
        clipboard.setPrimaryClip(clip)

        Toast.makeText(this, "Prompt in Zwischenablage kopiert!\nFüge ihn jetzt im Chat ein.", Toast.LENGTH_LONG).show()
    }

    // --- UI: VERWALTEN (LÖSCHEN) ---

    private fun showManageDialog() {
        val categories = allCards.map { it.kategorie }.distinct().sorted()
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Kategorie verwalten / löschen")
        
        val items = categories.map { cat ->
            val count = allCards.count { it.kategorie == cat }
            "$cat ($count Karten)"
        }.toTypedArray()

        builder.setItems(items) { _, which ->
            val selectedCat = categories[which]
            AlertDialog.Builder(this)
                .setTitle("Löschen bestätigen")
                .setMessage("Möchtest du wirklich ALLE Karten der Kategorie '$selectedCat' löschen? Das kann nicht rückgängig gemacht werden.")
                .setPositiveButton("Ja, löschen") { _, _ ->
                    allCards.removeAll { it.kategorie == selectedCat }
                    saveData()
                    Toast.makeText(this, "Kategorie '$selectedCat' gelöscht.", Toast.LENGTH_SHORT).show()
                    showCategoryScreen()
                }
                .setNegativeButton("Abbrechen", null)
                .show()
        }
        builder.setNegativeButton("Schließen", null)
        builder.show()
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
        var added = 0
        var updated = 0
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
                    updated++
                } else {
                    allCards.add(Flashcard(kat, beg, def, diag, ther, wiss))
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
