package pl.treningwymowy.app

import android.content.Context
import pl.treningwymowy.app.SentenceMatcher.WordStatus
import pl.treningwymowy.app.VoiceContent.Exercise
import kotlin.math.abs
import kotlin.math.roundToInt

/** Neutralne „kolory” wyników – telefon i komputer zamieniają je na swoje barwy. */
enum class Tone { TEXT, SECONDARY, GOOD, WARN, BAD, ACCENT }

/** Fragment kolorowanego tekstu (np. słowo w ocenionym zdaniu). */
class Seg(val text: String, val tone: Tone, val bold: Boolean = false, val underline: Boolean = false)

/** Wynik ćwiczenia głosu: nagłówek, karty miar, kolorowany tekst, wykres i wartości do historii. */
class VResult(val ex: Exercise) {
    class Card(val label: String, val value: String, val comment: String, val tone: Tone)
    var headline = ""
    var headlineTone = Tone.GOOD
    val cards = ArrayList<Card>()
    var colored: List<Seg>? = null
    var chart: List<Double>? = null
    var chartTitle = "Głośność w kolejnych odcinkach nagrania:"
    var chartUnit = "dB"
    var values: Map<String, Double?> = emptyMap()
    var detail = ""
    fun card(label: String, value: String, comment: String, tone: Tone) { cards.add(Card(label, value, comment, tone)) }
}

/**
 * Ocena ćwiczeń głosu – wspólna dla aplikacji na telefon i na komputer.
 * Nie zależy od Androida (Context służy tylko do odczytu historii wyników).
 */
object VoiceExerciseAnalyzer {

    /** Miary mowy zapisywane w historii (klucze wspólne dla wszystkich ćwiczeń z mową). */
    fun speechValues(m: SpeechMetrics.Result): Map<String, Double?> = mapOf(
        "duration" to m.durationSec, "words" to m.wordCount.toDouble(), "rate" to m.speechRate,
        "articulation" to m.articulationRate, "pausesPerMin" to m.pausesPerMinute,
        "longPauses" to m.longPauseCount.toDouble(), "loudness" to m.loudnessDb, "fade" to m.fadeDb,
        "phraseDrop" to m.phraseEndDropDb, "pitchRange" to m.pitchRangeSt,
        "clarity" to m.clarityPct?.toDouble(), "fillers" to m.fillerCount.toDouble()
    )

    class Ctx(
        val ex: Exercise, val reading: Pair<String, String>, val intonation: VoiceContent.IntonationItem,
        val ddk: String, val zone: Double
    ) {
        var logo: Pair<String, Int> = "" to 0
        var emotions: List<String> = emptyList()
        var emoTakes: List<ShortArray> = emptyList()
        var emoSentence = ""
        var noiseDb: Double? = null
        var liveDb: List<Double> = emptyList()
        var walkTakes: List<Pair<ByteArray, ShortArray>> = emptyList()   // (nagranie do rozpoznawania, surowy dźwięk)
        var walkMotion: List<Double> = emptyList()
        var melodic: List<Pair<String, Boolean>> = emptyList()
        var pacingSentence = ""
        var pacingTaps: List<Long> = emptyList()
        var noiseType = ""
        var noiseLevel = 0.0
        var meaning: VoiceContent.MeaningPair = VoiceContent.MEANING_PAIRS.first()
        var growing: List<String> = VoiceContent.GROWING_SENTENCES.first()
        var loudWord = ""
        var tempoUp = true
        /** Czytanie dłuższego tekstu: grupy oddechowe („/”) i tryb „mów dużo · głośno · krótko”. */
        var breathGroups: List<String> = emptyList()
        var clearSpeech = false
        var series: VoiceContent.Series = VoiceContent.SERIES_LIST.first()
        var halfPhrase = VoiceContent.HALF_BREATH_PHRASES.first()
        var pushTakes: List<ShortArray> = emptyList()
        var softWords: List<String> = emptyList()
        var stRow: List<String> = listOf("a", "e", "i", "o", "u", "y")
        var breathSound = "f"
        var stTempo: VoiceContent.StaccatoTempo = VoiceContent.StaccatoTempo.CALM
        var nameVowels: List<String> = emptyList()
        var concAsked: List<VoiceContent.ConcQuestion> = emptyList()
        var emoVowel: VoiceContent.EmoVowel = VoiceContent.EMO_VOWELS.first()
    }

    /** Cechy melodii pojedynczej samogłoski (półtony względem początku). */
    class VowelShape(val dur: Double, val rise: Double, val peak: Double, val dip: Double, val endFromPeak: Double, val db: Double)

    fun vowelShape(raw: ShortArray): VowelShape? {
        val en = ProsodyAnalyzer.energyTrack(raw)
        val f0 = ProsodyAnalyzer.pitchTrack(raw)
        if (en.isEmpty()) return null
        val maxE = en.maxOrNull() ?: return null
        val act = en.indices.filter { en[it] > maxE - 20 }
        if (act.size < 15) return null
        // najdłuższy ciągły odcinek głosu
        var bs = act[0]; var be = act[0]; var cs = act[0]; var pv = act[0]
        for (f in act.drop(1)) { if (f - pv > 15) cs = f; if (f - cs > be - bs) { bs = cs; be = f }; pv = f }
        val hz = (bs..be).mapNotNull { f0.getOrNull(it)?.takeIf { h -> h > 0 } }
        if (hz.size < 12) return null
        fun med(l: List<Double>) = l.sorted()[l.size / 2]
        val n = hz.size
        val ref = med(hz.take(maxOf(3, n / 5)))
        fun st(h: Double) = 12 * kotlin.math.ln(h / ref) / kotlin.math.ln(2.0)
        val smooth = hz.windowed(5, 1, true) { med(it) }.map { st(it) }
        val end = med(hz.takeLast(maxOf(3, n / 5))).let { st(it) }
        val peak = smooth.maxOrNull() ?: 0.0
        val dip = smooth.take(maxOf(1, n * 3 / 4)).minOrNull() ?: 0.0
        return VowelShape((be - bs) * 0.01, end, peak, dip, end - peak, (bs..be).map { en[it] }.average())
    }

    /** Która emocja najbardziej pasuje do melodii – proste reguły (punkty 0–3 dla każdej emocji). */
    fun guessEmotion(s: VowelShape): List<Pair<String, Double>> {
        val pts = linkedMapOf(
            "zdziwienie" to (if (s.rise >= 3) 3.0 else if (s.rise >= 1.5) 1.5 else 0.0) + (if (s.dur in 0.3..1.2) 0.5 else 0.0),
            "ostrzeżenie" to (if (s.dur <= 0.5) 2.0 else if (s.dur <= 0.7) 1.0 else 0.0) + (if (s.rise < 1.5) 1.0 else 0.0),
            "zrozumienie" to (if (s.rise <= -1.5 && s.peak < 2.5) 2.5 else 0.0) + (if (s.dur in 0.5..1.6) 0.5 else 0.0),
            "zachwyt" to (if (s.peak >= 3.5 && s.endFromPeak <= -2.5) 2.5 else 0.0) + (if (s.dur >= 0.7) 0.5 else 0.0),
            "powątpiewanie" to (if (s.dip <= -1.5 && s.rise - s.dip >= 2.0) 2.5 else 0.0) + (if (s.dur >= 0.6) 0.5 else 0.0),
            "podziw" to (if (s.dur >= 1.1) 1.5 else 0.0) + (if (s.rise <= -2.5) 1.5 else if (s.rise <= -1.0) 0.5 else 0.0)
        )
        return pts.entries.map { it.key to it.value }.sortedByDescending { it.second }
    }

