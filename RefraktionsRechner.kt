package com.example.augenkarten

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// ---------------------------------------------------------------
// Datenklassen
// ---------------------------------------------------------------

// Refraktion immer intern in Minuszylinder-Schreibweise. a = Achse 1..180 (bei z == 0 ohne Bedeutung)
data class Rx(val s: Double, val z: Double, val a: Int)

// Standardwerte (in der App unter ⚙ einstellbar). Alles Vorschlagswerte, keine Leitlinie.
data class RechnerKonfig(
    val skiaAbstandM: Double = 0.67,
    val hsaBrilleMm: Double = 12.0,
    val pluszylinder: Boolean = false,
    val tonusabzug: Double = 0.75,
    val teilkorrAbzug: Double = 1.00,
    val teilkorrSchwelle: Double = 2.00,
    val zylSchwelleTorisch: Double = 1.00
)

// stufe: 0 = Info, 1 = Warnung, 2 = wichtige Warnung
class Hinweis(val stufe: Int, val text: String)

class AugeErgebnis(
    val rx: Rx?,
    val basis: String,
    val begruendung: List<String>,
    val hinweise: List<Hinweis>,
    val teilanpassung: Rx?,
    val nahteil: Rx?,
    val addWert: Double?
)

class BrillenErgebnis(
    val rechts: AugeErgebnis?,
    val links: AugeErgebnis?,
    val hinweise: List<Hinweis>,
    val addRoh: Double?
)

// ---- Kontaktlinsen ----
class LinsenErgebnis(
    val typ: String,
    val rx: Rx,
    val addKategorie: String?,
    val begruendung: List<String>,
    val hinweise: List<Hinweis>
)

class KontaktlinsenErgebnis(
    val rechts: LinsenErgebnis?,
    val links: LinsenErgebnis?,
    val hinweise: List<Hinweis>
)

// Leistungsvektor (Thibos): M = sphärisches Äquivalent, J0 / J45 = Zylinderanteile
class Vec(val m: Double, val j0: Double, val j45: Double)

// ---------------------------------------------------------------
// Mathe-Hilfen
// ---------------------------------------------------------------

object RxMath {

    // Liest Zahlen mit Komma oder Punkt, auch mit Plus/Minus. Leer oder ungültig = null.
    fun zahl(s: String?): Double? {
        if (s == null) return null
        val t = s.trim().replace('\u2212', '-').replace(',', '.').replace(" ", "")
        if (t.isEmpty() || t == "+" || t == "-" || t == ".") return null
        val v = t.toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite()) return null
        return v
    }

    fun hatVorzeichen(s: String?): Boolean {
        if (s == null) return false
        val t = s.trim()
        if (t.isEmpty()) return false
        val c = t[0]
        return c == '+' || c == '-' || c == '\u2212'
    }

    // Auf 0,25 runden, .125 wird weg von Null gerundet (symmetrisch für Plus und Minus)
    fun runde025(x: Double): Double {
        val r = floor(abs(x) * 4.0 + 0.5) / 4.0
        if (r == 0.0) return 0.0
        return if (x < 0) -r else r
    }

    fun rund(r: Rx): Rx {
        val z = runde025(r.z)
        val s = runde025(r.s)
        return if (z == 0.0) Rx(s, 0.0, 0) else Rx(s, z, r.a)
    }

    // Sphärisches Äquivalent
    fun sae(r: Rx): Double = r.s + r.z / 2.0

    fun vec(r: Rx): Vec {
        val c = r.z
        val w = Math.toRadians(2.0 * r.a)
        return Vec(r.s + c / 2.0, -(c / 2.0) * cos(w), -(c / 2.0) * sin(w))
    }

    fun rx(v: Vec): Rx {
        val c = -2.0 * sqrt(v.j0 * v.j0 + v.j45 * v.j45)
        if (abs(c) < 1e-9) return Rx(v.m, 0.0, 0)
        val ang = Math.toDegrees(atan2(v.j45, v.j0)) / 2.0
        var ax = Math.round(ang).toInt()
        while (ax <= 0) ax += 180
        while (ax > 180) ax -= 180
        return Rx(v.m - c / 2.0, c, ax)
    }

    // Zwischenwert zwischen alt und neu (anteil 0..1), korrekt auch bei gedrehter Achse
    fun mitte(alt: Rx, neu: Rx, anteil: Double): Rx {
        val v1 = vec(alt)
        val v2 = vec(neu)
        return rx(
            Vec(
                v1.m + (v2.m - v1.m) * anteil,
                v1.j0 + (v2.j0 - v1.j0) * anteil,
                v1.j45 + (v2.j45 - v1.j45) * anteil
            )
        )
    }
}

