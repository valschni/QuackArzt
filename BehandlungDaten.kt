package com.example.augenkarten

// Datengrundlage für den Bereich "Behandlung" (Wissen → Behandlung).
// Alle Inhalte stehen NUR in dieser Datei.
//
// Grundlage (Stand der Recherche Dezember 2026):
// - AWMF 045-022 Nicht-infektiöse anteriore Uveitis (DOG/BVA, 12/2023)
// - AWMF 045-027 Virale anteriore Uveitis (DOG/BVA, 08/2022)
// - DOG/BVA-Leitlinie 24a Uveitis intermedia (06/2020), 24b nicht-infektiöse Uveitis posterior
// - AWMF 060-007 S2k Management der Großgefäßvaskulitiden (DGRh, 2020)
// - AWMF 045-010 S2e Optikusneuritis (DOG/BVA, 2018)
// - DOG/BVA-Leitlinien 12 (bakterielle Konjunktivitis) und 13 (Keratitis)
// - Internationale Standards für den akuten Winkelblock (keine deutsche S-Leitlinie gefunden)
// Wo eine Leitlinie keine Dosis nennt, steht die übliche Dosierung nach Fachinformation/Praxisstandard;
// das ist im Feld "quelle" jeweils vermerkt. Vor jeder Anwendung ärztlich prüfen.

// Regeltexte in Med: beginnt ein Text mit "!", gilt das Medikament für diese Konstellation als ungeeignet
// (rot, mit Alternative im Text). Ohne "!" ist es ein Hinweis oder eine Dosisanpassung (gelb).
class Med(
    val name: String,
    val dosis: String,
    val kgMg: Double? = null,          // mg pro kg KG und Tag (für die Gewichtsberechnung)
    val gaben: Int = 1,                // Anzahl Einzelgaben pro Tag
    val maxTag: Double? = null,        // Höchstdosis pro Tag in mg
    val schwanger: String? = null,
    val allergie: Map<String, String> = emptyMap(),
    val niere: String? = null,
    val asthmaHerz: String? = null,
    val diabetes: String? = null,
    val kind: String? = null
)

class Ergebnis(
    val diagnose: String,
    val meds: List<Med> = emptyList(),
    val massnahmen: List<String> = emptyList(),
    val kontrolle: String = "",
    val warnung: String? = null,
    val kortison: Boolean = false,     // blendet den Button zum Ausschleichen (Tablettenrechner) ein
    val quelle: String = ""
)

class Wahl(val text: String, val ziel: Knoten)

class Knoten(val frage: String, val wahlen: List<Wahl> = emptyList(), val ergebnis: Ergebnis? = null)

class Baum(val id: String, val titel: String, val untertitel: String, val start: Knoten)

object BehandlungDaten {

    const val BL = "Penicillin/Cephalosporine"
    const val SULF = "Sulfonamide"
    const val FQ = "Fluorchinolone"
    const val AG = "Aminoglykoside (Neomycin, Gentamicin)"

    private const val FI = "Dosierung, wo die Leitlinie keine nennt: übliche Fachinformationsdosierung/Praxisstandard."

    private fun frage(f: String, vararg w: Pair<String, Knoten>): Knoten =
        Knoten(f, w.map { Wahl(it.first, it.second) })

    private fun ende(x: Ergebnis): Knoten = Knoten(x.diagnose, emptyList(), x)

    val baeume: List<Baum> by lazy {
        listOf(uveitis(), konjunktivitis(), hornhaut(), glaukom(), lidOrbita(), sehnerv())
    }

    // ---------------------------------------------------------------
    // Wiederverwendete Medikamente
    // ---------------------------------------------------------------

    private fun steroidAT(dosis: String) = Med(
        "Prednisolonacetat 1 % AT (z. B. Inflanefran forte) oder Dexamethason 0,1 % AT", dosis,
        kind = "Kinder: Leitlinie gilt für Erwachsene; bei JIA-Uveitis S2k-Leitlinie 045-012 beachten. Tensio engmaschig (Steroid-Response)."
    )

    private fun zyklo(dosis: String) = Med(
        "Scopolamin 0,25 % AT (von der Leitlinie bevorzugt) oder Cyclopentolat 1 % AT", dosis,
        kind = "Kinder: Cyclopentolat/Atropin nur in niedriger Konzentration (systemische Wirkung), Rücksprache Kinderaugenheilkunde."
    )

    private fun cosopt(dosis: String) = Med(
        "Dorzolamid 2 % + Timolol 0,5 % AT (z. B. Cosopt)", dosis,
        schwanger = "Timolol gilt als 1. Wahl, Dorzolamid in der Schwangerschaft zurückhaltend (v. a. 1. Trimester) – Rücksprache Gynäkologie.",
        allergie = mapOf(SULF to "Dorzolamid ist ein Sulfonamid-Derivat: bei Sulfonamidallergie Vorsicht (Kreuzreaktion möglich) → Brimonidin als Alternative."),
        asthmaHerz = "!Timolol: nicht bei Asthma/COPD, Bradykardie, AV-Block oder Herzinsuffizienz → Dorzolamid allein 3×/d oder Brimonidin 2×/d.",
        kind = "Kinder: Timolol nur nach Rücksprache (Bradykardie, Bronchospasmus)."
    )

    private fun timolol(dosis: String) = Med(
        "Timolol 0,5 % AT", dosis,
        asthmaHerz = "!Timolol: nicht bei Asthma/COPD, Bradykardie, AV-Block oder Herzinsuffizienz → Brimonidin 2–3×/d oder Dorzolamid 2–3×/d.",
        kind = "Kinder: Timolol nur nach Rücksprache (Bradykardie, Bronchospasmus)."
    )

    private fun brimonidin(dosis: String) = Med(
        "Brimonidin 0,2 % AT (Alphagan)", dosis,
        kind = "Kinder unter 2 Jahren kontraindiziert, bis 12 Jahre zurückhaltend (ZNS-Depression)."
    )

    private fun acetazolamid(dosis: String) = Med(
        "Acetazolamid (Diamox/Glaupax)", dosis,
        schwanger = "!Acetazolamid systemisch in Schwangerschaft/Stillzeit meiden → lokale Therapie; Osmotherapie nur nach Rücksprache.",
        allergie = mapOf(SULF to "!Acetazolamid: Sulfonamidallergie → Alternative Mannitol 10–20 % 1–2 g/kg KG i.v. (Herz/Niere beachten)."),
        niere = "!Acetazolamid bei Niereninsuffizienz vermeiden (Azidose, Kalium) → Mannitol 1–2 g/kg KG i.v. nur nach Rücksprache."
    )

    private fun predniSys(dosis: String, kg: Double, max: Double) = Med(
        "Prednisolon p.o. (morgens)", dosis,
        kgMg = kg, gaben = 1, maxTag = max,
        schwanger = "Prednisolon ist in der Schwangerschaft anwendbar (niedrigste wirksame Dosis), Rücksprache Gynäkologie.",
        diabetes = "BZ-Kontrollen engmaschig, Antidiabetika/Insulin anpassen.",
        kind = "Kinder: Wachstums-/Cushing-Risiko – möglichst kurz, Rücksprache Pädiatrie."
    )

    private val ppi = Med("Pantoprazol 40 mg p.o.", "1-0-0 (Magenschutz unter systemischem Kortison, Praxisstandard).")

    private val kalziumD = Med(
        "Calcium 1000 mg + Vitamin D3 1000 IE", "1× täglich (Osteoporoseprophylaxe, bei Kortison > 3 Monate; Knochendichtemessung).",
        niere = "Bei Niereninsuffizienz Calcium-Dosis mit Internist abstimmen."
    )

    private fun hylan(dosis: String) = Med("Hylan 0,3 % AT (Tränenersatz, unkonserviert)", dosis)

    private fun ofloxacin(dosis: String) = Med(
        "Ofloxacin 0,3 % AT (Floxal)", dosis,
        allergie = mapOf(FQ to "!Ofloxacin: Fluorchinolonallergie → Azithromycin-AT (Azyter) 2×/d für 3 Tage (ab 2. Lebensjahr) oder Erythromycin-Augensalbe 3×/d."),
        kind = "Kinder: Moxifloxacin-AT (Vigamox) ab Neugeborenenalter möglich; Azithromycin-AT ab 2. Lebensjahr mit selteneren Gaben."
    )

