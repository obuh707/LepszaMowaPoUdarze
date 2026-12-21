package pl.lepszamowa.desktop

import pl.treningwymowy.app.SentenceMatcher
import pl.treningwymowy.app.SpeechMetrics
import pl.treningwymowy.app.SpontaneousHistory
import pl.treningwymowy.app.VoiceAnalysis
import pl.treningwymowy.app.VoskEngine
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Desktop
import java.awt.Dimension
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.SwingConstants
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Test tygodniowy – te same 4 próby co w telefonie (wyniki zapisują się pod tym samym kluczem),
 * raport do wydrukowania lub zapisania jako PDF (otwierany w przeglądarce).
 */
class CheckupScreen(private val win: MainWindow) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    companion object {
        const val KEY = "CHECKUP"
        const val TEXT = "Rano wyszedłem z domu i poszedłem na przystanek. Autobus spóźnił się kilka minut, więc rozmawiałem " +
            "z sąsiadką o pogodzie. Powiedziała, że w czwartek ma padać deszcz, a w sobotę znów zaświeci słońce. " +
            "W piekarni kupiłem świeży chleb, sześć bułek i ciasto z jabłkami. Wracając, zatrzymałem się przy parku, " +
            "gdzie dzieci grały w piłkę, a pies szczekał na gołębie."
        val TOPICS = listOf("Opowiedz, jak minął Ci ostatni tydzień.", "Opowiedz o swoim ulubionym posiłku i jak się go robi.",
            "Opowiedz o miejscu, które lubisz odwiedzać.", "Opowiedz, co zwykle robisz w niedzielę.",
            "Opowiedz o kimś z rodziny lub znajomych.", "Opowiedz o swoim hobby lub o tym, co lubisz robić.")