// ---------------------------------------------------------------
// Formatierung (deutsch: Komma, echtes Minuszeichen)
// ---------------------------------------------------------------

object RxFmt {

    // mit Vorzeichen: +1,50 / −2,25 / 0,00
    fun d(x: Double): String {
        val v = if (abs(x) < 0.005) 0.0 else x
        if (v == 0.0) return "0,00"
        return String.format(Locale.GERMANY, "%+.2f", v).replace('-', '\u2212')
    }

    // ohne Vorzeichen: 0,67
    fun p(x: Double): String = String.format(Locale.GERMANY, "%.2f", x)

    fun rx(r: Rx, plus: Boolean): String {
        if (r.z == 0.0) return if (r.s == 0.0) "plan" else "Sph ${d(r.s)}"
        var s = r.s
        var z = r.z
        var a = r.a
        if (plus) {
            s = s + z
            z = -z
            a = if (a <= 90) a + 90 else a - 90
        }
        return "Sph ${d(s)}  Zyl ${d(z)}  A ${a}°"
    }
}

// ---------------------------------------------------------------
// Brillenrechner
// ---------------------------------------------------------------

object RxBrille {

    private class Gelesen(val rx: Rx?, val hinweise: List<Hinweis>)

    private class AugeDaten(val seite: String) {
        var obj: Rx? = null
        var subj: Rx? = null
        var alt: Rx? = null
        var netto: Rx? = null
        var basis: Rx? = null
        var basisName: String = ""
        var objektivBasiert: Boolean = false
        val beg = mutableListOf<String>()
        val hin = mutableListOf<Hinweis>()
    }

    // Liest Sphäre / Zylinder / Achse eines Auges. Leer = null.
    private fun lese(
        f: Map<String, String>, kS: String, kZ: String, kA: String,
        cfg: RechnerKonfig, name: String
    ): Gelesen {
        val sTxt = (f[kS] ?: "").trim()
        val zTxt = (f[kZ] ?: "").trim()
        val aTxt = (f[kA] ?: "").trim()
        if (sTxt.isEmpty() && zTxt.isEmpty()) return Gelesen(null, emptyList())

        val sNum = RxMath.zahl(sTxt)
        val zNum = RxMath.zahl(zTxt)
        val aNum = RxMath.zahl(aTxt)
        val hs = mutableListOf<Hinweis>()
        if ((sTxt.isNotEmpty() && sNum == null) ||
            (zTxt.isNotEmpty() && zNum == null) ||
            (aTxt.isNotEmpty() && aNum == null)
        ) {
            hs.add(Hinweis(1, "$name: Eingabe nicht lesbar – Werte werden ignoriert."))
            return Gelesen(null, hs)
        }
        if (sTxt.isEmpty()) hs.add(Hinweis(0, "$name: Sphäre leer – 0,00 angenommen."))

        val s = sNum ?: 0.0
        var sOut = s
        var z = 0.0
        var a = 0
        if (zNum != null && zNum != 0.0) {
            if (aNum == null) {
                hs.add(Hinweis(1, "$name: Achse fehlt – Zylinder wird nicht berücksichtigt."))
            } else if (aNum < 0.0 || aNum > 180.0) {
                hs.add(Hinweis(1, "$name: Achse außerhalb 0–180° – Zylinder wird nicht berücksichtigt."))
            } else {
                var ax = Math.round(aNum).toInt()
                if (ax == 0) ax = 180
                val zAbs = abs(zNum)
                // Mit Vorzeichen eingegeben: Vorzeichen zählt. Ohne Vorzeichen: Einstellung (Minus/Plus).
                val plus = if (RxMath.hatVorzeichen(zTxt)) zNum > 0.0 else cfg.pluszylinder
                if (plus) {
                    sOut = s + zAbs
                    ax = if (ax <= 90) ax + 90 else ax - 90
                }
                z = -zAbs
                a = ax
            }
        }
        if (abs(sOut) > 20.0 || abs(z) > 10.0) {
            hs.add(Hinweis(1, "$name: ungewöhnlich hoher Wert – bitte prüfen."))
        }
        return Gelesen(Rx(sOut, z, a), hs)
    }

    private fun addRichtwert(alter: Double): Double {
        return when {
            alter < 45.0 -> 0.75
            alter < 50.0 -> 1.25
            alter < 55.0 -> 1.75
            alter < 60.0 -> 2.00
            else -> 2.50
        }
    }

