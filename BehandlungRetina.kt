package com.example.augenkarten

// Neue Therapiebäume (Bereich "Behandlung"): Netzhaut, Aderhaut & Pachychoroid, Tumore.
// Alle Inhalte stehen NUR in dieser Datei. Die Bäume werden über EigeneBehandlung zu den bestehenden gelegt.
//
// Wichtig zur Datengrundlage: Die Inhalte sind aus dem gängigen Fachwissen (Kanski, AAO Preferred Practice Patterns,
// EUGOGO/EULAR u. a., DOG/BVA-Empfehlungen) zusammengestellt und NICHT einzeln gegen den aktuellen Wortlaut der
// Leitlinien geprüft. Das steht bei jedem Ergebnis im Feld "Quelle". Vor jeder Anwendung ärztlich prüfen.
object BehandlungRetina {

    private const val LB = "Übersichtswissen nach gängigen Lehrbüchern/Leitlinien (Kanski, AAO PPP, DOG-Empfehlungen); " +
        "nicht einzeln gegen den aktuellen Leitlinienwortlaut geprüft – vor Anwendung abgleichen."
    private const val BL = BehandlungDaten.BL
    private const val SULF = BehandlungDaten.SULF

    private fun frage(f: String, vararg w: Pair<String, Knoten>): Knoten =
        Knoten(f, w.map { Wahl(it.first, it.second) })

    private fun ende(x: Ergebnis): Knoten = Knoten(x.diagnose, emptyList(), x)

    val baeume: List<Baum> by lazy { listOf(netzhaut(), aderhaut(), tumore()) }

    // ---------------------------------------------------------------
    // Wiederverwendete Medikamente
    // ---------------------------------------------------------------

    private fun antiVegf(dosis: String) = Med(
        "Anti-VEGF intravitreal (Aflibercept 2 mg, Ranibizumab 0,5 mg, Faricimab 6 mg; Biosimilars; Bevacizumab 1,25 mg off-label)", dosis,
        schwanger = "Schwangerschaft/Stillzeit: Anti-VEGF nur bei zwingender Indikation (systemische VEGF-Hemmung möglich) – Rücksprache Gynäkologie."
    )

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

    private fun mmf(dosis: String) = Med(
        "Mycophenolat-Mofetil p.o. (steroidsparend, über Uveitis-Zentrum)", dosis,
        schwanger = "!Mycophenolat ist teratogen (Schwangerschaft kontraindiziert, sichere Kontrazeption nötig) → Azathioprin/Ciclosporin über Uveitis-Zentrum.",
        niere = "Bei Niereninsuffizienz Dosis nach Fachinformation, Blutbildkontrollen."
    )

    // ---------------------------------------------------------------
    // Netzhaut
    // ---------------------------------------------------------------

