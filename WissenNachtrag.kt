package com.example.augenkarten

// Nachträge für den Reiter "Wissen": Merksätze und Praxis-Hinweise zu den neuen Therapiebäumen.
// WissenScreen spielt jeden Eintrag genau EINMAL ein (gemerkt über die ID). Gelöschte oder geänderte Einträge
// kommen nicht zurück bzw. werden nicht überschrieben. Neue Einträge später: neue ID vergeben (z. B. "n_xyz_v1").
// Formatierung wie im Wissen: "## Überschrift", "- Punkt" (zwei Leerzeichen davor = Unterpunkt), "|! Kopf | Kopf", "| Zelle | Zelle".
object WissenNachtrag {

    class N(val id: String, val kat: String, val titel: String, val text: String)

    val liste: List<N> = listOf(
        N(
            "n_tfsomdim_v1", "Tumoren", "Aderhautnävus: Merksatz TFSOM-DIM",
            """
## Merksatz (Shields 2019)
To Find Small Ocular Melanoma – Doing IMaging (TFSOM-DIM). Risikofaktoren, dass ein Nävus zum Melanom wird:
|! Buchstabe | Bedeutung | Mit welcher Untersuchung
| T | Thickness: Dicke > 2 mm | B-Scan (Ultraschall)
| F | Fluid: subretinale Flüssigkeit | OCT
| S | Symptoms: Visusverlust auf 20/50 (0,4) oder schlechter | Visustest
| O | Orange pigment | Autofluoreszenz
| M | Melanoma hollow: Hohlraum/niedrige Reflektivität | B-Scan
| DIM | DIaMeter: Durchmesser > 5 mm | Fundusfoto
## 5-Jahres-Risiko nach Zahl der Faktoren
- 0 Faktoren ca. 1 %, 1 ca. 11 %, 2 ca. 22 %, 3 ca. 34 %, 4 ca. 51 %, 5 ca. 55 %
- Die „großen drei“: Dicke, Flüssigkeit, orange Pigment
## Ältere Version (2009): TFSOM-UHHD
- To Find Small Ocular Melanoma Using Helpful Hints Daily
- T Thickness > 2 mm, F Fluid, S Symptoms, O Orange pigment, M Margin ≤ 3 mm zur Papille, UH Ultrasonographic Hollowness, H Halo fehlt, D Drusen fehlen
## Praxis
- Ohne Faktoren: Kontrolle 1× jährlich; mit Faktoren alle 3–6 Monate; ab ca. 3 Faktoren oder Wachstum: okuläres Onkologiezentrum.
- Immer Fotodokumentation mit Messung, damit Wachstum beurteilbar ist.
            """.trimIndent()
        ),
        N(
            "n_aderhautmelanom_v1", "Tumoren", "Aderhautmelanom: Größe, Therapie, Nachsorge",
            """
## COMS-Größeneinteilung
|! Größe | Dicke | Durchmesser
| Klein | 1,0–3,0 mm | 5–16 mm
| Mittel | 3,1–8,0 mm | ≤ 16 mm
| Groß | > 8 mm | oder > 16 mm
## Therapie (Zentrum)
- Brachytherapie: Ruthenium-106 bei geringer Prominenz (bis ca. 6–7 mm), Jod-125 bei höheren Tumoren
- Protonenbestrahlung: papillen-/makulanahe oder prominente Tumoren
- Enukleation: sehr große Tumoren, Optikusinfiltration, Versagen der Strahlentherapie
## Metastasen
- Zu > 90 % Leber; Spätmetastasen auch nach über 10 Jahren
- Staging bei Diagnose und Nachsorge: Leber-Sonographie/MRT etwa alle 6 Monate
- Prognose: Monosomie 3 und BAP1-Verlust = hohes Risiko; Gen-Expressionsklasse 1 vs. 2
- Metastasiert: Tebentafusp bei HLA-A*02:01
## Merke
- Pilzförmig, Aderhautexkavation und niedrige Reflektivität im B-Scan sind typisch.
- Strahlenfolgen (Retinopathie, Makulaödem, neovaskuläres Glaukom): Anti-VEGF und Kontrollen.
            """.trimIndent()
        ),
        N(
            "n_retinoblastom_v1", "Tumoren", "Retinoblastom: Merksätze",
            """
## Leitsymptom
- Leukokorie = Retinoblastom bis zum Beweis des Gegenteils
- Weitere Zeichen: Strabismus, rotes Auge, Pseudohypopyon, Glaukom
## Diagnostik
- Fundus in Narkose, B-Scan (Verkalkungen), MRT (kein CT wegen Strahlung)
- Trilaterales Retinoblastom: zusätzlich Pinealom
- RB1-Genetik, Familienscreening
## Differentialdiagnosen
- Coats, persistierender fetaler Gefäßstamm (PHPV), Katarakt, Toxokariasis, ROP
## Merke
- Strahlentherapie bei hereditärer Form vermeiden (Zweittumoren, z. B. Osteosarkom).
- Kind mit Leukokorie sofort an ein Retinoblastomzentrum.
            """.trimIndent()
        ),
        N(
            "n_lincoff_v1", "Netzhaut", "Ablatio: Lincoff-Regeln (Kurzform)",
            """
## Wo liegt der Riss?
- Obere temporale oder nasale Ablatio: Riss innerhalb von 1,5 Uhrzeiten vom höchsten Rand der Ablatio
- Obere Ablatio, die die 12-Uhr-Linie überschreitet: Riss bei 12 Uhr
- Untere Ablatio: Riss meist bei 6 Uhr (symmetrisch) bzw. auf der Seite mit dem höheren Flüssigkeitsstand
- Hilft bei der Suche, ersetzt aber nicht die vollständige Untersuchung mit Eindellung
## Merke
- Makula-on-Ablatio = Notfall, Makula-off innerhalb von 1–3 Tagen operieren
- Gas: Flug-/Höhenverbot, keine Lachgasnarkose
            """.trimIndent()
        ),
        N(
            "n_dr421_v1", "Netzhaut", "Diabetische Retinopathie: 4-2-1-Regel",
            """
## Schwere NPDR (eine genügt)
- 4: intraretinale Blutungen in allen 4 Quadranten
- 2: venöse Perlschnur in mindestens 2 Quadranten
- 1: IRMA in mindestens 1 Quadranten
## Stadien
- Milde, mäßige, schwere NPDR; proliferative Retinopathie (PDR) mit Neovaskularisation
## Praxis
- Schwere NPDR: Kontrolle höchstens alle 3 Monate, ggf. Laser
- PDR: panretinale Laserkoagulation und/oder Anti-VEGF
- Basis immer: HbA1c, Blutdruck, Blutfette
            """.trimIndent()
        ),
        N(
            "n_zav_v1", "Netzhaut", "Zentralarterienverschluss: Praxis",
            """
## Erkennen
- Schmerzloser plötzlicher Visusverlust, RAPD, kirschroter Fleck, Netzhautödem
- Zilioretinale Arterie kann ein Restareal versorgen
## Sofort
- Wie ein Schlaganfall behandeln: Stroke Unit, Duplex der Halsgefäße, Echokardiographie, EKG
- Ab 50 Jahren BSG/CRP: Riesenzellarteriitis ausschließen
- Bulbusmassage, Vorderkammerpunktion, Acetazolamid: Wirkung nicht belegt
## Danach
- Rubeosis-Kontrolle nach 2–4 Wochen (Gonioskopie)
            """.trimIndent()
        ),
        N(
            "n_rop_v1", "Netzhaut", "Frühgeborenenretinopathie (ROP): Zonen, Stadien, Plus",
            """
## Einteilung
- Zonen I–III von der Papille nach peripher (Zone I = am hinteren Pol)
- Stadien 1–5: Demarkationslinie, Leiste, Leiste mit Proliferation, partielle Ablatio, totale Ablatio
- Plus-Krankheit: erweiterte, geschlängelte Gefäße am hinteren Pol
## Typ-1-Behandlung
- Zone I jede Stadium mit Plus oder Stadium 3 ohne Plus
- Zone II Stadium 2 oder 3 mit Plus
- Laser oder Anti-VEGF innerhalb von 48–72 Stunden
## Screening
- Frühgeborene < 32 SSW bzw. < 1500 g; Erstuntersuchung etwa 6.–7. Lebenswoche
            """.trimIndent()
        ),
        N(
            "n_hcq_v1", "Netzhaut", "Hydroxychloroquin: Dosis und Screening",
            """
## Dosis
- Höchstens 5 mg/kg tatsächliches Körpergewicht pro Tag
## Risiko
- Dauer > 5 Jahre, Niereninsuffizienz, Tamoxifen, hohe Dosis
## Screening
- Baseline, ab dem 5. Jahr jährlich (bei Risiko früher)
- SD-OCT, Perimetrie 10-2 (bei Asiaten 24-2/30-2), Fundusautofluoreszenz
## Merke
- „Bulls-eye“-Makulopathie ist ein Spätzeichen; Schäden sind meist irreversibel.
            """.trimIndent()
        ),
        N(
            "n_horner_v1", "Neuroophthalmologie", "Horner-Syndrom: Trias und Notfälle",
            """
## Trias
- Ptosis (leicht), Miosis, Anhidrose
- Kongenital: Heterochromie
## Pharmakotest
- Apraclonidin 0,5 %: Pupille des Horner-Auges erweitert sich (Umkehr der Anisokorie)
## Drei Neurone
- 1. Neuron: Hirnstamm/Halsmark
- 2. Neuron: Lungenspitze/Pancoast, Thorax
- 3. Neuron: A. carotis interna/Sinus cavernosus
## Notfälle
- Plötzlich mit Hals-/Kopfschmerz: Carotisdissektion → sofort MRT/MRA
- Kind: Neuroblastom ausschließen
            """.trimIndent()
        ),
        N(
            "n_okulomotorius_v1", "Neuroophthalmologie", "Okulomotoriusparese: Die Pupille entscheidet",
            """
## Pupille beteiligt
- Aneurysma der A. communicans posterior bis zum Beweis des Gegenteils → sofort CTA/MRA
## Pupille verschont
- Meist mikrovaskulär (Diabetes, Hypertonie); ab 50 Jahren BSG/CRP (Riesenzellarteriitis)
- Besserung in 3 Monaten erwartbar; sonst Bildgebung
## Merke
- „Pupille mit = Aneurysma“ – kein Abwarten
            """.trimIndent()
        ),
        N(
            "n_augenmuskeln_v1", "Neuroophthalmologie", "Augenmuskelnerven: LR6 SO4 und Parks-3-Stufen-Test",
            """
## Merksatz
- LR6 SO4 – alles andere 3: M. rectus lateralis = N. VI (Abduzens), M. obliquus superior = N. IV (Trochlearis), alle übrigen = N. III (Okulomotorius)
## Parks-3-Stufen-Test (Trochlearisparese)
- Schritt 1: Welches Auge steht höher?
- Schritt 2: Bei welcher Blickrichtung (rechts/links) ist die Höhendifferenz größer?
- Schritt 3: Bei Kopfneigung zu welcher Schulter wird sie größer (Bielschowsky positiv)?
- Beispiel: Rechts höher, größer bei Linksblick, größer bei Neigung zur rechten Schulter = Parese des rechten M. obliquus superior
- Patient neigt den Kopf zur Gegenseite der Parese
            """.trimIndent()
        ),
        N(
            "n_iih_v1", "Neuroophthalmologie", "Papillenödem und IIH: Kriterien",
            """
## IIH (modifizierte Dandy-Kriterien)
- Zeichen erhöhten Hirndrucks (Kopfschmerz, Papillenödem, Tinnitus)
- Keine fokalen Ausfälle außer N. VI
- Normale Bildgebung (MRT/MRV) ohne Raumforderung oder Sinusvenenthrombose
- Normale Liquorzusammensetzung, Eröffnungsdruck > 25 cm H2O
## Therapie
- Gewichtsreduktion, Acetazolamid (bis 4 g/d)
- Drohender Visusverlust: Optikusscheidenfensterung oder Shunt/Stent
## Merke
- Zuerst Bildgebung, dann Lumbalpunktion.
- Pseudopapillenödem (Drusen) ausschließen: OCT, B-Scan, Autofluoreszenz.
            """.trimIndent()
        ),
        N(
            "n_mg_v1", "Neuroophthalmologie", "Myasthenie: Augenmedikamente mit Vorsicht",
            """
## Diagnostik
- Wechselnde Ptosis und Doppelbilder, Ermüdbarkeit, Eis-Test
- AChR-/MuSK-Antikörper, Thorax-CT (Thymom)
## Vorsicht bei
- Betablocker-Augentropfen (z. B. Timolol)
- Fluorchinolone, Aminoglykoside, Magnesium
- Botulinumtoxin
## Merke
- Okuläre Myasthenie generalisiert oft innerhalb von 2 Jahren – Neurologie einbinden.
            """.trimIndent()
        ),
        N(
            "n_hirschberg_v1", "Strabologie", "Hirschberg- und Krimsky-Test",
            """
## Hirschberg
- Hornhautreflexversatz: 1 mm ≈ 7° ≈ 15 pd
- Reflex am Pupillenrand ≈ 15°, am Limbus ≈ 45°
## Krimsky
- Prismen vor dem fixierenden Auge, bis die Reflexe symmetrisch sind
## Merke
- Beide sind Schätzungen; Cover-Test mit Prismen ist genauer.
            """.trimIndent()
        ),
        N(
            "n_amblyopie_v1", "Strabologie", "Amblyopie: Faustregeln",
            """
## Vorgehen
- Organische Ursache ausschließen, Vollkorrektur nach Zykloplegie
- Okklusion des besseren Auges: mäßig 2 Stunden/Tag, schwer 6 Stunden/Tag
- Penalisation: Atropin 1 % am besseren Auge
## Kontrolle
- Alle 4–8 Wochen; Erhaltungstherapie und langsames Ausschleichen
## Merke
- Besonders wirksam bis ca. 8 Jahre, Besserung auch später möglich.
            """.trimIndent()
        ),
        N(
            "n_eo_cas_v1", "Orbita", "Endokrine Orbitopathie: CAS und Schweregrad",
            """
## Clinical Activity Score (7 Punkte)
- Spontaner retrobulbärer Schmerz, Schmerz bei Blickbewegung
- Lidrötung, Bindehautrötung, Lidschwellung, Karunkelschwellung, Chemosis
- ≥ 3 von 7 = aktiv
## Merksatz NOSPECS (Werner)
- No signs, Only signs, Soft tissue, Proptosis, Extraocular muscles, Corneal, Sight loss
## Therapie nach Schweregrad (EUGOGO)
- Leicht: Selen 100 µg 2×/d, Tränenersatz, Nikotinverzicht
- Mäßig-schwer, aktiv: i.v. Methylprednisolon (kumulativ 4,5 g), ggf. + Mycophenolat
- Sehbedrohlich (DON): Methylprednisolon-Puls und Dekompression
            """.trimIndent()
        )
    )
}