    fun berechne(f: Map<String, String>, cfg: RechnerKonfig): BrillenErgebnis {
        val allg = mutableListOf<Hinweis>()

        // ---------- Alter (in Jahren, Kommazahlen für Säuglinge möglich) ----------
        val alterTxt = (f["alter"] ?: "").trim()
        var alterTmp: Double? = null
        if (alterTxt.isNotEmpty()) {
            val az = RxMath.zahl(alterTxt)
            if (az == null || az < 0.0 || az > 120.0) {
                allg.add(Hinweis(1, "Alter nicht lesbar – es gelten die Regeln für Erwachsene."))
            } else {
                alterTmp = az
            }
        } else {
            allg.add(Hinweis(0, "Alter nicht angegeben – es gelten die Regeln für Erwachsene."))
        }
        val alter: Double? = alterTmp
        val kind = alter != null && alter < 18.0

        // ---------- Messmethode / Arbeitsabstand ----------
        val methode = f["methode"]
        val skia = methode == "Skiaskopie"
        var dArb = cfg.skiaAbstandM
        if (skia) {
            val dTxt = (f["skiaAbstand"] ?: "").trim()
            if (dTxt.isNotEmpty()) {
                var dz = RxMath.zahl(dTxt)
                if (dz != null && dz >= 10.0 && dz <= 200.0) dz = dz / 100.0 // cm eingegeben
                if (dz == null || dz < 0.2 || dz > 2.0) {
                    allg.add(Hinweis(1, "Skiaskopie-Arbeitsabstand nicht plausibel – Standard ${RxFmt.p(cfg.skiaAbstandM)} m verwendet."))
                } else {
                    dArb = dz
                }
            }
        }
        // 0,67 m entspricht üblicherweise genau 1,50 dpt (2/3 m)
        val abzDpt = if (abs(dArb - 0.67) < 0.0051) 1.5 else 1.0 / dArb

        val zyklo = f["zyklo"] == "Ja"
        val tropie = f["schielen"] == "Ja"
        val amblyVorhanden = f["ambly"] == "Ja"

        // ---------- Werte lesen ----------
        val augen = listOf(AugeDaten("R"), AugeDaten("L"))
        for (e in augen) {
            val nm = if (e.seite == "R") "rechts" else "links"
            val o = lese(f, "oS_${e.seite}", "oZ_${e.seite}", "oA_${e.seite}", cfg, "Objektiv $nm")
            val s = lese(f, "sS_${e.seite}", "sZ_${e.seite}", "sA_${e.seite}", cfg, "Subjektiv $nm")
            e.obj = o.rx
            e.subj = s.rx
            e.hin.addAll(o.hinweise)
            e.hin.addAll(s.hinweise)
            // Vorbrille zählt nur bei Erwachsenen (bei Kindern ist das Feld ausgeblendet)
            if (!kind) {
                val b = lese(f, "bS_${e.seite}", "bZ_${e.seite}", "bA_${e.seite}", cfg, "Vorbrille $nm")
                e.alt = b.rx
                e.hin.addAll(b.hinweise)
            }
        }
        if (augen.any { it.obj != null } && methode == null) {
            allg.add(Hinweis(0, "Messmethode nicht gewählt – objektive Werte wie Autorefraktometer (ohne Arbeitsabstandskorrektur) gewertet."))
        }
        if (skia && augen.any { it.obj != null && (f["skiaAbstand"] ?: "").isBlank() }) {
            allg.add(Hinweis(0, "Skiaskopie mit Standard-Arbeitsabstand ${RxFmt.p(cfg.skiaAbstandM)} m (= ${RxFmt.p(if (abs(cfg.skiaAbstandM - 0.67) < 0.0051) 1.5 else 1.0 / cfg.skiaAbstandM)} dpt)."))
        }

        // ---------- Basis je Auge ----------
        for (e in augen) {
            val obj = e.obj
            val subj = e.subj
            val netto: Rx? = if (obj == null) null else if (skia) Rx(obj.s - abzDpt, obj.z, obj.a) else obj
            if (obj != null && skia && subj == null) {
                e.beg.add("Skiaskopie: Arbeitsabstand ${RxFmt.p(dArb)} m → ${RxFmt.d(-abzDpt)} dpt auf die Sphäre.")
            }
            e.netto = netto

            if (subj != null) {
                e.basis = subj
                e.basisName = "Subjektive Refraktion"
                e.beg.add("Basis ist die subjektive Refraktion (hat Vorrang vor objektiven Werten).")
            } else if (netto != null) {
                var b: Rx = netto
                e.basisName = if (skia) "Skiaskopie (netto)" else "Autorefraktometer"
                e.objektivBasiert = true
                if (zyklo && cfg.tonusabzug != 0.0) {
                    b = Rx(b.s - cfg.tonusabzug, b.z, b.a)
                    e.beg.add("Zykloplegie: Tonusabzug ${RxFmt.d(-cfg.tonusabzug)} dpt auf die Sphäre (Einstellung).")
                }
                e.basis = b
                e.beg.add("Keine subjektive Refraktion eingegeben – objektiver Wert als Basis.")
            }

            if (subj != null && netto != null) {
                val diff = RxMath.sae(netto) - RxMath.sae(subj)
                if (abs(diff) >= 1.0) {
                    var t = "Objektiv und subjektiv weichen im sphärischen Äquivalent um ${RxFmt.p(abs(diff))} dpt ab"
                    if (kind && diff <= -1.0 && !zyklo) {
                        t += " – objektiv myoper: Akkommodation/Pseudomyopie möglich."
                    } else if (diff >= 1.0 && !zyklo) {
                        t += " – objektiv hyperoper: latente Hyperopie möglich."
                    } else {
                        t += "."
                    }
                    e.hin.add(Hinweis(1, t))
                }
            }
        }

        // ---------- Kinder ohne Zykloplegie ----------
        if (kind && !zyklo) {
            val nettoSae = augen.mapNotNull { it.netto }.map { RxMath.sae(it) }
            if (nettoSae.isNotEmpty()) {
                if (nettoSae.any { it >= 1.0 } || tropie) {
                    allg.add(Hinweis(1, "Keine Zykloplegie angegeben: Akkommodation verdeckt Hyperopie – bei Hyperopie/Schielen Zykloplegie empfohlen."))
                } else if (nettoSae.any { it <= -0.5 }) {
                    allg.add(Hinweis(1, "Keine Zykloplegie angegeben: Pseudomyopie (Akkommodationsspasmus) nicht ausgeschlossen."))
                }
            }
        }

        // ---------- Anisometropie ----------
        val basisR = augen[0].basis
        val basisL = augen[1].basis
        var aniso = 0.0
        if (basisR != null && basisL != null) {
            val sr = RxMath.sae(basisR)
            val sl = RxMath.sae(basisL)
            aniso = abs(sr - sl)
            if (kind) {
                if (aniso >= 3.0) {
                    allg.add(Hinweis(2, "Hohe Anisometropie (${RxFmt.p(aniso)} dpt SÄ): hohes Amblyopierisiko – Vollkorrektur, engmaschige Visus-/Amblyopiekontrolle."))
                } else if (aniso >= 1.0) {
                    allg.add(Hinweis(1, "Anisometropie ${RxFmt.p(aniso)} dpt (SÄ): Amblyopierisiko – Vollkorrektur anstreben (kein Teilabzug), Visus kontrollieren."))
                }
            } else {
                if (aniso >= 3.0) {
                    allg.add(Hinweis(2, "Hohe Anisometropie (${RxFmt.p(aniso)} dpt SÄ): Aniseikonie wahrscheinlich, Brillenverträglichkeit fraglich – Kontaktlinse erwägen."))
                } else if (aniso >= 2.0) {
                    allg.add(Hinweis(1, "Anisometropie ${RxFmt.p(aniso)} dpt (SÄ): Aniseikonie möglich (Faustregel ca. 1 % pro dpt) – Verträglichkeit beachten."))
                }
                if (sr * sl < 0.0 && abs(sr) >= 0.5 && abs(sl) >= 0.5 && aniso >= 1.0) {
                    allg.add(Hinweis(0, "Antimetropie (ein Auge myop, das andere hyperop): Brille wird oft schlechter vertragen, v. a. beim Lesen."))
                }
            }
        }

        // ---------- Add / Nähe (nur Erwachsene) ----------
        val addTxt = (f["add"] ?: "").trim()
        val addIn: Double? = if (kind) null else RxMath.zahl(addTxt)
        if (!kind && addTxt.isNotEmpty() && addIn == null) allg.add(Hinweis(1, "Add nicht lesbar – ignoriert."))
        var addTmp: Double? = null
        if (addIn != null) {
            var eff: Double = addIn
            val cmTxt = (f["arbeitsabstand"] ?: "").trim()
            var arbCm = RxMath.zahl(cmTxt)
            if (cmTxt.isNotEmpty() && (arbCm == null || arbCm < 10.0 || arbCm > 200.0)) {
                allg.add(Hinweis(1, "Arbeitsabstand nicht plausibel (10–200 cm erwartet) – ignoriert."))
                arbCm = null
            }
            if (arbCm != null) {
                eff = addIn + (100.0 / arbCm - 2.5)
                allg.add(Hinweis(0, "Add ${RxFmt.d(addIn)} dpt (angenommen für 40 cm) auf ${arbCm.toInt()} cm umgerechnet: ${RxFmt.d(RxMath.runde025(eff))} dpt."))
            }
            if (eff < 0.0) {
                eff = 0.0
                allg.add(Hinweis(1, "Die umgerechnete Add wäre negativ – 0,00 angesetzt."))
            }
            addTmp = RxMath.runde025(eff)
            if (alter != null && alter < 40.0) {
                allg.add(Hinweis(0, "Add vor dem 40. Lebensjahr ungewöhnlich – Akkommodationsbreite prüfen."))
            }
        } else if (!kind && alter != null && alter >= 40.0) {
            allg.add(Hinweis(0, "Presbyopie-Alter: Add-Richtwert nach Alter ${RxFmt.d(addRichtwert(alter))} dpt (grob, subjektiv bestimmen) – bei Bedarf Add eintragen."))
        }
        val addFinal: Double? = addTmp
        val addRoh: Double? = if (addIn != null) RxMath.runde025(addIn) else null

        // ---------- Pro Auge: Teilkorrektur, Vorbrille, Ergebnis ----------
        val ergebnisse = mutableListOf<AugeErgebnis?>()
        for (e in augen) {
            val basis = e.basis
            if (basis == null) {
                allg.addAll(e.hin)
                ergebnisse.add(null)
                continue
            }
            var adj: Rx = basis
            val sa0 = RxMath.sae(basis)

            // Kinder: Teilkorrektur der Hyperopie (nur bei zykloplegischem, objektivem Wert)
            if (kind && e.objektivBasiert && zyklo && sa0 >= cfg.teilkorrSchwelle && cfg.teilkorrAbzug > 0.0) {
                val grund: String? = when {
                    tropie -> "Schielen"
                    amblyVorhanden -> "Amblyopie"
                    aniso >= 1.0 -> "Anisometropie"
                    else -> null
                }
                if (grund != null) {
                    e.beg.add("Hyperopie ${RxFmt.d(sa0)} dpt (SÄ): Vollkorrektur ohne Teilabzug wegen $grund.")
                } else {
                    val abz = min(cfg.teilkorrAbzug, sa0 - 1.0)
                    if (abz > 0.0) {
                        adj = Rx(basis.s - abz, basis.z, basis.a)
                        e.beg.add("Teilkorrektur der Hyperopie (Kind ohne Schielen/Amblyopie/Anisometropie): ${RxFmt.d(-abz)} dpt auf die Sphäre (Vorschlag, unter ⚙ einstellbar).")
                    }
                }
            }

            // Erwachsene (und unbekanntes Alter): Vergleich mit Vorbrille
            val alt = e.alt
            val schraeg = abs(adj.z) >= 1.0 && ((adj.a in 21..69) || (adj.a in 111..159))
            var teil: Rx? = null
            if (!kind && alt != null) {
                val vn = RxMath.vec(adj)
                val vo = RxMath.vec(alt)
                val dM = vn.m - vo.m
                val dj0 = vn.j0 - vo.j0
                val dj45 = vn.j45 - vo.j45
                val dZyl = 2.0 * sqrt(dj0 * dj0 + dj45 * dj45)
                var rot: Int? = null
                if (abs(adj.z) >= 0.5 && abs(alt.z) >= 0.5) {
                    val dd = abs(adj.a - alt.a)
                    rot = min(dd, 180 - dd)
                }
                var zeile = "Gegenüber der Vorbrille: SÄ ${RxFmt.d(dM)} dpt, Zylinderänderung ${RxFmt.p(dZyl)} dpt"
                if (rot != null) zeile += ", Achse um $rot° gedreht"
                e.beg.add("$zeile.")

                val sprung = abs(dM) >= 1.0 || dZyl >= 0.75 || (rot != null && rot >= 10 && abs(adj.z) >= 1.0)
                if (sprung) {
                    teil = RxMath.mitte(alt, adj, 0.5)
                    e.hin.add(Hinweis(1, "Deutliche Änderung gegenüber der Vorbrille: Eingewöhnung einplanen – Teilanpassung (50 %) siehe oben als Alternative."))
                    if (schraeg) {
                        e.hin.add(Hinweis(1, "Schräge Achse (${adj.a}°) bei Zylinder ≥ 1,00 dpt: verzerrungsempfindlich – Achsenänderung nur bei Visusgewinn."))
                    }
                }
            } else if (!kind && schraeg) {
                e.hin.add(Hinweis(0, "Schräge Achse (${adj.a}°) bei Zylinder ≥ 1,00 dpt: Eingewöhnung möglich."))
            }

            // Runden (0,25 dpt, Achse ganze Grad)
            val fin = RxMath.rund(adj)
            if (abs(fin.s - adj.s) > 0.001 || abs(fin.z - adj.z) > 0.001) {
                e.beg.add("Auf 0,25-dpt-Stufen gerundet (ungerundet: ${RxFmt.rx(adj, cfg.pluszylinder)}).")
            }
            val teilFin: Rx? = if (teil != null) RxMath.rund(teil) else null
            val teilAnz: Rx? = if (teilFin != null && teilFin != fin) teilFin else null
            val nah: Rx? = if (addFinal != null) RxMath.rund(Rx(adj.s + addFinal, adj.z, adj.a)) else null

            ergebnisse.add(AugeErgebnis(fin, e.basisName, e.beg, e.hin, teilAnz, nah, addFinal))
        }

        return BrillenErgebnis(ergebnisse[0], ergebnisse[1], allg.sortedByDescending { it.stufe }, addRoh)
    }
}