    private fun moxifloxacin(dosis: String) = Med(
        "Moxifloxacin 0,5 % AT (Vigamox)", dosis,
        allergie = mapOf(FQ to "!Moxifloxacin: Fluorchinolonallergie → fortifizierte Cefazolin-/Ceftazidim-AT nach Hornhautsprechstunde.")
    )

    // ---------------------------------------------------------------
    // Uveitis
    // ---------------------------------------------------------------

    private fun uveitis(): Baum {
        val akut = ende(
            Ergebnis(
                diagnose = "Akute nicht-infektiöse Uveitis anterior (z. B. HLA-B27-assoziiert)",
                meds = listOf(
                    steroidAT("Anfangs stündlich oder häufiger (ggf. unkonserviert), bei Besserung unter augenärztlicher Kontrolle reduzieren; in der Regel mehrwöchige Therapie. Ausschleichphase ggf. Prednisolonacetat 0,5 % oder Loteprednoletabonat 0,5 %."),
                    zyklo("Zur Lösung/Vermeidung hinterer Synechien und gegen Schmerz, z. B. 1–3×/d (Dosis nach Fachinformation)."),
                    cosopt("Bei erhöhtem Druck: Carboanhydrase-Hemmer, Betablocker oder Alpha-Agonist; 1 Tr. 2×/d. Prostaglandine nur nachrangig."),
                    acetazolamid("Nur wenn topisch nicht kontrollierbar: 125–250 mg 2–4×/d, Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Immer: Visus, Spaltlampe (Zellen/Tyndall graduieren), Tensio, Fundus in Mydriasis (mind. bei Erstdiagnose, peripher).",
                    "Sehr schwerer Verlauf (Fibrin, Hypopyon): subkonjunktivale Injektion Dexamethason 2–4 mg; systemisch orale Steroide bei schwerem/beidseitigem Verlauf, hohem Vitreous Haze oder Makulaödem (i.v. Methylprednisolon-Bolus bei besonders schwerem Verlauf).",
                    "Spätestens ab dem 2. Schub Ätiologie klären: Differentialblutbild, CRP/BSG, Lues-Serologie (TPHA/TPPA), Tuberkulose-Test (IGRA), Kreatinin, GOT/GPT, Elektrolyte. Je nach Bild: HLA-B27 (akut fibrinös), Röntgen-Thorax, sIL-2R/ACE, Kammerwasserpunktion.",
                    "HLA-B27 positiv mit Arthritis/entzündlichem Rückenschmerz: Rheumatologie; bei Darmbeschwerden Gastroenterologie.",
                    "Rezidivprophylaxe erwägen bei ≥ 2 Schüben/Jahr oder visusgefährdenden Komplikationen: topisch, oral Langzeitdosis ≤ 5 mg Prednisolon/d (ab > 3 Monaten Vitamin D3 1000 IE, Knochendichte), ggf. DMARDs über Uveitis-Zentrum.",
                    "Operationen am Auge nur im reizfreien Intervall (≥ 3 Monate), perioperativ intensiviert antientzündlich."
                ),
                kontrolle = "Im akuten Schub engmaschig (ggf. täglich); Tensiokontrollen zu Beginn und im Verlauf (steroid- oder entzündungsinduzierter Druck).",
                quelle = "AWMF 045-022 (DOG/BVA, 12/2023). Frequenzen von Zykloplegikum und Drucksenkern nach Fachinformation."
            )
        )
        val herpes = ende(
            Ergebnis(
                diagnose = "Herpetische Uveitis anterior (HSV/VZV)",
                meds = listOf(
                    Med(
                        "Aciclovir p.o.", "Erwachsene initial 5× 400–800 mg täglich. Alternative Valaciclovir 2–3× 500–1000 mg täglich. Dauer nach Verlauf (Leitlinie nennt keine feste Dauer).",
                        niere = "Krea/GFR vor und unter Therapie; Dosis bei Niereninsuffizienz nach Fachinformation reduzieren, ausreichend trinken. Hausärztliche/internistische Kontrollen (Niere, Knochenmark, Leber).",
                        kind = "Kinder: Leitlinie gilt für Erwachsene – Dosierung nach Pädiatrie/Fachinformation."
                    ),
                    Med("Aciclovir 3 % Augensalbe oder Ganciclovir 0,15 % Augengel", "Zusätzlich möglich: 5×/d."),
                    steroidAT("Bei Vorderkammerzellen oder erhöhtem Druck, unter antiviraler Abdeckung. Bei bekannter Steroidresponse Loteprednoletabonat 0,5 %."),
                    zyklo("Bei ausgeprägter Inflammation zur Verhinderung/Lösung posteriorer Synechien."),
                    cosopt("Bei Druckanstieg: Carboanhydrase-Hemmer, Betablocker oder Alpha-Agonist; Prostaglandine/Prostamide nur nachrangig (Herpes-Reaktivierung möglich).")
                ),
                massnahmen = listOf(
                    "Typisch: einseitig, mäßig Zellen, Hornhautendothelpräzipitate, Druckanstieg bei aktiver Entzündung; bei HSV/VZV ziliare Injektion und Symptome; kein Makulaödem. Ein alleiniger Druckanstieg bei sonst ruhigem Auge kann ein Rezidiv sein.",
                    "Vorderkammerpunktion (PCR) bei atypischem Verlauf oder fehlendem Ansprechen. Serologie von HSV/VZV/CMV im Blut soll nicht erfolgen.",
                    "Rezidivprophylaxe bei wiederkehrenden Schüben: Aciclovir 2× 400 mg p.o. bis zu 1 Jahr (kombinierbar mit max. 2×/d topischem Steroid); Alternative Valaciclovir 2× 500 mg.",
                    "Operationen nur im entzündungsfreien Intervall von ≥ 3 Monaten, perioperativ orale Virostatika.",
                    "Hornhaut mit Fluoreszein prüfen – bei Epitheldefekt/Dendriten zusätzlich Hornhaut-Baum."
                ),
                kontrolle = "Nach Grad der Inflammation und Druck; bei Entzündungsfreiheit nach bisherigem Verlauf.",
                quelle = "AWMF 045-027 (DOG/BVA, 08/2022)."
            )
        )
        val cmv = ende(
            Ergebnis(
                diagnose = "Verdacht CMV-assoziierte anteriore Uveitis / Posner-Schlossman-Syndrom",
                meds = listOf(
                    Med(
                        "Valganciclovir p.o.", "Erwachsene initial 2× 900 mg täglich. Rezidivprophylaxe bei gesicherter CMV-Uveitis: 2× 450 mg p.o. täglich oder Ganciclovir 0,15 % Gel topisch.",
                        schwanger = "!Valganciclovir ist in Schwangerschaft/Stillzeit kontraindiziert (teratogen) → Rücksprache Uveitis-Zentrum/Gynäkologie.",
                        niere = "Dosis zwingend nach Kreatinin-Clearance anpassen (Fachinformation); Blutbild-Kontrollen (Knochenmark), internistische Mitbetreuung.",
                        kind = "Kinder: Leitlinie gilt für Erwachsene."
                    ),
                    steroidAT("Bei Vorderkammerzellen oder erhöhtem Druck; bei Steroidresponse Loteprednoletabonat 0,5 %."),
                    cosopt("Druck steht im Vordergrund: Carboanhydrase-Hemmer, Betablocker oder Alpha-Agonist; Prostaglandine nachrangig."),
                    acetazolamid("Bei topisch nicht kontrollierbarem Druck: 125–250 mg 2–4×/d, Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Typisch: geringe Entzündung, ausgeprägter Druckanstieg, einseitig, wiederkehrend.",
                    "Diagnostische Vorderkammerpunktion (PCR) bei klinischem Verdacht auf CMV soll erfolgen.",
                    "Kontrollen und apparative Diagnostik wie beim Offenwinkelglaukom (Gesichtsfeld, RNFL)."
                ),
                kontrolle = "Tensio engmaschig bis zur Normalisierung, danach nach Verlauf.",
                quelle = "AWMF 045-027 (DOG/BVA, 08/2022)."
            )
        )
        val fuchs = ende(
            Ergebnis(
                diagnose = "Fuchs-Uveitis",
                meds = listOf(
                    cosopt("Nur bei erhöhtem Druck: Carboanhydrase-Hemmer, Betablocker oder Alpha-Agonist; Prostaglandine/Prostamide sind hier als Alternative möglich."),
                    acetazolamid("Bei topisch nicht kontrollierbarem Druck: 125–250 mg 2–4×/d, Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Keine topischen oder systemischen Kortikosteroide (kein funktioneller Nutzen, aber Komplikationen). Keine systemische Immunmodulation.",
                    "Typisch: einseitig (ca. 90 %), chronisch, asymptomatisch, sternförmige Endothelpräzipitate über die ganze Hornhaut, verwaschenes Irisstroma, keine hinteren Synechien, oft Glaskörperbeteiligung.",
                    "Bei relevanter Glaskörpertrübung ggf. Pars-plana-Vitrektomie; keine Steroide. Katarakt/Glaukom-OP auch bei Reizzustand möglich.",
                    "Eine Rezidivprophylaxe ist nicht möglich."
                ),
                kontrolle = "Nach Druck und Komplikationen.",
                warnung = "Fuchs-Uveitis nicht mit Kortikosteroiden behandeln.",
                quelle = "AWMF 045-027 (DOG/BVA, 08/2022)."
            )
        )
        val granul = ende(
            Ergebnis(
                diagnose = "Granulomatöse/chronische Uveitis anterior – Systemerkrankung abklären (Sarkoidose, TBC, Lues, Behçet)",
                meds = listOf(
                    steroidAT("Wie bei akuter Uveitis anterior: anfangs stündlich oder häufiger, dann reduzieren."),
                    zyklo("1–3×/d bei Synechiegefahr."),
                    predniSys("Bei schwerem/beidseitigem Verlauf, hohem Vitreous Haze oder Makulaödem: systemisch, Dosis nach Schweregrad (Leitlinie nennt keine feste Dosis; oft 0,5–1 mg/kg KG/d). Erst nach Ausschluss einer Infektion.", 1.0, 80.0)
                ),
                massnahmen = listOf(
                    "Basis: Differentialblutbild, CRP/BSG, Lues (TPHA/TPPA), IGRA, Kreatinin, GOT/GPT, Elektrolyte; plus Röntgen-Thorax, sIL-2R/ACE bei V. a. Sarkoidose.",
                    "Syphilis kann jede Form der Uveitis verursachen; TBC-Test insbesondere bei granulomatöser Form.",
                    "Behçet: plötzlich einsetzende Hypopyon-Iritis mit massiver Zellreaktion – Rheumatologie/Uveitis-Zentrum; bei ungünstiger Prognose Interferon-α oder TNF-Inhibitor.",
                    "Therapie der Grunderkrankung interdisziplinär (Rheumatologie, Pneumologie, Infektiologie).",
                    "Bei anhaltend aktiver oder visusgefährdender Uveitis Zuweisung Uveitis-Zentrum (DMARDs)."
                ),
                kontrolle = "Nach 1 Woche mit Laborergebnissen.",
                kortison = true,
                quelle = "AWMF 045-022 (DOG/BVA, 12/2023)."
            )
        )
        val kind = ende(
            Ergebnis(
                diagnose = "Chronische Uveitis anterior im Kindesalter (V. a. JIA-assoziiert)",
                meds = listOf(
                    Med("Topische Kortikosteroide", "Initial topisch (Details siehe S2k-Leitlinie 045-012), Tensio engmaschig."),
                    Med("Methotrexat", "Steroid-sparend als nächste Stufe, Dosierung durch Kinder-/Jugendrheumatologie."),
                    Med("Adalimumab", "Einziges für die chronische nicht-infektiöse Uveitis anterior bei Kindern ab 2 Jahren zugelassene Biologikum, bei unzureichendem Ansprechen auf konventionelle Therapie; Dosierung nach Fachinformation (nach Körpergewicht).")
                ),
                massnahmen = listOf(
                    "ANA-Bestimmung, Kinderrheumatologie einbinden; regelmäßiges Uveitis-Screening bei JIA.",
                    "Therapieentscheidung interdisziplinär (DOG, DGRh, GKJR) nach S2k-Leitlinie."
                ),
                kontrolle = "Engmaschig nach Aktivität.",
                quelle = "AWMF 045-012 S2k JIA-Uveitis (2021), AWMF 045-022."
            )
        )
        val inter = ende(
            Ergebnis(
                diagnose = "Intermediäre Uveitis (Pars planitis, Glaskörperzellen)",
                meds = listOf(
                    predniSys("Systemisch nach Stufenschema der Leitlinie 24a (meist initial 1 mg/kg KG/d, max. 80 mg); erst nach Ausschluss Lues/TBC. Den Stufenalgorithmus (Kortikosteroide → Ciclosporin A → Adalimumab; Dexamethason-/Fluocinolon-Implantat) bitte in der Leitlinie 24a nachlesen.", 1.0, 80.0),
                    ppi,
                    kalziumD,
                    acetazolamid("Bei Makulaödem (leichtgradig): 125–250 mg 2–4×/d, Kalium kontrollieren (off-label).")
                ),
                massnahmen = listOf(
                    "Typisch: Glaskörperzellen, snowballs/snowbanks; OCT (Makulaödem), FLA (Vaskulitis).",
                    "ca. 10–15 % entwickeln im Verlauf eine MS: MRT-Diagnostik und Neurologie einbinden. Infektiöse Ursachen (Lues, TBC) ca. 1 %: ausschließen.",
                    "Einseitiges Makulaödem: parabulbäres kristallines Triamcinolon 20–40 mg möglich (Stellungnahme DOG/RG/BVA 2014).",
                    "Chronischer/therapieresistenter Verlauf: Uveitis-Zentrum (Steroid-sparende Immunsuppression, Adalimumab)."
                ),
                kontrolle = "Nach 1–2 Wochen (Visus, OCT, Tensio).",
                kortison = true,
                quelle = "DOG/BVA-Leitlinie 24a (06/2020); Stellungnahme zur intravitrealen Therapie des Makulaödems bei Uveitis (2014). Initialdosis 1 mg/kg ist gängige Praxis, bitte im Algorithmus der LL 24a prüfen."
            )
        )
        val toxo = ende(
            Ergebnis(
                diagnose = "Verdacht Toxoplasmose-Retinochorioiditis",
                meds = listOf(
                    Med(
                        "Clindamycin p.o.", "300 mg 4×/d (in Deutschland am häufigsten gewählt, Umfrage 2022); Dauer meist 4–6 Wochen.",
                        niere = "Keine Dosisreduktion nötig; bei Durchfall (C. difficile) abbrechen."
                    ),
                    Med(
                        "Trimethoprim/Sulfamethoxazol (Cotrimoxazol forte 960 mg) p.o.", "1-0-1 für 4–6 Wochen als Alternative. Sekundärprophylaxe bei Rezidiven: 160/800 mg 3× pro Woche über 12 Monate.",
                        schwanger = "!Cotrimoxazol in der Schwangerschaft (v. a. 1. Trimester) meiden → Rücksprache Gynäkologie/Infektiologie.",
                        allergie = mapOf(SULF to "!Cotrimoxazol: Sulfonamidallergie → Clindamycin."),
                        niere = "Bei GFR 15–30 Dosis halbieren, bei GFR < 15 meiden.",
                        kind = "Kinder: Trimethoprim 6 mg/kg KG/d in 2 Gaben (Fachinformation)."
                    ),
                    predniSys("Zusätzlich nur bei Läsion nahe Makula/Papille oder starker Vitritis, frühestens unter antiparasitärer Abdeckung: z. B. 0,5–1 mg/kg KG/d (Praxisstandard, in der Leitliteratur nicht fest geregelt).", 0.5, 80.0),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: weißlicher Herd neben pigmentierter Narbe mit Vitritis. Diagnose primär klinisch; Serologie hat begrenzten Wert (hohe Durchseuchung in Deutschland).",
                    "Es gibt in Deutschland keinen einheitlichen Goldstandard (Umfrage DOG/RG 2022: Clindamycin 40 %, Pyrimethamin/Sulfadiazin 32 %, TMP/SMX 19 %). Pyrimethamin/Sulfadiazin + Folinsäure bitte über Uveitis-Zentrum/Infektiologie.",
                    "Steroid nie ohne antiparasitäre Therapie. Kleine periphere Herde bei Immunkompetenten können beobachtet werden.",
                    "Immunsuppression/HIV: immer behandeln."
                ),
                kontrolle = "Nach 1 Woche, dann alle 2 Wochen (Herdgröße, Vitritis, Visus).",
                kortison = true,
                quelle = "Umfrage DOG-Sektion Uveitis/RG (Ophthalmologie 2022); Rezidivprophylaxe-Übersicht (Klin Monatsbl 2020). Keine deutsche S-Leitlinie gefunden."
            )
        )
        val arn = ende(
            Ergebnis(
                diagnose = "Verdacht akute Retinanekrose (ARN, HSV/VZV) – NOTFALL",
                meds = listOf(
                    Med(
                        "Aciclovir i.v.", "10 mg/kg KG alle 8 h (= 30 mg/kg/d) für 14 Tage, danach oral Aciclovir 5× 800 mg täglich weiter (Absprache Uveitis-Zentrum).",
                        kgMg = 30.0, gaben = 3,
                        niere = "Dosis nach Kreatinin-Clearance anpassen (Fachinformation), auf ausreichende Hydrierung achten."
                    ),
                    Med("Prednison/Prednisolon p.o.", "40–60 mg täglich zusätzlich nur bei okklusiver Vaskulopathie oder Optikusneuropathie (Uveitis-Zentrum)."),
                    Med("Acetylsalicylsäure", "Im akuten Stadium oft zusätzlich empfohlen (nach Absprache; Blutungsrisiko beachten).")
                ),
                massnahmen = listOf(
                    "Sofortige stationäre Aufnahme und Rücksprache OA/Uveitis-Zentrum.",
                    "Vorderkammer-/Glaskörperpunktion (PCR HSV/VZV/CMV); Therapie nicht auf das Ergebnis warten.",
                    "Bei früh erkannter ARN auch orales Aciclovir/Valaciclovir plus intravitreales Foscarnet möglich; Alternativen Ganciclovir, Foscarnet.",
                    "Typisch: Vitritis, Schmerz, periphere Netzhautnekrosen mit rascher Progression nach zentral. DD CMV-Retinitis, PORN, Lues, Toxoplasmose.",
                    "HIV-Test/Immunstatus; Netzhautablösung als Spätkomplikation."
                ),
                kontrolle = "Täglich Visus, Fundus, Dokumentation; klinische Stabilität nach 48–72 h erwartbar.",
                warnung = "Rasch progrediente Nekrose bedroht das Auge – keine Verzögerung.",
                quelle = "Übersicht Universitäts-Augenklinik Freiburg (Th. Neß, Akute Retinanekrose)."
            )
        )
        val posteriorUnklar = ende(
            Ergebnis(
                diagnose = "Posteriore Uveitis / Panuveitis – Ursache unklar",
                meds = emptyList(),
                massnahmen = listOf(
                    "FLA, OCT, Fundusfoto; bei Visus-/Makulabeteiligung zeitnah.",
                    "Infektiöse Ursachen (Lues, TBC, Toxoplasmose, Herpesviren, CMV) vor Immunsuppression ausschließen.",
                    "Nicht-infektiöse posteriore Uveitis: Stufenschema der Leitlinie 24b (Kortikosteroide, Ciclosporin A, Adalimumab, Dexamethason-Implantat) – Zuweisung Uveitis-Zentrum.",
                    "Labor: CRP/BSG, Lues, IGRA, Differentialblutbild, Kreatinin, Leber; ggf. HLA-A29 (Birdshot), HLA-B51 (Behçet), sIL-2R/ACE; Rheumatologie bei Systemverdacht."
                ),
                kontrolle = "Kurzfristig innerhalb weniger Tage.",
                warnung = "Kein Kortison vor Ausschluss einer Infektion.",
                quelle = "DOG/BVA-Leitlinie 24b nicht-infektiöse Uveitis posterior; AWMF 045-022 (Labor)."
            )
        )

        val q1 = frage(
            "Welches Bild passt am besten?",
            "Akut, meist einseitig, fibrinös, nicht granulomatös (z. B. HLA-B27)" to akut,
            "Einseitig, mäßig Zellen, Endothelpräzipitate, Druckanstieg, Hornhautödem (V. a. Herpes: HSV/VZV)" to herpes,
            "Kaum Reizung, ausgeprägter Druckanstieg, wiederkehrend (V. a. CMV/Posner-Schlossman)" to cmv,
            "Streng einseitig, chronisch, asymptomatisch, sternförmige Beschläge, keine Synechien (Fuchs)" to fuchs,
            "Granulomatös, chronisch/beidseits oder Hypopyon (Sarkoidose, TBC, Lues, Behçet)" to granul,
            "Kind/Jugendlicher mit chronischer Uveitis anterior (V. a. JIA)" to kind
        )
        val q2 = frage(
            "Welches Bild passt am besten?",
            "Weißlicher Herd neben pigmentierter Narbe, Vitritis (V. a. Toxoplasmose)" to toxo,
            "Rasch progrediente, nekrotisierende Retinitis (V. a. ARN) – Notfall" to arn,
            "Multifokal oder unklar" to posteriorUnklar
        )
        val start = frage(
            "Wo sitzt die Entzündung?",
            "Vorderkammer (Iritis/Iridozyklitis)" to q1,
            "Glaskörper (Zellen, Pars planitis)" to inter,
            "Netzhaut/Aderhaut (Herd, Retinitis, Vaskulitis)" to q2
        )
        return Baum("uveitis", "Uveitis", "Nach DOG/BVA-Leitlinien: anterior, intermediär, posterior", start)
    }

    // ---------------------------------------------------------------
    // Bindehaut
    // ---------------------------------------------------------------

    private fun konjunktivitis(): Baum {
        val viral = ende(
            Ergebnis(
                diagnose = "Verdacht virale Konjunktivitis (Keratokonjunktivitis epidemica, Adenoviren)",
                meds = listOf(
                    hylan("1 Tr. 4–5×/d (bei Bedarf häufiger), kühlen.")
                ),
                massnahmen = listOf(
                    "Typisch: einseitiger Beginn, Übergreifen auf das 2. Auge, Follikel, präaurikuläre Lymphknoten, wässrig-schleimiges Sekret, oft Infekt.",
                    "Antibiotika bei viraler Genese nicht indiziert; Kortison initial nicht.",
                    "Hochansteckend: Händedesinfektion, Handtücher nicht teilen, Praxis-/Gerätedesinfektion; Tonometrie nur bei Glaukomverdacht (Übertragung!).",
                    "Krankschreibung ca. 1 Woche; nach Abheilen (ca. 14 Tage) Hornhaut kontrollieren; zentrale Stellata-Herde mit Visusminderung: Hornhautsprechstunde.",
                    "Abgrenzung: Iritis (Lichtscheu, Tyndall), Hornhautbeteiligung, Glaukomanfall."
                ),
                kontrolle = "In 1 Woche.",
                quelle = "Praxisstandard; DOG/BVA-Leitlinie 12 (Abgrenzung, Tonometrie). Keine Substanzempfehlung in der Leitlinie."
            )
        )
        val bakt = ende(
            Ergebnis(
                diagnose = "Bakterielle Konjunktivitis",
                meds = listOf(
                    ofloxacin("1 Tr. 4×/d (bis 5×/d) für 5–7 Tage (Leitlinie nennt nur „topische Antibiotika“, Substanz/Dosis nach Fachinformation)."),
                    hylan("1 Tr. 4–5×/d")
                ),
                massnahmen = listOf(
                    "Typisch: eitrig-schleimiges Sekret, Wimpern verklebt; Hornhaut, Sklera und Iris nicht primär beteiligt.",
                    "Kontaktlinsenpause, Linsen gründlich reinigen, Behälter wechseln.",
                    "Abstrich (Bakterien/Chlamydien, ggf. Resistenz) bei Nichtansprechen auf Antibiotika.",
                    "Gesicherte Chlamydien: systemisch z. B. Azithromycin 500 mg/d für 3 Tage nach Absprache mit Gynäkologe/Hausarzt, Mitbehandlung des Partners.",
                    "Rezidivierend: Tränenwege prüfen (Spülung), ggf. operative Sanierung."
                ),
                kontrolle = "Abhängig vom Verlauf; immer ambulant.",
                quelle = "DOG/BVA-Leitlinie 12 (08/2011). " + FI
            )
        )
        val allerg = ende(
            Ergebnis(
                diagnose = "Allergische Konjunktivitis",
                meds = listOf(
                    Med(
                        "Azelastin 0,05 % AT (alternativ Ketotifen 0,025 %)",
                        "1 Tr. 2×/d (bis 4×/d) für die Dauer der Exposition.",
                        schwanger = "Azelastin in der Schwangerschaft zurückhaltend (v. a. 1. Trimester) → Cromoglicinsäure 2 %-AT 4×/d bevorzugen.",
                        kind = "Kinder: Azelastin-AT ab 4 Jahren, Ketotifen-AT ab 3 Jahren; jüngere: Cromoglicinsäure."
                    ),
                    Med("Cromoglicinsäure 2 % AT (Mastzellstabilisator)", "1 Tr. 4×/d, wirkt erst nach Tagen; ideal prophylaktisch ca. 1 Monat vor erwartetem Pollenflug."),
                    hylan("1 Tr. 4–5×/d (Allergenspülung)")
                ),
                massnahmen = listOf(
                    "Typisch: Juckreiz, Chemosis, wässriges Sekret, saisonal oder nach Allergenkontakt.",
                    "Kalte Umschläge, Allergenkarenz, Augen nicht reiben.",
                    "Frühzeitiger Beginn mit Mastzellstabilisatoren/Antihistaminika verhindert viele Probleme; bei Vernal-/atopischer Keratokonjunktivitis oder Hornhautbeteiligung Facharzt/Hornhautsprechstunde (ggf. Ciclosporin, Steroid)."
                ),
                kontrolle = "Nach 1–2 Wochen.",
                quelle = "Praxisstandard; Hinweise zu frühzeitigem Therapiebeginn aus DOG/BVA-Fortbildung. " + FI
            )
        )
        val keine = ende(
            Ergebnis(
                diagnose = "Kein typisches Konjunktivitis-Bild – ernste Ursache ausschließen",
                meds = emptyList(),
                massnahmen = listOf(
                    "Bei jedem roten Auge Ursachen außerhalb der Bindehaut ausschließen: Glaukomanfall, Iritis, (Epi-)Skleritis, Dakryoadenitis/-zystitis, Hordeolum, Hornhautfremdkörper.",
                    "Hornhaut mit Fluoreszein, Tensio (bei Glaukomverdacht), Vorderkammer, Pupillen; dann passenden Baum wählen (Hornhaut, Uveitis, Glaukom)."
                ),
                kontrolle = "Direkt weiter abklären.",
                warnung = "Nicht als Konjunktivitis behandeln, bevor Hornhaut, Vorderkammer und Druck beurteilt sind.",
                quelle = "DOG/BVA-Leitlinie 12 (Differentialdiagnose rotes Auge)."
            )
        )
        val start = frage(
            "Hauptbefund?",
            "Wässrig, Follikel, präaurikuläre Lymphknoten, oft nach Infekt" to viral,
            "Eitrig-schleimig, Wimpern verklebt" to bakt,
            "Juckreiz, Chemosis, saisonal/Allergen" to allerg,
            "Stark einseitig, Schmerz, Lichtscheu, Visus ↓" to keine
        )
        return Baum("konjunktivitis", "Rotes Auge / Konjunktivitis", "Viral, bakteriell, allergisch", start)
    }

    // ---------------------------------------------------------------
    // Hornhaut
    // ---------------------------------------------------------------

    private fun hornhaut(): Baum {
        val klein = ende(
            Ergebnis(
                diagnose = "Kontaktlinsen-assoziiertes kleines Hornhautinfiltrat",
                meds = listOf(
                    moxifloxacin("1 Tr. 5–6×/d (alternativ Ofloxacin 5×/d), bei Besserung reduzieren."),
                    hylan("1 Tr. 4–5×/d")
                ),
                massnahmen = listOf(
                    "Kontaktlinsenkarenz, Linsen/Behälter entsorgen.",
                    "Bei Zunahme, Schmerz, zentraler Lage oder Hypopyon: Scraping und Aufnahme (Ulkus-Baum).",
                    "Infektallergische marginale Keratitis: Kortikosteroid-Antibiotika-Kombination nach Facharzt."
                ),
                kontrolle = "Nach 1–2 Tagen, dann alle 2–3 Tage.",
                quelle = "DOG/BVA-Leitlinie 13 Keratitis (2011). " + FI
            )
        )
        val ulkus = ende(
            Ergebnis(
                diagnose = "Infektiöses Hornhautulkus (bakteriell)",
                meds = listOf(
                    moxifloxacin("Breitspektrum, z. B. stündlich (bis zu viertelstündlich je nach Stadium), nach 48 h reduzieren."),
                    Med(
                        "Fortifizierte Antibiotika-AT (Cefazolin 50 mg/ml, Tobramycin 9–14 mg/ml oder Ceftazidim 50 mg/ml)",
                        "Bei schwerem/zentralem Ulkus im Wechsel mit Moxifloxacin stündlich (Apothekenzubereitung; AAO-Konzentrationen).",
                        allergie = mapOf(
                            BL to "!Cefazolin/Ceftazidim: Betalaktamallergie → Vancomycin 25–50 mg/ml oder Fluorchinolon, Rücksprache Hornhautsprechstunde.",
                            AG to "!Tobramycin: Aminoglykosidallergie → Ceftazidim oder Fluorchinolon."
                        )
                    ),
                    zyklo("1–2×/d (Schmerz, Synechienprophylaxe)."),
                    hylan("Stündlich (unkonserviert)")
                ),
                massnahmen = listOf(
                    "Erregerdiagnostik (Scraping/Kultur/PCR) vor Therapiebeginn; Kontaktlinsen absetzen.",
                    "Stationäre Aufnahme bei zentralem/großem Ulkus oder Hypopyon; tägliche Kontrolle.",
                    "Bei Pilzverdacht: gezielte Antimykotika (z. B. Natamycin 5 %, Voriconazol); keine Steroide vor Erregersicherung.",
                    "Therapieresistenz/Perforationsgefahr: Hornhautzentrum (Amnion, Crosslinking, Keratoplastik).",
                    "Bei Komplikationen tieferer Abschnitte/foudroyantem Verlauf: systemische Therapie."
                ),
                kontrolle = "Täglich; stationär bei Bedarf.",
                warnung = "Perforationsgefahr – bei Seidel-positiv sofort OP-Planung.",
                quelle = "DOG/BVA-Leitlinie 13 Keratitis (2011); AAO Preferred Practice Pattern Bakterielle Keratitis (dt. Übersetzung 2020)."
            )
        )
        val herpes = ende(
            Ergebnis(
                diagnose = "Epitheliale Herpeskeratitis (Keratitis dendritica/geografisches Ulkus)",
                meds = listOf(
                    Med("Ganciclovir 0,15 % Augengel (Virgan) oder Aciclovir 3 % Augensalbe", "5×/d bis zum Epithelschluss, danach ausschleichen."),
                    Med(
                        "Aciclovir p.o.", "400 mg 5×/d (bei ausgedehntem Befund, Immunsuppression, Kindern); bei Bedarf bis 800 mg 5×/d.",
                        niere = "Krea/GFR bestimmen, Dosis bei Niereninsuffizienz nach Fachinformation reduzieren."
                    ),
                    hylan("1 Tr. 5×/d (unkonserviert)")
                ),
                massnahmen = listOf(
                    "Typisch: Dendritenfigur oder geografisches Ulkus, Hornhautsensibilität vermindert.",
                    "KEIN Kortison bei epithelialer Keratitis.",
                    "Topische Virostatika sind epitheltoxisch – Dauer begrenzen.",
                    "Stromale Keratitis oder Endotheliitis: Hornhautsprechstunde; topisches Steroid nur unter antiviraler Abdeckung.",
                    "Rezidivprophylaxe bei häufigen Rezidiven: Aciclovir 2× 400 mg p.o. (analog Uveitis-Leitlinie)."
                ),
                kontrolle = "Alle 2–3 Tage bis Epithelschluss.",
                quelle = "Dosierung der Nukleosidanaloga analog AWMF 045-027; Keratitis: DOG/BVA-Leitlinie 13."
            )
        )
        val acanth = ende(
            Ergebnis(
                diagnose = "Verdacht Akanthamöben-Keratitis",
                meds = listOf(
                    Med("Polyhexanid (PHMB) 0,02 % AT", "Anfangs stündlich Tag und Nacht, über Wochen ausschleichen, Gesamtdauer Monate (Schema des Behandlungszentrums)."),
                    Med("Propamidin 0,1 % AT", "Kombination mit Polyhexanid (in Deutschland nicht im Handel – Import/Rezeptur über Zentrum)."),
                    zyklo("1–2×/d (Schmerz, Synechien).")
                ),
                massnahmen = listOf(
                    "Typisch: Kontaktlinsenträger, Süßwasserkontakt, Ringinfiltrat, Schmerz überproportional.",
                    "Abrasio/Scraping und Kontaktlinse zur PCR/Kultur; frühzeitig Zuweisung Hornhautzentrum.",
                    "Steroide umstritten, höchstens später und unter Erregerabdeckung."
                ),
                kontrolle = "Engmaschig (Tage).",
                warnung = "Frühe Diagnose entscheidet über das Ergebnis.",
                quelle = "DOG/BVA-Leitlinie 13 Keratitis (2011): Akanthamöben: Neomycin + Propamidin (+ Biguanide); Dosierung durch Hornhautzentrum."
            )
        )
        val erosio = ende(
            Ergebnis(
                diagnose = "Rezidivierende Hornhauterosion",
                meds = listOf(
                    hylan("Stündlich (unkonserviert), nachts Gel/Salbe"),
                    Med(
                        "Ofloxacin 0,3 % AT (unkonserviert)", "1 Tr. 4×/d, solange Verbandskontaktlinse getragen wird.",
                        allergie = mapOf(FQ to "!Ofloxacin: Fluorchinolonallergie → Erythromycin-Augensalbe 3×/d.")
                    )
                ),
                massnahmen = listOf(
                    "Verbandskontaktlinse über 14 Tage bis mehrere Wochen; Wechsel alle 7–10 Tage.",
                    "Bei erneuten Rezidiven: phototherapeutische Keratektomie (PTK); Rezidive auch danach möglich – aufklären."
                ),
                kontrolle = "Nach 1 Woche, dann nach Befund.",
                quelle = "Praxisstandard (Hornhaut). " + FI
            )
        )
        val fk = ende(
            Ergebnis(
                diagnose = "Fremdkörper-Erosio / Hornhautabrasio",
                meds = listOf(
                    ofloxacin("1 Tr. 4–5×/d"),
                    hylan("1 Tr. 5×/d bis 2-stündlich"),
                    Med("Dexpanthenol-Augensalbe", "3–5×/d; initial Salbenverband (nicht bei Kontaktlinsenträgern ohne Rücksprache).")
                ),
                massnahmen = listOf(
                    "Fremdkörper nach Lokalanästhesie entfernen; Rostring vorsichtig ausbohren.",
                    "Subtarsaler Fremdkörper (vertikale Kratzspuren): Oberlid ektropionieren.",
                    "Bulbusperforation ausschließen (Seidel); Tetanusschutz prüfen."
                ),
                kontrolle = "Am nächsten Tag.",
                quelle = "Praxisstandard. " + FI
            )
        )
        val start = frage(
            "Befund an der Hornhaut?",
            "Kleines, randständiges Infiltrat, Kontaktlinsenträger, wenig Schmerz" to klein,
            "Großes/zentrales Infiltrat bzw. Ulkus, Hypopyon, deutlicher Schmerz" to ulkus,
            "Dendritische oder geografische Figur, Sensibilität ↓" to herpes,
            "Ringinfiltrat, Schmerz überproportional, Kontaktlinse/Süßwasser" to acanth,
            "Rezidivierende Erosio (Schmerz morgens beim Öffnen)" to erosio,
            "Fremdkörper oder Erosio nach Trauma" to fk
        )
        return Baum("hornhaut", "Hornhaut", "Infiltrat, Ulkus, Herpes, Akanthamöben, Erosio", start)
    }

    // ---------------------------------------------------------------
    // Glaukom / Augendruck
    // ---------------------------------------------------------------

    private fun glaukom(): Baum {
        val winkelblock = ende(
            Ergebnis(
                diagnose = "Akuter Winkelblock (akuter Glaukomanfall)",
                meds = listOf(
                    acetazolamid("500 mg einmalig i.v. (langsam), danach 250 mg p.o. 4×/d; Kalium kontrollieren. Vorher Sulfonamidallergie, Sichelzellanämie und Niere abklären."),
                    timolol("1 Tr. sofort, dann 2×/d."),
                    brimonidin("Alternativ/zusätzlich Apraclonidin 1 %: 1 Tr. sofort, dann 2–3×/d."),
                    Med(
                        "Pilocarpin 2 % AT", "1 Tr., ggf. 2–4 Dosen im Abstand von 15 Minuten, dann 4×/d; keine intensive Dauergabe, nie über 4 %. Wirkt erst bei Druck unter ca. 40–50 mmHg.",
                        asthmaHerz = "Pilocarpin bei Asthma/COPD vorsichtig (Bronchokonstriktion)."
                    ),
                    Med("Prednisolonacetat 1 % oder Dexamethason 0,1 % AT", "1 Tr. 4×/d (entzündungshemmend, Hornhautödem/Vorderkammerreiz)."),
                    Med(
                        "Mannitol 10–20 % i.v.", "1–2 g/kg KG einmalig als Infusion, wenn der Druck nach 1–2 h nicht ausreichend sinkt (Alternative: Glycerol p.o. 1–1,5 g/kg KG).",
                        kgMg = 1000.0, gaben = 1,
                        niere = "Mannitol bei Herz-/Niereninsuffizienz nur nach Rücksprache (Volumenbelastung).",
                        diabetes = "Glycerol p.o. bei Diabetes kontraindiziert → Isosorbid oder Mannitol."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: Schmerz, Hornhautödem, mittelweite lichtstarre Pupille, steinharter Bulbus, Druck meist > 40 mmHg, flache Vorderkammer, Übelkeit/Erbrechen.",
                    "Analgetika und Antiemetika nach Bedarf; Patient aufrecht/Kopf hoch.",
                    "Druck nach 1 h kontrollieren; bei fehlender Senkung Vorderkammerpunktion, Laser-Iridoplastik oder Pupilloplastik als Optionen.",
                    "Definitive Therapie: Laser-Iridotomie (nicht bei ausgeprägtem Hornhautödem oder zu hohem Druck); nach Druckabfall erneut Gonioskopie. Am Partnerauge prophylaktische Iridotomie.",
                    "Bei gleichzeitiger Katarakt und Druck > 55 mmHg kann eine Katarakt-OP als definitive Therapie erwogen werden."
                ),
                kontrolle = "Druck nach 1 h, dann mehrfach täglich; Visus, Gonioskopie nach Druckabfall.",
                warnung = "Absoluter Notfall – Drucksenkung ohne Verzögerung, dann Laser-Iridotomie.",
                quelle = "Internationale Standards (NHS-Leitlinie Acute Angle-Closure 2022, Community Eye Health 2018, APGS-Konsens 2025); keine deutsche S-Leitlinie gefunden."
            )
        )
        val steroid = ende(
            Ergebnis(
                diagnose = "Steroid-Response / Druckanstieg bei Entzündung (okuläre Hypertension)",
                meds = listOf(
                    Med("Loteprednoletabonat 0,5 % AT (Lotemax)", "Umstellung des Steroids bei bekannter Steroidresponse (LL-Empfehlung); Dosis nach Entzündung, 2–4×/d."),
                    cosopt("Carboanhydrase-Hemmer, Betablocker oder Alpha-Agonist primär: 1 Tr. 2×/d."),
                    brimonidin("1 Tr. 2–3×/d."),
                    acetazolamid("Bei topisch nicht kontrollierbarem Druck: 125–250 mg 2–4×/d, Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Prostaglandine/Prostamide bei Uveitis nur nachrangig.",
                    "Steroid reduzieren oder absetzen bzw. auf schwächeren Wirkstoff umstellen; Druck vor und unter Therapie kontrollieren.",
                    "Gonioskopie, Papille/RNFL/Gesichtsfeld wie beim Offenwinkelglaukom."
                ),
                kontrolle = "Tensio nach 3–7 Tagen.",
                quelle = "AWMF 045-022 und 045-027 (Drucksenkung, Steroidresponse)."
            )
        )
        val nvg = ende(
            Ergebnis(
                diagnose = "Neovaskularisationsglaukom (Rubeosis iridis)",
                meds = listOf(
                    Med("Dexamethason 0,1 % AT", "1 Tr. 3–4×/d (Entzündung eindämmen)."),
                    zyklo("1–3×/d (Schmerz, Synechien)."),
                    cosopt("1 Tr. 2×/d."),
                    acetazolamid("Bei hohem Druck 125–250 mg 2–4×/d, Kalium kontrollieren.")
                ),
                massnahmen = listOf(
                    "Ursache suchen/behandeln: ischämische Netzhauterkrankung (diabetische Retinopathie, Zentralvenenverschluss).",
                    "Anti-VEGF (IVOM) und panretinale Laserkoagulation; drucksenkende OP/Zyklophotokoagulation über Glaukomsprechstunde.",
                    "Keine Prostaglandin-Analoga."
                ),
                kontrolle = "Wöchentlich bis zur Stabilisierung.",
                quelle = "Lehrbuchstandard; in dieser Recherche nicht einzeln gegen eine Leitlinie geprüft. " + FI
            )
        )
        val powg = ende(
            Ergebnis(
                diagnose = "Primär chronisches Offenwinkelglaukom – Therapiestart",
                meds = listOf(
                    Med(
                        "Latanoprost 0,005 % AT", "1 Tr. abends (0-0-1), nicht häufiger; erwartete Drucksenkung ca. 25–35 %.",
                        schwanger = "!Prostaglandin-Analoga in Schwangerschaft/Stillzeit meiden → Timolol 0,5 % 2×/d (1. Wahl).",
                        kind = "Kinder: nur nach Rücksprache (Kinderglaukom ist Spezialindikation)."
                    ),
                    timolol("Alternative/Zusatz: 1 Tr. 1–2×/d."),
                    cosopt("Bei unzureichender Wirkung statt Monotherapie: 1 Tr. 2×/d.")
                ),
                massnahmen = listOf(
                    "Ausgangsstatus: Gesichtsfeld (30-2), Papille/RNFL-OCT, Pachymetrie, Gonioskopie.",
                    "Zieldruck individuell festlegen; EGS-Leitlinie (5. Auflage) als Referenz.",
                    "Prostaglandine meiden bei Uveitis, Herpeskeratitis, zystoidem Makulaödem.",
                    "Bei unzureichender Wirkung: Kombination, SLT oder OP."
                ),
                kontrolle = "Tensio nach 4–6 Wochen, dann nach Verlauf.",
                quelle = "Lehrbuchstandard/EGS-Prinzipien; in dieser Recherche nicht einzeln gegen DOG/EGS geprüft. " + FI
            )
        )
        val start = frage(
            "Welche Situation liegt vor?",
            "Akuter Winkelblock (Schmerz, Hornhautödem, mittelweite starre Pupille, Druck hoch)" to winkelblock,
            "Druckanstieg bei Uveitis oder unter Steroid" to steroid,
            "Neovaskularisationsglaukom (Rubeosis)" to nvg,
            "Neu diagnostiziertes Offenwinkelglaukom – Therapiestart" to powg
        )
        return Baum("glaukom", "Glaukom / Augendruck", "Winkelblock, Steroid-Response, Rubeosis, POWG", start)
    }

    // ---------------------------------------------------------------
    // Lider und Orbita
    // ---------------------------------------------------------------

    private fun lidOrbita(): Baum {
        val hordeolum = ende(
            Ergebnis(
                diagnose = "Hordeolum (Gerstenkorn)",
                meds = listOf(
                    Med(
                        "Erythromycin-Augensalbe", "3×/d auf den Lidrand für 5–7 Tage (optional, vor allem bei Begleitkonjunktivitis).",
                        allergie = mapOf(AG to "Bei Aminoglykosidallergie keine Gentamicin-/Neomycin-Salbe verwenden.")
                    )
                ),
                massnahmen = listOf(
                    "Wärme/Rotlicht 3×/d für ca. 10 Minuten, Lidkantenpflege zur Rezidivprophylaxe.",
                    "Bei Abszess/Persistenz: Inzision.",
                    "Chalazion (schmerzlos, derber Knoten): Wärme und Massage, bei Persistenz nach 4–6 Wochen Exzision oder Triamcinolon-Injektion."
                ),
                kontrolle = "Nach 1 Woche.",
                quelle = "Praxisstandard (keine Leitlinie ausgewertet). " + FI
            )
        )
        val blepharitis = ende(
            Ergebnis(
                diagnose = "Blepharitis posterior / Meibom-Drüsen-Dysfunktion",
                meds = listOf(
                    Med(
                        "Doxycyclin 100 mg p.o.", "1-0-0 für 4 Wochen (alternativ niedrig dosiert 40 mg).",
                        schwanger = "!Doxycyclin (Tetrazykline) in Schwangerschaft/Stillzeit kontraindiziert → Lidkantenhygiene, Erythromycin-Augensalbe auf die Lidkante.",
                        kind = "!Tetrazykline unter 8 Jahren kontraindiziert → Lidkantenhygiene, Erythromycin-Augensalbe."
                    ),
                    hylan("4–5×/d, Lidkantenpflege 2×/d")
                ),
                massnahmen = listOf(
                    "Warme Kompresse, Lidrandmassage, Lidrandreinigung täglich.",
                    "Doxycyclin: Phototoxizität (Sonnenschutz)."
                ),
                kontrolle = "Nach 4–6 Wochen.",
                quelle = "Praxisstandard (keine Leitlinie ausgewertet). " + FI
            )
        )
        val praeseptal = ende(
            Ergebnis(
                diagnose = "Präseptale Lidphlegmone (Periorbitalphlegmone)",
                meds = listOf(
                    Med(
                        "Amoxicillin/Clavulansäure 875/125 mg p.o.", "1-0-1 für 7–10 Tage (initial gegen Sinusitis-Erreger).",
                        allergie = mapOf(BL to "!Amoxicillin/Clavulansäure: Penicillin-/Betalaktamallergie → Clindamycin 300–600 mg 3×/d p.o."),
                        niere = "Bei GFR < 30 ml/min Dosis anpassen (875/125 mg nicht empfohlen).",
                        kind = "Kinder: Dosierung nach KG laut Fachinformation; bei Säuglingen/Kleinkindern großzügig stationär."
                    )
                ),
                massnahmen = listOf(
                    "Abgrenzung zur postseptalen Form: Motilität frei, Visus normal, kein Exophthalmus, keine Bulbusbeteiligung.",
                    "Bei massiver Schwellung, Fieber oder Progress: stationär, i.v.-Antibiose und Bildgebung (CT).",
                    "Verlauf nach 24–48 h kontrollieren."
                ),
                kontrolle = "Nach 24–48 h.",
                quelle = "Praxisstandard/AMBOSS/MSD; HNO-Antibiotikaempfehlungen. " + FI
            )
        )
        val postseptal = ende(
            Ergebnis(
                diagnose = "Orbitaphlegmone (postseptal)",
                meds = listOf(
                    Med(
                        "Ampicillin/Sulbactam i.v.", "Erwachsene 3 g (2 g/1 g) 3×/d, i.v. bis klinisch deutliche Besserung, danach oral (z. B. Cefpodoxim/Amoxicillin-Clavulansäure); Gesamtdauer meist 10–21 Tage.",
                        allergie = mapOf(BL to "!Ampicillin/Sulbactam: Betalaktamallergie → Alternative nach Infektiologie/HNO (z. B. Clindamycin 600 mg i.v. 3×/d)."),
                        niere = "Dosis nach GFR anpassen (Fachinformation).",
                        kind = "Kinder: Dosierung nach KG/Pädiatrie/Infektiologie."
                    ),
                    Med(
                        "Alternative: Ceftriaxon i.v. ± Metronidazol", "Ceftriaxon 2 g 1×/d (Kinder nach KG), bei Sinusitis/anaerober Beteiligung Metronidazol 500 mg 3×/d.",
                        allergie = mapOf(BL to "!Ceftriaxon: Betalaktamallergie → Alternative nach Infektiologie.")
                    )
                ),
                massnahmen = listOf(
                    "Notfall: stationäre Aufnahme; Visus, Pupillen (RAPD), Motilität, Exophthalmus, Papille mehrfach täglich dokumentieren.",
                    "Sofort KM-CT der Orbita mit NNH (oder MRT); HNO-Mitbehandlung (in ca. 90 % Sinusitis).",
                    "Operative Therapie bei Abszess oder sinugener Ursache/Komplikationen.",
                    "Symptomatisch: Antipyrese, Analgesie, bei Sinusitis abschwellende Nasentropfen/NaCl-Spülung.",
                    "Komplikationen: Abszess, Sinus-cavernosus-Thrombose, Meningitis, Erblindung."
                ),
                kontrolle = "Mehrfach täglich; bei Visusabfall sofort OP-Entscheidung.",
                warnung = "Visus- und potenziell lebensbedrohlich – unverzüglich antibiotisch und ggf. operativ behandeln.",
                quelle = "AMBOSS Erkrankungen der Augenhöhle; klinischer Antibiotika-Leitfaden. Keine DOG/BVA-Leitlinie gefunden; lokale Antibiotika-Leitlinie beachten."
            )
        )
        val daky = ende(
            Ergebnis(
                diagnose = "Dakryozystitis (akut)",
                meds = listOf(
                    Med(
                        "Cefuroxim p.o.", "500 mg 1-0-1 für 7–10 Tage (bei schwerem Verlauf stationär Ceftriaxon 2 g i.v. 1×/d).",
                        allergie = mapOf(BL to "!Cefuroxim: Betalaktamallergie → Clindamycin 300–600 mg 3×/d p.o.")
                    ),
                    Med("Lokale Wärme", "3×/d.")
                ),
                massnahmen = listOf(
                    "Aufnahme bei Fieber, Abszess, Orbitabeteiligung oder fehlendem Ansprechen.",
                    "Nach Abklingen: Tränenwegsspülung/Sondierung, ggf. Dakryozystorhinostomie (DCR).",
                    "Canaliculitis: Azithromycin-AT 2×/d für 3 Tage."
                ),
                kontrolle = "Nach 2–3 Tagen.",
                quelle = "Praxisstandard (keine Leitlinie ausgewertet). " + FI
            )
        )
        val q = frage(
            "Motilität, Visus und Bulbus?",
            "Motilität frei, Visus normal, Bulbus reizfrei" to praeseptal,
            "Schmerz bei Augenbewegung, Exophthalmus, Doppelbilder, Visus ↓, RAPD" to postseptal
        )
        val start = frage(
            "Hauptbefund?",
            "Druckschmerzhafter, roter Knoten am Lidrand/Lid" to hordeolum,
            "Diffuse Lidrötung/-schwellung ± Fieber" to q,
            "Schwellung/Rötung im medialen Lidwinkel" to daky,
            "Lidrand: Schuppen, Krusten, chronisch" to blepharitis
        )
        return Baum("lid", "Lider & Orbita", "Hordeolum, Blepharitis, Lid-/Orbitaphlegmone, Dakryozystitis", start)
    }

    // ---------------------------------------------------------------
    // Sehnerv
    // ---------------------------------------------------------------

    private fun sehnerv(): Baum {
        val arteriitis = ende(
            Ergebnis(
                diagnose = "Verdacht Riesenzellarteriitis (Arteriitis temporalis) mit Sehstörung",
                meds = listOf(
                    Med(
                        "Methylprednisolon i.v.", "500–1000 mg täglich über 3–5 Tage bei akuter Visusminderung/Amaurosis fugax (Pulstherapie).",
                        diabetes = "BZ-Profil engmaschig, Insulinschema anpassen.",
                        schwanger = "Bei drohendem Visusverlust nicht verzögern; Rücksprache Gynäkologie."
                    ),
                    predniSys("Danach (und ohne Sehstörung als Start): 1 mg/kg KG morgens, max. 60 mg (EULAR); Leitlinie: initial 40–60 mg Prednisolonäquivalent. Reduktion nach Remission schrittweise: ca. 10–15 mg nach 3 Monaten, ≤ 5 mg nach 1 Jahr.", 1.0, 60.0),
                    ppi,
                    kalziumD
                ),
                massnahmen = listOf(
                    "Bei begründetem Verdacht sofort Glukokortikoide – Diagnostik darf den Therapiebeginn nicht verzögern; Vorstellung im spezialisierten Team (Rheumatologie), idealerweise binnen 24 h.",
                    "BSG/CRP sofort; Diagnose primär durch Bildgebung (Duplex der Temporalarterien, MRT, PET-CT), Biopsie nur noch in Ausnahmefällen.",
                    "RAPD, Papille (blass-ödematös), Gesichtsfeld, OCT; Partnerauge täglich kontrollieren; Kopf-/Kauschmerz und Polymyalgie erfragen.",
                    "Zusatztherapie/Steroid-Sparer (Tocilizumab, Methotrexat) über Rheumatologie; unter Kortison Knochendichtemessung.",
                    "Langer Verlauf: Kortison oft 12–18 Monate; Rezidivrisiko steigt unter 10 mg/d."
                ),
                kontrolle = "Täglich stationär, Partnerauge beachten; Ausschleichschema mitgeben.",
                kortison = true,
                warnung = "Visusbedrohlicher Notfall – Glukokortikoide sofort, Diagnostik danach.",
                quelle = "AWMF 060-007 S2k Großgefäßvaskulitiden (DGRh, 2020); Pulstherapie 500–1000 mg × 3–5 Tage laut Leitlinien-Zusammenfassung; EULAR (1 mg/kg, max. 60 mg)."
            )
        )
        val naion = ende(
            Ergebnis(
                diagnose = "Nicht-arteriitische anteriore ischämische Optikusneuropathie (NAION)",
                meds = emptyList(),
                massnahmen = listOf(
                    "Arteriitis immer zuerst ausschließen (BSG/CRP) – bei Verdacht den Arteriitis-Pfad nehmen.",
                    "Keine gesicherte kausale Therapie; systemisches Kortison nur in Einzelfällen durch Facharzt/Neurologie.",
                    "Risikofaktoren abklären/einstellen: Hypertonie, Diabetes, Schlafapnoe, nächtliche Hypotonie, PDE-5-Hemmer, Amiodaron.",
                    "Internistische Abklärung: Carotisdoppler, RR, EKG, Fette, Gerinnung.",
                    "Befunde: Gesichtsfeld, Papillen-OCT, OCT, Fundusfoto."
                ),
                kontrolle = "Wiedervorstellung am Folgetag (Fotodokumentation, Gesichtsfeld), dann nach 2–4 Wochen.",
                quelle = "Lehrbuchstandard; in dieser Recherche nicht einzeln gegen Leitlinie geprüft."
            )
        )
        val neuritis = ende(
            Ergebnis(
                diagnose = "Neuritis nervi optici (Optikusneuritis)",
                meds = listOf(
                    Med(
                        "Methylprednisolon i.v.", "Erwachsene 500–1000 mg täglich über 3–5 Tage (alternativ oral äquivalent). Beschleunigt die Erholung, verbessert aber nicht das funktionelle Endergebnis.",
                        diabetes = "BZ-Kontrollen, Insulinschema anpassen.",
                        schwanger = "Nur nach Rücksprache Neurologie/Gynäkologie.",
                        kind = "Kinder: Dosierung nach KG, Kinderneurologie."
                    ),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: Augenbewegungsschmerz, danach Visusabfall binnen 1–5 Tagen, Rotentsättigung, RAPD; Papille oft normal.",
                    "MRT Kopf/Orbita, Neurologie (MS-Risiko); AQP4- und MOG-Antikörper bei atypischem Verlauf (beidseitig, schwer, ausgeprägte Papillenschwellung).",
                    "Atypische Formen (NMOSD/MOGAD): früh hochdosiert Methylprednisolon, ggf. Plasmapherese; NMOSD-Langzeittherapie (z. B. Rituximab) neurologisch.",
                    "Oft Ausschluss anderer Ursachen (Infekte, Sarkoidose, Lues, Borreliose) nach Verlauf."
                ),
                kontrolle = "Kontrolle nach 1–2 Wochen mit Visus, Gesichtsfeld, Farbsehen.",
                quelle = "AWMF 045-010 S2e Optikusneuritis (DOG/BVA, 2018): 500–1000 mg/d × 3–5 Tage; AWMF 030-050 S2k (MS/NMOSD/MOGAD)."
            )
        )
        val start = frage(
            "Leitbefund?",
            "Visus ↓, älter als 50 Jahre, Kopf-/Kauschmerz, BSG/CRP ↑ (V. a. Riesenzellarteriitis)" to arteriitis,
            "Plötzlicher Visusverlust, Papillenödem, keine Arteriitis-Zeichen" to naion,
            "Junger Patient, Bewegungsschmerz, Rotentsättigung, Visus ↓" to neuritis
        )
        return Baum("sehnerv", "Sehnerv / Papille", "Arteriitis, NAION, Optikusneuritis", start)
    }
}
