package com.example.augenkarten

// Weitere Therapiebäume (Bereich "Behandlung"): Neuroophthalmologie, Strabologie & Kinder, Orbita & Schilddrüse,
// Trauma & Notfälle, Oberfläche & Hornhaut (Ergänzung).
// Alle Inhalte stehen NUR in dieser Datei. Datengrundlage wie in BehandlungRetina.kt: gängiges Fachwissen
// (Kanski, AAO PPP, EUGOGO 2021, DOG/BVA-Empfehlungen), nicht einzeln gegen den aktuellen Leitlinienwortlaut geprüft.
object BehandlungWeitere {

    private const val LB = "Übersichtswissen nach gängigen Lehrbüchern/Leitlinien (Kanski, AAO PPP, DOG-Empfehlungen); " +
        "nicht einzeln gegen den aktuellen Leitlinienwortlaut geprüft – vor Anwendung abgleichen."
    private const val BL = BehandlungDaten.BL
    private const val SULF = BehandlungDaten.SULF
    private const val FQ = BehandlungDaten.FQ

    private fun frage(f: String, vararg w: Pair<String, Knoten>): Knoten =
        Knoten(f, w.map { Wahl(it.first, it.second) })

    private fun ende(x: Ergebnis): Knoten = Knoten(x.diagnose, emptyList(), x)

    val baeume: List<Baum> by lazy { listOf(neuro(), strabo(), orbita(), trauma(), oberflaeche()) }

    // ---------------------------------------------------------------
    // Wiederverwendete Medikamente
    // ---------------------------------------------------------------

    private fun predni(dosis: String, kg: Double, max: Double) = Med(
        "Prednisolon p.o. (morgens)", dosis,
        kgMg = kg, gaben = 1, maxTag = max,
        schwanger = "Prednisolon ist in der Schwangerschaft anwendbar (niedrigste wirksame Dosis), Rücksprache Gynäkologie.",
        diabetes = "BZ-Kontrollen engmaschig, Antidiabetika/Insulin anpassen.",
        kind = "Kinder: Wachstums-/Cushing-Risiko – möglichst kurz, Rücksprache Pädiatrie."
    )

    private fun mpPuls(dosis: String) = Med(
        "Methylprednisolon i.v.", dosis,
        diabetes = "BZ-Profil engmaschig, Insulinschema anpassen.",
        schwanger = "Nur bei Visusbedrohung, Rücksprache Gynäkologie."
    )

    private val ppi = Med("Pantoprazol 40 mg p.o.", "1-0-0 (Magenschutz unter systemischem Kortison, Praxisstandard).")

    private fun acetazolamid(dosis: String) = Med(
        "Acetazolamid (Diamox/Glaupax)", dosis,
        schwanger = "!Acetazolamid systemisch in der Schwangerschaft (v. a. 1. Trimester)/Stillzeit meiden → Rücksprache Gynäkologie/Neurologie.",
        allergie = mapOf(SULF to "!Acetazolamid: Sulfonamidallergie → Alternative Topiramat (Rücksprache Neurologie)."),
        niere = "!Acetazolamid bei Niereninsuffizienz vermeiden (Azidose, Kalium) → Rücksprache Nephrologie."
    )

    // ---------------------------------------------------------------
    // Neuroophthalmologie
    // ---------------------------------------------------------------