    private fun netzhaut(): Baum {
        val riss = ende(
            Ergebnis(
                diagnose = "Symptomatischer Netzhautriss / Hufeisenforamen (ohne Ablatio)",
                massnahmen = listOf(
                    "Typisch: Lichtblitze, Rußregen oder Schatten nach hinterer Glaskörperabhebung. Netzhaut in Mydriasis bis zur Ora mit Skleraeindellung untersuchen.",
                    "Therapie: zeitnah (innerhalb von Tagen) Laserretinopexie (mehrere Reihen um den Riss) oder Kryopexie; die Haftung entwickelt sich in ca. 10–14 Tagen.",
                    "Asymptomatische Atrophielöcher und Gitterdegeneration ohne Zug: meist nur Aufklärung und Beobachtung. Prophylaxe erwägen bei Ablatio am Partnerauge, familiärer Belastung, Stickler/Marfan, hoher Myopie oder vor Katarakt-OP.",
                    "Alarmsymptome erklären (neue Blitze, Rußregen, Schatten, Vorhang) – dann sofort wiedervorstellen."
                ),
                kontrolle = "Nach 2–4 Wochen (Lasernarbe, neue Risse), dann nach 3 Monaten; bei neuen Symptomen sofort.",
                quelle = LB
            )
        )
        val ablatio = ende(
            Ergebnis(
                diagnose = "Rhegmatogene Netzhautablösung (Ablatio retinae)",
                massnahmen = listOf(
                    "Typisch: Blitze, Rußregen, dann Schatten/Vorhang von peripher; flottierende Netzhaut, Riss(e), „Tabakstaub“ im Glaskörper (Shafer-Zeichen); Augendruck oft niedriger.",
                    "Dringlichkeit: Makula-on = Notfall, möglichst am selben/nächsten Tag operieren; Makula-off möglichst innerhalb von 1–3 Tagen. Bis zur OP Lagerung so, dass die Flüssigkeit von der Makula weg läuft.",
                    "Verfahren (Wahl nach Lage, Linsenstatus, PVR): Pneumatische Retinopexie (einzelner Riss im oberen Drittel), Plombe/Cerclage (junge phake Patienten, Löcher, ohne PVR), Vitrektomie mit Gas- oder Silikonöltamponade (pseudophak, Glaskörperblutung, PVR, große/hintere Risse).",
                    "Gastamponade (SF6 ca. 2 Wochen, C3F8 ca. 6–8 Wochen): Flug- und Höhenverbot, keine Lachgasnarkose, Patientenausweis aushändigen. Silikonöl wird nach ca. 3–6 Monaten entfernt.",
                    "Lincoff-Regeln helfen, den Riss zu finden (siehe Wissen). Bei Visusabfall durch exsudative Ablatio (flüssigkeitsverlagert, ohne Riss): Aderhaut-/Uveitis-/Tumor-Bäume prüfen."
                ),
                kontrolle = "Tag 1, Woche 1, dann nach Befund; Augendruck unter Gas/Silikon beachten.",
                warnung = "Makula-on-Ablatio ist ein Notfall – nicht auf den nächsten freien Termin vertrösten.",
                quelle = LB
            )
        )
        val pvr = ende(
            Ergebnis(
                diagnose = "Traktive Ablatio / proliferative Vitreoretinopathie (PVR)",
                massnahmen = listOf(
                    "Traktive Ablatio v. a. bei proliferativer diabetischer Retinopathie: Vitrektomie mit Membran-Peeling/Segmentation, ggf. Endolaser und Tamponade; präoperativ Anti-VEGF (Blutungsprophylaxe) erwägen.",
                    "PVR (Zug nach Ablatio/Operation): Vitrektomie, Membran- und ggf. ILM-Peeling, Retinotomie nach Bedarf, Silikonöl-Tamponade.",
                    "Hohes Rezidivrisiko: Aufklärung, enge Kontrolle, ggf. Referral an ein Netzhautzentrum."
                ),
                kontrolle = "Tag 1, Woche 1, dann alle 2–4 Wochen.",
                quelle = LB
            )
        )
        val gk = ende(
            Ergebnis(
                diagnose = "Glaskörperblutung",
                meds = listOf(antiVegf("Nur bei proliferativer Retinopathie/Neovaskularisation als Zusatz (Dosis nach Fachinformation).")),
                massnahmen = listOf(
                    "Ursachen: proliferative diabetische Retinopathie, Netzhautriss/-ablatio, hintere Glaskörperabhebung, Venenverschluss, Makroaneurysma, Trauma, Frühgeborenenretinopathie.",
                    "Sicht verdeckt: B-Scan, um eine Ablatio auszuschließen (anfangs ca. wöchentlich); Partnerauge untersuchen.",
                    "Kopfhochlagerung, Beobachtung 1–2 Wochen; Vitrektomie bei fehlender Aufklarung, Ablatio oder proliferativer Diabetes (je nach Befund früher).",
                    "Antikoagulation nicht eigenmächtig absetzen – Rücksprache Hausarzt/Internist."
                ),
                kontrolle = "Nach wenigen Tagen (B-Scan bei fehlendem Einblick), dann wöchentlich bis zur Klärung.",
                quelle = LB
            )
        )
        val zav = ende(
            Ergebnis(
                diagnose = "Zentralarterienverschluss (ZAV) / Arterienastverschluss",
                meds = listOf(
                    Med(
                        "Acetazolamid i.v. (Drucksenkung, Wirksamkeit nicht belegt)", "500 mg einmalig i.v. (langsam).",
                        schwanger = "!Acetazolamid in Schwangerschaft/Stillzeit meiden.",
                        allergie = mapOf(SULF to "!Acetazolamid: Sulfonamidallergie → weglassen."),
                        niere = "!Acetazolamid bei Niereninsuffizienz vermeiden."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: schmerzloser plötzlicher Visusverlust (oft Zählfinger/Handbewegung), RAPD, kirschroter Fleck, Netzhautödem. Ein Astverschluss zeigt einen Sektordefekt.",
                    "Behandle wie einen Schlaganfall: sofortige stationäre Abklärung (Stroke Unit/Neurologie): Duplex der Halsgefäße, Echokardiographie, EKG/Langzeit-EKG, Labor, MRT.",
                    "Bei Alter > 50 Jahre immer BSG/CRP: Riesenzellarteriitis ausschließen (dann Arteriitis-Pfad im Baum Sehnerv).",
                    "Kein etabliertes Therapieverfahren (Bulbusmassage, Vorderkammerpunktion, Acetazolamid, Carbogen: keine belegte Wirkung). Lyse nur in Einzelfällen/Studien innerhalb weniger Stunden nach Rücksprache Stroke Unit.",
                    "Nach 2–4 Wochen Gonioskopie/Rubeosis-Kontrolle (Neovaskularisation in ca. 15–20 %), bei Rubeosis panretinale Laserkoagulation."
                ),
                kontrolle = "Akut stationär; danach Rubeosiskontrolle nach 2–4 Wochen, dann nach 3 Monaten.",
                warnung = "Notfall: wie Schlaganfall behandeln – Hirninfarktrisiko in den ersten Tagen.",
                quelle = LB + " Lysetherapie: Studienlage uneinheitlich."
            )
        )
        val zvv = ende(
            Ergebnis(
                diagnose = "Zentralvenenverschluss (ZVV)",
                meds = listOf(
                    antiVegf("Bei Makulaödem: Aflibercept 2 mg bzw. Ranibizumab 0,5 mg monatlich bis Visus/OCT stabil, dann Intervall verlängern (Treat-and-Extend/PRN)."),
                    Med(
                        "Dexamethason-Implantat 0,7 mg intravitreal (Ozurdex)", "Einmalig, bei Bedarf Wiederholung frühestens nach ca. 4–6 Monaten (Option bei Nichtansprechen auf Anti-VEGF, pseudophak oder vitrektomiert).",
                        kind = "Kinder: nicht zugelassen."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: schmerzloser Visusverlust, flammenförmige Blutungen in allen Quadranten, geschwollene dunkle Venen, Papillenödem. Ischämisch (viel Kapillarausfall, RAPD, Visus < 0,1) vs. nicht ischämisch.",
                    "Gonioskopie/Rubeosis-Kontrolle in den ersten 6 Monaten (v. a. bei ischämischer Form, ca. monatlich); bei Rubeosis/Neovaskularisation panretinale Laserkoagulation (± Anti-VEGF).",
                    "Risikofaktoren abklären: Hypertonie, Diabetes, Glaukom/okuläre Hypertension, Fettstoffwechsel; unter 50 Jahren Thrombophilie, Hyperviskosität, Vaskulitis (Internist).",
                    "Antikoagulation/ASS wirken nicht auf den Verschluss selbst."
                ),
                kontrolle = "Monatlich (OCT, Visus, Rubeosis).",
                quelle = LB
            )
        )
        val vav = ende(
            Ergebnis(
                diagnose = "Venenastverschluss (VAV)",
                meds = listOf(
                    antiVegf("Bei Makulaödem mit Visusminderung: Aflibercept 2 mg bzw. Ranibizumab 0,5 mg monatlich bis stabil, dann Treat-and-Extend/PRN."),
                    Med("Dexamethason-Implantat 0,7 mg intravitreal (Ozurdex)", "Alternative/Zweitlinie: Einmalgabe, Wiederholung frühestens nach ca. 4–6 Monaten.")
                ),
                massnahmen = listOf(
                    "Typisch: sektorförmige Blutungen im Versorgungsgebiet einer Vene, meist an einer Arterien-Venen-Kreuzung im oberen temporalen Quadranten.",
                    "Bei Neovaskularisation oder ausgedehnter Ischämie sektorale Laserkoagulation; bei ausbleibender Erholung des Makulaödems ggf. fokale/Gitter-Laserkoagulation.",
                    "Risikofaktoren (Hypertonie, Diabetes, Fettstoffwechsel, Glaukom) mit Hausarzt/Internist einstellen."
                ),
                kontrolle = "Monatlich (OCT, Visus), nach Stabilisierung alle 2–3 Monate.",
                quelle = LB
            )
        )
        val namd = ende(
            Ergebnis(
                diagnose = "Neovaskuläre (feuchte) altersbedingte Makuladegeneration (nAMD)",
                meds = listOf(
                    antiVegf("Loading mit 3–4 monatlichen Injektionen (je nach Präparat, z. B. Aflibercept 2 mg: 3× im Abstand von 4 Wochen), danach Treat-and-Extend (Intervall in 2-Wochen-Schritten verlängern, max. ca. 12–16 Wochen)."),
                    Med("Aflibercept 8 mg (Eylea HD)", "Hochdosis-Variante: 3 monatliche Loading-Injektionen, danach Intervalle von 8–16 Wochen (Fachinformation).")
                ),
                massnahmen = listOf(
                    "Typisch: Metamorphopsien, zentrales Skotom; OCT (subretinale/intraretinale Flüssigkeit), Fluoreszein-Angiographie, ggf. OCT-Angiographie; ICGA bei Verdacht auf Polypen (siehe Pachychoroid).",
                    "Behandlungsindikation: aktive Exsudation; Therapie so früh wie möglich (Wochen, nicht Monate).",
                    "Brolucizumab: erhöhtes Risiko intraokularer Entzündung/Vaskulitis – Aufklärung und Kontrolle.",
                    "Amsler-Gitter für zu Hause; Rauchstopp; bei Partnerauge Frühzeichen kontrollieren lassen.",
                    "Antikoagulation ist keine Kontraindikation für IVOM."
                ),
                kontrolle = "Im Loading monatlich; im Treat-and-Extend vor jeder Injektion OCT und Visus.",
                quelle = LB
            )
        )
        val trocken = ende(
            Ergebnis(
                diagnose = "Trockene AMD / geographische Atrophie (GA)",
                meds = listOf(
                    Med(
                        "AREDS2-Mikronährstoffe (bei intermediärer AMD bzw. einseitiger später AMD)",
                        "Täglich: Vitamin C 500 mg, Vitamin E 400 IE, Lutein 10 mg, Zeaxanthin 2 mg, Zink 80 mg, Kupfer 2 mg (Kombinationspräparate nach Fachinformation).",
                        kind = "Kinder: nicht indiziert."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: Drusen, RPE-Veränderungen, bei GA scharf begrenzte Atrophie mit Lesestörung.",
                    "Zugelassene GA-Therapie: Komplementinhibitoren (Pegcetacoplan, Avacincaptad) sind in den USA zugelassen; in der EU nach meinem Kenntnisstand nicht – bitte aktuell prüfen.",
                    "Nicht-medikamentös: Lesehilfen, Beleuchtung, Low-Vision-Beratung; Rauchstopp.",
                    "Bei plötzlicher Verschlechterung/Verzerrung sofort Kontrolle (Übergang zur feuchten Form)."
                ),
                kontrolle = "Alle 6–12 Monate, Amsler-Selbsttest.",
                quelle = LB + " AREDS2-Dosierungen nach der AREDS2-Studie."
            )
        )
        val foramen = ende(
            Ergebnis(
                diagnose = "Makulaforamen / epiretinale Membran / vitreomakuläre Traktion",
                massnahmen = listOf(
                    "Makulaforamen (OCT-gesichert, Visus meist ≤ 0,3–0,5): Vitrektomie mit ILM-Peeling und Gastamponade; bei großem Foramen (> 400 µm) inverted-flap-Technik. Lagerung nach Zentrum (bei kleinen Foramina oft nicht streng nötig).",
                    "Epiretinale Membran: OP nur bei relevantem Visusverlust oder starken Metamorphopsien; die meisten ERM bleiben stabil – Beobachtung.",
                    "Vitreomakuläre Traktion: häufig spontane Lösung, Beobachtung; bei Visusabfall/Foramenentstehung Vitrektomie.",
                    "Gas: Flug- und Höhenverbot, keine Lachgasnarkose."
                ),
                kontrolle = "Postoperativ Tag 1, Woche 1, Monat 1; ohne OP nach 3 Monaten (OCT).",
                quelle = LB
            )
        )
        val cme = ende(
            Ergebnis(
                diagnose = "Zystoides Makulaödem nach Katarakt-OP (Irvine-Gass)",
                meds = listOf(
                    Med(
                        "Nepafenac 0,3 % AT (alternativ 0,1 % 3×/d) oder Bromfenac 0,9 mg/ml AT", "1 Tr. 1×/d (Nepafenac 0,3 %) für 6–12 Wochen.",
                        schwanger = "NSAR-Augentropfen in der Schwangerschaft zurückhaltend (v. a. 3. Trimester), Rücksprache Gynäkologie."
                    ),
                    Med("Prednisolonacetat 1 % AT", "1 Tr. 4×/d; bei Nichtansprechen Wechsel/Eskalation (Triamcinolon sub-Tenon, Dexamethason-Implantat).")
                ),
                massnahmen = listOf(
                    "Typisch: 4–12 Wochen nach der OP Visusabfall mit zystoidem Ödem im OCT; Fluoreszein: Petaloid-Leckage.",
                    "Ausschluss anderer Ursachen: Uveitis, Diabetes, Venenverschluss, Medikamente (Prostaglandine), Vitreomakuläre Traktion.",
                    "Bei fehlendem Ansprechen: Anti-VEGF-Injektion, Dexamethason-Implantat 0,7 mg oder Triamcinolon sub-Tenon."
                ),
                kontrolle = "Nach 4–6 Wochen (OCT).",
                quelle = LB
            )
        )
        val dr = ende(
            Ergebnis(
                diagnose = "Diabetische Retinopathie (schwere NPDR / proliferativ)",
                meds = listOf(
                    antiVegf("Alternative zur Laserkoagulation bei PDR (v. a. bei gleichzeitigem DMÖ) nach Fachinformation; engmaschige Kontrolle, sonst Verlust zur Nachsorge.")
                ),
                massnahmen = listOf(
                    "Schwere NPDR (4-2-1-Regel: Blutungen in 4 Quadranten, venöse Perlschnur in 2, IRMA in 1): Kontrollintervall ≤ 3 Monate, bei Risikopatienten Laserkoagulation.",
                    "PDR (Neovaskularisation): panretinale Laserkoagulation (PRP, in mehreren Sitzungen, typisch ca. 1200–2000 Herde) und/oder Anti-VEGF; Vitrektomie bei Glaskörperblutung oder Zug.",
                    "Stoffwechseleinstellung ist Basistherapie: HbA1c, Blutdruck und Blutfette mit Hausarzt/Diabetologie optimieren.",
                    "Screening (NVL, Richtwerte): keine DR 1–2 Jahre, milde NPDR ca. 12 Monate, mäßige NPDR ca. 6 Monate, schwere NPDR/PDR ≤ 3 Monate bzw. Therapie – Intervalle nach Leitlinie und Risiko festlegen.",
                    "Schwangerschaft: engmaschigere Kontrolle (z. B. alle 1–3 Monate), Progressionsrisiko."
                ),
                kontrolle = "Nach Stadium (3–12 Monate), nach PRP nach 4–8 Wochen.",
                quelle = LB + " Screeningintervalle nach NVL Netzhautkomplikationen bei Diabetes, nicht einzeln geprüft."
            )
        )
        val dmoe = ende(
            Ergebnis(
                diagnose = "Diabetisches Makulaödem (DMÖ)",
                meds = listOf(
                    antiVegf("Aflibercept 2 mg: 5 monatliche Injektionen, dann alle 8 Wochen; Ranibizumab 0,5 mg: monatlich bis stabil; Faricimab 6 mg: mindestens 4 monatliche Injektionen, dann Intervalle bis ca. 16 Wochen (Fachinformation)."),
                    Med(
                        "Dexamethason-Implantat 0,7 mg intravitreal", "Einmalgabe, Wiederholung nach ca. 4–6 Monaten (pseudophak, vitrektomiert oder unzureichendes Ansprechen auf Anti-VEGF).",
                        kind = "Kinder: nicht zugelassen."
                    )
                ),
                massnahmen = listOf(
                    "Zentrumsbeteiligung mit Visusminderung: primär Anti-VEGF. Fokale Laserkoagulation nur bei Ödem ohne Zentrumsbeteiligung oder als Ergänzung.",
                    "Basis: Stoffwechsel- und Blutdruckeinstellung, Nierenwerte (bei Anti-VEGF ggf. systemische Wirkung), Schlafapnoe.",
                    "Vor Kataraktoperation Ödem vorbehandeln."
                ),
                kontrolle = "Monatlich im Loading, später 1–3 Monate (OCT, Visus).",
                quelle = LB
            )
        )
        val hyper = ende(
            Ergebnis(
                diagnose = "Hypertensive Retinopathie / Makroaneurysma",
                massnahmen = listOf(
                    "Typisch: Arterienverengung, Kreuzungszeichen, Blutungen, Cotton-wool-Herde, harte Exsudate; bei hypertensiver Krise Papillenödem.",
                    "Hypertensive Krise = Notfall: Blutdrucksenkung über Hausarzt/Notaufnahme (langsam, nicht abrupt).",
                    "Retinales Arterienmakroaneurysma: oft Spontanregression, sonst Laser bei Exsudation/Makulabeteiligung; Anti-VEGF bei Makulaödem.",
                    "Ursachen abklären: Niere, endokrine Hypertonie, Schwangerschaft (Präeklampsie)."
                ),
                kontrolle = "Nach Einstellung und Befund (Wochen).",
                quelle = LB
            )
        )
        val rop = ende(
            Ergebnis(
                diagnose = "Frühgeborenenretinopathie (ROP) – Typ-1-Behandlungsindikation",
                meds = listOf(
                    Med(
                        "Ranibizumab 0,2 mg (ROP-Zulassung) oder Aflibercept 0,4 mg intravitreal", "Einmalig, Kontrolle auf Rezidiv/Reaktivierung über Wochen (Fachinformation); Spezialindikation.",
                        kind = "Nur Spezialzentrum: Neonatologie/Kinderaugenheilkunde."
                    )
                ),
                massnahmen = listOf(
                    "Screening: Frühgeborene < 32 SSW bzw. < 1500 g; Erstuntersuchung etwa 6.–7. Lebenswoche, nicht vor 31+0 SSW (aktuelle Leitlinie beachten); Intervalle nach Befund (wöchentlich bis 2-wöchentlich).",
                    "Typ-1-Behandlung (Laser oder Anti-VEGF): Zone I jede Stadium mit Plus oder Stadium 3 ohne Plus; Zone II Stadium 2 oder 3 mit Plus.",
                    "Laserkoagulation der avaskulären Netzhaut ist Standard; Anti-VEGF v. a. bei Zone I, posteriorem Zone II oder schlechter Einsicht (langfristige Kontrollen, späte Reaktivierung).",
                    "Stadium 4/5 (Ablatio): Vitrektomie/Skleraplombe im Spezialzentrum.",
                    "Lebenslang erhöhtes Risiko für Myopie, Strabismus, Amblyopie, Glaukom: regelmäßige Kontrollen."
                ),
                kontrolle = "Nach Behandlung 2–4 Tage, dann 1–2 Wochen bis Regression.",
                warnung = "Behandlung innerhalb von 48–72 h nach Indikationsstellung.",
                quelle = LB
            )
        )
        val rp = ende(
            Ergebnis(
                diagnose = "Retinitis pigmentosa / hereditäre Netzhautdystrophie",
                meds = listOf(
                    Med("Voretigen neparvovec (Luxturna) subretinal", "Einmalige Gentherapie, nur bei biallelischer RPE65-Mutation und ausreichend vitalen Netzhautzellen; ausschließlich Spezialzentrum.", kind = "Ab 12 Monaten zugelassen (Fachinformation)."),
                    Med("Dorzolamid 2 % AT", "1 Tr. 3×/d bei zystoidem Makulaödem (off-label/individuell).", allergie = mapOf(SULF to "Dorzolamid ist ein Sulfonamid-Derivat: Vorsicht bei Sulfonamidallergie."))
                ),
                massnahmen = listOf(
                    "Typisch: Nachtblindheit, Gesichtsfeldeinengung (Ringskotom), „Knochenbälkchen“-Pigment, enge Gefäße, wachsgelbe Papille; ERG stark vermindert oder erloschen.",
                    "Humangenetik und molekulare Diagnostik (Therapieoptionen, Familienberatung); Usher-Syndrom: Hör- und Gleichgewichtsprüfung.",
                    "Katarakt (hintere Schalenkatarakt) und Makulaödem behandeln; Blendschutz, Low-Vision-Rehabilitation, Mobilitätstraining.",
                    "Keine gesicherte Wirkung von Vitamin A oder Antioxidantien; Patientenorganisation Pro Retina nennen."
                ),
                kontrolle = "1× jährlich (Visus, Gesichtsfeld, OCT, Katarakt/Makulaödem).",
                quelle = LB
            )
        )
        val stargardt = ende(
            Ergebnis(
                diagnose = "Morbus Stargardt / Makuladystrophie",
                massnahmen = listOf(
                    "Typisch: juveniler beidseitiger Visusverlust, gelbliche Flecken (Flecks), Silent-Choroid in der Fluoreszein-Angiographie, Autofluoreszenz auffällig; ABCA4-Genetik.",
                    "Lichtschutz (UV-/Blendschutz), Rauchverzicht; hochdosierte Vitamin-A-Präparate vermeiden.",
                    "Keine zugelassene kausale Therapie; Studien und Zentrum (Humangenetik, Low-Vision).",
                    "Differentialdiagnosen: Best-Krankheit, Zapfendystrophie, toxische Makulopathie (Hydroxychloroquin)."
                ),
                kontrolle = "Alle 6–12 Monate.",
                quelle = LB
            )
        )
        val coats = ende(
            Ergebnis(
                diagnose = "Morbus Coats (Teleangiektasien mit Exsudation)",
                massnahmen = listOf(
                    "Typisch: meist einseitig, junge Jungen, gelbe Exsudate, Gefäßteleangiektasien, Leukokorie; Ablatio (exsudativ).",
                    "Differentialdiagnose Retinoblastom unbedingt abgrenzen (Leukokorie, Verkalkungen im B-Scan/MRT).",
                    "Therapie: Laserkoagulation/Kryopexie der Teleangiektasien, ggf. Anti-VEGF; bei Ablatio Vitrektomie; Stadium 5 mit Glaukom: Enukleation selten."
                ),
                kontrolle = "Kontrollen alle 2–4 Wochen bis Stabilisierung (Spezialzentrum).",
                quelle = LB
            )
        )
        val schisis = ende(
            Ergebnis(
                diagnose = "Retinoschisis",
                meds = listOf(Med("Dorzolamid 2 % AT", "1 Tr. 3×/d bei X-chromosomaler juveniler Retinoschisis mit Makulaschisis (individuell, off-label).", allergie = mapOf(SULF to "Dorzolamid ist ein Sulfonamid-Derivat: Vorsicht bei Sulfonamidallergie."))),
                massnahmen = listOf(
                    "Degenerative (senile) Retinoschisis: meist asymptomatisch, symptomlos beobachten; selten Ablatio bei Außen-/Innenblattdefekt.",
                    "X-chromosomale juvenile Retinoschisis (RS1): radspeichenartige Makulaschisis, Jungen; Genetik, Komplikation Glaskörperblutung/Ablatio.",
                    "Therapie bei Glaskörperblutung oder Ablatio: Vitrektomie."
                ),
                kontrolle = "Alle 6–12 Monate.",
                quelle = LB
            )
        )
        val hcq = ende(
            Ergebnis(
                diagnose = "Hydroxychloroquin- / Chloroquin-Makulopathie",
                massnahmen = listOf(
                    "Dosisrichtwert: Hydroxychloroquin höchstens 5 mg/kg tatsächliches Körpergewicht pro Tag; Risiko steigt nach 5 Jahren und bei Niereninsuffizienz, Tamoxifen oder hoher Dosis.",
                    "Screening: Baseline-Untersuchung, ab dem 5. Jahr jährlich (bei Risikofaktoren früher): SD-OCT, automatisierte Perimetrie (10-2, bei Asiaten 24-2/30-2), Fundusautofluoreszenz.",
                    "Bei Verdacht oder Schaden: Medikament in Absprache mit Rheumatologie absetzen/umstellen; Schäden sind meist irreversibel und können nach Absetzen fortschreiten.",
                    "Weitere medikamentöse Netzhauttoxizität: Tamoxifen, MEK-Inhibitoren (seröse Abhebung), Pentosanpolysulfat (Makulopathie), Vigabatrin (Gesichtsfeld)."
                ),
                kontrolle = "Jährlich nach 5 Jahren; bei Auffälligkeit kürzere Intervalle.",
                quelle = LB + " Dosisgrenze nach AAO-Empfehlung."
            )
        )
        val sichel = ende(
            Ergebnis(
                diagnose = "Sichelzell-Retinopathie",
                massnahmen = listOf(
                    "Typisch: periphere Gefäßverschlüsse, „sea fan“-Neovaskularisationen, Glaskörperblutung, Ablatio; v. a. HbSC.",
                    "Therapie: sektorale Laserkoagulation der avaskulären Netzhaut, Anti-VEGF bei Neovaskularisation, Vitrektomie bei Blutung/Ablatio.",
                    "Vorsicht bei Hyphäma und Augendruck: Carboanhydrasehemmer (Acetazolamid) und Mydriatika können Sichelung begünstigen – Rücksprache; Operationen nur mit Hämatologie abstimmen."
                ),
                kontrolle = "Alle 6–12 Monate, bei Proliferation kürzer.",
                quelle = LB
            )
        )

        val qRiss = frage(
            "Befund?",
            "Hufeisenriss/Foramen mit Symptomen, keine Ablatio" to riss,
            "Netzhautablösung mit Riss (flottierende Netzhaut, Gesichtsfeldausfall)" to ablatio,
            "Zug- oder PVR-Ablatio, proliferative Membranen" to pvr,
            "Glaskörperblutung (Rußregen, diffuser Visusabfall)" to gk
        )
        val qGefaess = frage(
            "Befund?",
            "Zentralarterienverschluss (kirschroter Fleck, RAPD) bzw. Astverschluss" to zav,
            "Zentralvenenverschluss (Blutungen in allen Quadranten)" to zvv,
            "Venenastverschluss (sektorale Blutungen)" to vav
        )
        val qMakula = frage(
            "Befund?",
            "Drusen, Flüssigkeit, Blutung, Verzerrung (V. a. feuchte AMD)" to namd,
            "Drusen/Atrophie ohne Flüssigkeit (trockene AMD, GA)" to trocken,
            "Makulaforamen, Membran, Traktion" to foramen,
            "Zystoides Ödem nach Katarakt-OP" to cme
        )
        val qDiab = frage(
            "Welche Gefäßerkrankung?",
            "Diabetes: schwere NPDR / PDR" to dr,
            "Diabetisches Makulaödem" to dmoe,
            "Bluthochdruck: hypertensive Retinopathie/Makroaneurysma" to hyper,
            "Frühgeborenes mit Gefäßproliferation (ROP)" to rop
        )
        val qDyst = frage(
            "Befund?",
            "Nachtblindheit, Gesichtsfeldeinengung, Knochenbälkchen (RP)" to rp,
            "Juveniler Visusverlust, Flecken, Makulaveränderung (Stargardt)" to stargardt
        )
        val qSelten = frage(
            "Welche seltene Entität?",
            "Coats (Exsudate, Teleangiektasien, junge Jungen)" to coats,
            "Retinoschisis" to schisis,
            "Medikamentöse Makulopathie (z. B. Hydroxychloroquin)" to hcq,
            "Sichelzell-Retinopathie" to sichel
        )
        val start = frage(
            "Leitbefund?",
            "Lichtblitze, Rußregen, Schatten/Vorhang" to qRiss,
            "Plötzlicher schmerzloser Visusverlust (Gefäßverschluss)" to qGefaess,
            "Verzerrtes Sehen, zentraler Visusverlust (Makula)" to qMakula,
            "Systemerkrankung/Frühgeborenes (Diabetes, Hypertonie, ROP)" to qDiab,
            "Familiäre Netzhautdystrophie, Nachtblindheit" to qDyst,
            "Seltenes (Coats, Retinoschisis, Medikamente, Sichelzell)" to qSelten
        )
        return Baum("netzhaut", "Netzhaut", "Ablatio, Gefäßverschlüsse, Makula, Retinopathie, Dystrophien, Seltenes", start)
    }

    // ---------------------------------------------------------------
    // Aderhaut & Pachychoroid
    // ---------------------------------------------------------------

    private fun aderhaut(): Baum {
        val cscAkut = ende(
            Ergebnis(
                diagnose = "Akute Chorioretinopathia centralis serosa (CSC)",
                massnahmen = listOf(
                    "Typisch: junger bis mittelalter Patient (meist Männer), Verzerrung/Mikropsie/Zentralskotom, seröse Netzhautabhebung der Makula im OCT, verdickte Aderhaut (Pachychoroid).",
                    "Beobachtung für 3–4 Monate: ca. 80–90 % heilen spontan.",
                    "Auslöser suchen und abstellen: Kortikosteroide jeder Art (auch nasal, inhalativ, Haut, Injektionen), Stress, Schlafapnoe, Schlafmangel; Cushing-Syndrom, PDE-5-Hemmer, Sympathomimetika prüfen.",
                    "Behandlungsindikation: Persistenz > 3–4 Monate, Rezidive, Visus < 0,5 oder berufliche Notwendigkeit (Fluglotsen, Fahrer).",
                    "Keine Wirkung belegt: Eplerenon (VICI-Studie), Anti-VEGF, Acetazolamid."
                ),
                kontrolle = "Nach 4–6 Wochen (OCT), dann alle 4–8 Wochen bis zur Resorption.",
                quelle = LB
            )
        )
        val cscChron = ende(
            Ergebnis(
                diagnose = "Chronische oder rezidivierende CSC",
                meds = listOf(
                    Med(
                        "Verteporfin (Visudyne) i.v. für photodynamische Therapie (Halbdosis-PDT)", "3 mg/m² KOF als 10-minütige Infusion, Laser 15 min nach Infusionsbeginn, 83 s, 50 J/cm² (Halbdosis; PLACE-Studie überlegen gegenüber Mikropuls-Laser).",
                        schwanger = "!Verteporfin: Schwangerschaft/Stillzeit meiden (keine Daten) → Mikropuls-Laser/Beobachtung.",
                        niere = "Nach Fachinformation; Lichtschutz (Haut/Augen) für 48 h nach Infusion."
                    )
                ),
                massnahmen = listOf(
                    "Halbdosis-PDT ist Erstwahl bei persistierender subfovealer Flüssigkeit; Alternative: subthreshold Mikropuls-Laser (577/810 nm) bei extrafovealem Leck.",
                    "Fluoreszein-Angiographie/ICGA und OCT (Aderhautdicke), Autofluoreszenz; Differentialdiagnose polypoidale Vaskulopathie und Neovaskularisation (OCT-A).",
                    "Risikofaktoren (Kortison, Stress, Schlafapnoe) konsequent reduzieren."
                ),
                kontrolle = "Nach PDT nach 4–6 Wochen, dann nach 3 Monaten.",
                quelle = LB
            )
        )
        val pcv = ende(
            Ergebnis(
                diagnose = "Polypoidale chorioidale Vaskulopathie (PCV) / Pachychoroid-Neovaskulopathie",
                meds = listOf(
                    antiVegf("Aufsättigung mit 3 monatlichen Injektionen (z. B. Aflibercept 2 mg), danach Treat-and-Extend; bei Polypenpersistenz zusätzlich PDT."),
                    Med(
                        "Verteporfin (Visudyne) für PDT", "Standard 6 mg/m² KOF, 50 J/cm² (in Kombination mit Anti-VEGF, EVEREST II/PLANET).",
                        schwanger = "!Verteporfin: Schwangerschaft/Stillzeit meiden."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: ältere Patienten, oft Asiaten, orange-rötliche subretinale Knoten, Blutungen/Exsudate/Pigmentepithelabhebung; ICG-Angiographie zeigt Polypen (Goldstandard).",
                    "Pachychoroid-Neovaskulopathie: CNV auf dem Boden von Pachychoroid mit verdickter Aderhaut; Anti-VEGF wie bei nAMD.",
                    "Aderhautdicke (EDI-OCT) und Gefäße (OCT-A) zur Verlaufskontrolle."
                ),
                kontrolle = "Monatlich im Loading, später Treat-and-Extend.",
                quelle = LB
            )
        )
        val myop = ende(
            Ergebnis(
                diagnose = "Myope choroidale Neovaskularisation (mCNV)",
                meds = listOf(antiVegf("Initial 1 Injektion, danach nach Bedarf (PRN): meist 1–3 Injektionen (Aflibercept 2 mg/Ranibizumab 0,5 mg).")),
                massnahmen = listOf(
                    "Typisch: junger Patient mit pathologischer Myopie (> 6 dpt oder Achsenlänge > 26,5 mm), frische Blutung, kleine graue Läsion, Fuchs-Fleck.",
                    "Laserkoagulation ist bei subfovealer CNV kontraindiziert.",
                    "Myope Makulopathie: Staphylom, Lacksprünge, Makulaschisis – Netzhautrisse und Ablatio-Risiko beachten."
                ),
                kontrolle = "Nach 4 Wochen, dann nach Aktivität.",
                quelle = LB
            )
        )
        val cnvSonst = ende(
            Ergebnis(
                diagnose = "Chorioidale Neovaskularisation anderer Ursache",
                meds = listOf(antiVegf("Initial Aufsättigung nach Fachinformation, dann nach Bedarf (PRN).")),
                massnahmen = listOf(
                    "Ursachen: Angioid streaks (Pseudoxanthoma elasticum, Morbus Paget), Histoplasmose-ähnliche Narben, multifokale Choroiditis/PIC, Chorioretinitis, Ruptur nach Trauma, Best-Krankheit, Drusenpapille.",
                    "Zugrunde liegende Entzündung zusätzlich behandeln (Steroid/Immunsuppression, Uveitis-Zentrum).",
                    "Angioid streaks: Kontaktsportarten und Trauma meiden (Aderhautruptur), Systemabklärung."
                ),
                kontrolle = "Monatlich bis stabil, dann nach Verlauf.",
                quelle = LB
            )
        )
        val vkh = ende(
            Ergebnis(
                diagnose = "Vogt-Koyanagi-Harada-Syndrom (VKH)",
                meds = listOf(
                    mpPuls("1000 mg täglich für 3 Tage (Pulstherapie) bei akuter Erkrankung."),
                    predni("Danach 1 mg/kg KG (max. 80 mg) morgens, langsam über mindestens 6 Monate ausschleichen; frühe steroidsparende Immunsuppression (Mycophenolat, Ciclosporin, Azathioprin, Adalimumab) über Uveitis-Zentrum.", 1.0, 80.0),
                    ppi,
                    mmf("Als steroidsparender Partner (z. B. 2× 1 g/d, Dosis nach Uveitis-Zentrum).")
                ),
                massnahmen = listOf(
                    "Typisch: beidseitige granulomatöse Panuveitis mit exsudativer Netzhautablösung, Papillenschwellung; Prodromi: Kopfschmerz, Meningismus, Tinnitus, Hörstörung. Später: Sunset-glow-Fundus, Alopezie, Poliosis, Vitiligo.",
                    "Diagnostik: Fluoreszein (multiple Leckpunkte), OCT (subretinale Septen, Aderhaut), EDI-OCT, ICGA; Lumbalpunktion (Pleozytose), Audiometrie.",
                    "Kein Absetzen unter 6 Monaten – Rezidive (chronisch-rezidivierende Form) vermeiden; Zuweisung Uveitis-Zentrum.",
                    "Infektionsausschluss (Lues, TBC, Sarkoidose) vor Immunsuppression."
                ),
                kontrolle = "Wöchentlich zu Beginn, dann alle 2–4 Wochen.",
                kortison = true,
                quelle = LB + " Steroiddosis in der Leitliteratur nicht einheitlich – Zentrum fragen."
            )
        )
        val sympath = ende(
            Ergebnis(
                diagnose = "Sympathische Ophthalmie",
                meds = listOf(
                    mpPuls("500–1000 mg täglich für 3 Tage, danach orales Prednisolon (Zentrum)."),
                    predni("1 mg/kg KG (max. 80 mg) morgens, langsam ausschleichen; steroidsparende Immunsuppression über Uveitis-Zentrum.", 1.0, 80.0),
                    ppi
                ),
                massnahmen = listOf(
                    "Typisch: granulomatöse Uveitis am Partnerauge Wochen bis Jahre nach Perforation oder intraokularer Operation (z. B. Vitrektomie).",
                    "Prophylaxe: Enukleation des verletzten, hoffnungslos blinden Auges innerhalb weniger Tage bis ca. 2 Wochen (kontrovers; Gespräch mit Patient).",
                    "Nach Ausbruch Erhalt des verletzten Auges möglich, wenn Funktion erhalten ist.",
                    "Infektionsausschluss vor Immunsuppression."
                ),
                kontrolle = "Wöchentlich zu Beginn (Visus, Tyndall, Fundus).",
                kortison = true,
                quelle = LB
            )
        )
        val chorio = ende(
            Ergebnis(
                diagnose = "Chronisch-multifokale/serpiginöse Choroiditis, Birdshot-Chorioretinopathie",
                meds = listOf(
                    predni("Initial 0,5–1 mg/kg KG (max. 80 mg) morgens, danach nach Befund; Birdshot und serpiginöse Choroiditis brauchen meist dauerhafte steroidsparende Therapie über das Uveitis-Zentrum.", 1.0, 80.0),
                    ppi,
                    mmf("Steroidsparende Basistherapie (z. B. 2× 1 g/d).")
                ),
                massnahmen = listOf(
                    "Birdshot: HLA-A29 positiv (> 95 %), cremefarbene Läsionen, Vitritis, Papillenödem, zystoides Makulaödem, retinale Vaskulitis; ERG/Gesichtsfeld zur Verlaufskontrolle.",
                    "Serpiginöse Choroiditis: von der Papille ausgehende, schlangenförmig fortschreitende Läsionen; vor Immunsuppression Tuberkulose (IGRA) und Lues ausschließen (serpiginous-like TB).",
                    "Multifokale Choroiditis/PIC: Steroid; Anti-VEGF bei CNV.",
                    "Alternativen: Ciclosporin, Adalimumab, Dexamethason-/Fluocinolon-Implantat (Zentrum)."
                ),
                kontrolle = "Alle 4–8 Wochen, bei Aktivität kürzer.",
                kortison = true,
                quelle = LB + " Birdshot/Serpiginöse: DOG/BVA-Leitlinie 24b."
            )
        )
        val apmppe = ende(
            Ergebnis(
                diagnose = "APMPPE / MEWDS (selbstlimitierende Choroiditiden)",
                meds = listOf(
                    predni("Nur bei APMPPE mit Fovea- oder ZNS-Beteiligung (z. B. 1 mg/kg KG, Dauer nach Verlauf), sonst keine Therapie.", 1.0, 80.0)
                ),
                massnahmen = listOf(
                    "APMPPE: junge Erwachsene nach Infekt/Impfung, plötzliche beidseitige Skotome, cremefarbene Plaques; ZNS-Vaskulitis ausschließen (Kopfschmerz, MRT, Neurologie).",
                    "MEWDS: junge myope Frauen, einseitig, vergrößerter blinder Fleck, kleine weiße Punkte; spontane Erholung in Wochen.",
                    "Fluoreszein, ICGA, OCT, Autofluoreszenz zur Abgrenzung."
                ),
                kontrolle = "Nach 2–4 Wochen.",
                quelle = LB
            )
        )
        val abheb = ende(
            Ergebnis(
                diagnose = "Aderhautabhebung / uveale Effusion",
                meds = listOf(
                    Med("Prednisolonacetat 1 % AT", "1 Tr. 4–6×/d (bei Hypotonie nach Operation)."),
                    Med("Atropin 1 % AT", "1 Tr. 1–2×/d, bei Vorderkammerabflachung (Zykloplegie).", kind = "Kinder: nur nach Rücksprache (systemische Wirkung).")
                ),
                massnahmen = listOf(
                    "Typisch: nach OP oder Hypotonie: glatte braune Aderhautabhebung, flache Vorderkammer, niedriger Druck; hämorrhagische Form mit Schmerz und Druckanstieg.",
                    "Ursachen: Wundleck, Zyklodialyse, Skleritis, uveale Effusion (Nanophthalmus), Tumor (DD Aderhautmelanom), Entzündung.",
                    "Drainage bei „kissing choroidals“ (Aderhautkontakt), Linsenkontakt oder persistierender Abflachung; hämorrhagisch: Beobachtung, später Drainage.",
                    "Uveales Effusionssyndrom: Skleraresektion/Vortexvenen-Dekompression im Spezialzentrum."
                ),
                kontrolle = "Täglich bis Besserung, dann wöchentlich.",
                quelle = LB
            )
        )

        val qChoroiditis = frage(
            "Befund?",
            "Beidseitig, Kopfschmerz/Hörstörung, exsudative Abhebung (VKH)" to vkh,
            "Nach Perforation/Operation, Partnerauge entzündet" to sympath,
            "Chronisch-multifokal, serpiginös, Birdshot (HLA-A29)" to chorio,
            "Plötzliche Skotome nach Infekt, selbstlimitierend (APMPPE/MEWDS)" to apmppe
        )
        val qCsc = frage(
            "Verlauf?",
            "Akut (< 3–4 Monate)" to cscAkut,
            "Chronisch oder rezidivierend (> 3–4 Monate)" to cscChron
        )
        val start = frage(
            "Leitbefund?",
            "Seröse Netzhautabhebung zentral, Pachychoroid (CSC)" to qCsc,
            "Orange-rötliche Knoten, Blutung (PCV/Pachychoroid-Neovaskulopathie)" to pcv,
            "Neovaskularisation bei pathologischer Myopie" to myop,
            "Neovaskularisation anderer Ursache (Angioid streaks, Narben, Trauma)" to cnvSonst,
            "Choroiditis (VKH, sympathische Ophthalmie, Birdshot, serpiginös, APMPPE)" to qChoroiditis,
            "Aderhautabhebung/Effusion" to abheb
        )
        return Baum("aderhaut", "Aderhaut & Pachychoroid", "CSC, PCV, myope CNV, Choroiditis, Aderhautabhebung", start)
    }

    // ---------------------------------------------------------------
    // Tumore
    // ---------------------------------------------------------------

    private fun tumore(): Baum {
        val naevus = ende(
            Ergebnis(
                diagnose = "Aderhautnävus / kleine melanozytäre Läsion (Verdacht auf Transformation)",
                massnahmen = listOf(
                    "Risikofaktoren (TFSOM-DIM, siehe Wissen): Dicke > 2 mm (Ultraschall), subretinale Flüssigkeit (OCT), Symptome/Visus ≤ 0,4 (20/50), orange Pigment (Autofluoreszenz), Melanom-Hohlraum (Ultraschall-Hohlraumzeichen), Durchmesser > 5 mm.",
                    "5-Jahres-Risiko der Umwandlung in ein Melanom nach Zahl der Faktoren (Shields 2019): 0 Faktoren ca. 1 %, 1 ca. 11 %, 2 ca. 22 %, 3 ca. 34 %, 4 ca. 51 %, 5 ca. 55 %.",
                    "Multimodale Bildgebung: Fundusfoto mit Messung, OCT, Autofluoreszenz, B-Scan (Dicke, Echogenität).",
                    "Kontrolle: ohne Risikofaktoren 1× jährlich; mit Risikofaktoren alle 3–6 Monate; ab ca. 3 Faktoren oder Wachstum Überweisung an ein okuläres Onkologiezentrum.",
                    "Nävus-Fotodokumentation für den Verlauf, Patient zur Selbstbeobachtung (Skotom, Blitze) anleiten; Sonnenschutz."
                ),
                kontrolle = "Siehe Risikostratifizierung: jährlich bis 3–6-monatlich.",
                quelle = LB + " TFSOM-DIM nach Shields et al. 2019 (Retina)."
            )
        )
        val melanom = ende(
            Ergebnis(
                diagnose = "Aderhautmelanom / Ziliarkörpermelanom",
                massnahmen = listOf(
                    "Typisch: pilzförmige (kuppel- bis pilzförmige) braun-graue Raumforderung, Ultraschall: niedrige interne Reflektivität, Aderhautexkavation; oft sekundäre Ablatio; Ziliarkörper: Gefäßzeichen, Linsenschiefstand.",
                    "Zuweisung an ein okuläres Onkologiezentrum (z. B. Essen, Berlin mit Protonentherapie).",
                    "Größeneinteilung nach COMS: klein 1,0–3,0 mm Dicke und 5–16 mm Durchmesser; mittel 3,1–8,0 mm und ≤ 16 mm; groß > 8 mm oder > 16 mm.",
                    "Therapie: Brachytherapie (Ruthenium-106 bei geringer Prominenz bis etwa 6–7 mm, Jod-125 bei höheren Tumoren), Protonenbestrahlung (v. a. papillen-/makulanah oder prominent), Enukleation bei sehr großen Tumoren, Optikusinfiltration oder nach Versagen der Strahlentherapie; Endoresektion in Einzelfällen.",
                    "Systemisches Staging und Nachsorge: Leber (Sonographie/MRT) bei Diagnose und lebenslang etwa alle 6 Monate (Spätmetastasen > 10 Jahre); Metastasen v. a. Leber (> 90 % der Fälle).",
                    "Prognose: Zytogenetik/Genexpression (Monosomie 3, BAP1-Verlust = hohes Risiko; Gen-Expressionsklasse 1/2).",
                    "Metastasiert: onkologische Zentren; Tebentafusp bei HLA-A*02:01-positiven Patienten (EU-zugelassen), lokale Leberverfahren (Resektion, Ablation, SIRT, Melphalan-Perfusion).",
                    "Strahlenfolgen (Retinopathie, Makulaödem, neovaskuläres Glaukom): Anti-VEGF und Laser, Nachsorge jährlich."
                ),
                kontrolle = "Nach Strahlentherapie alle 3–6 Monate (Zentrum); Leberbildgebung etwa halbjährlich.",
                warnung = "Dringlicher Verdacht: Weiterleitung an das Onkologiezentrum ohne Verzögerung (Wochen).",
                quelle = LB + " COMS-Klassifikation; Therapie- und Zulassungsangaben in der Leitliteratur ändern sich – aktuell prüfen."
            )
        )
        val metastase = ende(
            Ergebnis(
                diagnose = "Aderhautmetastase",
                massnahmen = listOf(
                    "Typisch: cremig-gelbe, flache, oft multifokale oder beidseitige Läsion mit subretinaler Flüssigkeit; häufigste Primärtumoren: Mammakarzinom (Frauen), Bronchialkarzinom (Männer).",
                    "Behandlung durch Onkologie (Systemtherapie); okuläre Behandlung bei Visusbedrohung: Strahlentherapie (äußere Bestrahlung z. B. 30 Gy in 10 Fraktionen), Brachytherapie, ggf. PDT.",
                    "Ohne bekannten Primärtumor: Ganzkörper-Diagnostik (CT/PET), Onkologie."
                ),
                kontrolle = "Nach Therapie alle 4–8 Wochen.",
                quelle = LB
            )
        )
        val haemangiom = ende(
            Ergebnis(
                diagnose = "Zirkumskriptes Aderhauthämangiom",
                meds = listOf(
                    Med(
                        "Verteporfin (Visudyne) für PDT", "6 mg/m² KOF, Laser 50 J/cm² (Standard-PDT) bei symptomatischem Hämangiom.",
                        schwanger = "!Verteporfin: Schwangerschaft/Stillzeit meiden."
                    )
                ),
                massnahmen = listOf(
                    "Typisch: orange-rötliche, glatte Läsion am hinteren Pol, ICG-Angiographie: schnelle Füllung, Auswaschen; B-Scan: hohe interne Reflektivität.",
                    "Behandlung nur bei Symptomen (Flüssigkeit, Visusverlust): PDT; Alternativen Protonenbestrahlung bei Persistenz.",
                    "Diffuses Hämangiom: Sturge-Weber-Syndrom (Glaukom!), Neuroradiologie/Neuropädiatrie."
                ),
                kontrolle = "Nach PDT nach 4–6 Wochen.",
                quelle = LB
            )
        )
        val osteom = ende(
            Ergebnis(
                diagnose = "Aderhautosteom",
                massnahmen = listOf(
                    "Typisch: junge Frau, gelblich-orange Läsion peripapillär, B-Scan/CT: Verkalkung; selten Visusabfall durch CNV.",
                    "Keine Therapie nötig; bei CNV Anti-VEGF.",
                    "Regelmäßige Kontrolle (Wachstum, Entkalkung)."
                ),
                kontrolle = "1× jährlich.",
                quelle = LB
            )
        )
        val rb = ende(
            Ergebnis(
                diagnose = "Retinoblastom (Verdacht bei Leukokorie)",
                massnahmen = listOf(
                    "Leukokorie = Retinoblastom bis zum Beweis des Gegenteils; weitere Zeichen: Strabismus, Rotes Auge, Pseudohypopyon, Glaukom. Kinder meist < 5 Jahre.",
                    "Diagnostik: Spaltlampe/Fundus in Narkose, B-Scan (Verkalkungen), MRT (kein CT wegen Strahlenbelastung); ggf. trilaterales Retinoblastom (Pinealom).",
                    "Genetik (RB1): Familienscreening von Geschwistern und Eltern, genetische Beratung.",
                    "Therapie im Zentrum (z. B. Essen): systemische Chemotherapie (Vincristin/Etoposid/Carboplatin), intraarterielle Melphalan-Chemotherapie, intravitreale Chemotherapie, Laser, Kryo, Brachytherapie; Enukleation bei weit fortgeschrittenem Tumor (Gruppe E).",
                    "Strahlentherapie bei hereditärer Form vermeiden (Zweittumoren)."
                ),
                kontrolle = "Engmaschig im Zentrum (alle 2–4 Wochen in Narkose).",
                warnung = "Notfall: Kind mit Leukokorie sofort an ein Retinoblastomzentrum überweisen.",
                quelle = LB
            )
        )
        val vhl = ende(
            Ergebnis(
                diagnose = "Retinales kapilläres Hämangioblastom (von-Hippel-Lindau)",
                massnahmen = listOf(
                    "Typisch: orange-rote Läsion mit Nährgefäß und Drainagevene; oft multifokal, beidseitig bei VHL.",
                    "Therapie: Laserkoagulation (klein, peripher), Kryo, ggf. PDT; bei größeren Tumoren Brachytherapie/Vitrektomie.",
                    "Humangenetik, VHL-Screening (MRT Gehirn/Wirbelsäule, Abdomen, Katecholamine); Zuweisung an ein VHL-Zentrum."
                ),
                kontrolle = "Alle 3–6 Monate, bei Therapie kürzer.",
                quelle = LB
            )
        )
        val lymphom = ende(
            Ergebnis(
                diagnose = "Vitreoretinales Lymphom (Maskerade-Uveitis)",
                meds = listOf(
                    Med("Methotrexat intravitreal", "400 µg/0,1 ml: Induktion wöchentlich (z. B. 8 Injektionen), danach Intervallverlängerung (Zentrum).", niere = "!Systemisches Methotrexat bei Niereninsuffizienz problematisch – Hochdosis nur im Neuroonkologie-Zentrum.")
                ),
                massnahmen = listOf(
                    "Verdacht: Patient > 50 Jahre mit chronischer therapieresistenter Vitritis, subretinalen gelblichen Infiltraten; oft in Kombination mit ZNS-Lymphom.",
                    "Diagnostik: diagnostische Vitrektomie (Zytologie, IL-10/IL-6-Quotient, MYD88-L265P, Flowzytometrie), MRT Schädel, Liquor; Neuroonkologie/Hämatologie.",
                    "Therapie interdisziplinär: Hochdosis-Methotrexat systemisch (ZNS-Prophylaxe/Therapie), intravitreale Therapie lokal, ggf. Bestrahlung.",
                    "Vor Steroiden bei Verdacht Biopsie anstreben (Steroide verschleiern die Zytologie)."
                ),
                kontrolle = "Nach Therapie engmaschig (Zentrum).",
                warnung = "Maskerade: Immer an ein Lymphom denken, wenn „Uveitis“ auf Steroid nicht anspricht.",
                quelle = LB
            )
        )
        val ossn = ende(
            Ergebnis(
                diagnose = "Okuläre Oberflächen-Plattenepithelneoplasie (OSSN) / Bowen",
                meds = listOf(
                    Med("5-Fluorouracil 1 % AT", "1 Tr. 4×/d für 4 Tage, danach 24 Tage Pause, 3–4 Zyklen (alternativ Interferon alfa-2b 1 Mio IE/ml 4×/d oder Mitomycin C 0,02–0,04 %).", schwanger = "!5-FU/Mitomycin: Schwangerschaft kontraindiziert → Exzision.")
                ),
                massnahmen = listOf(
                    "Typisch: gelatinöse, leukoplakische Läsion am Limbus (oft im Lidspaltenbereich), UV-/HIV-Risiko.",
                    "Therapie: Exzision („no-touch“) mit Kryotherapie der Ränder oder topische Chemotherapie; Histologie zur Randkontrolle.",
                    "Cave: Epithelschäden unter 5-FU/Mitomycin, Tränenpünktchenstenose."
                ),
                kontrolle = "Nach 4–8 Wochen, dann alle 3 Monate (Rezidive).",
                quelle = LB
            )
        )
        val konjMel = ende(
            Ergebnis(
                diagnose = "Konjunktivales Melanom / primär erworbene Melanose (PAM)",
                massnahmen = listOf(
                    "Typisch: pigmentierte, vaskularisierte Läsion der Bindehaut; PAM mit Atypie ist Präkursor.",
                    "Therapie: No-touch-Exzision mit Kryotherapie, ggf. topische Therapie (Mitomycin C) bei PAM; Histologie.",
                    "Staging: Lymphknoten (präaurikulär/zervikal), MRT; Dicke > 2 mm hat schlechtere Prognose."
                ),
                kontrolle = "Alle 3 Monate im 1. Jahr, später halbjährlich.",
                warnung = "Pigmentierte Bindehautläsion mit Vaskularisation: Biopsie/Exzision zeitnah.",
                quelle = LB
            )
        )
        val bcc = ende(
            Ergebnis(
                diagnose = "Basalzellkarzinom des Lides / Talgdrüsenkarzinom (Maskerade)",
                massnahmen = listOf(
                    "Basalzellkarzinom: perlschnurartiger Randsaum, Teleangiektasien, Ulzeration; Therapie: mikrographisch kontrollierte Exzision (Mohs oder 3D-Histologie) und rekonstruktive Lidchirurgie.",
                    "Vismodegib bei lokal fortgeschrittenem/inoperablem BCC (Dermatoonkologie).",
                    "Talgdrüsenkarzinom: oft als wiederkehrendes „Chalazion“ oder chronische einseitige Blepharokonjunktivitis – bei Rezidiv Biopsie; Therapie: Exzision mit großen Sicherheitsabständen, Mapping-Biopsien der Bindehaut."
                ),
                kontrolle = "Nach Exzision alle 6 Monate (Rezidive, Lymphknoten).",
                quelle = LB
            )
        )
        val haem = ende(
            Ergebnis(
                diagnose = "Kapilläres Säuglingshämangiom (Lid/Orbita)",
                meds = listOf(
                    Med(
                        "Propranolol (Hemangiol) p.o.", "Erhaltungsdosis 3 mg/kg KG/Tag in 2 Gaben; Einschleichen: 1 mg/kg/d, nach 1 Woche 2 mg/kg/d, nach 2 Wochen 3 mg/kg/d. Beginn mit Pädiatrie unter Monitoring.",
                        kgMg = 3.0, gaben = 2, maxTag = 40.0,
                        asthmaHerz = "!Propranolol: kontraindiziert bei Bronchospasmus/Asthma, Bradykardie, AV-Block, Herzinsuffizienz → Pädiatrie/Kardiologie.",
                        diabetes = "Hypoglykämiegefahr (Mahlzeiten!), BZ-Kontrollen.",
                        kind = "Nur für Säuglinge (Beginn typischerweise 5 Wochen bis 5 Monate) unter pädiatrischer Betreuung."
                    ),
                    Med("Timolol 0,5 % Gel (oberflächliches Hämangiom)", "1 Tr. 2×/d lokal auf die Läsion, Wirkung langsam.", asthmaHerz = "!Timolol: nicht bei Asthma, Bradykardie, AV-Block → systemische Therapie über Pädiatrie.")
                ),
                massnahmen = listOf(
                    "Gefahr der Amblyopie durch Lidverschluss oder Astigmatismus (Druck): frühe Mitbeurteilung, Refraktion und Amblyopie-Prophylaxe.",
                    "Rasch wachsendes Hämangiom im Lid/Orbita: Zuweisung Pädiatrie/Kinderaugenheilkunde zur systemischen Therapie.",
                    "Differentialdiagnose Rhabdomyosarkom bei schnell wachsender, nicht typischer Raumforderung im Kindesalter: Notfall."
                ),
                kontrolle = "Alle 2–4 Wochen (Größe, Visus, Refraktion).",
                quelle = LB + " Propranolol-Schema nach Fachinformation (Hemangiol)."
            )
        )

        val qAder = frage(
            "Befund?",
            "Pigmentierte Läsion – Nävus oder kleines Melanom" to naevus,
            "Prominente Raumforderung, subretinale Flüssigkeit (V. a. Aderhautmelanom)" to melanom,
            "Cremig-gelbe, multifokale Läsion (V. a. Metastase)" to metastase,
            "Orange-rötliche glatte Läsion (V. a. Hämangiom)" to haemangiom,
            "Gelblich-orange peripapillär, verkalkt (V. a. Osteom)" to osteom
        )
        val qRetina = frage(
            "Befund?",
            "Leukokorie / Kind mit Netzhauttumor (V. a. Retinoblastom)" to rb,
            "Orange-roter Tumor mit Nährgefäß (V. a. VHL-Hämangioblastom)" to vhl,
            "Therapieresistente Vitritis > 50 Jahre (V. a. Lymphom)" to lymphom
        )
        val qOber = frage(
            "Lokalisation?",
            "Gelatinöse/leukoplakische Läsion am Limbus (V. a. OSSN)" to ossn,
            "Pigmentierte vaskularisierte Bindehautläsion (V. a. Melanom/PAM)" to konjMel,
            "Lidtumor, rezidivierendes „Chalazion“ (V. a. BCC/Talgdrüsenkarzinom)" to bcc
        )
        val start = frage(
            "Wo sitzt der Befund?",
            "Aderhaut / Ziliarkörper" to qAder,
            "Netzhaut / Glaskörper" to qRetina,
            "Bindehaut / Lid" to qOber,
            "Lid-/Orbitahämangiom beim Säugling" to haem
        )
        return Baum("tumore", "Tumore", "Aderhaut, Netzhaut, Bindehaut/Lid, Hämangiom", start)
    }
}
