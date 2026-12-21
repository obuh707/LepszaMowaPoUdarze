package pl.treningwymowy.app

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tygodniowy test kontrolny: cztery krótkie próby zawsze w tej samej formie
 * (długie „aaa”, pa-ta-ka, czytanie stałego tekstu, 30 s mowy swobodnej) i jednostronicowy raport z porównaniem.
 */
class CheckupActivity : AppCompatActivity() {

    companion object {
        const val KEY = "CHECKUP"
        /** Stały tekst do czytania – ten sam co tydzień, żeby wyniki były porównywalne. */
        const val TEXT = "Rano wyszedłem z domu i poszedłem na przystanek. Autobus spóźnił się kilka minut, więc rozmawiałem " +
            "z sąsiadką o pogodzie. Powiedziała, że w czwartek ma padać deszcz, a w sobotę znów zaświeci słońce. " +
            "W piekarni kupiłem świeży chleb, sześć bułek i ciasto z jabłkami. Wracając, zatrzymałem się przy parku, " +
            "gdzie dzieci grały w piłkę, a pies szczekał na gołębie."
        val TOPICS = listOf("Opowiedz, jak minął Ci ostatni tydzień.", "Opowiedz o swoim ulubionym posiłku i jak się go robi.",
            "Opowiedz o miejscu, które lubisz odwiedzać.", "Opowiedz, co zwykle robisz w niedzielę.",
            "Opowiedz o kimś z rodziny lub znajomych.", "Opowiedz o swoim hobby lub o tym, co lubisz robić.")

        /** Miary raportu: klucz, nazwa, jednostka, czy więcej = lepiej (null – bez oceny). */
        class M(val key: String, val label: String, val unit: String, val higher: Boolean?)
        val METRICS = listOf(
            M("vowelDur", "Długie „aaa”", "s", true),
            M("vowelLoud", "Głośność „aaa”", "dB", true),
            M("tremorF0", "Drżenie tonu", "%", false),
            M("tremorAmp", "Drżenie głośności", "%", false),
            M("jitter", "Jitter", "%", false),
            M("shimmer", "Shimmer", "%", false),
            M("ddkRate", "Pa-ta-ka – tempo", "syl/s", true),
            M("ddkCv", "Pa-ta-ka – nierówność", "%", false),
            M("readAcc", "Czytanie – wyraźne słowa", "%", true),
            M("readRate", "Czytanie – tempo", "syl/s", null),
            M("readLoud", "Czytanie – głośność", "dB", true),
            M("readFade", "Czytanie – słabnięcie", "dB", false),
            M("freeLoud", "Mowa swobodna – głośność", "dB", true),
            M("freePauses", "Mowa swobodna – przerwy/min", "", null),
            M("freeRange", "Mowa swobodna – melodia", "półt.", true)
        )
    }