// ---------------------------------------------------------------
// Kontaktlinsen (rechnet aus dem Brillenvorschlag)
// ---------------------------------------------------------------

object RxKontaktlinse {

    private val torikStufen = doubleArrayOf(0.75, 1.25, 1.75, 2.25, 2.75)

    // Scheitelbrechwert-Umrechnung: F_neu = F / (1 − Δd · F), Δd = HSA_Brille − HSA_Linse (in Metern)
    private fun vertex(fBrille: Double, d: Double): Double = fBrille / (1.0 - d * fBrille)

    // Sphäre der Kontaktlinse: 0,25er-Stufen bis ±6,00 dpt, darüber 0,50er-Stufen
    private fun rundeSph(x: Double): Double {
        if (abs(x) <= 6.0) return RxMath.runde025(x)
        val r = floor(abs(x) * 2.0 + 0.5) / 2.0
        return if (x < 0) -r else r
    }

    private fun torikZyl(zAbs: Double): Double {
        var best = torikStufen[0]
        for (s in torikStufen) {
            if (abs(s - zAbs) <= abs(best - zAbs)) best = s
        }
        return best
    }

    private fun achse10(a: Int): Int {
        var ax = (Math.round(a / 10.0) * 10).toInt()
        if (ax <= 0) ax = 180
        if (ax > 180) ax = 180
        return ax
    }