        class M(val key: String, val label: String, val unit: String, val higher: Boolean?)
        val METRICS = listOf(
            M("vowelDur", "Długie „aaa”", "s", true), M("vowelLoud", "Głośność „aaa”", "dB", true),
            M("tremorF0", "Drżenie tonu", "%", false), M("tremorAmp", "Drżenie głośności", "%", false),
            M("jitter", "Jitter", "%", false), M("shimmer", "Shimmer", "%", false),
            M("ddkRate", "Pa-ta-ka – tempo", "syl/s", true), M("ddkCv", "Pa-ta-ka – nierówność", "%", false),
            M("readAcc", "Czytanie – wyraźne słowa", "%", true), M("readRate", "Czytanie – tempo", "syl/s", null),
            M("readLoud", "Czytanie – głośność", "dB", true), M("readFade", "Czytanie – słabnięcie", "dB", false),
            M("freeLoud", "Mowa swobodna – głośność", "dB", true), M("freePauses", "Mowa swobodna – przerwy/min", "", null),
            M("freeRange", "Mowa swobodna – melodia", "półt.", true)
        )
    }

    private enum class Step(val title: String, val instruction: String, val endSilence: Int, val maxMs: Int, val autoStop: Int = 0) {
        VOWEL("Długie „aaa”", "Weź głęboki oddech i mów „aaaa” jak najdłużej – równo, w wygodnej wysokości.", 700, 45_000),
        DDK("Pa-ta-ka", "Powtarzaj „pa-ta-ka” jak najszybciej, ale równo i wyraźnie, przez 8 sekund.", 1_500, 15_000, 8),
        READ("Czytanie", "Przeczytaj tekst na głos, zwykłym głosem i tempem. Na końcu naciśnij Stop.", 6_000, 120_000),
        FREE("Mowa swobodna", "Mów przez 30 sekund na podany temat.", 31_000, 30_000)
    }

    private val body = JPanel(BorderLayout()).apply { background = Palette.bg }
    private var stepIdx = 0
    private var recorder: Recorder? = null
    private var token = 0
    private val values = LinkedHashMap<String, Double?>()
    private val topic get() = TOPICS[Calendar.getInstance().get(Calendar.WEEK_OF_YEAR) % TOPICS.size]

    init {
        background = Palette.bg
        add(header("Test tygodniowy") { win.showHome() }, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
        showIntro()
    }

    private fun history() = SpontaneousHistory.load(App).filter { it.task == KEY }

    private fun setBody(col: JPanel) {
        body.removeAll(); body.add(scroll(col), BorderLayout.CENTER); body.revalidate(); body.repaint()
    }

    private fun showIntro() {
        val col = column()
        col.add(wrapLabel("Cztery krótkie próby, zawsze takie same – razem ok. 3 minut. Raz w tygodniu, najlepiej o podobnej porze dnia, " +
            "w cichym pomieszczeniu i z tym samym mikrofonem. Wyniki z telefonu i komputera najlepiej porównywać osobno.", 17, width = 760))
        col.add(gap(10))
        Step.values().forEachIndexed { i, s -> col.add(wrapLabel("${i + 1}.  ${s.title}", 18)) }
        val h = history()
        h.lastOrNull()?.let {
            val days = ((System.currentTimeMillis() - it.time) / 86_400_000L).toInt()
            col.add(gap(10))
            col.add(wrapLabel(when {
                days == 0 -> "Ostatni test: dzisiaj."
                days < 6 -> "Ostatni test: $days ${if (days == 1) "dzień" else "dni"} temu. Najlepiej co 7 dni."
                else -> "Ostatni test: $days dni temu – czas na kolejny."
            }, 16, if (days >= 6) Palette.accent else Palette.textSecondary))
        }
        col.add(gap(16))
        val btns = ArrayList<Component>()
        btns += RoundButton("▶  Zacznij test", primary = true, size = 19).apply {
            addActionListener {
                if (!ModelState.ready) JOptionPane.showMessageDialog(this@CheckupScreen, ModelState.message.ifEmpty { "Rozpoznawanie mowy jeszcze się przygotowuje – chwilę." })
                else { values.clear(); startStep(0) }
            }
        }
        if (h.isNotEmpty()) btns += RoundButton("Ostatni raport").apply {
            addActionListener { showReport(METRICS.associate { m -> m.key to h.last().value(m.key) }) }
        }
        col.add(row(*btns.toTypedArray()))
        setBody(col)
    }

    // ------------------------------------------------------------ kroki

    private lateinit var status: JLabel
    private lateinit var timer: JLabel
    private lateinit var meter: LiveMeter
    private lateinit var mainBtn: RoundButton

    private fun startStep(i: Int) {
        stepIdx = i
        val s = Step.values()[i]
        val col = column()
        col.add(wrapLabel("Krok ${i + 1} z ${Step.values().size}", 15, Palette.textSecondary))
        col.add(wrapLabel(s.title, 24, Palette.accent, bold = true))
        col.add(wrapLabel(s.instruction, 17, width = 760))
        col.add(gap(10))
        col.add(when (s) {
            Step.READ -> wrapLabel(TEXT, 21, width = 760)
            Step.FREE -> wrapLabel(topic, 26, bold = true, width = 760)
            Step.VOWEL -> JLabel("aaaaaa…").apply { font = Fonts.bold(34) }
            Step.DDK -> JLabel("pa-ta-ka").apply { font = Fonts.bold(34) }
        })
        timer = JLabel(" ").apply { font = Fonts.bold(28); foreground = Palette.accent }
        col.add(timer)
        meter = LiveMeter().apply { preferredSize = Dimension(700, 50); maximumSize = Dimension(Int.MAX_VALUE, 50); alignmentX = Component.LEFT_ALIGNMENT }
        col.add(meter)
        col.add(gap(8))
        status = JLabel("Naciśnij Start, gdy będziesz gotowy.").apply { font = Fonts.plain(17); foreground = Palette.textSecondary }
        col.add(status)
        col.add(gap(10))
        mainBtn = RoundButton("●  Start", primary = true, size = 19)
        mainBtn.addActionListener { if (recorder != null) recorder?.stop() else record() }
        col.add(row(mainBtn, RoundButton("Pomiń ten krok").apply { addActionListener { stopAll(); next() } }))
        setBody(col)
    }

    private fun record() {
        val s = Step.values()[stepIdx]
        val my = ++token
        var speechStart = 0L
        val startAt = System.currentTimeMillis()
        val rec = Recorder(s.endSilence, s.maxMs, 10_000, false,
            onFrame = { db, _ -> App.ui { if (my == token) meter.setLevel(db) } },
            onSpeechStart = { App.ui { speechStart = System.currentTimeMillis() } },
            onDone = { r -> App.ui { if (my == token) onRecorded(s, r) } })
        recorder = rec
        if (!rec.start()) return
        mainBtn.text = "■  Stop"
        status.foreground = Palette.accent
        status.text = "Nagrywam…"
        Timer(100) { t ->
            if (my != token || recorder == null) { (t.source as Timer).stop(); return@Timer }
            val since = if (speechStart > 0) (System.currentTimeMillis() - speechStart) / 1000.0 else 0.0
            timer.text = when (s) {
                Step.VOWEL -> if (speechStart > 0) "%.1f s".format(since) else " "
                Step.DDK -> if (speechStart > 0) "${(8 - since).coerceAtLeast(0.0).roundToInt()} s" else " "
                Step.FREE -> "${(30 - (System.currentTimeMillis() - startAt) / 1000).coerceAtLeast(0)} s"
                Step.READ -> ((System.currentTimeMillis() - startAt) / 1000).toInt().let { "%d:%02d".format(it / 60, it % 60) }
            }
            if (s.autoStop > 0 && speechStart > 0 && since >= s.autoStop) recorder?.stop()
        }.start()
    }

    private fun onRecorded(s: Step, r: Recording) {
        recorder = null
        timer.text = " "
        if (r.error != null || !r.speechDetected) {
            mainBtn.text = "●  Start"
            status.foreground = Palette.warn
            status.text = if (r.error != null) "Błąd mikrofonu: ${r.error.message}" else "Nie usłyszałem głosu – spróbuj jeszcze raz (bliżej mikrofonu)."
            return
        }
        mainBtn.isEnabled = false
        status.foreground = Palette.textSecondary
        status.text = "Analizuję…"
        val my = token
        App.worker.execute {
            val res = runCatching { analyze(s, r) }.getOrNull()
            App.ui {
                if (my != token) return@ui
                mainBtn.isEnabled = true
                if (res == null) {
                    mainBtn.text = "●  Start"
                    status.foreground = Palette.warn
                    status.text = "Nie udało się przeanalizować – spróbuj jeszcze raz."
                    return@ui
                }
                values.putAll(res.first)
                status.foreground = Palette.good
                status.text = "✓  ${res.second}"
                mainBtn.text = if (stepIdx < Step.values().size - 1) "Dalej  ›" else "Pokaż raport"
                mainBtn.actionListeners.forEach { mainBtn.removeActionListener(it) }
                mainBtn.addActionListener { next() }
            }
        }
    }

    private fun next() {
        if (stepIdx < Step.values().size - 1) startStep(stepIdx + 1)
        else {
            if (values.values.any { it != null }) runCatching { SpontaneousHistory.appendGeneric(App, KEY, values, "test tygodniowy (komputer)") }
            showReport(values)
        }
    }

    private fun words(h: VoskEngine.Hypothesis) = h.words.indices.mapNotNull { i ->
        val st = h.starts.getOrNull(i) ?: return@mapNotNull null
        val en = h.ends.getOrNull(i) ?: return@mapNotNull null
        SpeechMetrics.Word(h.words[i], st, en, h.wordConfidences.getOrNull(i))
    }

    private fun analyze(s: Step, r: Recording): Pair<Map<String, Double?>, String>? {
        val raw = r.raw
        return when (s) {
            Step.VOWEL -> {
                val v = VoiceAnalysis.sustainedVowel(raw) ?: return null
                val t = runCatching { VoiceAnalysis.tremor(raw) }.getOrNull()
                mapOf("vowelDur" to v.durationSec, "vowelLoud" to v.meanDb, "tremorF0" to t?.f0ModPct, "tremorAmp" to t?.ampModPct,
                    "jitter" to t?.jitterPct, "shimmer" to t?.shimmerPct, "pitch" to t?.meanHz) to "%.1f s".format(v.durationSec)
            }
            Step.DDK -> {
                val d = VoiceAnalysis.ddk(raw) ?: return null
                mapOf("ddkRate" to d.rate, "ddkCv" to d.regularityCv) to "%.1f sylaby/s".format(d.rate)
            }
            Step.READ -> {
                val h = VoskEngine.recognizeFree(r.pcmForVosk)
                val ev = SentenceMatcher.evaluate(TEXT, h.words, h.wordConfidences)
                val m = SpeechMetrics.compute(raw, words(h))
                mapOf("readAcc" to ev.score * 100.0, "readRate" to m.speechRate, "readLoud" to m.loudnessDb, "readFade" to m.fadeDb) to
                    "wyraźne słowa: ${(ev.score * 100).roundToInt()}%"
            }
            Step.FREE -> {
                val h = VoskEngine.recognizeFree(r.pcmForVosk)
                val m = SpeechMetrics.compute(raw, words(h))
                mapOf("freeLoud" to m.loudnessDb, "freePauses" to m.pausesPerMinute, "freeRange" to m.pitchRangeSt) to "${m.wordCount} słów"
            }
        }
    }

    // ------------------------------------------------------------ raport

    private fun fmt(v: Double?, unit: String) = v?.let { (if (abs(it) >= 10) "%.0f" else "%.1f").format(it) + if (unit.isNotEmpty()) " $unit" else "" } ?: "—"

    /** (strzałka, ocena: 1 lepiej, -1 gorzej, 0 bez zmian / bez oceny) */
    private fun change(m: M, now: Double?, prev: Double?): Pair<String, Int> {
        if (now == null || prev == null) return "" to 0
        val d = now - prev
        val small = when (m.unit) { "dB" -> 2.0; "%" -> if (m.key == "readAcc") 5.0 else maxOf(0.3, abs(prev) * 0.15); "s" -> 1.5; else -> abs(prev) * 0.1 }
        if (abs(d) < small) return "≈" to 0
        val better = m.higher?.let { if (it) d > 0 else d < 0 }
        return (if (d > 0) "↑" else "↓") to when (better) { true -> 1; false -> -1; null -> 0 }
    }

    private fun showReport(now: Map<String, Double?>) {
        stopAll()
        val h = history()
        val prev = h.dropLast(1).lastOrNull()
        val first = h.firstOrNull()?.takeIf { h.size >= 3 }
        val col = column()
        col.add(wrapLabel("Raport – test tygodniowy", 24, Palette.accent, bold = true))
        col.add(wrapLabel(SimpleDateFormat("d MMMM yyyy", Locale("pl", "PL")).format(Date(h.lastOrNull()?.time ?: System.currentTimeMillis())) +
            "  •  test nr ${h.size}", 15, Palette.textSecondary))
        col.add(gap(10))
        val table = Compact(GridBagLayout()).apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
        var y = 0
        fun cell(t: String, x: Int, c: Color = Palette.text, bold: Boolean = false, size: Int = 16) {
            table.add(JLabel(t).apply { font = if (bold) Fonts.bold(size) else Fonts.plain(size); foreground = c },
                GridBagConstraints().apply { gridx = x; gridy = y; anchor = GridBagConstraints.WEST; insets = Insets(4, 0, 4, 28) })
        }
        listOf("Miara", "Teraz", "Poprzednio", if (first != null) "Pierwszy" else "").forEachIndexed { i, t -> cell(t, i, Palette.textSecondary, true, 14) }
        y++
        for (m in METRICS) {
            val v = now[m.key]
            if (v == null && prev?.value(m.key) == null) continue
            val (arrow, score) = change(m, v, prev?.value(m.key))
            cell(m.label, 0)
            cell(fmt(v, m.unit) + if (arrow.isNotEmpty()) "  $arrow" else "", 1, when (score) { 1 -> Palette.good; -1 -> Palette.bad; else -> Palette.text }, true)
            cell(fmt(prev?.value(m.key), m.unit), 2, Palette.textSecondary)
            if (first != null) cell(fmt(first.value(m.key), m.unit), 3, Palette.textSecondary)
            y++
        }
        col.add(Card().apply { add(table, BorderLayout.WEST); alignmentX = Component.LEFT_ALIGNMENT; maximumSize = Dimension(900, table.preferredSize.height + 40) })
        col.add(gap(10))
        col.add(wrapLabel("Strzałki zielone – zmiana na lepsze, czerwone – na gorsze, ≈ – bez wyraźnej zmiany. Pojedynczy wynik może się wahać " +
            "(zmęczenie, pora dnia, hałas) – ważny jest kierunek z kilku tygodni. Pomiar orientacyjny, nie jest badaniem medycznym.",
            14, Palette.textSecondary, width = 760))
        col.add(gap(14))
        col.add(row(RoundButton("Raport do druku / PDF", primary = true).apply { addActionListener { exportHtml(now) } },
            RoundButton("Wykresy w „Postępach”").apply { addActionListener { win.open(ProgressScreen(win, KEY)) } },
            RoundButton("Menu").apply { addActionListener { win.showHome() } }))
        setBody(col)
    }

    /** Raport HTML z tabelą i wykresami trendu – otwiera się w przeglądarce; tam „Drukuj → Zapisz jako PDF”. */
    private fun exportHtml(now: Map<String, Double?>) {
        val h = history()
        val prev = h.dropLast(1).lastOrNull()
        val first = h.firstOrNull()
        val date = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("pl", "PL")).format(Date())
        val rows = StringBuilder()
        for (m in METRICS) {
            val v = now[m.key]
            if (v == null && prev?.value(m.key) == null) continue
            val (arrow, score) = change(m, v, prev?.value(m.key))
            val cls = when (score) { 1 -> "good"; -1 -> "bad"; else -> "" }
            val word = when (score) { 1 -> " lepiej"; -1 -> " gorzej"; else -> "" }
            rows.append("<tr><td>${escape(m.label)}</td><td class='now'>${fmt(v, m.unit)}</td><td>${fmt(prev?.value(m.key), m.unit)}</td>" +
                "<td>${fmt(first?.value(m.key), m.unit)}</td><td class='$cls'>$arrow$word</td></tr>\n")
        }
        val charts = StringBuilder()
        for (key in listOf("vowelDur", "ddkRate", "readAcc", "readLoud", "tremorF0", "freeLoud")) {
            val m = METRICS.first { it.key == key }
            val s = h.mapNotNull { it.value(key) }
            charts.append("<div class='chart'><div class='ct'>${escape(m.label)} (${m.unit})</div>")
            if (s.size >= 2) {
                val lo = s.min(); val hi = s.max().let { if (it - lo < 1e-6) lo + 1 else it }
                val pts = s.mapIndexed { i, v -> "%.1f,%.1f".format(Locale.US, 8 + i * 204.0 / (s.size - 1), 72 - (v - lo) / (hi - lo) * 60) }
                charts.append("<svg width='220' height='80'><polyline fill='none' stroke='#0F6E56' stroke-width='2' points='${pts.joinToString(" ")}'/>")
                pts.forEach { p -> val (x, yy) = p.split(","); charts.append("<circle cx='$x' cy='$yy' r='2.5' fill='#0F6E56'/>") }
                charts.append("</svg><div class='last'>ostatnio: ${fmt(s.last(), "")}</div>")
            } else charts.append("<div class='none'>za mało testów</div>")
            charts.append("</div>")
        }
        val html = """<!DOCTYPE html><html lang="pl"><head><meta charset="utf-8"><title>Raport – test tygodniowy</title>
<style>
body{font-family:'Segoe UI',Arial,sans-serif;color:#17302B;margin:32px;max-width:820px}
h1{color:#0F6E56;font-size:24px;margin:0 0 4px}.sub{color:#5B6F6A;margin-bottom:20px}
table{border-collapse:collapse;width:100%}th{text-align:left;color:#5B6F6A;font-size:13px;border-bottom:2px solid #D3E8E2;padding:6px}
td{padding:6px;border-bottom:1px solid #E7EFED}.now{font-weight:bold}.good{color:#2E7D32;font-weight:bold}.bad{color:#B4583A;font-weight:bold}
.charts{display:flex;flex-wrap:wrap;gap:14px;margin-top:20px}.chart{border:1px solid #D3E8E2;border-radius:10px;padding:8px;width:220px}
.ct{font-size:12px;color:#5B6F6A}.last,.none{font-size:12px;color:#5B6F6A}.note{color:#5B6F6A;font-size:12px;margin-top:22px}
.print{background:#0F6E56;color:#fff;border:0;border-radius:10px;padding:10px 18px;font-size:15px;cursor:pointer}
@media print{.print{display:none}body{margin:12mm}}
</style></head><body>
<button class="print" onclick="window.print()">Drukuj / zapisz jako PDF</button>
<h1>Mowa po udarze – raport z testu tygodniowego</h1>
<div class="sub">$date &nbsp;•&nbsp; liczba testów: ${h.size}</div>
<table><tr><th>Miara</th><th>Teraz</th><th>Poprzedni</th><th>Pierwszy</th><th>Zmiana</th></tr>
$rows</table>
<h3 style="margin-top:26px">Trend z kolejnych testów</h3><div class="charts">$charts</div>
<div class="note">Stały tekst do czytania i ta sama kolejność prób co tydzień. Wyniki orientacyjne (mikrofon komputera) – nie są badaniem medycznym.
Pojedynczy wynik może się wahać; ważny jest kierunek zmian z kilku tygodni.</div>
</body></html>"""
        val f = File(App.documents, "raport_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".html")
        runCatching { f.writeText(html, Charsets.UTF_8) }.onFailure {
            JOptionPane.showMessageDialog(this, "Nie udało się zapisać raportu: ${it.message}"); return
        }
        val opened = runCatching { Desktop.getDesktop().browse(f.toURI()) }.isSuccess
        JOptionPane.showMessageDialog(this,
            "Raport zapisano w:\n${f.absolutePath}\n\n" + (if (opened) "Otworzył się w przeglądarce – przycisk „Drukuj / zapisz jako PDF” " +
                "pozwala go wydrukować albo zapisać jako PDF (drukarka „Microsoft Print to PDF”)." else "Otwórz ten plik w przeglądarce."),
            "Raport", JOptionPane.INFORMATION_MESSAGE)
    }

    private fun stopAll() {
        token++
        recorder?.cancel(); recorder = null
    }

    override fun close() { stopAll() }
}