    private enum class Step(val title: String, val instruction: String) {
        VOWEL("Długie „aaa”", "Weź głęboki oddech i mów „aaaa” jak najdłużej – równo, w wygodnej wysokości."),
        DDK("Pa-ta-ka", "Powtarzaj „pa-ta-ka” jak najszybciej, ale równo i wyraźnie, przez 8 sekund."),
        READ("Czytanie", "Przeczytaj tekst na głos, zwykłym głosem i tempem. Na końcu naciśnij Stop."),
        FREE("Mowa swobodna", "Mów przez 30 sekund na podany temat.")
    }

    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var root: LinearLayout
    private lateinit var stepTitle: TextView
    private lateinit var stepInfo: TextView
    private lateinit var prompt: TextView
    private lateinit var timer: TextView
    private lateinit var meter: LiveMeterView
    private lateinit var status: TextView
    private lateinit var mainButton: Button
    private lateinit var skipButton: Button
    private var recorder: VoiceRecorder? = null
    private var stepIdx = -1
    private var recording = false
    private var speechStart = 0L
    private var recordStart = 0L
    private var token = 0
    private val values = LinkedHashMap<String, Double?>()
    private val topic: String get() = TOPICS[Calendar.getInstance().get(Calendar.WEEK_OF_YEAR) % TOPICS.size]

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun col(r: Int) = ContextCompat.getColor(this, r)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        title = "📋 Test tygodniowy"
        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(col(R.color.bg)) }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(18)) }
        scroll.addView(root)
        setContentView(scroll)
        SystemBars.apply(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { stopRecording(); finish() }
        })
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        showIntro()
    }

    private fun text(t: CharSequence, size: Float, c: Int = R.color.text, bold: Boolean = false, top: Int = 0, parent: LinearLayout = root) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(col(c))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(top), 0, dp(4))
            parent.addView(this)
        }

    private fun button(t: String, primary: Boolean = false, onClick: () -> Unit) =
        (if (primary) Button(this, null, 0, R.style.PrimaryButton) else Button(this)).apply {
            text = t; textSize = 18f; isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)).apply { topMargin = dp(10) }
            setOnClickListener { onClick() }
            root.addView(this)
        }

    private fun history() = SpontaneousHistory.load(this).filter { it.task == KEY }

    // ------------------------------------------------------------------ wstęp

    private fun showIntro() {
        root.removeAllViews()
        text("📋 Test tygodniowy", 24f, R.color.accent, bold = true)
        text("Cztery krótkie próby, zawsze w tej samej formie – razem ok. 3 minut. Raz w tygodniu, najlepiej o podobnej porze dnia " +
            "i w cichym miejscu. Dzięki temu łatwo zauważyć zmianę i pokazać wyniki logopedzie lub lekarzowi.", 17f, top = 6)
        Step.values().forEachIndexed { i, s -> text("${i + 1}. ${s.title}", 18f, top = if (i == 0) 10 else 0) }
        val h = history()
        h.lastOrNull()?.let { last ->
            val days = ((System.currentTimeMillis() - last.time) / 86_400_000L).toInt()
            text(when {
                days == 0 -> "Ostatni test: dzisiaj."
                days < 6 -> "Ostatni test: $days ${if (days == 1) "dzień" else "dni"} temu. Najlepiej co 7 dni."
                else -> "Ostatni test: $days dni temu – czas na kolejny."
            }, 16f, if (days >= 6) R.color.accent else R.color.text_secondary, top = 10)
        }
        button("▶  Zacznij test", primary = true) { ModelGate.ensure(this, { s -> if (s.isNotEmpty()) showStatus(s) }) { startStep(0) } }
        if (h.isNotEmpty()) button("📄  Ostatni raport") { showReport(METRICS.associate { m -> m.key to h.last().value(m.key) }, saved = true) }
        button("‹  Wróć") { finish() }
    }

    private fun showStatus(s: String) { if (::status.isInitialized) status.text = s else text(s, 15f, R.color.text_secondary) }

    // ------------------------------------------------------------------ kroki

    private fun startStep(i: Int) {
        stepIdx = i
        val s = Step.values()[i]
        root.removeAllViews()
        text("Krok ${i + 1} z ${Step.values().size}", 15f, R.color.text_secondary)
        stepTitle = text(s.title, 24f, R.color.accent, bold = true)
        stepInfo = text(s.instruction, 17f)
        prompt = text(when (s) {
            Step.VOWEL -> "aaaaaa…"
            Step.DDK -> "pa-ta-ka"
            Step.READ -> TEXT
            Step.FREE -> topic
        }, if (s == Step.READ) 20f else 28f, bold = s != Step.READ, top = 10)
        prompt.gravity = if (s == Step.READ) Gravity.START else Gravity.CENTER
        timer = text("", 30f, R.color.accent, bold = true).apply { gravity = Gravity.CENTER }
        meter = LiveMeterView(this)
        root.addView(FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
            addView(meter, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        })
        status = text("Naciśnij Start, gdy będziesz gotowy.", 16f, R.color.text_secondary, top = 6)
        mainButton = button("🎤  Start", primary = true) { if (recording) recorder?.stop() else record() }
        skipButton = button("Pomiń ten krok") { stopRecording(); next() }
    }

    private fun record() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1); return
        }
        val s = Step.values()[stepIdx]
        val (endSilence, maxMs) = when (s) {
            Step.VOWEL -> 700 to 45_000
            Step.DDK -> 1_500 to 15_000
            Step.READ -> 6_000 to 120_000
            Step.FREE -> 31_000 to 30_000
        }
        val my = ++token
        val rec = VoiceRecorder(object : VoiceRecorder.Listener {
            override fun onLevel(level: Float) {}
            override fun onSpeechStart() { if (my == token) speechStart = System.currentTimeMillis() }
            override fun onFinished(result: VoiceRecorder.Result) {
                if (my != token) return
                handler.post { recorder = null; recording = false; onRecorded(s, result) }
            }
        }, endSilence, maxMs, 10_000, { _, db -> handler.post { if (my == token) meter.setLevel(db) } }, s == Step.VOWEL)
        if (!rec.start()) { status.text = "Nie udało się włączyć mikrofonu."; return }
        recorder = rec
        recording = true
        speechStart = 0
        recordStart = System.currentTimeMillis()
        mainButton.text = "■  Stop"
        status.text = "🎤 Nagrywam…"
        status.setTextColor(col(R.color.accent))
        tick(my)
    }

    private fun tick(my: Int) {
        if (!recording || my != token) return
        val s = Step.values()[stepIdx]
        val since = if (speechStart > 0) (System.currentTimeMillis() - speechStart) / 1000.0 else 0.0
        when (s) {
            Step.VOWEL -> timer.text = if (speechStart > 0) "%.1f s".format(since) else ""
            Step.DDK -> {
                timer.text = if (speechStart > 0) "${(8 - since).coerceAtLeast(0.0).roundToInt()} s" else ""
                if (speechStart > 0 && since >= 8) recorder?.stop()
            }
            Step.FREE -> timer.text = "${(30 - (System.currentTimeMillis() - recordStart) / 1000).coerceAtLeast(0)} s"
            Step.READ -> {
                val t = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
                timer.text = "%d:%02d".format(t / 60, t % 60)
            }
        }
        handler.postDelayed({ tick(my) }, 100)
    }

    private fun stopRecording() {
        token++
        recorder?.cancel()
        recorder = null
        recording = false
    }

    private fun onRecorded(s: Step, r: VoiceRecorder.Result) {
        timer.text = ""
        if (r.error != null || !r.speechDetected) {
            mainButton.text = "🎤  Start"
            status.setTextColor(col(R.color.warn))
            status.text = "Nie usłyszałem głosu – spróbuj jeszcze raz (bliżej telefonu)."
            return
        }
        mainButton.isEnabled = false
        skipButton.isEnabled = false
        status.setTextColor(col(R.color.text_secondary))
        status.text = "⏳ Analizuję…"
        worker.execute {
            val res = runCatching { analyze(s, r) }.getOrElse { runCatching { CrashLog.save(this, "test: ${s.name}", it) }; null }
            handler.post {
                mainButton.isEnabled = true
                skipButton.isEnabled = true
                if (res == null) {
                    mainButton.text = "🎤  Start"
                    status.setTextColor(col(R.color.warn))
                    status.text = "Nie udało się przeanalizować – spróbuj jeszcze raz."
                    return@post
                }
                values.putAll(res.first)
                status.setTextColor(col(R.color.good))
                status.text = "✓ ${res.second}"
                mainButton.text = if (stepIdx < Step.values().size - 1) "Dalej  ›" else "📋  Pokaż raport"
                mainButton.setOnClickListener { next() }
            }
        }
    }

    private fun next() {
        if (stepIdx < Step.values().size - 1) startStep(stepIdx + 1)
        else {
            if (values.values.any { it != null })
                runCatching { SpontaneousHistory.appendGeneric(this, KEY, values, "test tygodniowy") }
            showReport(values, saved = false)
        }
    }

    private fun words(h: VoskEngine.Hypothesis) = h.words.indices.mapNotNull { i ->
        val st = h.starts.getOrNull(i) ?: return@mapNotNull null
        val en = h.ends.getOrNull(i) ?: return@mapNotNull null
        SpeechMetrics.Word(h.words[i], st, en, h.wordConfidences.getOrNull(i))
    }

    /** Zwraca (wartości, krótkie podsumowanie kroku). */
    private fun analyze(s: Step, r: VoiceRecorder.Result): Pair<Map<String, Double?>, String>? {
        val raw = SpeechMetrics.rawFromNormalized(r.pcm, r.gain)
        return when (s) {
            Step.VOWEL -> {
                val v = VoiceAnalysis.sustainedVowel(raw) ?: return null
                val t = runCatching { VoiceAnalysis.tremor(raw) }.getOrNull()
                mapOf("vowelDur" to v.durationSec, "vowelLoud" to v.meanDb, "tremorF0" to t?.f0ModPct,
                    "tremorAmp" to t?.ampModPct, "jitter" to t?.jitterPct, "shimmer" to t?.shimmerPct, "pitch" to t?.meanHz) to
                    "%.1f s".format(v.durationSec)
            }
            Step.DDK -> {
                val d = VoiceAnalysis.ddk(raw) ?: return null
                mapOf("ddkRate" to d.rate, "ddkCv" to d.regularityCv) to "%.1f sylaby/s".format(d.rate)
            }
            Step.READ -> {
                val h = VoskEngine.recognizeFree(r.pcm)
                val ev = SentenceMatcher.evaluate(TEXT, h.words, h.wordConfidences)
                val m = SpeechMetrics.compute(raw, words(h))
                mapOf("readAcc" to ev.score * 100.0, "readRate" to m.speechRate, "readLoud" to m.loudnessDb, "readFade" to m.fadeDb) to
                    "wyraźne słowa: ${(ev.score * 100).roundToInt()}%"
            }
            Step.FREE -> {
                val h = VoskEngine.recognizeFree(r.pcm)
                val m = SpeechMetrics.compute(raw, words(h))
                mapOf("freeLoud" to m.loudnessDb, "freePauses" to m.pausesPerMinute, "freeRange" to m.pitchRangeSt) to
                    "${m.wordCount} słów"
            }
        }
    }

    // ------------------------------------------------------------------ raport

    private fun fmt(v: Double?, unit: String) = v?.let { (if (abs(it) >= 10) "%.0f" else "%.1f").format(it) + if (unit.isNotEmpty()) " $unit" else "" } ?: "—"

    /** Strzałka i kolor zmiany względem poprzedniego testu. */
    private fun change(m: M, now: Double?, prev: Double?): Pair<String, Int> {
        if (now == null || prev == null) return "" to R.color.text_secondary
        val d = now - prev
        val small = when (m.unit) { "dB" -> 2.0; "%" -> if (m.key == "readAcc") 5.0 else maxOf(0.3, abs(prev) * 0.15); "s" -> 1.5; else -> abs(prev) * 0.1 }
        if (abs(d) < small) return "≈" to R.color.text_secondary
        val better = m.higher?.let { if (it) d > 0 else d < 0 }
        return (if (d > 0) "↑" else "↓") to when (better) { true -> R.color.good; false -> R.color.bad; null -> R.color.text }
    }

    private fun showReport(now: Map<String, Double?>, saved: Boolean) {
        root.removeAllViews()
        val h = history()
        val prev = if (saved) h.dropLast(1).lastOrNull() else h.dropLast(1).lastOrNull()
        val first = h.firstOrNull()?.takeIf { h.size >= 3 }
        text("📋 Raport – test tygodniowy", 22f, R.color.accent, bold = true)
        text(SimpleDateFormat("d MMMM yyyy", Locale("pl", "PL")).format(Date(h.lastOrNull()?.time ?: System.currentTimeMillis())) +
            "  •  test nr ${h.size}", 15f, R.color.text_secondary)
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(header)
        fun cell(parent: LinearLayout, t: String, w: Float, c: Int = R.color.text, bold: Boolean = false, size: Float = 15f) =
            parent.addView(TextView(this).apply {
                text = t; textSize = size; setTextColor(col(c)); if (bold) setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
            })
        cell(header, "Miara", 2.3f, R.color.text_secondary, true, 13f)
        cell(header, "Teraz", 1.2f, R.color.text_secondary, true, 13f)
        cell(header, "Poprz.", 1.2f, R.color.text_secondary, true, 13f)
        if (first != null) cell(header, "Pierwszy", 1.2f, R.color.text_secondary, true, 13f)
        for (m in METRICS) {
            val v = now[m.key]
            if (v == null && prev?.value(m.key) == null) continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, dp(6))
            }
            val (arrow, c) = change(m, v, prev?.value(m.key))
            cell(row, m.label, 2.3f)
            cell(row, fmt(v, m.unit) + if (arrow.isNotEmpty()) " $arrow" else "", 1.2f, c, true)
            cell(row, fmt(prev?.value(m.key), m.unit), 1.2f, R.color.text_secondary)
            if (first != null) cell(row, fmt(first.value(m.key), m.unit), 1.2f, R.color.text_secondary)
            root.addView(row)
        }
        text("↑/↓ zielone – zmiana na lepsze, czerwone – na gorsze, ≈ – bez wyraźnej zmiany. Pojedynczy wynik może się wahać " +
            "(zmęczenie, pora dnia, hałas) – ważny jest kierunek z kilku tygodni. Pomiar orientacyjny, nie jest badaniem medycznym.",
            13f, R.color.text_secondary, top = 10)
        button("📄  Zapisz raport PDF i udostępnij", primary = true) { exportPdf(now) }
        button("📈  Wykresy w „Postępach”") {
            startActivity(Intent(this, ProgressActivity::class.java).putExtra(ProgressActivity.EXTRA_EXERCISE, KEY))
        }
        button("Zamknij") { finish() }
    }

    // ------------------------------------------------------------------ PDF

    private fun exportPdf(now: Map<String, Double?>) {
        val h = history()
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = 0xFF17302B.toInt() }
        val bold = Paint(p).apply { typeface = Typeface.DEFAULT_BOLD }
        val grey = Paint(p).apply { color = 0xFF5B6F6A.toInt(); textSize = 9f }
        val accent = Paint(bold).apply { color = 0xFF0F6E56.toInt(); textSize = 18f }
        var y = 50f
        c.drawText("Mowa po udarze – raport z testu tygodniowego", 40f, y, accent); y += 20
        c.drawText(SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("pl", "PL")).format(Date()) + "   •   liczba testów: ${h.size}", 40f, y, grey); y += 26
        val cols = floatArrayOf(40f, 230f, 310f, 390f, 470f)
        listOf("Miara", "Teraz", "Poprzedni", "Pierwszy", "Zmiana").forEachIndexed { i, t -> c.drawText(t, cols[i], y, bold) }
        y += 6; c.drawLine(40f, y, 555f, y, grey); y += 14
        val prev = h.dropLast(1).lastOrNull()
        val first = h.firstOrNull()
        for (m in METRICS) {
            val v = now[m.key]
            if (v == null && prev?.value(m.key) == null) continue
            val (arrow, cr) = change(m, v, prev?.value(m.key))
            c.drawText(m.label, cols[0], y, p)
            c.drawText(fmt(v, m.unit), cols[1], y, bold)
            c.drawText(fmt(prev?.value(m.key), m.unit), cols[2], y, p)
            c.drawText(fmt(first?.value(m.key), m.unit), cols[3], y, p)
            c.drawText(when (cr) { R.color.good -> "$arrow lepiej"; R.color.bad -> "$arrow gorzej"; else -> arrow }, cols[4], y,
                Paint(p).apply { color = when (cr) { R.color.good -> 0xFF2E7D32.toInt(); R.color.bad -> 0xFFB4583A.toInt(); else -> 0xFF5B6F6A.toInt() } })
            y += 17
        }
        // małe wykresy trendu z kolejnych testów
        y += 14
        c.drawText("Trend z kolejnych testów", 40f, y, bold); y += 12
        val trend = listOf("vowelDur", "ddkRate", "readAcc", "readLoud", "tremorF0", "freeLoud")
        val w = 160f; val hh = 70f
        trend.forEachIndexed { i, key ->
            val m = METRICS.first { it.key == key }
            val x0 = 40f + (i % 3) * (w + 17.5f)
            val y0 = y + (i / 3) * (hh + 34f)
            val series = h.mapNotNull { it.value(key) }
            c.drawText("${m.label} (${m.unit})", x0, y0 + 10, grey)
            val box = Paint(grey).apply { style = Paint.Style.STROKE; strokeWidth = 0.5f }
            c.drawRect(x0, y0 + 14, x0 + w, y0 + 14 + hh, box)
            if (series.size >= 2) {
                val lo = series.min(); val hi = series.max().let { if (it - lo < 1e-6) lo + 1 else it }
                val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F6E56.toInt(); strokeWidth = 1.6f }
                val pts = series.mapIndexed { k, v ->
                    (x0 + 6 + k * (w - 12) / (series.size - 1)) to (y0 + 14 + hh - 6 - ((v - lo) / (hi - lo) * (hh - 12)).toFloat())
                }
                pts.zipWithNext { a, b -> c.drawLine(a.first, a.second, b.first, b.second, line) }
                pts.forEach { (px, py) -> c.drawCircle(px, py, 2f, line) }
                c.drawText(fmt(series.last(), ""), x0 + w - 30, y0 + 26, grey)
            } else c.drawText("za mało testów", x0 + 40, y0 + 14 + hh / 2, grey)
        }
        y += 2 * (hh + 34f) + 10
        c.drawText("Stały tekst do czytania i ta sama kolejność prób co tydzień. Wyniki orientacyjne (mikrofon telefonu) – nie są", 40f, y, grey); y += 12
        c.drawText("badaniem medycznym. Pojedynczy wynik może się wahać; ważny jest kierunek zmian z kilku tygodni.", 40f, y, grey)
        doc.finishPage(page)
        val name = "raport_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".pdf"
        val uri: Uri? = try {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MowaPoUdarze")
            }
            contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)?.also { u ->
                contentResolver.openOutputStream(u)?.use { doc.writeTo(it) }
            }
        } catch (e: Exception) { null } finally { doc.close() }
        if (uri == null) {
            android.widget.Toast.makeText(this, "Nie udało się zapisać PDF.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        android.widget.Toast.makeText(this, "Zapisano w Pobranych/MowaPoUdarze: $name", android.widget.Toast.LENGTH_LONG).show()
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Mowa po udarze – raport z testu tygodniowego")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Udostępnij raport"))
    }

    override fun onPause() {
        super.onPause()
        if (recording) { stopRecording(); if (stepIdx >= 0) startStep(stepIdx) }
    }

    override fun onDestroy() {
        stopRecording()
        worker.shutdown()
        super.onDestroy()
    }
}