    private fun addKategorie(add: Double): String {
        val name = when {
            add <= 1.25 -> "Low (niedrig)"
            add <= 1.75 -> "Medium (mittel)"
            else -> "High (hoch)"
        }
        return "$name · Add ${RxFmt.d(add)} dpt"
    }

    fun berechne(f: Map<String, String>, cfg: RechnerKonfig, brille: BrillenErgebnis): KontaktlinsenErgebnis {
        val allg = mutableListOf<Hinweis>()
        val wunsch = f["clWunsch"] ?: ""
        val multi = wunsch == "Multifokal"
        val mono = wunsch == "Monovision"
        val dominantTxt = f["dominant"]
        val domR = dominantTxt != "L"

        // Scheitelabstand der Brille
        val hsaTxt = (f["hsa"] ?: "").trim()
        var hsa = cfg.hsaBrilleMm
        if (hsaTxt.isNotEmpty()) {
            val h = RxMath.zahl(hsaTxt)
            if (h == null || h < 0.0 || h > 25.0) {
                allg.add(Hinweis(1, "HSA nicht plausibel (0–25 mm) – Standard ${cfg.hsaBrilleMm.toInt()} mm verwendet."))
            } else {
                hsa = h
            }
        }
        val d = hsa / 1000.0

        val add = brille.addRoh
        if ((multi || mono) && add == null) {
            allg.add(Hinweis(1, "Für Multifokal/Monovision fehlt die Addition – bitte eintragen. Bis dahin ist die Fernkorrektur berechnet."))
        }
        if (mono && add != null && dominantTxt == null) {
            allg.add(Hinweis(1, "Dominantes Auge nicht gewählt – rechts als dominant angenommen."))
        }

        val ergebnisse = mutableListOf<LinsenErgebnis?>()
        var maxPowGesamt = 0.0
        for (idx in 0..1) {
            val ba = if (idx == 0) brille.rechts else brille.links
            val br = ba?.rx
            if (br == null) {
                ergebnisse.add(null)
                continue
            }
            val seite = if (idx == 0) "R" else "L"
            val beg = mutableListOf<String>()
            val hin = mutableListOf<Hinweis>()

            // ---- Umrechnung auf die Hornhautebene ----
            val s = br.s
            val zs = br.s + br.z
            val sCl = vertex(s, d)
            val gesCl = vertex(zs, d)
            val zCl = gesCl - sCl
            val zAbs = abs(zCl)
            val sae = RxMath.sae(br)
            val saeCl = vertex(sae, d)
            val maxPow = max(abs(s), abs(zs))
            if (maxPow > maxPowGesamt) maxPowGesamt = maxPow

            beg.add(
                "Brillenvorschlag ${RxFmt.rx(br, false)} auf die Hornhautebene umgerechnet (HSA ${hsa.toInt()} mm → 0 mm): " +
                    "Sph ${RxFmt.d(s)} → ${RxFmt.d(sCl)}, zweiter Hauptschnitt ${RxFmt.d(zs)} → ${RxFmt.d(gesCl)}, " +
                    "Zylinder ${RxFmt.d(br.z)} → ${RxFmt.d(zCl)} dpt."
            )
            beg.add(
                if (maxPow >= 4.0) "Bei ${RxFmt.p(maxPow)} dpt ist die HSA-Korrektur klinisch relevant."
                else "Unter 4 dpt ist der Effekt der HSA-Korrektur gering."
            )

            // ---- Linsentyp ----
            val schwelle = cfg.zylSchwelleTorisch
            val torisch = zAbs >= schwelle - 1e-9 && zAbs > 0.0
            if (torisch) {
                beg.add("Torische Linse: Zylinder auf Hornhautebene ${RxFmt.p(zAbs)} dpt ≥ Schwelle ${RxFmt.p(schwelle)} dpt (Einstellung ⚙).")
            } else {
                beg.add("Sphärische Linse über das sphärische Äquivalent: SÄ ${RxFmt.d(sae)} → ${RxFmt.d(saeCl)} dpt.")
                if (zAbs >= 0.75) {
                    hin.add(Hinweis(1, "Restzylinder ${RxFmt.p(zAbs)} dpt (Grauzone) bleibt unkorrigiert – bei Visus- oder Komfortproblemen torische Linse erwägen."))
                } else if (zAbs >= 0.5) {
                    hin.add(Hinweis(0, "Restzylinder ${RxFmt.p(zAbs)} dpt bleibt unkorrigiert."))
                }
            }

            // ---- Presbyopie: Multifokal / Monovision ----
            val multiFokal = multi && add != null
            val nahAuge = mono && add != null && ((idx == 0 && !domR) || (idx == 1 && domR))
            val fernAugeMono = mono && add != null && !nahAuge

            var bs = if (torisch) sCl else saeCl
            val bz = if (torisch) zCl else 0.0
            val ba2 = if (torisch) br.a else 0
            if (nahAuge && add != null) {
                bs += add
                beg.add("Monovision: ${if (idx == 0) "rechtes" else "linkes"} Auge ist nicht dominant und bekommt die Nahkorrektur (Fernwert + Add ${RxFmt.d(add)} dpt).")
                hin.add(Hinweis(0, "Monovision: Stereosehen und Kontrast können leicht nachlassen – Probetragen empfohlen."))
            } else if (fernAugeMono) {
                beg.add("Monovision: ${if (idx == 0) "rechtes" else "linkes"} Auge ist dominant und bekommt die Fernkorrektur.")
            }

            // ---- Runden auf lieferbare Stufen ----
            val sOut = rundeSph(bs)
            var zOut = 0.0
            var aOut = 0
            if (torisch) {
                zOut = -torikZyl(abs(bz))
                aOut = achse10(ba2)
            }
            val rxOut = Rx(sOut, zOut, aOut)
            beg.add(
                "Auf übliche Linsenstufen gerundet (Sph 0,25 dpt bis ±6,00, darüber 0,50 dpt" +
                    (if (torisch) "; Zylinder −0,75/−1,25/−1,75/−2,25/−2,75; Achse in 10°-Schritten" else "") +
                    ") – die genauen Stufen sind herstellerabhängig."
            )

            // ---- Typ-Bezeichnung ----
            val typ = when {
                multiFokal && torisch -> "Multifokal torisch"
                multiFokal -> "Multifokal"
                nahAuge && torisch -> "Monovision – Nahlinse (torisch)"
                nahAuge -> "Monovision – Nahlinse"
                fernAugeMono && torisch -> "Monovision – Fernlinse (torisch)"
                fernAugeMono -> "Monovision – Fernlinse"
                torisch -> "Torisch"
                else -> "Sphärisch"
            }
            var addKat: String? = null
            if (multiFokal && add != null) {
                addKat = addKategorie(add)
                beg.add("Multifokal: Add ${RxFmt.d(add)} dpt entspricht der Stufe ${addKat.substringBefore(" ·")} – Bezeichnungen und Grenzen sind herstellerabhängig; am dominanten Auge eher die niedrigere Stufe.")
                hin.add(Hinweis(0, "Multifokal: Kompromisse bei Kontrast und Nachtsicht (Halos/Glare) besprechen, Eingewöhnung einplanen."))
            }

            // ---- Hinweise zur Linse ----
            if (abs(sOut) > 10.0) {
                hin.add(Hinweis(1, "Brechkraft über ±10 dpt: Standardserien enden meist früher – Sonderanfertigung oder Alternative prüfen."))
            }
            if (torisch && abs(zCl) > 3.0) {
                hin.add(Hinweis(1, "Zylinder ${RxFmt.p(zAbs)} dpt liegt über der üblichen Serie (−2,75) – Sonderanfertigung nötig."))
            }
            if (torisch && ((br.a in 21..69) || (br.a in 111..159))) {
                hin.add(Hinweis(1, "Schräge Achse (${br.a}°): Lagestabilität/Rotation der Probelinse besonders genau prüfen."))
            }
            if (torisch) {
                hin.add(Hinweis(0, "Probelinse einsetzen, Rotation nach 10–15 Minuten beurteilen und die Achse nach der LARS-Regel (Left Add, Right Subtract) korrigieren."))
            }

            // ---- Keratometrie (optional) ----
            val rF = RxMath.zahl(f["kFlach_$seite"])
            val rS = RxMath.zahl(f["kSteil_$seite"])
            if (rF != null && rS != null) {
                if (rF < 5.0 || rF > 10.0 || rS < 5.0 || rS > 10.0) {
                    hin.add(Hinweis(1, "Keratometrie-Radien nicht plausibel (5,0–10,0 mm erwartet) – Eingabe prüfen."))
                } else {
                    val kF = 337.5 / max(rF, rS)
                    val kS = 337.5 / min(rF, rS)
                    val kz = kS - kF
                    beg.add("Hornhaut: flach ${RxFmt.p(kF)} dpt, steil ${RxFmt.p(kS)} dpt → Hornhautzylinder ${RxFmt.p(kz)} dpt.")
                    if (kz < 0.5 && zAbs >= schwelle) {
                        hin.add(Hinweis(0, "Astigmatismus überwiegend lentikulär (Hornhautzylinder nur ${RxFmt.p(kz)} dpt): weiche torische Linse nötig, eine formstabile Linse würde ihn nicht korrigieren."))
                    } else if (kz >= 0.75 && abs(zAbs - kz) <= 0.5) {
                        hin.add(Hinweis(0, "Astigmatismus überwiegend korneal: eine formstabile sphärische Linse korrigiert ihn über die Tränenlinse."))
                    }
                    if (abs(zAbs - kz) > 1.0) {
                        hin.add(Hinweis(1, "Hornhautzylinder (${RxFmt.p(kz)} dpt) und Refraktionszylinder (${RxFmt.p(zAbs)} dpt) weichen um mehr als 1,00 dpt ab – Messungen und Achsen prüfen."))
                    }
                    if (kS >= 48.0 || kz >= 3.0) {
                        hin.add(Hinweis(2, "Steil-K ≥ 48 dpt oder hoher Hornhautzylinder: Keratokonus/irreguläre Hornhaut ausschließen (Topografie) – ggf. formstabile Linse."))
                    }
                }
            } else if (rF != null || rS != null) {
                hin.add(Hinweis(1, "Keratometrie unvollständig – flachen und steilen Radius eintragen."))
            }

            ergebnisse.add(LinsenErgebnis(typ, rxOut, addKat, beg, hin))
        }

        if (maxPowGesamt >= 4.0 && hsaTxt.isEmpty()) {
            allg.add(Hinweis(if (maxPowGesamt >= 5.0) 1 else 0, "HSA nicht angegeben – Standard ${cfg.hsaBrilleMm.toInt()} mm angenommen. Ab ±4 dpt wirkt sich der Scheitelabstand klinisch aus."))
        }
        if (ergebnisse.all { it == null }) {
            allg.add(Hinweis(0, "Es liegt noch kein Brillenvorschlag vor – trage zuerst die Refraktionswerte im Reiter „Brillenrezept“ ein."))
        }
        return KontaktlinsenErgebnis(ergebnisse[0], ergebnisse[1], allg.sortedByDescending { it.stufe })
    }
}