    /** Ocena nagrania. [pcm] – nagranie do rozpoznawania mowy (16 kHz, 16 bit), [raw] – surowy dźwięk do pomiarów. */
    fun analyze(app: Context, c: Ctx, pcm: ByteArray, raw: ShortArray): VResult? {
        val o = VResult(c.ex)
        when (c.ex) {
            Exercise.VOWEL -> {
                val v = VoiceAnalysis.sustainedVowel(raw) ?: return null
                o.headline = "Czas: %.1f s".format(v.durationSec)
                o.headlineTone = if (v.durationSec >= 15) Tone.GOOD else if (v.durationSec >= 8) Tone.WARN else Tone.BAD
                o.card("Głośność", "${v.meanDb.roundToInt()} dB",
                    if (v.meanDb < -38) "Cicho – spróbuj mocniej, z brzucha." else "Dobra moc głosu.",
                    if (v.meanDb < -38) Tone.WARN else Tone.GOOD)
                o.card("Równość głośności", "± %.1f dB".format(v.loudnessSdDb),
                    if (v.loudnessSdDb > 4) "Głośność się wahała – staraj się prowadzić głos równo." else "Równy, stabilny głos.",
                    if (v.loudnessSdDb > 4) Tone.WARN else Tone.GOOD)
                o.card("Słabnięcie", "%.1f dB".format(v.dropDb),
                    if (v.dropDb > 6) "Pod koniec głos wyraźnie słabnie – utrzymuj moc do końca oddechu." else "Głos utrzymany do końca.",
                    if (v.dropDb > 6) Tone.WARN else Tone.GOOD)
                v.pitchSdSt?.let {
                    o.card("Stabilność tonu", "± %.2f półtonu".format(it),
                        if (it > 0.6) "Ton drżał lub się zmieniał – próbuj trzymać jedną wysokość." else "Stabilny ton (${v.pitchHz?.roundToInt()} Hz).",
                        if (it > 0.6) Tone.WARN else Tone.GOOD)
                }
                val tr = runCatching { VoiceAnalysis.tremor(raw) }.getOrNull()
                tr?.let { t ->
                    o.card("Drżenie głosu", tremorLabel(t.level),
                        "Ton: ±%.1f%%, głośność: ±%.0f%%. Dokładniejszy pomiar: ćwiczenie „Drżenie głosu”.".format(t.f0ModPct, t.ampModPct),
                        if (t.level == 0) Tone.GOOD else Tone.WARN)
                }
                o.values = mapOf("duration" to v.durationSec, "loudness" to v.meanDb, "loudnessSd" to v.loudnessSdDb,
                    "drop" to v.dropDb, "pitchSd" to v.pitchSdSt, "tremorF0" to tr?.f0ModPct, "tremorAmp" to tr?.ampModPct)
                o.detail = "%.1f s".format(v.durationSec)
            }
            Exercise.GLIDE -> {
                val g = VoiceAnalysis.glide(raw) ?: return null
                o.headline = "Rozpiętość: %.1f półtonu".format(g.rangeSt)
                o.headlineTone = if (g.rangeSt >= 12) Tone.GOOD else if (g.rangeSt >= 7) Tone.WARN else Tone.BAD
                o.card("Od – do", "${g.minHz.roundToInt()} – ${g.maxHz.roundToInt()} Hz",
                    when {
                        g.rangeSt >= 12 -> "Ponad oktawa – świetnie!"
                        g.rangeSt >= 7 -> "Dobrze. Spróbuj sięgnąć jeszcze wyżej (np. jak pisk) i niżej."
                        else -> "Mała rozpiętość – przesadzaj: zacznij bardzo nisko, skończ bardzo wysoko."
                    }, if (g.rangeSt >= 7) Tone.GOOD else Tone.WARN)
                o.values = mapOf("range" to g.rangeSt)
                o.detail = "${g.minHz.roundToInt()}–${g.maxHz.roundToInt()} Hz"
            }
            Exercise.SINGSONG -> {
                val p = VoiceAnalysis.parts(raw, 3) ?: return null
                val before = p[0].rangeSt; val sing = p[1].rangeSt; val after = p[2].rangeSt
                if (before == null || after == null) return null
                val gain = after - before
                o.headline = if (gain >= 1.0) "Po śpiewaniu melodia żywsza o %.1f półtonu".format(gain)
                    else "Zwykłe liczenie brzmiało podobnie jak przed śpiewaniem"
                o.headlineTone = if (gain >= 1.0) Tone.GOOD else Tone.WARN
                o.card("Przed", "%.1f półtonu".format(before), "Rozpiętość melodii zwykłego liczenia na początku.", Tone.TEXT)
                o.card("Śpiewnie", sing?.let { "%.1f półtonu".format(it) } ?: "—",
                    if ((sing ?: 0.0) >= 8) "Szeroko – po całej skali, tak trzymaj." else "Spróbuj śmielej: wysoko jak ptak, nisko jak niedźwiedź.",
                    if ((sing ?: 0.0) >= 8) Tone.GOOD else Tone.WARN)
                o.card("Po", "%.1f półtonu".format(after),
                    if (gain >= 1.0) "Śpiewanie „rozruszało” melodię – mowa brzmi ciekawiej." else "Przy kolejnej próbie pozwól, by trochę śpiewności zostało w zwykłym liczeniu.",
                    if (gain >= 1.0) Tone.GOOD else Tone.WARN)
                o.values = mapOf("before" to before, "sing" to sing, "after" to after, "gain" to gain)
                o.detail = "%.1f → %.1f półt.".format(before, after)
            }
            Exercise.MEANING -> {
                val p = VoiceAnalysis.parts(raw, 2) ?: return null
                val m = c.meaning
                val (a, b) = p
                val (diff, unit, ok) = when (m.dim) {
                    VoiceContent.Dim.PITCH -> {
                        val ha = a.medianHz; val hb = b.medianHz
                        if (ha == null || hb == null) return null
                        val st = 12 * kotlin.math.ln(ha / hb) / kotlin.math.ln(2.0)
                        Triple(st, "półtonu", st >= 2.0)
                    }
                    VoiceContent.Dim.LOUD -> (a.db - b.db).let { Triple(it, "dB", it >= 5.0) }
                    VoiceContent.Dim.LONG -> (if (b.durationSec > 0) a.durationSec / b.durationSec else 0.0).let { Triple(it, "×", it >= 1.4) }
                }
                o.headline = if (ok) "✅ Głos oddał znaczenie: „${m.first}” ${m.dim.label} niż „${m.second}”"
                    else "„${m.first}” powinno zabrzmieć wyraźnie ${m.dim.label} niż „${m.second}”"
                o.headlineTone = if (ok) Tone.GOOD else Tone.WARN
                o.card("Różnica", if (m.dim == VoiceContent.Dim.LONG) "%.1f×".format(diff) else "%+.1f %s".format(diff, unit),
                    when (m.dim) {
                        VoiceContent.Dim.PITCH -> "Cel: co najmniej 2 półtony wyżej."
                        VoiceContent.Dim.LOUD -> "Cel: co najmniej 5 dB głośniej."
                        VoiceContent.Dim.LONG -> "Cel: pierwsze słowo co najmniej 1,4 raza dłuższe."
                    }, if (ok) Tone.GOOD else Tone.WARN)
                o.card("Podpowiedź", "", m.tip, Tone.TEXT)
                o.values = mapOf("match" to if (ok) 100.0 else 0.0)
                o.detail = "${m.first} / ${m.second}"
            }
            Exercise.LOUD_STEPS -> {
                val p = VoiceAnalysis.parts(raw, 4) ?: return null
                val db = p.map { it.db }
                val steps = (1 until 4).map { db[it] - db[it - 1] }
                val ok = steps.count { it >= 2.5 }
                val range = db.last() - db.first()
                o.headline = when {
                    ok == 3 -> "✅ Cztery wyraźne stopnie – od cichego do mocnego"
                    ok == 2 -> "Prawie – jeden stopień zlał się z sąsiednim"
                    else -> "Stopnie głośności były mało różne"
                }
                o.headlineTone = if (ok == 3) Tone.GOOD else Tone.WARN
                o.card("Rozpiętość", "%.0f dB".format(range),
                    if (range >= 15) "Szeroko – od cichego do mocnego głosu." else "Odważniej: pierwszy raz naprawdę cicho, ostatni pełnym głosem (bez krzyku).",
                    if (range >= 15) Tone.GOOD else Tone.WARN)
                VoiceContent.LOUD_STEP_LABELS.forEachIndexed { i, l ->
                    val d = if (i == 0) null else steps[i - 1]
                    o.card("${i + 1}. $l", if (d == null) "start" else "%+.0f dB".format(d),
                        if (d == null) "Punkt wyjścia." else if (d >= 2.5) "Wyraźnie głośniej niż poprzednio." else "Za mała różnica względem poprzedniego stopnia.",
                        if (d == null || d >= 2.5) Tone.GOOD else Tone.WARN)
                }
                o.chart = db; o.chartTitle = "Głośność kolejnych powtórzeń:"
                o.values = mapOf("steps" to ok.toDouble(), "range" to range)
                o.detail = "„${c.loudWord}”: %.0f dB".format(range)
            }
            Exercise.STACCATO -> {
                val n = c.stRow.size
                val p = VoiceAnalysis.parts(raw, 0, minGap = 6) ?: return null
                if (p.size < 2) return null
                val leg = p.last()
                val st = p.dropLast(1)
                val shortOnes = st.count { it.durationSec <= 0.6 }
                val countOk = st.size == n || (n >= 5 && abs(st.size - n) <= 1)
                val stOk = countOk && shortOnes >= st.size - 1
                // tempo części osobnej: samogłoski na sekundę (od pierwszej do ostatniej)
                val rate = if (st.size >= 3) (st.size - 1) / (st.last().startSec - st.first().startSec).coerceAtLeast(0.1) else null
                val tempoOk = rate == null || rate in c.stTempo.min..c.stTempo.max
                // część płynna: długość i równość (głośność, wysokość)
                val legMin = maxOf(0.8, 0.45 * n)
                val legOk = leg.durationSec >= legMin
                val f0 = (leg.startSec * 100).toInt()
                val f1 = ((leg.startSec + leg.durationSec) * 100).toInt()
                val en = ProsodyAnalyzer.energyTrack(raw).let { e -> (f0 until minOf(f1, e.size)).map { e[it] } }
                val pmax = en.maxOrNull() ?: 0.0
                val loudSd = en.filter { it > pmax - 20 }.let { l -> if (l.size < 10) null else kotlin.math.sqrt(l.map { (it - l.average()).let { d -> d * d } }.average()) }
                val hz = ProsodyAnalyzer.pitchTrack(raw).let { t -> (f0 until minOf(f1, t.size)).mapNotNull { t[it].takeIf { h -> h > 0 } } }
                val pitchSd = if (hz.size < 10) null else hz.map { 12 * kotlin.math.ln(it / hz.sorted()[hz.size / 2]) / kotlin.math.ln(2.0) }
                    .let { l -> kotlin.math.sqrt(l.map { it * it }.average()) }
                val loudOk = loudSd == null || loudSd <= 4.0
                val pitchOk = pitchSd == null || pitchSd <= 2.5
                val all = stOk && legOk && tempoOk && loudOk && pitchOk
                o.headline = when {
                    all -> "✅ Kropki i jedna równa, płynna linia"
                    !stOk -> "Część osobno: rozdziel samogłoski wyraźniej"
                    !legOk -> "Część płynna była za krótka lub się rwała"
                    !tempoOk -> "Dobrze – tylko tempo części osobnej inne niż wybrane"
                    else -> "Dobrze – wyrównaj jeszcze część płynną"
                }
                o.headlineTone = if (all) Tone.GOOD else Tone.WARN
                o.card("Osobno (staccato)", "${st.size} z $n",
                    if (stOk) "Każda samogłoska osobno, krótko – tak ma być." else "Celem jest $n krótkich, oddzielnych samogłosek z wyraźną ciszą między nimi.",
                    if (stOk) Tone.GOOD else Tone.WARN)
                rate?.let { o.card("Tempo osobno", "%.1f na s".format(it), if (tempoOk) "Zgodnie z wybranym: ${c.stTempo.how}."
                    else if (it < c.stTempo.min) "Wolniej niż „${c.stTempo.label}” – przyspiesz, możesz klaskać do każdej samogłoski."
                    else "Szybciej niż „${c.stTempo.label}” – zwolnij, każda samogłoska ma być wyraźna.", if (tempoOk) Tone.GOOD else Tone.WARN) }
                o.card("Płynnie (legato)", "%.1f s".format(leg.durationSec),
                    if (legOk) "Bez przerw – samogłoski przechodzą jedna w drugą." else "Połącz samogłoski w jeden ciąg, każdą lekko wydłuż (razem co najmniej %.1f s).".format(legMin),
                    if (legOk) Tone.GOOD else Tone.WARN)
                if (loudSd != null || pitchSd != null) o.card("Równość części płynnej",
                    listOfNotNull(loudSd?.let { "±%.1f dB".format(it) }, pitchSd?.let { "±%.1f półt.".format(it) }).joinToString(" · "),
                    when {
                        loudOk && pitchOk -> "Ta sama głośność i wysokość do końca – tak ma być."
                        !loudOk -> "Głośność się chwieje – oprzyj głos na oddechu i nie ściszaj pod koniec."
                        else -> "Wysokość „pływa” – trzymaj jeden ton, zmieniaj tylko kształt ust."
                    }, if (loudOk && pitchOk) Tone.GOOD else Tone.WARN)
                o.values = mapOf("ok" to if (all) 100.0 else 0.0, "legato" to leg.durationSec, "staccato" to st.size.toDouble(), "rate" to rate)
                o.detail = c.stRow.joinToString("") + " · " + c.stTempo.label
            }
            Exercise.PITCH_STEPS -> {
                val n = VoiceContent.PITCH_STEP_NOTES
                val p = VoiceAnalysis.parts(raw, n, minGap = 8) ?: return null
                val hz = p.map { it.medianHz }
                if (hz.any { it == null }) return null
                val st = hz.map { 12 * kotlin.math.ln(it!! / hz[0]!!) / kotlin.math.ln(2.0) }
                val diffs = (1 until n).map { st[it] - st[it - 1] }
                val up = n / 2 + 1 - 1                          // 3 kroki w górę (1→4)
                val dirOk = diffs.mapIndexed { i, d -> if (i < up) d >= 0.7 else d <= -0.7 }.count { it }
                val sizes = diffs.map { kotlin.math.abs(it) }
                val mean = sizes.average()
                val spread = kotlin.math.sqrt(sizes.map { (it - mean) * (it - mean) }.average())
                val steady = p.mapNotNull { it.rangeSt }.let { if (it.isEmpty()) null else it.average() }
                o.headline = if (dirOk == n - 1) "✅ Wszystkie stopnie we właściwą stronę" else "Stopnie we właściwą stronę: $dirOk z ${n - 1}"
                o.headlineTone = if (dirOk >= n - 2) Tone.GOOD else Tone.WARN
                o.card("Wielkość stopnia", "%.1f półtonu".format(mean),
                    when { mean < 1.0 -> "Bardzo małe stopnie – zrób je trochę wyraźniejsze."; mean > 4.5 -> "Duże skoki – wystarczą mniejsze stopnie, bez wysiłku."; else -> "Wygodna wielkość stopni." },
                    if (mean in 1.0..4.5) Tone.GOOD else Tone.WARN)
                o.card("Równość stopni", "±%.1f".format(spread),
                    if (spread <= 1.0) "Stopnie podobnej wielkości – jak równe schody." else "Stopnie bardzo różnej wielkości – staraj się iść równymi krokami.",
                    if (spread <= 1.0) Tone.GOOD else Tone.WARN)
                steady?.let {
                    o.card("Równy dźwięk", "%.1f półtonu".format(it),
                        if (it <= 1.5) "Każdy stopień brzmi stabilnie." else "Dźwięk na stopniu „pływa” – trzymaj go równo przez chwilę.",
                        if (it <= 1.5) Tone.GOOD else Tone.WARN)
                }
                o.chart = st; o.chartTitle = "Wysokość kolejnych dźwięków (półtony od pierwszego):"; o.chartUnit = "półt."
                o.values = mapOf("dir" to 100.0 * dirOk / (n - 1), "step" to mean, "spread" to spread)
                o.detail = "$dirOk/${n - 1}, stopień %.1f".format(mean)
            }
            Exercise.TEMPO_CHANGE -> {
                val (peaks, _) = VoiceAnalysis.energyPeaks(raw) ?: return null
                if (peaks.size < 8) return null
                val iv = (1 until peaks.size).map { (peaks[it] - peaks[it - 1]) * 0.01 }
                val k = maxOf(3, iv.size / 3)
                fun med(l: List<Double>) = l.sorted()[l.size / 2]
                val first = med(iv.take(k)); val last = med(iv.takeLast(k))
                val ratio = if (c.tempoUp) first / last else last / first
                val good = ratio >= 1.8
                val dir = if (c.tempoUp) "przyspieszyłeś" else "zwolniłeś"
                o.headline = if (good) "✅ Wyraźnie $dir – %.1f raza".format(ratio)
                    else if (ratio >= 1.2) "Trochę $dir (%.1f raza) – śmiało przesadzaj".format(ratio)
                    else "Tempo prawie się nie zmieniło"
                o.headlineTone = if (good) Tone.GOOD else Tone.WARN
                o.card("Początek", "%.1f syl/s".format(1 / first), if (c.tempoUp) "Na początku ma być bardzo wolno." else "Na początku ma być bardzo szybko.", Tone.TEXT)
                o.card("Koniec", "%.1f syl/s".format(1 / last), if (c.tempoUp) "Na końcu bardzo szybko – ale wyraźnie." else "Na końcu bardzo wolno – rozciągaj sylaby.", Tone.TEXT)
                o.card("Zmiana tempa", "%.1f×".format(ratio),
                    if (good) "Świetna kontrola tempa – to przydaje się, by podkreślać ważne fragmenty wypowiedzi."
                    else "Cel: co najmniej 2 razy szybciej (albo wolniej) na końcu niż na początku.", if (good) Tone.GOOD else Tone.WARN)
                o.values = mapOf("ratio" to ratio, if (c.tempoUp) "up" to ratio else "down" to ratio)
                o.detail = (if (c.tempoUp) "przyspieszanie" else "zwalnianie") + " %.1f×".format(ratio)
            }
            Exercise.GROWING -> {
                val parts = c.growing
                val text = parts.joinToString(" ")
                val tokens = SentenceMatcher.tokens(text)
                val grammar = (tokens + ExerciseLists.DEFAULT_WORDS).map { WordMatcher.normalize(it) }.distinct()
                val hyp = VoskEngine.recognize(pcm, grammar)
                val ev = SentenceMatcher.evaluate(text, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val reached = VoiceAnalysis.wordsReached(ev.words)
                var acc = 0
                val ends = parts.map { acc += SentenceMatcher.tokens(it).size; acc }
                val done = ends.count { it <= reached }
                val prevBest = SpontaneousHistory.load(app).filter { it.task == "GROWING" }.mapNotNull { it.value("parts") }.maxOrNull()
                o.headline = if (done > 0) "Na jednym oddechu: $done z ${parts.size} kawałków" else "Nie udało się przeczytać pierwszego kawałka"
                o.headlineTone = if (done > 0) Tone.GOOD else Tone.WARN
                o.card("Zdanie", if (done > 0) "do „${parts[done - 1].trimEnd(',', '.')}”" else "—",
                    when {
                        done == parts.size -> "🎉 Całe zdanie na jednym oddechu!"
                        prevBest == null -> "Pierwszy wynik. Następnym razem spróbuj o jeden kawałek dalej."
                        done > prevBest -> "🎉 Nowy rekord! Poprzednio: ${prevBest.toInt()}."
                        else -> "Rekord: ${prevBest.toInt()} kawałków."
                    }, Tone.GOOD)
                val tailBad = ev.words.take(reached).takeLast(3).count {
                    it.status == SentenceMatcher.WordStatus.UNCLEAR || it.status == SentenceMatcher.WordStatus.WRONG
                }
                o.card("Końcówka", if (tailBad == 0) "wyraźnie" else "słabnie",
                    if (tailBad == 0) "Ostatnie słowa nadal czytelne – dobrze gospodarujesz powietrzem."
                    else "Ostatnie słowa robiły się niewyraźne – lepiej skończyć kawałek wcześniej, ale czysto.",
                    if (tailBad == 0) Tone.GOOD else Tone.WARN)
                o.colored = growingSegs(parts, reached, ev.words)
                o.values = mapOf("parts" to done.toDouble(), "words" to reached.toDouble())
                o.detail = "$done/${parts.size}"
            }
            Exercise.INTONATION -> {
                val i = VoiceAnalysis.intonation(raw) ?: return null
                val want = if (c.intonation.question) VoiceAnalysis.Contour.RISING else VoiceAnalysis.Contour.FALLING
                val ok = i.contour == want
                o.headline = when {
                    ok && c.intonation.question -> "✅ Brzmiało jak pytanie"
                    ok -> "✅ Brzmiało jak stwierdzenie"
                    i.contour == VoiceAnalysis.Contour.UNCLEAR -> "Końcówka była płaska – wyraźniej ${if (c.intonation.question) "podnieś" else "obniż"} ton"
                    c.intonation.question -> "To zabrzmiało jak stwierdzenie – na końcu podnieś ton"
                    else -> "To zabrzmiało jak pytanie – na końcu obniż ton"
                }
                o.headlineTone = if (ok) Tone.GOOD else Tone.WARN
                o.card("Zmiana tonu na końcu", "%+.1f półtonu".format(i.finalChangeSt),
                    "Pytanie: wyraźnie w górę (powyżej +1,5). Stwierdzenie: w dół (poniżej −1).",
                    if (ok) Tone.GOOD else Tone.WARN)
                o.values = mapOf("correct" to if (ok) 100.0 else 0.0, "change" to i.finalChangeSt)
                o.detail = c.intonation.text
            }
            Exercise.DDK -> {
                val d = VoiceAnalysis.ddk(raw) ?: return null
                o.headline = "%.1f sylaby na sekundę".format(d.rate)
                o.headlineTone = if (d.rate >= 5) Tone.GOOD else if (d.rate >= 3.5) Tone.WARN else Tone.BAD
                o.card("Sylaby", "${d.syllables} w %.1f s".format(d.durationSec),
                    if (d.rate >= 5) "Szybko i sprawnie." else "Spróbuj trochę szybciej – ale wyraźnie.",
                    if (d.rate >= 5) Tone.GOOD else Tone.WARN)
                o.card("Nierówność rytmu", "${d.regularityCv.roundToInt()}%",
                    if (d.regularityCv > 20) "Rytm był nierówny – lepiej wolniej, ale równo." else "Równy rytm.",
                    if (d.regularityCv > 20) Tone.WARN else Tone.GOOD)
                o.card("Słabnięcie", "%.1f dB".format(d.dropDb),
                    if (d.dropDb > 6) "Pod koniec sylaby cichły – utrzymuj głośność." else "Głośność utrzymana.",
                    if (d.dropDb > 6) Tone.WARN else Tone.GOOD)
                o.values = mapOf("rate" to d.rate, "regularity" to d.regularityCv, "drop" to d.dropDb)
                o.detail = c.ddk
            }
            Exercise.ZONE -> {
                val z = VoiceAnalysis.zone(raw, c.zone) ?: return null
                o.headline = "W zielonej strefie: ${z.inZonePct}% czasu"
                o.headlineTone = if (z.inZonePct >= 70) Tone.GOOD else if (z.inZonePct >= 40) Tone.WARN else Tone.BAD
                o.card("Za cicho", "${z.belowPct}%", if (z.belowPct > 25) "Często za cicho – mów mocniej." else "OK",
                    if (z.belowPct > 25) Tone.WARN else Tone.GOOD)
                o.card("Za głośno", "${z.abovePct}%", if (z.abovePct > 25) "Często powyżej strefy." else "OK",
                    if (z.abovePct > 25) Tone.WARN else Tone.GOOD)
                o.card("Średnia głośność", "${z.meanDb.roundToInt()} dB (strefa ${c.zone.roundToInt()} ± 6)",
                    z.fadeDb?.let { if (it > 4) "Pod koniec głos słabł o ${it.roundToInt()} dB." else "Głośność równa do końca." } ?: "",
                    if ((z.fadeDb ?: 0.0) > 4) Tone.WARN else Tone.GOOD)
                o.chart = VoiceAnalysis.loudnessSegments(raw, 5.0)
                o.values = mapOf("inZone" to z.inZonePct.toDouble(), "below" to z.belowPct.toDouble(), "loudness" to z.meanDb)
                o.detail = c.reading.first
            }
            Exercise.COUNT -> {
                val hyp = VoskEngine.recognizeFree(pcm)
                val nums = VoiceAnalysis.numbers(hyp.words)
                val upTo = VoiceAnalysis.countedUpTo(nums)
                val m = SpeechMetrics.compute(raw, words(hyp))
                o.headline = "Doliczono do $upTo"
                o.headlineTone = if (upTo >= 15) Tone.GOOD else if (upTo >= 8) Tone.WARN else Tone.BAD
                o.card("Rozpoznane", nums.joinToString(", ").ifEmpty { "—" },
                    if (nums.size > upTo) "Część liczb była niewyraźna lub pominięta." else "Wszystkie liczby po kolei.",
                    if (nums.size > upTo) Tone.WARN else Tone.GOOD)
                m.fadeDb?.let {
                    o.card("Słabnięcie głosu", "%.1f dB".format(it),
                        if (it > 5) "Ostatnie liczby były dużo ciszej – lepiej zakończyć wcześniej, ale głośno." else "Głos równy do końca.",
                        if (it > 5) Tone.WARN else Tone.GOOD)
                }
                o.values = mapOf("count" to upTo.toDouble(), "fade" to m.fadeDb, "loudness" to m.loudnessDb)
                o.detail = "do $upTo"
            }
            Exercise.LONG_READ -> {
                val hyp = VoskEngine.recognizeFree(pcm)
                val ev = SentenceMatcher.evaluate(c.reading.second, hyp.words, hyp.wordConfidences)
                val m = SpeechMetrics.compute(raw, words(hyp))
                val acc = (ev.score * 100).roundToInt()
                o.headline = "Poprawnie przeczytane słowa: $acc%"
                o.headlineTone = if (acc >= 85) Tone.GOOD else if (acc >= 65) Tone.WARN else Tone.BAD
                o.colored = coloredText(ev.words)
                val extra = HashMap<String, Double?>()
                if (c.breathGroups.size >= 2) {
                    val b = breathMarkStats(c.breathGroups, ev.words, hyp)
                    extra["atMarks"] = b.atMarksPct; extra["groupLen"] = b.wordsPerBreath
                    if (c.clearSpeech) {
                        val z = VoiceAnalysis.zone(raw, c.zone)
                        val big = acc >= 85
                        val loud = z != null && z.belowPct <= 25
                        val short = b.pauses >= 1 && b.wordsPerBreath <= 6.5
                        fun mark(ok: Boolean) = if (ok) "✓" else "✗"
                        o.headline = "DUŻO ${mark(big)} · GŁOŚNO ${mark(loud)} · KRÓTKO ${mark(short)}"
                        o.headlineTone = when (listOf(big, loud, short).count { it }) { 3 -> Tone.GOOD; 2 -> Tone.WARN; else -> Tone.BAD }
                        o.card("DUŻO – wyraźnie", "$acc% słów",
                            (if (big) "Słowa czytelne – duże ruchy ust działają." else "Część słów niewyraźna – otwieraj usta szerzej, każdą sylabę do końca.") +
                                " Tempo artykulacji: %.1f syl/s.".format(m.articulationRate),
                            if (big) Tone.GOOD else Tone.WARN)
                        o.card("GŁOŚNO", z?.let { "${it.meanDb.roundToInt()} dB · za cicho ${it.belowPct}% czasu" } ?: "—",
                            if (loud) "Głos niesie – tak trzymaj." else "Często poniżej zielonej strefy (${c.zone.roundToInt()} dB) – więcej głosu, z oddechu.",
                            if (loud) Tone.GOOD else Tone.WARN)
                        o.card("KRÓTKO – słów na oddech", "%.1f".format(b.wordsPerBreath),
                            if (short) "Krótkie kawałki – łatwiej utrzymać głos i wyrazistość." else "Za długie kawałki bez pauzy – zatrzymuj się na każdym „/”.",
                            if (short) Tone.GOOD else Tone.WARN)
                        z?.let { extra["inZone"] = it.inZonePct.toDouble() }
                    }
                    o.card("Pauzy przy „/”", "${b.atMarks} z ${b.marks}",
                        if (b.atMarksPct >= 70) "Oddech brany w zaznaczonych miejscach – tekst brzmi spokojnie i logicznie."
                        else "Spróbuj zatrzymywać się (i brać oddech) dokładnie przy kreskach „/”.",
                        if (b.atMarksPct >= 70) Tone.GOOD else Tone.WARN)
                    if (b.elsewhere > 0) o.card("Pauzy w innych miejscach", "${b.elsewhere}",
                        "Przerwy w środku grupy dzielą myśl – staraj się czytać grupę do „/” jednym ciągiem.", Tone.WARN)
                }
                speechCards(o, m)
                o.chart = VoiceAnalysis.loudnessSegments(raw, 10.0)
                o.values = mapOf("accuracy" to acc.toDouble()) + speechValues(m) + extra
                o.detail = c.reading.first + (if (c.clearSpeech) " (dużo·głośno·krótko)" else if (c.breathGroups.size >= 2) " (z „/”)" else "")
            }
            Exercise.SERIES -> {
                val list = c.series.items
                val text = list.joinToString(", ")
                val grammar = (list + ExerciseLists.DEFAULT_WORDS).map { WordMatcher.normalize(it) }.distinct()
                val hyp = VoskEngine.recognize(pcm, grammar)
                val ev = SentenceMatcher.evaluate(text, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val reached = VoiceAnalysis.wordsReached(ev.words)
                val m = SpeechMetrics.compute(raw, words(hyp))
                val breaths = pausesBetween(ev.words, hyp, 0.4).size
                o.headline = if (reached >= list.size) "✅ Cały szereg: ${c.series.label.lowercase()}" else "Szereg: $reached z ${list.size}"
                o.headlineTone = if (reached >= list.size) Tone.GOOD else if (reached >= list.size / 2) Tone.WARN else Tone.BAD
                o.card("Dobrane oddechy", "$breaths",
                    when {
                        breaths == 0 -> "Cały szereg na jednym oddechu."
                        breaths <= (list.size - 1) / 4 -> "Oddech tylko w zaznaczonych miejscach – dobrze."
                        else -> "Częste przerwy – spróbuj dłuższych kawałków (do „/”) na jednym wydechu."
                    }, if (breaths <= (list.size - 1) / 4) Tone.GOOD else Tone.WARN)
                m.fadeDb?.let {
                    o.card("Głos do końca", "%.1f dB spadku".format(it),
                        if (it > 5) "Ostatnie słowa dużo ciszej – lepiej dobrać powietrza wcześniej, ale skończyć głośno." else "Ostatnie słowa tak samo mocne jak pierwsze.",
                        if (it > 5) Tone.WARN else Tone.GOOD)
                }
                val unclear = ev.words.take(reached).count { it.status == WordStatus.UNCLEAR || it.status == WordStatus.WRONG }
                if (unclear > 0) o.card("Niewyraźne słowa", "$unclear", "Pod koniec oddechu słowa łatwo się „rozmywają” – wtedy weź oddech.", Tone.WARN)
                o.colored = coloredText(ev.words)
                o.values = mapOf("count" to reached.toDouble(), "breaths" to breaths.toDouble(), "fade" to m.fadeDb, "loudness" to m.loudnessDb)
                o.detail = c.series.label
            }
            Exercise.HALF_BREATH -> {
                val phrase = c.halfPhrase
                val grammar = (SentenceMatcher.tokens(phrase) + ExerciseLists.DEFAULT_WORDS).map { WordMatcher.normalize(it) }.distinct()
                val hyp = VoskEngine.recognize(pcm, grammar)
                val ev = SentenceMatcher.evaluate(phrase, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val m = SpeechMetrics.compute(raw, words(hyp))
                val acc = (ev.score * 100).roundToInt()
                val tail = ev.words.takeLast(2).count { it.status == WordStatus.OK || it.status == WordStatus.SKIPPED }
                val fade = m.fadeDb ?: 0.0
                val ok = acc >= 80 && tail == minOf(2, ev.words.size) && fade <= 5
                val level = VoiceContent.HALF_BREATH_PHRASES.indexOf(phrase) + 1
                o.headline = if (ok) "✅ Zdanie wybrzmiało do końca" else "Końcówka zdania słabła lub była niewyraźna"
                o.headlineTone = if (ok) Tone.GOOD else Tone.WARN
                o.card("Wyraźność", "$acc%", if (acc >= 80) "Słowa czytelne." else "Część słów niewyraźna.", if (acc >= 80) Tone.GOOD else Tone.WARN)
                o.card("Koniec zdania", if (fade > 5) "ciszej o ${fade.roundToInt()} dB" else "równo",
                    if (fade > 5) "Pod koniec zabrakło głosu – pół wdechu wystarczy, ale mów od razu po wdechu, bez wypuszczania powietrza."
                    else "Głos utrzymany do ostatniego słowa.", if (fade > 5) Tone.WARN else Tone.GOOD)
                m.loudnessDb?.let { db ->
                    o.card("Głośność", "${db.roundToInt()} dB", if (db < -38) "Cicho – więcej głosu." else "Dobra głośność.", if (db < -38) Tone.WARN else Tone.GOOD)
                }
                o.card("Poziom", "$level z ${VoiceContent.HALF_BREATH_PHRASES.size}",
                    if (ok && level < VoiceContent.HALF_BREATH_PHRASES.size) "Gotowe na dłuższe zdanie – naciśnij „Następne ›”." else "Powtórz to zdanie jeszcze raz albo dwa.", Tone.SECONDARY)
                o.colored = coloredText(ev.words)
                o.values = mapOf("ok" to if (ok) 100.0 else 0.0, "accuracy" to acc.toDouble(), "fade" to m.fadeDb,
                    "loudness" to m.loudnessDb, "length" to level.toDouble())
                o.detail = phrase
            }
            Exercise.PUSH -> {
                if (c.pushTakes.size < 3) return null
                val v = c.pushTakes.map { VoiceAnalysis.sustainedVowel(it) }
                if (v.any { it == null }) return null
                val (a, b, d) = v.map { it!! }
                val gain = b.meanDb - a.meanDb
                val carry = d.meanDb - a.meanDb
                o.headline = when {
                    carry >= 2 -> "✅ Moc z pchania została w głosie (+%.0f dB)".format(carry)
                    gain >= 2 -> "Z pchaniem głośniej – teraz przenieś to na zwykły głos"
                    else -> "Pchanie nie zmieniło głośności – spróbuj mocniej oprzeć głos"
                }
                o.headlineTone = if (carry >= 2) Tone.GOOD else Tone.WARN
                VoiceContent.PUSH_TAKES.forEachIndexed { i, (label, _) ->
                    val x = v[i]!!
                    o.card("${i + 1}. ${label.replaceFirstChar { it.uppercase() }}", "${x.meanDb.roundToInt()} dB · %.1f s".format(x.durationSec),
                        when (i) {
                            0 -> "Punkt wyjścia."
                            1 -> if (gain >= 2) "Głośniej o %.0f dB – głos lepiej się zamyka.".format(gain) else "Prawie bez zmiany – pchaj mocniej, ale bez wstrzymywania oddechu."
                            else -> if (carry >= 2) "Bez pchania nadal głośniej o %.0f dB niż na początku.".format(carry) else "Moc wróciła do początkowej – przypomnij sobie czucie z próby 2."
                        }, if (i == 0 || (i == 1 && gain >= 2) || (i == 2 && carry >= 2)) Tone.GOOD else Tone.WARN)
                }
                o.card("Uwaga", "", "Jeśli przy pchaniu głos robi się szorstki, „ściśnięty” albo boli gardło – przerwij i zapytaj logopedę.", Tone.SECONDARY)
                o.chart = listOf(a.meanDb, b.meanDb, d.meanDb); o.chartTitle = "Głośność trzech prób:"
                o.values = mapOf("gain" to gain, "carry" to carry, "loudness" to d.meanDb)
                o.detail = "+%.0f / +%.0f dB".format(gain, carry)
            }
            Exercise.SOFT_ONSET -> {
                val ons = onsets(raw)
                if (ons.isEmpty()) return null
                val soft = ons.count { it >= 50 }
                val hard = ons.count { it < 25 }
                val pct = 100.0 * soft / ons.size
                o.headline = when {
                    hard == 0 && pct >= 70 -> "✅ Głos startuje miękko"
                    hard <= 1 -> "Prawie – kilka startów było twardszych"
                    else -> "Głos często „uderza” na początku słów"
                }
                o.headlineTone = if (hard == 0 && pct >= 70) Tone.GOOD else if (hard <= 1) Tone.WARN else Tone.BAD
                o.card("Miękkie początki", "$soft z ${ons.size}",
                    "Miękki start: głos narasta płynnie (ponad 50 ms) – jak po cichym „h”.", if (pct >= 70) Tone.GOOD else Tone.WARN)
                o.card("Twarde początki", "$hard",
                    if (hard == 0) "Brak twardych startów – świetnie." else "Głos zaczął się nagle (poniżej 25 ms). Pomyśl „h” przed słowem i rozluźnij szyję.",
                    if (hard == 0) Tone.GOOD else Tone.WARN)
                if (c.softWords.isNotEmpty() && ons.size != c.softWords.size)
                    o.card("Słowa", "${ons.size} z ${c.softWords.size}", "Rób wyraźne przerwy między słowami – wtedy każdy start da się ocenić.", Tone.SECONDARY)
                o.colored = ons.mapIndexed { i, ms ->
                    val w = c.softWords.getOrNull(i) ?: "${i + 1}"
                    Seg("$w (${ms.roundToInt()} ms)  ", when { ms >= 50 -> Tone.GOOD; ms >= 25 -> Tone.WARN; else -> Tone.BAD })
                }
                o.chart = ons; o.chartTitle = "Czas narastania głosu na początku kolejnych słów (więcej = miękciej):"; o.chartUnit = "ms"
                o.values = mapOf("soft" to pct, "hard" to hard.toDouble())
                o.detail = c.softWords.joinToString(" ")
            }
            Exercise.LOGOTOMY -> {
                val d = VoiceAnalysis.ddk(raw) ?: return null
                val (text, expected) = c.logo
                val diff = abs(d.syllables - expected)
                val match = 100.0 * minOf(d.syllables, expected) / maxOf(d.syllables, expected)
                o.headline = if (diff <= 1) "✅ Sylab: ${d.syllables} z $expected" else "Sylab: ${d.syllables} z $expected"
                o.headlineTone = if (diff <= 1) Tone.GOOD else Tone.WARN
                o.card("Liczba sylab", "${d.syllables} / $expected",
                    when {
                        diff <= 1 -> "Każda sylaba wyraźnie oddzielona."
                        d.syllables < expected -> "Część sylab się zlała – zrób między nimi małe odstępy i wyraźniej otwieraj usta."
                        else -> "Wyszło więcej sylab niż trzeba – mów płynniej, bez dodatkowych przydechów."
                    }, if (diff <= 1) Tone.GOOD else Tone.WARN)
                o.card("Równość rytmu", "${d.regularityCv.roundToInt()}% zmienności",
                    if (d.regularityCv > 25) "Rytm był nierówny – spróbuj jak metronom: ta, ta, ta." else "Równy, spokojny rytm.",
                    if (d.regularityCv > 25) Tone.WARN else Tone.GOOD)
                o.card("Głośność do końca", "%.1f dB spadku".format(d.dropDb),
                    if (d.dropDb > 6) "Ostatnie sylaby cichły – ostatnia ma być tak samo wyraźna jak pierwsza." else "Wszystkie sylaby równie mocne.",
                    if (d.dropDb > 6) Tone.WARN else Tone.GOOD)
                o.values = mapOf("match" to match, "regularity" to d.regularityCv, "drop" to d.dropDb)
                o.detail = text.replace("  ", " ")
            }
            Exercise.EMOTION -> {
                if (c.emoTakes.size < 2) return null
                data class Take(val label: String, val pitchHz: Double?, val rangeSt: Double?, val loudDb: Double?, val sec: Double)
                val takes = c.emoTakes.mapIndexed { i, t ->
                    val f0 = ProsodyAnalyzer.pitchTrack(t).filter { it > 0 }.sorted()
                    val med = if (f0.size >= 10) f0[f0.size / 2] else null
                    val range = if (f0.size >= 20) VoiceAnalysis.semitones(f0[(f0.size * 0.9).toInt().coerceAtMost(f0.size - 1)], f0[f0.size / 10]) else null
                    Take(c.emotions.getOrElse(i) { "?" }, med, range, VoiceAnalysis.zone(t, -26.0)?.meanDb, t.size / 16000.0)
                }
                val meds = takes.mapNotNull { it.pitchHz }.map { VoiceAnalysis.semitones(it) }
                val louds = takes.mapNotNull { it.loudDb }
                val pitchSpread = if (meds.size >= 2) meds.max() - meds.min() else 0.0
                val loudSpread = if (louds.size >= 2) louds.max() - louds.min() else 0.0
                val distinct = pitchSpread >= 2.5 || loudSpread >= 4.0
                o.headline = if (distinct) "✅ Wersje wyraźnie różne" else "Wersje brzmiały dość podobnie"
                o.headlineTone = if (distinct) Tone.GOOD else Tone.WARN
                o.card("Różnice między wersjami", "ton %.1f półt. · głośność %.0f dB".format(pitchSpread, loudSpread),
                    if (distinct) "Słychać różne emocje – melodia i siła głosu się zmieniały."
                    else "Spróbuj przesadzić: radość i zdziwienie wyżej i żywiej, smutek niżej i ciszej, złość mocniej.",
                    if (distinct) Tone.GOOD else Tone.WARN)
                for (t in takes) {
                    o.card(t.label.replaceFirstChar { it.uppercase() },
                        listOfNotNull(t.pitchHz?.let { "${it.roundToInt()} Hz" }, t.rangeSt?.let { "melodia %.1f półt.".format(it) },
                            t.loudDb?.let { "${it.roundToInt()} dB" }, "%.1f s".format(t.sec)).joinToString(" · "),
                        when (t.label) {
                            "smutek" -> "Smutek zwykle: niżej, ciszej, wolniej."
                            "radość" -> "Radość zwykle: wyżej, żywa melodia."
                            "zdziwienie" -> "Zdziwienie: ton idzie mocno w górę."
                            "złość" -> "Złość: mocniej i twardziej, krócej."
                            "spokój" -> "Spokój: równo, umiarkowanie, bez skoków."
                            "duma" -> "Duma: pewnie, głośniej, ze wzniesieniem."
                            else -> "Obawa: ciszej, niepewnie, z wahaniem."
                        }, Tone.TEXT)
                }
                o.values = mapOf("pitchSpread" to pitchSpread, "loudSpread" to loudSpread,
                    "range" to takes.mapNotNull { it.rangeSt }.takeIf { it.isNotEmpty() }?.average())
                o.detail = "${c.emoSentence} (${c.emotions.joinToString(", ")})"
            }
            Exercise.EXHALE -> {
                // wydech może chwilowo słabnąć – dopuszczamy przerwy do 0,5 s
                val v = VoiceAnalysis.sustainedVowel(raw, maxGapFrames = 50) ?: return null
                o.headline = "Wydech: %.1f s".format(v.durationSec)
                o.headlineTone = if (v.durationSec >= 15) Tone.GOOD else if (v.durationSec >= 8) Tone.WARN else Tone.BAD
                o.card("Równość wydechu", "± %.1f dB".format(v.loudnessSdDb),
                    if (v.loudnessSdDb > 4) "Strumień powietrza się wahał – wydychaj spokojniej i równiej." else "Równy, spokojny strumień powietrza.",
                    if (v.loudnessSdDb > 4) Tone.WARN else Tone.GOOD)
                o.card("Słabnięcie", "%.1f dB".format(v.dropDb),
                    if (v.dropDb > 8) "Pod koniec wydech mocno słabł – zostaw sobie małą rezerwę powietrza." else "Wydech utrzymany do końca.",
                    if (v.dropDb > 8) Tone.WARN else Tone.GOOD)
                if (c.breathSound in VoiceContent.VOICED_SOUNDS) o.card("Głoska z głosem", "„${c.breathSound}”",
                    "Połóż dłoń na klatce piersiowej albo na czubku głowy – poczuj drgania. Gardło luźne, bez ściskania.", Tone.TEXT)
                o.values = mapOf("duration" to v.durationSec, "loudnessSd" to v.loudnessSdDb, "drop" to v.dropDb)
                o.detail = "%s: %.1f s".format(c.breathSound, v.durationSec)
            }
            Exercise.PUFFS -> {
                val d = VoiceAnalysis.ddk(raw) ?: return null
                o.headline = "Krótkich wydechów: ${d.syllables}"
                o.headlineTone = if (d.syllables >= 15) Tone.GOOD else Tone.WARN
                o.card("Tempo", "%.1f na sekundę".format(d.rate),
                    "Zmieniaj długość wydechów – raz krótko, raz dłużej. Brzuch powinien pracować przy każdym „${c.breathSound}”.",
                    Tone.GOOD)
                o.values = mapOf("puffs" to d.syllables.toDouble(), "rate" to d.rate)
                o.detail = "${c.breathSound}: ${d.syllables} wydechów"
            }
            Exercise.BREATH_WORDS -> {
                val list = RelaxContent.BREATH_WORDS
                val text = list.joinToString(", ")
                val grammar = (list + ExerciseLists.DEFAULT_WORDS).map { WordMatcher.normalize(it) }.distinct()
                val hyp = VoskEngine.recognize(pcm, grammar)
                val ev = SentenceMatcher.evaluate(text, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val reached = VoiceAnalysis.wordsReached(ev.words)
                val prevBest = SpontaneousHistory.load(app).filter { it.task == "BREATH_WORDS" }
                    .mapNotNull { it.value("count") }.maxOrNull()
                val starts = hyp.starts.filterNotNull()
                val ends = hyp.ends.filterNotNull()
                val dur = if (starts.isNotEmpty() && ends.isNotEmpty()) ends.last() - starts.first() else 0.0
                o.headline = if (reached > 0) "Na jednym oddechu: $reached ${slowa(reached)}" else "Nie rozpoznałem słów z listy"
                o.headlineTone = if (reached > 0) Tone.GOOD else Tone.BAD
                if (reached > 0) {
                    o.card("Doszedłeś do słowa", "„${list[reached - 1]}”",
                        when {
                            prevBest == null -> "To Twój pierwszy wynik. Następnym razem spróbuj dojść choć o jedno słowo dalej – do „${list.getOrElse(reached) { list.last() }}”."
                            reached > prevBest -> "🎉 Nowy rekord! Poprzednio: ${prevBest.toInt()}."
                            else -> "Rekord: ${prevBest.toInt()}. Spróbuj dojść do „${list.getOrElse(prevBest.toInt()) { list.last() }}”."
                        }, Tone.GOOD)
                    o.card("Czas wydechu", "%.1f s".format(dur),
                        "Czytaj spokojnie i oszczędnie – nie wypuszczaj powietrza między słowami.", Tone.GOOD)
                    val unclear = ev.words.take(reached).count {
                        it.status == SentenceMatcher.WordStatus.UNCLEAR || it.status == SentenceMatcher.WordStatus.WRONG
                    }
                    if (unclear > 0) o.card("Niewyraźne słowa", "$unclear",
                        "Pod koniec oddechu słowa często stają się niewyraźne – lepiej skończyć wcześniej, ale wyraźnie.",
                        Tone.WARN)
                    o.colored = breathWordsSegs(reached, ev.words)
                }
                o.values = mapOf("count" to reached.toDouble(), "duration" to dur)
                o.detail = if (reached > 0) "do „${list[reached - 1]}”" else ""
            }
            Exercise.TREMOR -> {
                val t = VoiceAnalysis.tremor(raw) ?: return null
                o.headline = tremorLabel(t.level)
                o.headlineTone = when (t.level) { 0 -> Tone.GOOD; 1 -> Tone.WARN; else -> Tone.BAD }
                o.card("Drżenie tonu", "±%.2f%%".format(t.f0ModPct) + (t.f0FreqHz?.let { " (%.1f Hz)".format(it) } ?: ""),
                    when {
                        t.f0ModPct >= 1.2 && t.f0Prominence >= 3 -> "Wysokość głosu wyraźnie faluje w regularnym rytmie."
                        t.f0ModPct >= 0.7 && t.f0Prominence >= 2.5 -> "Lekkie, regularne falowanie wysokości."
                        else -> "Wysokość stabilna."
                    }, if (t.f0ModPct >= 0.7 && t.f0Prominence >= 2.5) Tone.WARN else Tone.GOOD)
                o.card("Drżenie głośności", "±%.1f%%".format(t.ampModPct) + (t.ampFreqHz?.let { " (%.1f Hz)".format(it) } ?: ""),
                    when {
                        t.ampModPct >= 10 && t.ampProminence >= 3 -> "Głośność wyraźnie faluje w regularnym rytmie."
                        t.ampModPct >= 6 && t.ampProminence >= 2.5 -> "Lekkie, regularne falowanie głośności."
                        else -> "Głośność stabilna."
                    }, if (t.ampModPct >= 6 && t.ampProminence >= 2.5) Tone.WARN else Tone.GOOD)
                if (t.level > 0) t.freqHz?.let { f ->
                    o.card("Rytm drżenia", "%.1f razy na sekundę".format(f),
                        "Tyle razy na sekundę głos „faluje”. Warto obserwować, czy to się zmienia w kolejnych pomiarach.", Tone.TEXT)
                }
                t.jitterPct?.let { j ->
                    o.card("Jitter (nieregularność drgań)", "%.2f%%".format(j),
                        if (j > 1.5) "Drgania fałdów głosowych są nieregularne – głos może brzmieć szorstko." else "Drgania regularne.",
                        if (j > 1.5) Tone.WARN else Tone.GOOD)
                }
                t.shimmerPct?.let { sh ->
                    o.card("Shimmer (zmienność siły drgań)", "%.1f%%".format(sh),
                        if (sh > 6) "Siła kolejnych drgań mocno się zmienia – głos może brzmieć chrapliwie." else "Siła drgań równa.",
                        if (sh > 6) Tone.WARN else Tone.GOOD)
                }
                o.card("Pomiar", "%.1f s stabilnego „aaa”, ton %d Hz".format(t.durationSec, t.meanHz.roundToInt()),
                    "Wynik orientacyjny (mikrofon telefonu) – nie jest diagnozą. Najlepiej mierzyć zawsze w tych samych warunkach i porównywać wykresy w „Postępach”.",
                    Tone.SECONDARY)
                o.chart = t.contour
                o.chartTitle = "Wysokość głosu w czasie (falowanie = drżenie):"
                o.chartUnit = "Hz"
                o.values = mapOf("tremorF0" to t.f0ModPct, "tremorAmp" to t.ampModPct, "tremorHz" to t.freqHz,
                    "jitter" to t.jitterPct, "shimmer" to t.shimmerPct, "pitch" to t.meanHz, "level" to t.level.toDouble())
                o.detail = tremorLabel(t.level)
            }
            Exercise.FATIGUE -> {
                val f = VoiceAnalysis.fatigue(raw) ?: return null
                val hyp = VoskEngine.recognizeFree(pcm)
                val upTo = VoiceAnalysis.countedUpTo(VoiceAnalysis.numbers(hyp.words))
                val drop = f.startDb - f.endDb
                val pitchCh = if (f.startHz != null && f.endHz != null) VoiceAnalysis.semitones(f.endHz, f.startHz) else null
                val prev = SpontaneousHistory.load(app).filter { it.task == "FATIGUE" }.lastOrNull()?.value("drop")
                o.headline = if (drop > 6) "Głos słabnie o %.0f dB".format(drop) else "Głos równy do końca"
                o.headlineTone = if (drop > 6) Tone.WARN else Tone.GOOD
                o.card("Głośność: początek → koniec", "${f.startDb.roundToInt()} → ${f.endDb.roundToInt()} dB",
                    when {
                        drop > 6 -> "Wyraźny spadek pod koniec – głos się męczy. Rób przerwy i bierz oddech częściej."
                        drop > 3 -> "Lekki spadek głośności pod koniec."
                        else -> "Głośność utrzymana do końca."
                    }, if (drop > 3) Tone.WARN else Tone.GOOD)
                pitchCh?.let {
                    o.card("Wysokość głosu: początek → koniec", "%+.1f półtonu".format(it),
                        if (abs(it) > 2) "Wysokość głosu wyraźnie się zmieniła pod koniec." else "Wysokość stabilna.",
                        if (abs(it) > 2) Tone.WARN else Tone.GOOD)
                }
                o.card("Doliczono do", if (upTo > 0) "$upTo" else "—",
                    if (upTo in 1..44) "Część liczb była niewyraźna lub nie dokończono do 50." else "", Tone.TEXT)
                prev?.let { p -> o.card("Poprzedni test", "spadek %.0f dB".format(p),
                    "Zrób test rano i wieczorem – zobaczysz, czy głos męczy się w ciągu dnia.", Tone.SECONDARY) }
                o.chart = f.segments
                o.values = mapOf("drop" to drop, "pitchChange" to pitchCh, "count" to upTo.toDouble(), "loudness" to f.startDb)
                o.detail = "spadek %.0f dB".format(drop)
            }
            Exercise.NOISE -> {
                val n = c.noiseDb ?: return null
                val speech = c.liveDb.drop(100).filter { it > n + 4 }
                if (speech.size < 50) return null
                val corrected = speech.map { 10 * kotlin.math.log10(Math.pow(10.0, it / 10) - Math.pow(10.0, n / 10)) }
                val mean = corrected.average()
                val inZone = 100.0 * corrected.count { abs(it - c.zone) <= 6 } / corrected.size
                val below = 100.0 * corrected.count { it < c.zone - 6 } / corrected.size
                val snr = mean - n
                val quiet = SpontaneousHistory.load(app).filter { it.task == "ZONE" }.lastOrNull()?.value("loudness")
                o.headline = "W zielonej strefie: ${inZone.roundToInt()}% czasu"
                o.headlineTone = if (inZone >= 70) Tone.GOOD else if (inZone >= 40) Tone.WARN else Tone.BAD
                o.card("Przewaga głosu nad szumem", "%+.0f dB".format(snr),
                    when {
                        snr >= 10 -> "Głos wyraźnie ponad gwarem – łatwo Cię zrozumieć."
                        snr >= 5 -> "Słychać Cię, ale w głośniejszym miejscu będzie trudniej."
                        else -> "Głos ginie w szumie – mów mocniej, z oddechu, bez krzyku."
                    }, if (snr >= 10) Tone.GOOD else Tone.WARN)
                o.card("Twój głos (bez szumu)", "${mean.roundToInt()} dB (strefa ${c.zone.roundToInt()} ± 6)",
                    if (below > 25) "Często poniżej strefy (${below.roundToInt()}% czasu)." else "Dobrze trzymana głośność.",
                    if (below > 25) Tone.WARN else Tone.GOOD)
                quiet?.let { q ->
                    val d = mean - q
                    o.card("W porównaniu z ciszą", "%+.0f dB".format(d),
                        if (d >= 2) "W hałasie mówisz głośniej niż w ciszy – tak właśnie powinno być." else "W hałasie mówisz tak samo jak w ciszy (lub ciszej) – spróbuj świadomie dodać głosu.",
                        if (d >= 2) Tone.GOOD else Tone.WARN)
                }
                val lvIdx = VoiceContent.NOISE_LEVELS.indexOfFirst { abs(it.second - c.noiseLevel) < 0.005 }
                val lvName = VoiceContent.NOISE_LEVELS.getOrNull(lvIdx)?.first ?: ""
                o.card("Szum tła", "${n.roundToInt()} dB – poziom $lvName (${VoiceContent.NOISES.firstOrNull { it.key == c.noiseType }?.label ?: ""})",
                    when {
                        snr >= 12 && inZone >= 70 && lvIdx in 0 until VoiceContent.NOISE_LEVELS.size - 1 ->
                            "Świetnie Ci idzie – następnym razem spróbuj poziomu „${VoiceContent.NOISE_LEVELS[lvIdx + 1].first}”."
                        snr < 5 && lvIdx > 0 ->
                            "Na tym poziomie jest trudno – wróć do poziomu „${VoiceContent.NOISE_LEVELS[lvIdx - 1].first}” i podnoś stopniowo."
                        snr < 5 -> "Jeśli nadal trudno, ścisz telefon przyciskiem głośności – liczy się różnica między Tobą a szumem."
                        else -> "Zostań na tym poziomie, aż będzie łatwo."
                    }, Tone.SECONDARY)
                o.values = mapOf("inZone" to inZone, "loudness" to mean, "snr" to snr, "noise" to n)
                o.detail = c.reading.first
            }
            Exercise.WALK -> {
                if (c.walkTakes.size < 2) return null
                val ms = c.walkTakes.map { (tPcm, tRaw) ->
                    val hyp = VoskEngine.recognizeFree(tPcm)
                    SpeechMetrics.compute(tRaw, words(hyp))
                }
                val (sit, walk) = ms[0] to ms[1]
                val loudD = if (sit.loudnessDb != null && walk.loudnessDb != null) walk.loudnessDb - sit.loudnessDb else null
                val rateD = if (sit.speechRate > 0) 100 * (walk.speechRate - sit.speechRate) / sit.speechRate else null
                val moving = c.walkMotion.getOrNull(1) ?: 0.0
                o.headline = when {
                    loudD == null -> "Porównanie: siedząc i idąc"
                    loudD <= -3 -> "W ruchu głos cichnie o ${(-loudD).roundToInt()} dB"
                    else -> "W ruchu głos się utrzymał"
                }
                o.headlineTone = if (loudD != null && loudD <= -3) Tone.WARN else Tone.GOOD
                if (moving < 0.5) o.card("Ruch", "nie wykryto chodu",
                    "Telefon prawie się nie poruszał w 2. próbie – czy na pewno szedłeś? Wynik może nie pokazywać różnicy.", Tone.WARN)
                loudD?.let { o.card("Głośność", "${sit.loudnessDb!!.roundToInt()} → ${walk.loudnessDb!!.roundToInt()} dB",
                    if (it <= -3) "Gdy uwagę zajmuje chodzenie, głos słabnie. Ćwicz: idź i mów „za dwóch”." else "Głośność bez zmian – świetnie.",
                    if (it <= -3) Tone.WARN else Tone.GOOD) }
                rateD?.let { o.card("Tempo mowy", "%.1f → %.1f syl/s".format(sit.speechRate, walk.speechRate),
                    when {
                        it > 15 -> "W ruchu mówisz szybciej – zwolnij, rób pauzy."
                        it < -15 -> "W ruchu mówisz wolniej i z większymi przerwami – to normalne, gdy uwaga się dzieli."
                        else -> "Tempo podobne."
                    }, if (abs(it) > 15) Tone.WARN else Tone.GOOD) }
                o.card("Przerwy na minutę", "%.0f → %.0f".format(sit.pausesPerMinute, walk.pausesPerMinute), "", Tone.TEXT)
                if (sit.clarityPct != null && walk.clarityPct != null) o.card("Wyraźne słowa", "${sit.clarityPct}% → ${walk.clarityPct}%",
                    if (walk.clarityPct < sit.clarityPct - 10) "W ruchu mowa jest mniej wyraźna." else "", 
                    if (walk.clarityPct < sit.clarityPct - 10) Tone.WARN else Tone.GOOD)
                o.card("Słowa", "${sit.wordCount} → ${walk.wordCount}", "Liczba słów w 30 sekund.", Tone.SECONDARY)
                o.values = mapOf("loudDiff" to loudD, "rateDiff" to rateD, "loudWalk" to walk.loudnessDb,
                    "clarityWalk" to walk.clarityPct?.toDouble(), "motion" to moving)
                o.detail = ""
            }
            Exercise.MELODIC -> {
                val pat = c.melodic
                val pitches = VoiceAnalysis.syllablePitches(raw, pat.size) ?: return null
                if (pitches.size < pat.size / 2) return null
                val st = pitches.map { it?.let { hz -> VoiceAnalysis.semitones(hz) } }
                val hi = pat.indices.filter { pat[it].second && it < st.size && st[it] != null }.map { st[it]!! }
                val lo = pat.indices.filter { !pat[it].second && it < st.size && st[it] != null }.map { st[it]!! }
                if (hi.isEmpty() || lo.isEmpty()) return null
                val diff = hi.average() - lo.average()
                val mid = (hi.average() + lo.average()) / 2
                val marks = pat.indices.map { i ->
                    val v = st.getOrNull(i)
                    when {
                        v == null -> null
                        diff < 1.0 -> !pat[i].second
                        else -> (v > mid) == pat[i].second
                    }
                }
                val ok = marks.count { it == true }
                val pct = 100.0 * ok / pat.size
                o.headline = "Melodia zgodna w ${pct.roundToInt()}%"
                o.headlineTone = if (pct >= 80) Tone.GOOD else if (pct >= 50) Tone.WARN else Tone.BAD
                o.card("Różnica dźwięków", "%+.1f półtonu".format(diff),
                    when {
                        diff >= 2.5 -> "Wyraźne dwa dźwięki – tak trzymać."
                        diff >= 1.0 -> "Różnica jest, ale mała – wyższe sylaby śpiewaj jeszcze wyżej."
                        else -> "Prawie jeden dźwięk – przesadź: sylaby ze strzałką wyraźnie wyżej, jak w piosence."
                    }, if (diff >= 2.5) Tone.GOOD else Tone.WARN)
                if (pitches.size != pat.size) o.card("Sylaby", "${pitches.size} z ${pat.size}",
                    "Nie wszystkie sylaby były osobno – pomaga wolniejsze tempo i wyraźne otwieranie ust.", Tone.WARN)
                o.colored = pat.mapIndexed { i, (syl, high) ->
                    val m = marks.getOrNull(i)
                    Seg((if (high) "↑" else "") + syl + "  ", when (m) { true -> Tone.GOOD; false -> Tone.WARN; null -> Tone.SECONDARY }, bold = high)
                }
                o.values = mapOf("match" to pct, "step" to diff)
                o.detail = pat.joinToString("") { it.first }
            }
            Exercise.PACING -> {
                val hyp = VoskEngine.recognizeFree(pcm)
                val ev = SentenceMatcher.evaluate(c.pacingSentence, hyp.words, hyp.wordConfidences)
                val m = SpeechMetrics.compute(raw, words(hyp))
                val acc = (ev.score * 100).roundToInt()
                val taps = c.pacingTaps
                val n = SentenceMatcher.tokens(c.pacingSentence).size
                val iv = taps.zipWithNext { a, b -> (b - a) / 1000.0 }
                val cv = if (iv.size >= 2) 100 * kotlin.math.sqrt(iv.sumOf { (it - iv.average()) * (it - iv.average()) } / iv.size) / iv.average() else null
                val perMin = if (iv.isNotEmpty()) 60 / iv.average() else null
                o.headline = "Wyraźne słowa: $acc%"
                o.headlineTone = if (acc >= 85) Tone.GOOD else if (acc >= 65) Tone.WARN else Tone.BAD
                o.card("Dotknięcia", "${taps.size} z $n",
                    if (taps.size == n) "Każde słowo miało swoje pole." else "Liczba dotknięć różni się od liczby słów – jedno słowo, jedno pole.",
                    if (taps.size == n) Tone.GOOD else Tone.WARN)
                cv?.let { o.card("Równość tempa", "${it.roundToInt()}% zmienności",
                    if (it > 35) "Odstępy między słowami bardzo różne – spróbuj jak metronom." else "Równe, spokojne tempo.",
                    if (it > 35) Tone.WARN else Tone.GOOD) }
                perMin?.let { o.card("Tempo", "${it.roundToInt()} słów/min (%.1f syl/s)".format(m.speechRate),
                    if (m.speechRate > 4.5) "Wciąż dość szybko – tablica ma pomóc zwolnić." else "Spokojne tempo – dobrze dla wyrazistości.",
                    if (m.speechRate > 4.5) Tone.WARN else Tone.GOOD) }
                o.colored = coloredText(ev.words)
                o.values = mapOf("accuracy" to acc.toDouble(), "tapCv" to cv, "rate" to m.speechRate)
                o.detail = c.pacingSentence
            }
            Exercise.NAME_VOWELS -> {
                val want = c.nameVowels.size
                if (want == 0) return null
                val p = VoiceAnalysis.parts(raw, 0, minGap = 5) ?: return null
                val long = p.count { it.durationSec >= 0.3 }
                val ok = p.size == want
                o.headline = if (ok) "✅ Wszystkie samogłoski: ${c.nameVowels.joinToString(" – ")}" else "Usłyszałem ${p.size} samogłosek, powinno być $want"
                o.headlineTone = if (ok) Tone.GOOD else Tone.WARN
                o.card("Samogłoski", "${p.size} / $want", if (ok) "Każda osobno – tak ma być."
                    else if (p.size < want) "Zrób krótką przerwę między samogłoskami – niektóre się zlały." else "Mów każdą samogłoskę jednym dźwiękiem, bez dodatkowych przerw.",
                    if (ok) Tone.GOOD else Tone.WARN)
                o.card("Wydłużenie", "$long z ${p.size}", if (long >= p.size - 1) "Samogłoski dobrze wydłużone." else "Wydłuż każdą samogłoskę (ok. pół sekundy).",
                    if (long >= p.size - 1) Tone.GOOD else Tone.WARN)
                o.chart = p.map { it.db }; o.chartTitle = "Głośność kolejnych samogłosek:"
                o.values = mapOf("ok" to if (ok) 100.0 else 0.0)
                o.detail = c.nameVowels.joinToString("-")
            }
            Exercise.CONCENTRATION -> {
                val hyp = VoskEngine.recognizeFree(pcm)
                val said = hyp.words.map { WordMatcher.normalize(it) }
                val res = c.concAsked.map { q -> q to q.answers.any { a -> said.any { it.startsWith(a) } } }
                val ok = res.count { it.second }
                val dur = raw.size / 16000.0
                if (res.isEmpty()) {
                    o.headline = "Nagranie skończyło się przed pierwszym pytaniem"
                    o.headlineTone = Tone.WARN
                } else {
                    o.headline = if (ok == res.size) "✅ Wszystkie odpowiedzi trafione ($ok z ${res.size})" else "Odpowiedzi: $ok z ${res.size}"
                    o.headlineTone = if (ok >= res.size - 1) Tone.GOOD else Tone.WARN
                    res.forEach { (q, hit) ->
                        o.card(q.text, if (hit) "✅" else "➖", if (hit) "Odpowiedź usłyszana." else "Nie usłyszałem odpowiedzi – mów ją wyraźnie, osobnym słowem.",
                            if (hit) Tone.GOOD else Tone.WARN)
                    }
                }
                o.card("Czas", "%.0f s".format(dur), "Po odpowiedzi wracaj do samogłosek tam, gdzie skończyłeś – to trening uwagi.", Tone.TEXT)
                o.values = mapOf("answered" to if (res.isEmpty()) null else 100.0 * ok / res.size)
                o.detail = "$ok/${res.size}"
            }
            Exercise.EMO_VOWEL -> {
                val s = vowelShape(raw) ?: return null
                val ranking = guessEmotion(s)
                val best = ranking.first()
                val target = c.emoVowel.emotion
                val tScore = ranking.first { it.first == target }.second
                val hit = best.second > 0 && (best.first == target || tScore >= best.second)
                o.headline = if (best.second <= 0) "Nie rozpoznaję emocji – przesadź melodię" else
                    if (hit) "✅ Brzmiało jak $target ${c.emoVowel.icon}" else "Brzmiało raczej jak: ${best.first}"
                o.headlineTone = if (hit) Tone.GOOD else Tone.WARN
                o.card("Melodia", when {
                    s.rise >= 1.5 -> "↗ w górę o %.1f półtonu".format(s.rise)
                    s.rise <= -1.5 -> "↘ w dół o %.1f półtonu".format(-s.rise)
                    else -> "→ prawie płasko"
                }, "Jak zagrać „$target”: ${VoiceContent.EMO_HOW[target]}.", if (hit) Tone.GOOD else Tone.TEXT)
                o.card("Długość", "%.1f s".format(s.dur), if (s.dur < 0.5) "Krótko i mocno." else if (s.dur > 1.2) "Długo, przeciągle." else "Średnio.", Tone.TEXT)
                if (!hit && ranking.size > 1) o.card("Moje zgadywanie", ranking.take(3).joinToString(", ") { it.first },
                    "Zgaduję tylko po melodii i długości – przesadzaj śmiało.", Tone.SECONDARY)
                o.values = mapOf("hit" to if (hit) 100.0 else 0.0)
                o.detail = "${c.emoVowel.vowel} – $target → ${best.first}"
            }
            else -> return null
        }
        return o
    }

    /** Przerwy (s) między kolejnymi dopasowanymi słowami tekstu: indeks słowa przed przerwą → długość. */
    fun pausesBetween(checks: List<SentenceMatcher.WordCheck>, hyp: VoskEngine.Hypothesis, minSec: Double): Map<Int, Double> {
        val out = LinkedHashMap<Int, Double>()
        for (k in 0 until checks.size - 1) {
            val h1 = checks[k].hypIndex ?: continue
            val h2 = checks[k + 1].hypIndex ?: continue
            if (h2 <= h1) continue
            val e = hyp.ends.getOrNull(h1) ?: continue
            val st = hyp.starts.getOrNull(h2) ?: continue
            if (st - e >= minSec) out[k] = st - e
        }
        return out
    }

    class BreathMarks(val marks: Int, val atMarks: Int, val elsewhere: Int, val pauses: Int, val wordsPerBreath: Double) {
        val atMarksPct: Double get() = if (marks == 0) 0.0 else 100.0 * atMarks / marks
    }

    /** Czy pauzy w czytaniu wypadły przy znacznikach „/” (z tolerancją ±1 słowo). */
    fun breathMarkStats(groups: List<String>, checks: List<SentenceMatcher.WordCheck>, hyp: VoskEngine.Hypothesis): BreathMarks {
        val bounds = ArrayList<Int>()
        var acc = 0
        for (g in groups.dropLast(1)) { acc += SentenceMatcher.tokens(g).size; bounds += acc - 1 }
        val pauses = pausesBetween(checks, hyp, 0.25).keys
        fun near(k: Int, set: Collection<Int>) = set.any { abs(it - k) <= 1 }
        val at = bounds.count { near(it, pauses) }
        val elsewhere = pauses.count { !near(it, bounds) }
        val matched = checks.count { it.hypIndex != null }
        return BreathMarks(bounds.size, at, elsewhere, pauses.size, matched.toDouble() / (pauses.size + 1))
    }

    /**
     * Czas narastania głosu (ms) na początku kolejnych słów wypowiadanych z przerwami:
     * od poziomu −30 dB do −6 dB względem szczytu słowa. Krótko (&lt; 25 ms) = twardy atak, długo (≥ 50 ms) = miękki start.
     */
    fun onsets(raw: ShortArray): List<Double> {
        val frame = 80                                        // 5 ms
        val n = raw.size / frame
        if (n < 40) return emptyList()
        val env = DoubleArray(n) { f ->
            var sum = 0.0
            for (i in f * frame until (f + 1) * frame) { val v = raw[i].toDouble(); sum += v * v }
            10 * kotlin.math.log10(sum / frame / (32768.0 * 32768.0) + 1e-12)
        }
        val max = env.maxOrNull() ?: return emptyList()
        val floor = env.sorted()[n / 10]
        val thr = maxOf(max - 35, floor + 10)
        // odcinki głosu: powyżej progu, przerwy krótsze niż 120 ms łączymy, odcinki krótsze niż 100 ms pomijamy
        val segs = ArrayList<IntRange>()
        var f = 0
        while (f < n) {
            if (env[f] > thr) {
                val s0 = f
                var last = f
                while (f < n && (env[f] > thr || f - last < 24)) { if (env[f] > thr) last = f; f++ }
                if (last - s0 >= 20) segs += s0..last
            } else f++
        }
        return segs.map { r ->
            val peakEnd = minOf(r.last, r.first + 60)
            val peak = (r.first..peakEnd).maxOf { env[it] }
            val from = maxOf(0, r.first - 20)
            val t30 = (from..peakEnd).firstOrNull { env[it] >= peak - 30 } ?: r.first
            val t6 = (t30..peakEnd).firstOrNull { env[it] >= peak - 6 } ?: t30
            (t6 - t30) * 5.0
        }
    }

    fun tremorLabel(level: Int) = when (level) {
        0 -> "Nie widać drżenia głosu"
        1 -> "Lekkie drżenie głosu"
        else -> "Wyraźne drżenie głosu"
    }

    fun slowa(n: Int) = when {
        n == 1 -> "słowo"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "słowa"
        else -> "słów"
    }

    /** Lista słów „na jednym oddechu”: przeczytane na zielono (niewyraźne na pomarańczowo), reszta szara. */
    fun breathWordsSegs(reached: Int, checks: List<SentenceMatcher.WordCheck>? = null): List<Seg> =
        RelaxContent.BREATH_WORDS.mapIndexed { i, w ->
            val st = checks?.getOrNull(i)?.status
            val tone = when {
                reached < 0 -> Tone.TEXT
                i >= reached -> Tone.SECONDARY
                st == SentenceMatcher.WordStatus.UNCLEAR || st == SentenceMatcher.WordStatus.WRONG ||
                    st == SentenceMatcher.WordStatus.MISSING -> Tone.WARN
                else -> Tone.GOOD
            }
            Seg(if (i < RelaxContent.BREATH_WORDS.size - 1) "$w, " else w, tone, bold = i == reached - 1)
        }

    /** Rosnące zdanie: kawałki rozdzielone „/”; po próbie przeczytane na zielono, reszta szara. */
    fun growingSegs(parts: List<String>, reached: Int, checks: List<SentenceMatcher.WordCheck>? = null): List<Seg> {
        val out = ArrayList<Seg>()
        var i = 0
        parts.forEachIndexed { pi, part ->
            for (w in part.split(" ").filter { it.isNotBlank() }) {
                val st = checks?.getOrNull(i)?.status
                val tone = when {
                    reached < 0 -> Tone.TEXT
                    i >= reached -> Tone.SECONDARY
                    st == SentenceMatcher.WordStatus.UNCLEAR || st == SentenceMatcher.WordStatus.WRONG -> Tone.WARN
                    else -> Tone.GOOD
                }
                out += Seg("$w ", tone)
                i++
            }
            if (pi < parts.size - 1) out += Seg("/ ", Tone.ACCENT, bold = true)
        }
        return out
    }

    fun words(h: VoskEngine.Hypothesis): List<SpeechMetrics.Word> = h.words.indices.mapNotNull { i ->
        val s = h.starts.getOrNull(i) ?: return@mapNotNull null
        val e = h.ends.getOrNull(i) ?: return@mapNotNull null
        SpeechMetrics.Word(h.words[i], s, e, h.wordConfidences.getOrNull(i))
    }

    fun speechCards(o: VResult, m: SpeechMetrics.Result) {
        m.clarityPct?.let {
            o.card("Zrozumiałość", "$it%", if (it >= 85) "Wyraźnie." else "Część słów niewyraźna.",
                if (it >= 85) Tone.GOOD else Tone.WARN)
        }
        m.loudnessDb?.let { db ->
            val fade = m.fadeDb?.takeIf { it >= 4 }
            o.card("Głośność", "${db.roundToInt()} dB",
                (if (db < -38) "Cicho. " else "Dobra głośność. ") + (fade?.let { "Pod koniec ciszej o ${it.roundToInt()} dB." } ?: "Równo do końca."),
                if (db < -38 || fade != null) Tone.WARN else Tone.GOOD)
        }
        o.card("Tempo", "%.1f syl/s".format(m.speechRate),
            if (m.speechRate > 5) "Szybko – zwolnij." else if (m.speechRate < 2.5) "Wolno." else "Dobre tempo.",
            if (m.speechRate in 2.5..5.0) Tone.GOOD else Tone.WARN)
        if (m.verbalFillers.isNotEmpty()) {
            val total = m.verbalFillers.values.sum()
            o.card("Protezy językowe", "$total",
                m.verbalFillers.entries.joinToString(", ") { "„${it.key}” ×${it.value}" } + ". Spróbuj zastąpić je pauzą.",
                if (total >= 3) Tone.WARN else Tone.GOOD)
        }
        m.pitchRangeSt?.let {
            o.card("Melodia", "%.1f półtonu".format(it), if (it < 3) "Monotonnie – więcej melodii." else "Żywa melodia.",
                if (it < 3) Tone.WARN else Tone.GOOD)
        }
    }

    /** Tekst wzorcowy pokolorowany według oceny każdego słowa. */
    fun coloredText(checks: List<SentenceMatcher.WordCheck>): List<Seg> = checks.mapIndexed { k, c ->
        val tone = when (c.status) {
            WordStatus.OK -> Tone.GOOD
            WordStatus.UNCLEAR -> Tone.WARN
            WordStatus.WRONG, WordStatus.MISSING -> Tone.BAD
            WordStatus.SKIPPED -> Tone.SECONDARY
        }
        Seg(if (k < checks.size - 1) c.word + " " else c.word, tone, underline = c.status != WordStatus.OK)
    }

}