    private fun neuro(): Baum {
        val okulomotorius = ende(
            Ergebnis(
                diagnose = "Okulomotoriusparese",
                massnahmen = listOf(
                    "Pupille beteiligt (Mydriasis, Lichtreaktion träge), ± Kopfschmerz, plötzlich: Aneurysma der A. communicans posterior bis zum Beweis des Gegenteils → sofort CT-/MR-Angiographie, Neurochirurgie.",
                    "Pupille verschont (Ptosis, Doppelbilder, Augenbewegung): meist mikrovaskulär (Diabetes, Hypertonie, Hyperlipidämie); Blutdruck, Zucker, Fette; BSG/CRP ab 50 Jahren (Riesenzellarteriitis).",
                    "Bildgebung bei < 50 Jahren, atypischem Verlauf, zusätzlichen Hirnnerven oder fehlender Besserung nach 3 Monaten.",
                    "Symptomatisch: Okklusion eines Auges oder Prismen; Strabismus-OP erst nach Stabilisierung (ca. 6 Monate)."
                ),
                kontrolle = "Wiedervorstellung nach 1–2 Wochen, dann monatlich bis 3 Monate.",
                warnung = "Pupillenbeteiligte Okulomotoriusparese ist ein Notfall (Aneurysma).",
                quelle = LB
            )
        )
        val trochlearis = ende(
            Ergebnis(
                diagnose = "Trochlearisparese (M. obliquus superior)",
                massnahmen = listOf(
                    "Typisch: vertikale/torsionale Doppelbilder (v. a. beim Lesen, Treppenabstieg), Kopfneigung zur Gegenseite. Parks-3-Stufen-Test (siehe Wissen).",
                    "Ursachen: Trauma, mikrovaskulär, angeboren (dekompensiert), selten Tumor.",
                    "Therapie: Prismen, ggf. Okklusion; bei Persistenz > 6 Monate Strabismus-OP (z. B. Harada-Ito, Obliquus-inferior-Abschwächung)."
                ),
                kontrolle = "Nach 4–6 Wochen mit Orthoptik, dann nach 3–6 Monaten.",
                quelle = LB
            )
        )
        val abduzens = ende(
            Ergebnis(
                diagnose = "Abduzensparese",
                massnahmen = listOf(
                    "Typisch: horizontale Doppelbilder, Esotropie im Fernblick > Nähe, Abduktionsdefizit.",
                    "Beidseitig oder mit Papillenödem: Hirndruck/Tumor, Idiopathische intrakranielle Hypertension → Neurologie, MRT/MRV; Mastoiditis (Gradenigo) bei Otitis.",
                    "Kinder: postviral häufig, aber MRT bei Persistenz; Erwachsene vaskulär, BSG/CRP ab 50 Jahren.",
                    "Therapie: Prismen, Botulinumtoxin A in den M. rectus medialis (z. B. 2,5 IE, nach Erfahrung/Zentrum) bei längerer Parese, Strabismus-OP nach 6–12 Monaten."
                ),
                kontrolle = "Wiedervorstellung nach 4 Wochen, bei fehlender Besserung nach 3 Monaten Bildgebung.",
                quelle = LB
            )
        )
        val mg = ende(
            Ergebnis(
                diagnose = "Okuläre Myasthenia gravis",
                meds = listOf(
                    Med(
                        "Pyridostigmin p.o. (Mestinon)", "Start 30 mg 3×/d, nach Wirkung bis 60 mg 3–4×/d steigern (Neurologie).",
                        asthmaHerz = "Pyridostigmin: Vorsicht bei Asthma, Bradykardie, AV-Block (cholinerg) – Neurologie/Kardiologie.",
                        niere = "Bei Niereninsuffizienz Dosis reduzieren (Fachinformation)."
                    ),
                    predni("Bei Persistenz/Generalisierungsrisiko niedrig dosiert (z. B. 0,5 mg/kg KG), Dosis durch Neurologie.", 0.5, 60.0),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: wechselnde Ptosis und Doppelbilder, Ermüdbarkeit (Blick nach oben 30–60 s), Cogan-Lidzucken; Eis-Test (2 Minuten, Ptosis-Besserung).",
                    "Diagnostik: Antikörper (Acetylcholinrezeptor, MuSK, LRP4), Repetitive Nervenstimulation/Einzelfaser-EMG, CT/MRT Thorax (Thymom).",
                    "Neurologie einbinden; ca. 50–80 % der okulären Formen generalisieren innerhalb von 2 Jahren (Kortison kann das senken).",
                    "Vorsicht bei Augenmedikamenten: Betablocker-Augentropfen (z. B. Timolol), Fluorchinolone und Aminoglykoside können eine Myasthenie verschlechtern; Botulinumtoxin meiden."
                ),
                kontrolle = "Nach 2–4 Wochen mit Neurologie.",
                quelle = LB
            )
        )
        val ino = ende(
            Ergebnis(
                diagnose = "Internukleäre Ophthalmoplegie (INO)",
                massnahmen = listOf(
                    "Typisch: verzögerte oder fehlende Adduktion eines Auges, abduzierendes Auge mit Nystagmus, Konvergenz erhalten.",
                    "Junge Patienten: Multiple Sklerose (häufig beidseitig); ältere: Hirnstamminfarkt (einseitig) – MRT Hirnstamm, Neurologie.",
                    "Symptomatisch: Prismen, Okklusion."
                ),
                kontrolle = "Mit Neurologie nach Befund.",
                quelle = LB
            )
        )
        val horner = ende(
            Ergebnis(
                diagnose = "Horner-Syndrom (Ptosis, Miosis, Anhidrose)",
                meds = listOf(
                    Med("Apraclonidin 0,5 % AT (Pharmakotest)", "1 Tr. je Auge, Kontrolle nach 30–60 Minuten: Pupillenerweiterung des Horner-Auges (Umkehr der Anisokorie) spricht für Horner.", kind = "Kinder < 1 Jahr: Vorsicht (ZNS-Depression).")
                ),
                massnahmen = listOf(
                    "Plötzlich + Hals-/Kopf-/Gesichtsschmerz: Dissektion der A. carotis → sofort MRT/MRA (CTA) Kopf-Hals, Neurologie/Stroke Unit.",
                    "Kinder: Neuroblastom ausschließen (MRT, Urin-Katecholamine); Erwachsene: Pancoast-Tumor (CT/MRT Thorax-Apex), Schilddrüse, Trauma.",
                    "Lokalisation (1.–3. Neuron): Hydroxyamphetamin-Test (nicht überall verfügbar) oder Bildgebung; kongenital Heterochromie.",
                    "Therapie: Ursachenbehandlung; Ptosis ggf. operativ."
                ),
                kontrolle = "Abklärung innerhalb von Tagen (Dissektion: sofort).",
                warnung = "Horner mit akutem Hals-/Kopfschmerz: Notfall (Carotisdissektion).",
                quelle = LB
            )
        )
        val adie = ende(
            Ergebnis(
                diagnose = "Adie-Pupille (tonische Pupille)",
                meds = listOf(
                    Med("Pilocarpin 0,1 % AT (Pharmakotest/Naharbeit)", "1 Tr.: tonische Pupille verengt sich deutlich (Denervationsüberempfindlichkeit); zur Lesehilfe ggf. 0,125 % am Abend.", asthmaHerz = "Pilocarpin bei Asthma/COPD vorsichtig (Bronchokonstriktion).")
                ),
                massnahmen = listOf(
                    "Typisch: einseitig, mittelweit, Lichtreaktion fehlt, träge Konvergenzreaktion, Sektorlähmung der Iris; oft junge Frauen; abgeschwächte Sehnenreflexe (Holmes-Adie).",
                    "Differentialdiagnose: Argyll-Robertson (Lues-Serologie), Okulomotorius, pharmakologisch (Atropin-ähnliche Substanzen).",
                    "Keine Therapie nötig; Blendschutz, bei Akkommodationsstörung Lesehilfe."
                ),
                kontrolle = "Bei klarer Diagnose nur nach Bedarf.",
                quelle = LB
            )
        )
        val iih = ende(
            Ergebnis(
                diagnose = "Idiopathische intrakranielle Hypertension (IIH, Pseudotumor cerebri)",
                meds = listOf(
                    acetazolamid("Start 500 mg 2×/d, Steigerung nach Verträglichkeit und Papillenstatus bis max. 4 g/d (Gewichtsreduktion parallel, IIHTT-Schema); Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Typisch: übergewichtige Frau im gebärfähigen Alter, Kopfschmerz, transiente Sehstörungen, pulssynchroner Tinnitus, Papillenödem (Frisén-Grad), Abduzensparese.",
                    "Diagnostik: MRT/MRV vor Lumbalpunktion (Raumforderung, Sinusvenenthrombose ausschließen), Lumbalpunktion mit Eröffnungsdruck > 25 cm H2O, normale Zusammensetzung; Gesichtsfeld, OCT (RNFL).",
                    "Gewichtsreduktion (5–10 %), Medikamente prüfen (Tetrazykline, Vitamin A, Retinoide, Lithium, Steroide-Absetzen).",
                    "Drohender Visusverlust: Optikusscheidenfensterung oder Shunt/Venenstent (Neurochirurgie/Neuroradiologie) – nicht abwarten.",
                    "Schwangerschaft: Acetazolamid nur streng indiziert; Topiramat als Alternative (Neurologie)."
                ),
                kontrolle = "Alle 2–4 Wochen (Visus, Gesichtsfeld, Papille) bis Stabilität.",
                warnung = "Bei fulminantem Verlauf (rascher Visus-/Gesichtsfeldverlust) sofort operativ entlasten.",
                quelle = LB + " IIHTT: Acetazolamid + Gewichtsreduktion."
            )
        )
        val stauung = ende(
            Ergebnis(
                diagnose = "Papillenödem anderer Ursache / Pseudopapillenödem",
                massnahmen = listOf(
                    "Papillenödem (beidseitig): Hirndruck bis zum Beweis des Gegenteils – MRT/CT, Neurologie, Notfall bei Kopfschmerz, Erbrechen, neurologischen Ausfällen.",
                    "Differentialdiagnose: hypertensive Krise, Anämie, Sinusvenenthrombose, Hirntumor, Meningitis, Optikusneuritis (einseitig).",
                    "Pseudopapillenödem (Drusenpapille, kleine volle Papille): OCT (RNFL), B-Scan/EDI-OCT (Drusen), Autofluoreszenz; Fluoreszein: keine Leckage – keine Therapie, Gesichtsfeld kontrollieren."
                ),
                kontrolle = "Notfall: sofort; Drusen: 1× jährlich.",
                warnung = "Echtes Papillenödem: sofortige Hirndruckdiagnostik.",
                quelle = LB
            )
        )
        val chiasma = ende(
            Ergebnis(
                diagnose = "Chiasmasyndrom (bitemporale Hemianopsie)",
                meds = listOf(
                    Med("Cabergolin p.o. (bei Prolaktinom)", "Beginn mit niedriger Dosis (z. B. 0,25 mg 2×/Woche), Steigerung durch Endokrinologie.", schwanger = "Cabergolin: Schwangerschaft nur nach Rücksprache Endokrinologie/Gynäkologie.")
                ),
                massnahmen = listOf(
                    "Typisch: bitemporale Gesichtsfelddefekte, Papillenatrophie; Ursache meist Hypophysenadenom, auch Kraniopharyngeom, Meningeom.",
                    "MRT Sellaregion, Hormonstatus (Prolaktin, IGF-1, Cortisol, Schilddrüse); Endokrinologie.",
                    "Neurochirurgische (transsphenoidale) Entlastung bei Visusbedrohung; Prolaktinom primär medikamentös.",
                    "Hypophysenapoplexie (plötzliche Kopfschmerzen, Visusverlust): Notfall – Hydrocortison, Neurochirurgie."
                ),
                kontrolle = "Gesichtsfeld/OCT alle 3–6 Monate.",
                quelle = LB
            )
        )
        val homonym = ende(
            Ergebnis(
                diagnose = "Homonyme Hemianopsie / Sehbahnläsion",
                massnahmen = listOf(
                    "Plötzlich (Infarkt, Blutung): Stroke Unit, Bildgebung; langsam: Tumor, Abszess, Demyelinisierung.",
                    "Lokalisation: kongruent = okzipital; inkongruent = Tractus/Corpus geniculatum; mit RAPD = Tractus.",
                    "Sehrehabilitation: Lese- und Explorationstraining, Prismen (z. B. Peli), Orientierung; Fahreignung nach Begutachtung (Gesichtsfeldausfall).",
                    "Neurologie, Neuro-Rehabilitation."
                ),
                kontrolle = "Mit Neurologie nach Verlauf.",
                quelle = LB
            )
        )
        val toxisch = ende(
            Ergebnis(
                diagnose = "Toxisch-nutritive Optikusneuropathie",
                massnahmen = listOf(
                    "Typisch: beidseitiger langsamer, schmerzloser Visus- und Farbsehverlust, zentrale/zentrozökale Skotome.",
                    "Medikamente: Ethambutol (Dosis höchstens 15 mg/kg/d, Visus- und Farbsehkontrollen regelmäßig; bei Verdacht Absetzen mit Pneumologie/Infektiologie), Linezolid (> 28 Tage), Amiodaron, Isoniazid, Chloramphenicol.",
                    "Methanol-Intoxikation: Notfall (Fomepizol/Ethanol, Hämodialyse, Folinsäure).",
                    "Nutritiv: Vitamin B12, Folat, Thiamin, Alkohol/Tabak; Substitution und Ernährungsberatung.",
                    "Vigabatrin: konzentrische Gesichtsfeldeinengung, Perimetrie-Screening."
                ),
                kontrolle = "Nach 4–6 Wochen (Visus, Farbsehen, Gesichtsfeld).",
                quelle = LB
            )
        )
        val lhon = ende(
            Ergebnis(
                diagnose = "Lebersche hereditäre Optikusneuropathie (LHON)",
                meds = listOf(
                    Med("Idebenon (Raxone) p.o.", "900 mg/Tag (300 mg 3×/d zu den Mahlzeiten), möglichst früh nach Symptombeginn (EU-zugelassen).", kind = "Kinder: nur nach Spezialzentrum.")
                ),
                massnahmen = listOf(
                    "Typisch: junge Männer (15–35 Jahre), schmerzloser zentraler Visusverlust eines Auges, Zweitauge nach Wochen bis Monaten, „Pseudoödem“ der Papille.",
                    "Mitochondriale DNA-Mutationen (11778, 3460, 14484); Humangenetik, Familienberatung (maternale Vererbung).",
                    "Rauchen und Alkohol strikt meiden; EKG (Präexzitation), Neurologie.",
                    "Gentherapie derzeit in Studien/Zentrum."
                ),
                kontrolle = "Alle 4–8 Wochen (Visus, Gesichtsfeld, OCT).",
                quelle = LB
            )
        )
        val traumaON = ende(
            Ergebnis(
                diagnose = "Traumatische Optikusneuropathie",
                massnahmen = listOf(
                    "Typisch: Visusverlust nach Kopf-/Gesichtstrauma, RAPD, Papille anfangs normal.",
                    "Bildgebung (CT: Fraktur Canalis opticus, Orbitahämatom).",
                    "Keine gesicherte Therapie: Steroide und operative Dekompression ohne belegten Nutzen; nach Rücksprache Neurochirurgie/Orbitachirurgie.",
                    "Orbitales Kompartmentsyndrom (Hämatom, Exophthalmus, RAPD): sofort laterale Kanthotomie/Kantholyse."
                ),
                kontrolle = "Täglich in der Akutphase.",
                quelle = LB
            )
        )
        val tumorON = ende(
            Ergebnis(
                diagnose = "Optikusgliom / Optikusscheidenmeningeom",
                massnahmen = listOf(
                    "Optikusgliom: Kinder, NF1, spindelförmige Verdickung des Sehnervs; viele bleiben stabil – Beobachtung; bei Progression Chemotherapie (Carboplatin/Vincristin), bei NF1 Strahlentherapie vermeiden.",
                    "Optikusscheidenmeningeom: Frauen mittleren Alters, „Tramlinien“ im MRT; stereotaktische fraktionierte Strahlentherapie bei Visusbedrohung.",
                    "MRT Orbita/Schädel, Neuro-Onkologie, NF1-Beratung."
                ),
                kontrolle = "Alle 3–6 Monate (Visus, Gesichtsfeld, OCT, MRT).",
                quelle = LB
            )
        )

        val qDopp = frage(
            "Befund?",
            "Ptosis + Doppelbilder, Okulomotorius-Muster" to okulomotorius,
            "Vertikale Doppelbilder, Kopfneigung (Trochlearis)" to trochlearis,
            "Horizontale Doppelbilder, Abduktionsdefizit (Abduzens)" to abduzens,
            "Wechselnde Ptosis/Doppelbilder, Ermüdbarkeit (Myasthenie)" to mg,
            "Verzögerte Adduktion, Nystagmus (INO)" to ino
        )
        val qPupille = frage(
            "Befund?",
            "Miosis + Ptosis (Horner)" to horner,
            "Weite, tonische Pupille ohne Lichtreaktion (Adie)" to adie
        )
        val qPapille = frage(
            "Befund?",
            "Papillenödem beidseitig, übergewichtige junge Frau (IIH)" to iih,
            "Papillenödem anderer Ursache oder Pseudopapillenödem" to stauung
        )
        val qGF = frage(
            "Befund?",
            "Bitemporale Hemianopsie (Chiasma)" to chiasma,
            "Homonyme Hemianopsie" to homonym
        )
        val qSehnerv = frage(
            "Befund?",
            "Toxisch/nutritiv (Medikamente, Mangel)" to toxisch,
            "Junger Mann, subakuter beidseitiger Zentralverlust (LHON)" to lhon,
            "Nach Trauma" to traumaON,
            "Raumforderung am Sehnerv (Gliom/Meningeom)" to tumorON
        )
        val start = frage(
            "Leitsymptom?",
            "Doppelbilder / Augenbewegungsstörung" to qDopp,
            "Pupillenstörung" to qPupille,
            "Papillenödem / Stauungspapille" to qPapille,
            "Gesichtsfelddefekt (zentral/hemianop)" to qGF,
            "Sehnervenerkrankung (nicht Neuritis/Arteriitis)" to qSehnerv
        )
        return Baum("neuro", "Neuroophthalmologie", "Doppelbilder, Pupille, Papille, Gesichtsfeld, Sehnerv", start)
    }

    // ---------------------------------------------------------------
    // Strabologie & Kinder
    // ---------------------------------------------------------------

    private fun strabo(): Baum {
        val amblyopie = ende(
            Ergebnis(
                diagnose = "Amblyopie (Schwachsichtigkeit)",
                meds = listOf(
                    Med(
                        "Atropin 1 % AT (Penalisation)", "1 Tr. ins bessere Auge: täglich oder an 2 Tagen pro Woche (Wochenende), Dauer nach Visusentwicklung.",
                        kind = "Kinder: systemische Wirkung (Tachykardie, Fieber, Unruhe) – Aufklärung der Eltern, nur unter augenärztlicher Kontrolle."
                    )
                ),
                massnahmen = listOf(
                    "Erst organische Ursache ausschließen (Hornhaut, Linse, Netzhaut, Papille); dann Ursache der Amblyopie: Strabismus, Anisometropie, Deprivation.",
                    "Vollkorrektur nach Zykloplegie (Refraktionsadaption bis ca. 16 Wochen vor Okklusion), regelmäßiges Tragen.",
                    "Okklusion des besseren Auges: mäßig 2 Stunden/Tag, schwer 6 Stunden/Tag (PEDIG); Bangerter-Folien bei leichter Amblyopie; Kontrolle alle 4–8 Wochen.",
                    "Binokulare Therapie (Dichoptik, Computer/Spiele) als Ergänzung; Alter: besonders wirksam bis ca. 8 Jahre, auch später Besserung möglich.",
                    "Therapieende ausschleichen (Rezidivgefahr), Kontrollen bis ca. 10–12 Jahre."
                ),
                kontrolle = "Alle 4–8 Wochen (Visus, Fixation, Orthoptik).",
                quelle = LB
            )
        )
        val fruehET = ende(
            Ergebnis(
                diagnose = "Frühkindliche Esotropie (Strabismus convergens infantilis)",
                massnahmen = listOf(
                    "Typisch: Beginn < 6 Monate, großer Schielwinkel (> 30–40 pd), Kreuzfixation, DVD/Obliquus-inferior-Überfunktion, latenter Nystagmus.",
                    "Zuerst Hyperopie und Amblyopie behandeln, Abduktionsdefizit/Duane/Abduzensparese und neurologische Ursachen abklären.",
                    "Operative Korrektur zwischen dem 6. und 24. Lebensmonat (frühe OP verbessert Binokularfunktion), Botulinumtoxin als Alternative.",
                    "Weiter Amblyopie-Therapie, Brille falls nötig."
                ),
                kontrolle = "Nach OP Tag 1, Woche 1, Monat 1, dann alle 3–6 Monate.",
                quelle = LB
            )
        )
        val akkommET = ende(
            Ergebnis(
                diagnose = "Akkommodative Esotropie",
                meds = listOf(
                    Med("Atropin 1 % AT oder Cyclopentolat 1 % AT (zykloplegische Refraktion)", "Cyclopentolat 1 %: 1 Tr., 2. Tropfen nach 5–10 min; Atropin 1 %: 2× tgl. über 3 Tage (Zentrum/Orthoptik).", kind = "Kinder: systemische Wirkung (Cyclopentolat/Atropin) – niedrigste wirksame Dosis, Eltern aufklären.")
                ),
                massnahmen = listOf(
                    "Typisch: Beginn mit 2–4 Jahren, Hyperopie +3 bis +7 dpt, Schielen bei Nahfixation oder Müdigkeit.",
                    "Therapie: volle zykloplegische Brillenkorrektur (dauerhaft tragen); bei erhöhtem AC/A-Quotienten Bifokalbrille; Amblyopie behandeln.",
                    "Nicht-akkommodativer Restwinkel: Strabismus-OP."
                ),
                kontrolle = "Alle 3–6 Monate (Refraktion, Winkel).",
                quelle = LB
            )
        )
        val exo = ende(
            Ergebnis(
                diagnose = "Intermittierende Exotropie / Konvergenzinsuffizienz",
                massnahmen = listOf(
                    "Intermittierende Exotropie: häufigste Exotropie, Fern > Nah, Sonnenblinzeln; Kontrolle des Anteils manifester Phasen.",
                    "Beobachtung bei guter Kontrolle; Overminus (−1 bis −3 dpt), Okklusionstherapie, orthoptische Übungen; OP bei schlechter Kontrolle oder Dekompensation (nicht zu früh, Überkorrekturgefahr).",
                    "Konvergenzinsuffizienz: asthenopische Beschwerden beim Lesen; Therapie der Wahl Konvergenz-/Fusionstraining (Büro-basiert, z. B. CITT-Schema ca. 12 Wochen), Prismen bei Bedarf."
                ),
                kontrolle = "Alle 3–6 Monate.",
                quelle = LB
            )
        )
        val erwachsen = ende(
            Ergebnis(
                diagnose = "Strabismus beim Erwachsenen / dekompensierter Strabismus",
                meds = listOf(
                    Med("Botulinumtoxin A (Injektion in den Augenmuskel)", "Typisch 2,5 IE pro Muskel (Dosis nach Erfahrung/Zentrum); Wirkung 6–12 Wochen.", schwanger = "!Botulinumtoxin: Schwangerschaft/Stillzeit meiden.")
                ),
                massnahmen = listOf(
                    "Neu aufgetretene Doppelbilder zuerst neurologisch abklären (siehe Baum Neuroophthalmologie).",
                    "Chronische Schielwinkel: Prismen (Fresnel), Strabismus-OP (Rücklagerung/Resektion), Botulinumtoxin bei akuter Parese oder Fusionsförderung.",
                    "Hohe Myopie: „Heavy-eye-Syndrom“ (Esotropie/Hypotropie) – MRT, Muskelverlagerung (Yokoyama).",
                    "Schilddrüsen-Orbitopathie: Orbita-Baum; Duane/Brown/Fibrose: Orthoptik und Zentrum."
                ),
                kontrolle = "Nach Prismen/OP in 4–6 Wochen.",
                quelle = LB
            )
        )
        val nystagmus = ende(
            Ergebnis(
                diagnose = "Infantiles Nystagmus-Syndrom (kongenitaler Nystagmus)",
                massnahmen = listOf(
                    "Typisch: Beginn in den ersten Lebensmonaten, horizontal, Nullzone/Kopfzwangshaltung.",
                    "Ursachensuche: Albinismus (Iris-Transillumination, Fovea-Hypoplasie), Achromatopsie, LCA, Optikushypoplasie, Katarakt – ERG, OCT, Genetik.",
                    "Therapie: Refraktion/Kontaktlinsen, Prismen, bei Kopfzwangshaltung Kestenbaum-OP; Medikamente (Gabapentin, Memantin) individuell.",
                    "Erworbener Nystagmus bei älteren Kindern/Erwachsenen: Neuroophthalmologie (Notfall bei zentralen Zeichen)."
                ),
                kontrolle = "Alle 6 Monate.",
                quelle = LB
            )
        )
        val tras = ende(
            Ergebnis(
                diagnose = "Kongenitale Dakryostenose (Säugling mit Tränenträufeln)",
                massnahmen = listOf(
                    "Typisch: Epiphora und Sekret seit den ersten Lebenswochen, Wischzeichen.",
                    "Tränenwegsmassage (Crigler) 2–3×/d; bei Infektion antibiotische Augentropfen.",
                    "Etwa 90 % lösen sich spontan bis zum 12. Lebensmonat; Sondierung ab ca. 6–12 Monaten (ggf. früher bei Dakryozystozele/Infektion), bei Misserfolg Intubation/Ballondilatation, später DCR.",
                    "Akute Dakryozystitis beim Kind: stationär, systemische Antibiose."
                ),
                kontrolle = "Alle 4–8 Wochen bis zur Sondierung.",
                quelle = LB
            )
        )
        val leuko = ende(
            Ergebnis(
                diagnose = "Leukokorie / angeborene Katarakt",
                massnahmen = listOf(
                    "Weiße Pupille immer abklären: Retinoblastom (Notfall), Katarakt, Coats, PHPV/persistierender fetaler Gefäßstamm, Netzhautablösung, ROP.",
                    "Dichte angeborene Katarakt: Operation so früh wie möglich (einseitig ca. 6 Wochen, beidseitig ca. 6–8 Wochen), danach Amblyopie-Therapie; Aphakie-Korrektur (Kontaktlinse/IOL nach Zentrum).",
                    "Ursachen: Galaktosämie, Röteln/CMV/Toxoplasmose, Stoffwechsel, Trisomie 21 – Pädiatrie.",
                    "Vor Katarakt-OP immer Fundus/B-Scan/MRT zum Tumorausschluss."
                ),
                kontrolle = "Sofort Abklärung; nach OP Tag 1, Woche 1, Monat 1.",
                warnung = "Leukokorie nie als „nur Katarakt“ abtun – Retinoblastom ausschließen.",
                quelle = LB
            )
        )
        val myop = ende(
            Ergebnis(
                diagnose = "Myopie-Progression im Kindesalter (Myopiekontrolle)",
                meds = listOf(
                    Med(
                        "Atropin 0,01–0,05 % AT (niedrig dosiert)", "1 Tr. abends beidseits; Wirkung dosisabhängig (Studienlage), Zulassungsstatus/Präparat prüfen.",
                        kind = "Kinder: Photophobie, Nahsehstörung; Aufklärung, Kontrollen alle 4–6 Monate."
                    )
                ),
                massnahmen = listOf(
                    "Risikofaktoren: Eltern myop, wenig Aufenthalt im Freien, intensive Naharbeit; Achsenlänge (IOLMaster) dokumentieren.",
                    "Optionen: mindestens 1–2 Stunden Aufenthalt im Freien pro Tag, DIMS-/HAL-Brillengläser, Orthokeratologie, Multifokal-Kontaktlinsen, niedrig dosiertes Atropin.",
                    "Hyperope Kinder nicht überkorrigieren; Kontrolle halbjährlich (Refraktion, Achsenlänge)."
                ),
                kontrolle = "Alle 4–6 Monate.",
                quelle = LB
            )
        )

        val qKind = frage(
            "Befund?",
            "Amblyopie (Visusdifferenz, Strabismus/Anisometropie)" to amblyopie,
            "Einwärtsschielen im 1. Lebensjahr" to fruehET,
            "Einwärtsschielen mit Hyperopie (2–4 Jahre)" to akkommET,
            "Auswärtsschielen (Exotropie/Konvergenzinsuffizienz)" to exo,
            "Nystagmus" to nystagmus,
            "Säugling: Tränenträufeln/Sekret" to tras,
            "Weiße Pupille (Leukokorie) / angeborene Katarakt" to leuko,
            "Zunehmende Kurzsichtigkeit" to myop
        )
        val start = frage(
            "Wer ist der Patient?",
            "Kind / Säugling" to qKind,
            "Erwachsener mit Schielen/Doppelbildern" to erwachsen
        )
        return Baum("strabo", "Strabologie & Kinder", "Amblyopie, Schielen, Nystagmus, Tränenwege, Leukokorie, Myopie", start)
    }

    // ---------------------------------------------------------------
    // Orbita & Schilddrüse
    // ---------------------------------------------------------------

    private fun orbita(): Baum {
        val eoMild = ende(
            Ergebnis(
                diagnose = "Endokrine Orbitopathie – leichte Form",
                meds = listOf(
                    Med("Natriumselenit p.o.", "100 µg 2×/d für 6 Monate (EUGOGO).", niere = "Bei Niereninsuffizienz Rücksprache."),
                    Med("Unkonservierter Tränenersatz / Gel nachts", "4–5×/d, nachts Gel/Salbe (Expositionsschutz).")
                ),
                massnahmen = listOf(
                    "Euthyreose anstreben (Endokrinologie), Rauchstopp, Kopf hoch lagern, Sonnenbrille, ggf. Prismen für Doppelbilder.",
                    "Aktivität mit Clinical Activity Score (CAS, 7 Punkte): ≥ 3/7 = aktiv (Schmerz, Lidrötung, Bindehautrötung, Lidschwellung, Karunkelschwellung, Chemosis, retrobulbärer Schmerz).",
                    "Verlauf abwarten; bei Progression höhere Therapiestufe."
                ),
                kontrolle = "Alle 4–6 Wochen.",
                quelle = LB + " EUGOGO-Leitlinie 2021."
            )
        )
        val eoAktiv = ende(
            Ergebnis(
                diagnose = "Endokrine Orbitopathie – mäßig-schwere, aktive Form",
                meds = listOf(
                    mpPuls("Wöchentlich 6× 0,5 g, danach 6× 0,25 g (kumulativ 4,5 g, EUGOGO); bei schwerer aktiver Form bis kumulativ 7,5 g (6× 0,75 g, dann 6× 0,5 g)."),
                    Med(
                        "Mycophenolat-Natrium p.o.", "Ergänzung zu i.v.-Methylprednisolon: 720 mg 2×/d (MINGO-Schema, 24 Wochen).",
                        schwanger = "!Mycophenolat ist teratogen (kontraindiziert in der Schwangerschaft).",
                        niere = "Dosis nach Fachinformation, Blutbild."
                    ),
                    ppi
                ),
                massnahmen = listOf(
                    "Vor Methylprednisolon: Leber (Transaminasen, Hepatitis B/C), Blutdruck, Zucker; kumulativ nicht über 8 g.",
                    "Zweite Linie: Orbitaradiotherapie, Rituximab, Tocilizumab, Teprotumumab (IGF-1R-Antikörper; in den USA zugelassen, EU-Status bitte aktuell prüfen).",
                    "Rehabilitative OP erst bei Inaktivität: Dekompression → Strabismus → Lidchirurgie (in dieser Reihenfolge).",
                    "Radiojodtherapie: bei Risikopatienten Steroidprophylaxe (z. B. Prednisolon 0,3–0,5 mg/kg)."
                ),
                kontrolle = "Wöchentlich während der Infusionen, danach alle 4 Wochen.",
                quelle = LB + " EUGOGO-Leitlinie 2021."
            )
        )
        val don = ende(
            Ergebnis(
                diagnose = "Dysthyreote Optikusneuropathie (DON) – sehbedrohlich",
                meds = listOf(
                    mpPuls("1000 mg täglich für 3 aufeinanderfolgende Tage (alternativ 500 mg ×3 Tage); bei fehlender Besserung nach 1–2 Wochen Dekompression."),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: Visusabfall, Farbsehstörung, RAPD, Gesichtsfeld; Papille normal oder ödematös, Muskelverdickung am Apex (CT/MRT).",
                    "Operative Orbitadekompression bei fehlendem Ansprechen binnen 1–2 Wochen; bei schwerer Visusminderung früher.",
                    "Hornhautexposition mit Ulkus: Tarsorrhaphie, Gel/Salbe, ggf. Botulinumtoxin Lidheber."
                ),
                kontrolle = "Täglich, bis Visus stabil.",
                warnung = "Visusbedrohlich – nicht abwarten; Methylprednisolon-Puls und Dekompression planen.",
                quelle = LB + " EUGOGO-Leitlinie 2021."
            )
        )
        val pseudo = ende(
            Ergebnis(
                diagnose = "Idiopathische Orbitaentzündung (Pseudotumor) / IgG4-assoziierte Erkrankung",
                meds = listOf(
                    predni("1 mg/kg KG (max. 60–80 mg) morgens für 1–2 Wochen, dann über Wochen bis Monate ausschleichen.", 1.0, 80.0),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: akut schmerzhafte Orbita-Raumforderung, Lidschwellung, Motilitätseinschränkung; MRT/CT (Muskel- oder Tränendrüsenbeteiligung).",
                    "Differentialdiagnosen vor Steroid: Lymphom, Infektion, Sarkoidose, GPA (ANCA), IgG4 (Serum-IgG4), Tumor; bei Atypie/Nichtansprechen Biopsie.",
                    "IgG4/steroidabhängig: Rituximab oder steroidsparende Immunsuppression (Rheumatologie)."
                ),
                kontrolle = "Nach 1 Woche (Ansprechen), dann nach 2–4 Wochen.",
                kortison = true,
                quelle = LB
            )
        )
        val raum = ende(
            Ergebnis(
                diagnose = "Orbitale Raumforderung / Proptosis – Abklärung",
                massnahmen = listOf(
                    "Achse bestimmen: axial (Muskelkonus: Hämangiom, Optikustumor, Schilddrüse) vs. nicht axial (Tränendrüse, Dermoid, Knochen, Sinus).",
                    "MRT/CT Orbita; Exophthalmometrie, Motilität, Visus/RAPD, Papille.",
                    "Typische Differentialdiagnosen: kavernöses Hämangiom (Erwachsene, glatt, langsam, OP bei Visus-/Motilitätsfolgen), Lymphom, Tränendrüsentumor (pleomorphes Adenom nicht biopsieren, komplette Exzision), Dermoidzyste, Metastasen (Mamma, Prostata), Karotis-Sinus-cavernosus-Fistel (pulsierend, Korkenzieher-Gefäße), Rhabdomyosarkom (Kind, rasche Progression – Notfall).",
                    "Biopsie/Therapie durch Orbitachirurgie, Onkologie/Radiotherapie bei Malignität."
                ),
                kontrolle = "Innerhalb weniger Tage (Notfall: Visusverlust, Kind, rasche Progression).",
                quelle = LB
            )
        )

        val qEO = frage(
            "Schweregrad und Aktivität?",
            "Leicht (Lidretraktion, Reizung, keine Motilitätsstörung)" to eoMild,
            "Mäßig-schwer, aktiv (CAS ≥ 3, Doppelbilder, Exophthalmus)" to eoAktiv,
            "Sehbedrohlich: Visus ↓, Farbsehen ↓, RAPD (Optikusneuropathie)" to don
        )
        val start = frage(
            "Leitbefund?",
            "Schilddrüsen-Augenerkrankung (Graves)" to qEO,
            "Schmerzhafte Orbita-Entzündung ohne Schilddrüse" to pseudo,
            "Proptosis/Raumforderung unklarer Ursache" to raum
        )
        return Baum("orbita", "Orbita & Schilddrüse", "Endokrine Orbitopathie, Pseudotumor, Raumforderung", start)
    }

    // ---------------------------------------------------------------
    // Trauma & Notfälle
    // ---------------------------------------------------------------

    private fun trauma(): Baum {
        val offen = ende(
            Ergebnis(
                diagnose = "Offenes Globustrauma / Bulbusperforation / intraokularer Fremdkörper",
                meds = listOf(
                    Med(
                        "Moxifloxacin p.o./i.v. (systemische Prophylaxe)", "400 mg 1×/d (alternativ Cefuroxim 1,5 g i.v. 3×/d), Beginn so früh wie möglich.",
                        allergie = mapOf(FQ to "!Moxifloxacin: Fluorchinolonallergie → Cefuroxim/Vancomycin nach Rücksprache.", BL to "Cefuroxim: Betalaktamallergie → Moxifloxacin."),
                        schwanger = "!Fluorchinolone in der Schwangerschaft meiden → Cefuroxim.",
                        kind = "!Fluorchinolone bei Kindern nur in Ausnahmen → Cefuroxim/Vancomycin."
                    )
                ),
                massnahmen = listOf(
                    "Verdacht: Zeichen von Perforation (Seidel positiv, Irisprolaps, abgeflachte Vorderkammer, verformte Pupille, Hypotonie); Anamnese: Metall/Hammer-Meißel, Holz, Glas.",
                    "Fox-Schild (kein Druckverband), nüchtern lassen, keine lokale Therapie in den Bulbus, Analgetika/Antiemetika, Tetanusschutz prüfen.",
                    "CT Orbita (Fremdkörper, Fraktur); MRT nur bei sicherem Ausschluss von Metall.",
                    "Operative Primärversorgung möglichst innerhalb von 24 h; Endophthalmitis-Prophylaxe (intraokular, systemisch) und Verlaufskontrolle."
                ),
                kontrolle = "Stationär; täglich.",
                warnung = "Notfall: Wundverschluss in OP, nüchtern, keine Manipulation am Auge.",
                quelle = LB
            )
        )
        val verätzung = ende(
            Ergebnis(
                diagnose = "Chemische Verätzung des Auges",
                meds = listOf(
                    Med("Prednisolonacetat 1 % AT", "1 Tr. 6–8×/d in den ersten 7–10 Tagen, danach reduzieren (Einschmelzungsgefahr der Hornhaut nach ca. 10 Tagen beachten)."),
                    Med("Atropin 1 % oder Cyclopentolat 1 % AT", "1 Tr. 2×/d (Schmerz, Zykloplegie).", kind = "Kinder: nur nach Rücksprache (systemische Wirkung)."),
                    Med(
                        "Doxycyclin p.o. (Kollagenasehemmung)", "100 mg 1–0–1 über 2–4 Wochen (Praxis).",
                        schwanger = "!Doxycyclin in Schwangerschaft/Stillzeit kontraindiziert → weglassen.",
                        kind = "!Tetrazykline unter 8 Jahren kontraindiziert."
                    ),
                    Med("Natrium-Ascorbat 10 % AT (Apothekenzubereitung)", "1 Tr. 2-stündlich für 1–2 Wochen (bei schwerem Verlauf).")
                ),
                massnahmen = listOf(
                    "Sofort: ausgiebig spülen (Leitungswasser, Ringer oder NaCl; mindestens 30 Minuten bzw. bis pH 7,0–7,5, 1–2 Liter), Lider ektropionieren, Fornices spülen, Partikel entfernen – nicht auf Transport warten.",
                    "pH-Papier vor und 5–10 Minuten nach Spülung; Stoff und Menge erfragen; Spülung wiederholen bis neutral.",
                    "Schweregrad (Roper-Hall/Dua): Limbusischämie, Hornhauttrübung; Augendruck kontrollieren.",
                    "Basen (Laugen, Kalk, Zement) sind gefährlicher als Säuren; Hornhaut-Transplantat, Amnion bei Stufe III–IV."
                ),
                kontrolle = "Täglich in den ersten Tagen.",
                warnung = "Notfall: zuerst spülen, dann untersuchen – jede Minute zählt.",
                quelle = LB
            )
        )
        val hyphaema = ende(
            Ergebnis(
                diagnose = "Hyphäma nach stumpfem Trauma",
                meds = listOf(
                    Med("Prednisolonacetat 1 % AT", "1 Tr. 4×/d (Entzündung, Nachblutung)."),
                    Med("Atropin 1 % AT", "1 Tr. 1×/d (Schmerz, Zykloplegie).", kind = "Kinder: nur nach Rücksprache (systemische Wirkung)."),
                    Med(
                        "Timolol 0,5 % AT / Dorzolamid 2 % AT (bei Drucksteigerung)", "1 Tr. 2×/d bzw. 3×/d, Acetazolamid bei Sichelzellanämie vermeiden.",
                        asthmaHerz = "!Timolol: nicht bei Asthma/COPD, Bradykardie, AV-Block → Brimonidin 2×/d oder Dorzolamid allein.",
                        allergie = mapOf(SULF to "Dorzolamid: Sulfonamid-Derivat – bei Allergie Vorsicht.")
                    )
                ),
                massnahmen = listOf(
                    "Oberkörperhochlagerung 30–45°, Schutzschild, körperliche Ruhe; keine ASS/NSAR/Antikoagulanzien ohne Notwendigkeit.",
                    "Gonioskopie und Funduskopie erst nach Abklingen (Vorsicht bei starker Blutung); Sichelzellanämie testen (Kinder, Herkunft).",
                    "Komplikationen: Rezidivblutung am Tag 3–5, Hämatokornea, Drucksteigerung, Winkelrezession (lebenslang Glaukomrisiko).",
                    "OP-Indikation: Druck > 35 mmHg über 7 Tage oder > 50 mmHg über 2 Tage (Sichelzell bereits bei > 25 mmHg), Hämatokornea."
                ),
                kontrolle = "Täglich in den ersten Tagen (Druck, Blutung), dann nach Verlauf.",
                quelle = LB
            )
        )
        val blowout = ende(
            Ergebnis(
                diagnose = "Orbitabodenfraktur (Blow-out)",
                meds = listOf(
                    Med(
                        "Amoxicillin/Clavulansäure p.o.", "875/125 mg 1-0-1 für 5–7 Tage (Prophylaxe bei Sinusbeteiligung).",
                        allergie = mapOf(BL to "!Amoxicillin/Clavulansäure: Betalaktamallergie → Clindamycin 300–600 mg 3×/d p.o."),
                        niere = "Bei GFR < 30 ml/min Dosis anpassen.",
                        kind = "Kinder: Dosierung nach KG (Fachinformation)."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: Doppelbilder in Aufwärtsblick, Hypästhesie N. infraorbitalis, Enophthalmus, subkutanes Emphysem; Nase nicht schnäuzen.",
                    "CT Orbita/NNH (koronar); Muskelinkarzeration/„trap-door“ beim Kind: Notfall-OP innerhalb von 24–48 Stunden (okulokardialer Reflex: Übelkeit, Bradykardie).",
                    "Ausschluss Bulbusverletzung (Spaltlampe, Funduskopie).",
                    "Elektive OP bei großem Defekt, persistierender Diplopie oder Enophthalmus nach Abschwellung (ca. 1–2 Wochen)."
                ),
                kontrolle = "Nach 1 Woche, dann nach Befund.",
                quelle = LB
            )
        )
        val stumpf = ende(
            Ergebnis(
                diagnose = "Stumpfes Bulbustrauma – Kontrollprogramm (Commotio, Aderhautruptur, Winkelrezession)",
                massnahmen = listOf(
                    "Funduskopie in Mydriasis: Commotio retinae (Berlin-Ödem), Aderhautruptur, Netzhautriss, Glaskörperblutung, Makulaforamen.",
                    "Gonioskopie nach Abklingen: Winkelrezession – lebenslange Druckkontrollen (Glaukom Jahre später möglich).",
                    "Commotio retinae: Beobachtung (spontane Erholung); Aderhautruptur: ggf. CNV-Kontrolle.",
                    "Linsenluxation, Iridodialyse und Zyklodialyse beachten."
                ),
                kontrolle = "Nach 1 Woche, 1 Monat, 3 Monaten, dann jährlich (Druck).",
                quelle = LB
            )
        )
        val photo = ende(
            Ergebnis(
                diagnose = "Photokeratitis (UV-Keratitis, Schneeblindheit, Schweißerblitz)",
                meds = listOf(
                    Med("Dexpanthenol-Augensalbe", "3–5×/d, nachts Gel/Salbe."),
                    hylan("Stündlich (unkonserviert)"),
                    Med("Cyclopentolat 1 % AT", "1 Tr. 1–2×/d (kurz, bei starkem Schmerz).", kind = "Kinder: nur nach Rücksprache (systemische Wirkung).")
                ),
                massnahmen = listOf(
                    "Typisch: 6–12 Stunden nach Exposition starke Schmerzen, Lichtscheu, Fremdkörpergefühl, punktförmige Hornhauterosionen beidseits.",
                    "Kühlen, Analgetika; Verbandskontaktlinse bei großem Epitheldefekt.",
                    "Heilung meist in 24–48 Stunden; Kontrolle am nächsten Tag; Schutzbrille aufklären."
                ),
                kontrolle = "Am nächsten Tag.",
                quelle = LB
            )
        )
        val endo = ende(
            Ergebnis(
                diagnose = "Endophthalmitis (postoperativ / nach IVOM / endogen)",
                meds = listOf(
                    Med(
                        "Vancomycin intravitreal", "1 mg/0,1 ml (Glaskörperinjektion nach Probenentnahme).",
                        niere = "Intravitreal geringe systemische Belastung."
                    ),
                    Med(
                        "Ceftazidim intravitreal", "2,25 mg/0,1 ml (Glaskörperinjektion nach Probenentnahme).",
                        allergie = mapOf(BL to "!Ceftazidim: Betalaktamallergie → Alternative nach Rücksprache Netzhautzentrum.")
                    ),
                    Med(
                        "Moxifloxacin p.o. (ergänzend, Praxis)", "400 mg 1×/d.",
                        allergie = mapOf(FQ to "!Moxifloxacin: Fluorchinolonallergie → weglassen."),
                        schwanger = "!Fluorchinolone in der Schwangerschaft meiden.",
                        kind = "!Fluorchinolone bei Kindern nur in Ausnahmen."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: Tage bis Wochen nach OP/IVOM Schmerz, Visusabfall, Hypopyon, Vitritis, starke Injektion; nach IVOM oft innerhalb einer Woche.",
                    "Notfall: Vorderkammer-/Glaskörperprobe (Kultur, PCR) und sofortige intravitreale Antibiotika (EVS-Schema).",
                    "Vitrektomie sofort bei Lichtscheinwahrnehmung oder schlechter; bei besserem Visus Tap und Injektion, Wiederholung nach 48–72 Stunden bei fehlender Besserung.",
                    "Adjuvant: Steroid (lokal, ggf. intravitreal Dexamethason) nach Antibiotikagabe; Analgetika; Mikrobiologie/Resistenz."
                ),
                kontrolle = "Täglich, nach 24–48 Stunden Entscheidung über Wiederholung.",
                warnung = "Absoluter Notfall: Verdachtsfall nicht vertrösten, sofort operativ/intravitreal behandeln.",
                quelle = LB + " EVS-Studie (Endophthalmitis Vitrectomy Study)."
            )
        )

        val start = frage(
            "Welche Situation?",
            "Offene Verletzung, Fremdkörper, V. a. Perforation" to offen,
            "Säure/Laugen/Chemikalie im Auge" to verätzung,
            "Blut in der Vorderkammer nach Trauma (Hyphäma)" to hyphaema,
            "Orbitatrauma, Doppelbilder (Blow-out)" to blowout,
            "Stumpfes Trauma ohne offene Verletzung" to stumpf,
            "UV-Keratitis (Schweißen, Schnee, Solarium)" to photo,
            "Endophthalmitis-Verdacht (nach OP/IVOM, Hypopyon)" to endo
        )
        return Baum("trauma", "Trauma & Notfälle", "Perforation, Verätzung, Hyphäma, Blow-out, Endophthalmitis", start)
    }

    private fun hylan(dosis: String) = Med("Hylan 0,3 % AT (Tränenersatz, unkonserviert)", dosis)

    // ---------------------------------------------------------------
    // Oberfläche & Hornhaut (Ergänzung)
    // ---------------------------------------------------------------

    private fun oberflaeche(): Baum {
        val trocken = ende(
            Ergebnis(
                diagnose = "Trockenes Auge / Keratoconjunctivitis sicca (Stufentherapie)",
                meds = listOf(
                    hylan("4–6×/d, bei Bedarf häufiger (Stufe 1)."),
                    Med(
                        "Ciclosporin A 0,1 % AT (Ikervis)", "1 Tr. 1×/d abends (Stufe 2–3, bei schwerer Keratitis trotz Tränenersatz; Wirkung nach Wochen).",
                        schwanger = "Ciclosporin AT in der Schwangerschaft zurückhaltend, Rücksprache Gynäkologie."
                    ),
                    Med("Autologes Serum 20–50 %", "4–6×/d (Stufe 3, Apothekenherstellung).")
                ),
                massnahmen = listOf(
                    "Stufe 1: Aufklärung, Umgebung (Luftfeuchte, Bildschirmpausen), unkonservierter Tränenersatz, Lidhygiene/Wärme, Triggermedikamente prüfen.",
                    "Stufe 2: Lipidhaltiger Tränenersatz (z. B. Perfluorhexyloctan), Lidrandtherapie (IPL/Wärme), Tränenpünktchen-Plugs, ggf. Ciclosporin A.",
                    "Stufe 3–4: Autologes Serum, kurzzeitig Steroid-Augentropfen, Bandage-/Sklerallinsen, Amnionmembran, Tarsorrhaphie.",
                    "Immer Sjögren/Rheumatologie bedenken (Schirmer, Anti-SSA/SSB), Lagophthalmus und Blepharitis behandeln."
                ),
                kontrolle = "Nach 4–6 Wochen, dann nach Befund.",
                quelle = LB + " TFOS DEWS II."
            )
        )
        val nk = ende(
            Ergebnis(
                diagnose = "Neurotrophe Keratitis",
                meds = listOf(
                    Med("Cenegermin 20 µg/ml AT (Oxervate)", "1 Tr. 6×/d für 8 Wochen (Stadium 2/3: persistierender Epitheldefekt/Ulkus).", schwanger = "Schwangerschaft: nur nach Nutzen-Risiko-Abwägung (keine Daten).", kind = "Kinder: Anwendung nach Fachinformation/Spezialzentrum."),
                    hylan("Stündlich (unkonserviert), nachts Gel/Salbe")
                ),
                massnahmen = listOf(
                    "Typisch: verminderte Hornhautsensibilität, Epitheldefekt, Ulkus; Ursachen: Herpes, Trigeminusläsion, Diabetes, OP, Medikamente.",
                    "Stadium 1: Tränenersatz; Stadium 2/3: Cenegermin, Verbandslinse, Amnionmembran, Tarsorrhaphie/Botulinumtoxin-Ptosis; Stadium 3 mit Perforation: Hornhautchirurgie.",
                    "Antibiotische Prophylaxe bei Epitheldefekt; Herpes-Abklärung."
                ),
                kontrolle = "Alle 2–3 Tage bis Epithelschluss.",
                quelle = LB
            )
        )
        val kk = ende(
            Ergebnis(
                diagnose = "Keratokonus",
                massnahmen = listOf(
                    "Diagnostik: Topographie/Tomographie (Kmax, Pachymetrie), Visus mit Brille/Kontaktlinse; Reiben vermeiden, Atopie behandeln.",
                    "Progression (z. B. Kmax-Anstieg ≥ 1 dpt in 12 Monaten, Pachymetrieabnahme): Corneal Cross-Linking (Epi-off, Riboflavin 0,1 % 30 Minuten, UV-A 370 nm 3 mW/cm² für 30 Minuten = 5,4 J/cm²; Hornhautdicke ≥ 400 µm nach Abrasio).",
                    "Optische Rehabilitation: formstabile/Sklerallinse, Ringsegmente (INTACS), bei Narbe/fortgeschrittenem Befund DALK/Keratoplastik.",
                    "Akuter Hydrops: 5 % NaCl-AT/Salbe, Zykloplegie, Geduld; Hornhautzentrum bei Perforationsgefahr."
                ),
                kontrolle = "Alle 6–12 Monate, bei Jugendlichen kürzer.",
                quelle = LB + " Cross-Linking nach Dresdner Protokoll."
            )
        )
        val abstossung = ende(
            Ergebnis(
                diagnose = "Immunreaktion nach Keratoplastik (Transplantatabstoßung)",
                meds = listOf(
                    Med("Prednisolonacetat 1 % AT", "Stündlich (Tag), 1×/Nacht für ≥ 7 Tage, danach langsam reduzieren."),
                    predni("Zusätzlich systemisch bei schwerer Reaktion (z. B. 1 mg/kg KG für 3–5 Tage, Zentrum).", 1.0, 80.0),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: Rötung, Schmerz, Visusabfall, Endothelpräzipitate/Khodadoust-Linie, Transplantatödem; Zeitraum Wochen bis Jahre nach Keratoplastik.",
                    "So früh wie möglich behandeln; Zentrum informieren.",
                    "Hochrisiko-Transplantat: Ciclosporin/Immunsuppression nach Zentrum."
                ),
                kontrolle = "Täglich bis Besserung, dann wöchentlich.",
                kortison = true,
                warnung = "Rasches Handeln rettet das Transplantat.",
                quelle = LB
            )
        )
        val pterygium = ende(
            Ergebnis(
                diagnose = "Pterygium / Pinguecula",
                meds = listOf(hylan("4–6×/d (Reizzustand)")),
                massnahmen = listOf(
                    "Pinguecula: Tränenersatz, UV-Schutz; kein OP-Bedarf.",
                    "Pterygium: OP-Indikation bei Visusminderung (Astigmatismus), Wachstum zur Pupille, Motilitätseinschränkung oder Kosmetik/Irritation.",
                    "Technik: Exzision mit Bindehaut-Autograft und Fibrinkleber (geringe Rezidivrate); Mitomycin C intraoperativ bei Rezidiv.",
                    "UV-Schutz, Rezidivgefahr aufklären."
                ),
                kontrolle = "Nach OP Tag 1, Woche 1, Monat 1.",
                quelle = LB
            )
        )

        val start = frage(
            "Befund?",
            "Trockenes Auge, Brennen, Fremdkörpergefühl" to trocken,
            "Hornhaut ohne Sensibilität, Epitheldefekt (neurotroph)" to nk,
            "Verzerrung/Visusabfall, dünne/steile Hornhaut (Keratokonus)" to kk,
            "Rötung/Schmerz nach Hornhauttransplantation" to abstossung,
            "Fleischige Bindehautwucherung auf der Hornhaut" to pterygium
        )
        return Baum("oberflaeche", "Oberfläche & Hornhaut II", "Trockenes Auge, neurotrophe Keratitis, Keratokonus, Transplantat, Pterygium", start)
    }
}
