package pl.treningwymowy.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import pl.treningwymowy.app.StrokeContent.ClearLevel
import pl.treningwymowy.app.StrokeContent.Pic
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * „Po udarze” – ćwiczenia dla osób z afazją, apraksją mowy i dyzartrią po udarze:
 * szukanie słów (nazywanie z drabinką podpowiedzi, cechy znaczenia i brzmienia), czasowniki i zdania
 * (sieć czasownika, rozbudowywanie odpowiedzi, odmiana), apraksja (drille, „patrz–słuchaj–mów razem”,
 * terapia melodyczna, mowa automatyczna), mowa codzienna (skrypty, tablica, porady dla opiekuna),
 * rozumienie, czytanie, pisanie, wyraźna mowa krok po kroku, ustawienia trybu i raport dla logopedy.
 */
class StrokeActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var root: LinearLayout
    private lateinit var mirror: MirrorView
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private val main = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor()
    private val doneCallbacks = HashMap<String, () -> Unit>()
    private var uttSeq = 0
    private var recorder: VoiceRecorder? = null
    private var track: AudioTrack? = null
    private var player: MediaPlayer? = null
    private var lastWav: File? = null
    private var statusView: TextView? = null
    /** Numer ekranu – zapobiega działaniu spóźnionych wywołań z poprzedniego ekranu. */
    private var gen = 0
    private var backAction: (() -> Unit)? = null

    private val prefs get() = getSharedPreferences("stroke", MODE_PRIVATE)
    private val big get() = prefs.getBoolean("big", true)
    private val caregiver get() = prefs.getBoolean("caregiver", false)
    private val longWait get() = prefs.getBoolean("longWait", true)
    private val slowLector get() = prefs.getBoolean("slow", true)
    private val sessionLen get() = prefs.getInt("session", 8)
    private val scale get() = if (big) 1.25f else 1f

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun color(r: Int) = ContextCompat.getColor(this, r)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Po udarze"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        mirror = MirrorView(this)
        mirror.visibility = View.GONE
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(28))
        }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.bg))
            addView(mirror, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(200)).apply {
                setMargins(dp(16), dp(8), dp(16), 0)
            })
            addView(ScrollView(this@StrokeActivity).apply { addView(root) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(outer)
        SystemBars.apply(this)
        tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val b = backAction
                if (b != null) b() else finish()
            }
        })
        demo = intent.getBooleanExtra(EXTRA_DEMO, false)
        val screen = intent.getStringExtra(EXTRA_SCREEN)
        if (screen != null) runCatching { openScreen(screen) }.onFailure { showHub() } else showHub()
    }

    companion object {
        /** Ekran do otwarcia od razu (zrzuty ekranu do dokumentacji). */
        const val EXTRA_SCREEN = "screen"
        /** Tryb pokazowy: bez sprawdzania modelu mowy. */
        const val EXTRA_DEMO = "demo"
    }

    private var demo = false

    /** Otwiera konkretny ekran z przykładowym stanem – do zrzutów ekranu w README. */
    private fun openScreen(screen: String) {
        fun pic(n: String) = StrokeContent.picByName(n) ?: StrokeContent.PICS.first()
        when (screen) {
            "hub2" -> { showHub(); (root.parent as? ScrollView)?.let { sv -> sv.post { sv.fullScroll(View.FOCUS_DOWN) } } }
            "naming" -> { nItems = listOf(pic("parasol"), pic("czajnik"), pic("rower")); nIdx = 0; nCue = 2; nRes.clear(); showNaming(null) }
            "sfa" -> { sfaPic = pic("czajnik"); sfaStep = 2; sfaCount = 1; showSfa() }
            "vnest" -> { vVerb = StrokeContent.VERBS[0]; vStep = 6; showVnest() }
            "ret" -> { rScene = StrokeContent.SCENES[0]; rStep = 2; rCount = 1; showRet() }
            "drill" -> { dSound = "p"; dSets = StrokeContent.drillSets("p"); dIdx = 0; showDrill() }
            "mit" -> { mItems = listOf(StrokeContent.MIT[0]); mIdx = 0; mStep = 2; showMit() }
            "scripts" -> showScripts()
            "script" -> practiceScript(1, 2)
            "board" -> showBoard()
            "card" -> showCard()
            "comp" -> { cMode = 0; cIdx = 0; cGood = 0; cTotal = 0; showComp() }
            "read" -> { rdMode = 2; rdIdx = 0; rdGood = 0; showRead() }
            "write" -> { wMode = 1; wIdx = 0; wGood = 0; wPic = pic("rower"); wCopies = 0; wBuilt = StringBuilder("ro"); showWrite() }
            "clear" -> showClearStairs()
            "settings" -> showSettings()
            "caregiver" -> showCaregiver()
            "report" -> showReport()
            else -> showHub()
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.setLanguage(Locale("pl", "PL"))
        applyRate()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { fire(utteranceId) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { fire(utteranceId) }
            override fun onError(utteranceId: String?, errorCode: Int) { fire(utteranceId) }
        })
        ttsReady = true
    }

    private fun fire(id: String?) {
        if (id == null) return
        main.post { synchronized(doneCallbacks) { doneCallbacks.remove(id) }?.invoke() }
    }

    private fun applyRate() { if (::tts.isInitialized) tts.setSpeechRate(if (slowLector) 0.7f else 0.9f) }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        mirror.onPermissionResult(requestCode, grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
    }

    override fun onPause() {
        super.onPause()
        stopAudio()
    }

    override fun onDestroy() {
        stopAudio()
        mirror.stop()
        tts.shutdown()
        exec.shutdown()
        super.onDestroy()
    }

    // ================================================================== widoki

    private fun clear(title: String, back: (() -> Unit)?) {
        gen++
        stopAudio()
        hideKeyboard()
        root.removeAllViews()
        statusView = null
        backAction = back
        setTitle(title)
    }

    private fun text(t: CharSequence, size: Float, c: Int = R.color.text, bold: Boolean = false, top: Int = 0,
                     center: Boolean = false, into: LinearLayout = root) =
        TextView(this).apply {
            text = t; textSize = size * scale; setTextColor(color(c))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            if (center) gravity = Gravity.CENTER
            setPadding(0, dp(top), 0, dp(4))
            into.addView(this)
        }

    private fun header(t: String) = text(t, 18f, R.color.accent, bold = true)
    private fun hint(t: String, top: Int = 6, into: LinearLayout = root) = text(t, 14f, R.color.text_secondary, top = top, into = into)

    private fun emoji(e: String) = TextView(this).apply {
        text = e; textSize = 96f; gravity = Gravity.CENTER
        setPadding(0, dp(6), 0, dp(6))
        root.addView(this)
    }

    private fun button(label: String, primary: Boolean = false, into: LinearLayout = root, onClick: () -> Unit) =
        (if (primary) Button(this, null, 0, R.style.PrimaryButton) else Button(this)).apply {
            text = label
            textSize = 18f * scale
            isAllCaps = false
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(if (big) 72 else 58))
                .apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
            into.addView(this)
        }

    private fun row(vararg buttons: Pair<String, () -> Unit>, into: LinearLayout = root, tall: Boolean = false, wrap: Boolean = false) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        }
        buttons.forEachIndexed { i, (label, action) ->
            r.addView(Button(this).apply {
                text = label; textSize = (if (tall) 34f else 16f) * scale; isAllCaps = false
                setOnClickListener { action() }
                layoutParams = LinearLayout.LayoutParams(0,
                    if (wrap) ViewGroup.LayoutParams.MATCH_PARENT else dp(if (tall) 110 else if (big) 68 else 56), 1f)
                    .apply { if (i > 0) marginStart = dp(8) }
                if (wrap) minHeight = dp(if (big) 84 else 68)
            })
        }
        into.addView(r)
    }

    private fun box(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        root.addView(this)
    }

    private fun statusLine() { statusView = text("", 15f, R.color.text_secondary, top = 6) }

    private fun status(t: String, c: Int = R.color.text_secondary) {
        statusView?.text = t; statusView?.setTextColor(color(c))
    }

    private fun editField(hintText: String, multi: Boolean = false, value: String = "") = EditText(this).apply {
        hint = hintText
        setText(value)
        textSize = 20f * scale
        inputType = if (multi) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        if (!multi) setSingleLine(true)
        root.addView(this)
    }

    private fun hideKeyboard() {
        runCatching {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
        }
    }

    private fun String.cap() = replaceFirstChar { it.uppercase() }
    private fun pct(a: Int, n: Int) = if (n == 0) 0.0 else 100.0 * a / n

    // ================================================================== dźwięk i rozpoznawanie

    /** Lektor czyta tekst; [then] po zakończeniu (także gdy lektor nie działa). */
    private fun speak(t: String, then: (() -> Unit)? = null) {
        if (!ttsReady) { if (then != null) main.postDelayed({ then() }, 300); return }
        val id = "s${++uttSeq}"
        val g = gen
        if (then != null) synchronized(doneCallbacks) { doneCallbacks[id] = { if (g == gen) then() } }
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    private fun stopAudio() {
        recorder?.cancel(); recorder = null
        track?.let { runCatching { it.stop() }; it.release() }; track = null
        player?.let { runCatching { it.stop() }; it.release() }; player = null
        if (ttsReady) tts.stop()
        synchronized(doneCallbacks) { doneCallbacks.clear() }
    }

    private fun needModel(then: () -> Unit): Unit = if (demo) then() else ModelGate.ensure(this, { status(it) }, then)

    private fun hasMic(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return true
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        return false
    }

    /** Nagrywa jedną wypowiedź; [long] – dłuższe wypowiedzi (skrypt, seria, opowiadanie). */
    private fun listen(long: Boolean, onPcm: (ByteArray?) -> Unit) {
        if (!hasMic()) { status("Zezwól na mikrofon i spróbuj jeszcze raz.", R.color.warn); return }
        recorder?.cancel()
        if (ttsReady) tts.stop()
        val g = gen
        val end = if (long) 2500 else if (longWait) 2000 else 1200
        val noSpeech = if (longWait) 15_000 else 8_000
        val rec = VoiceRecorder(object : VoiceRecorder.Listener {
            override fun onLevel(level: Float) {}
            override fun onSpeechStart() { runOnUiThread { if (g == gen) status("🎤 Słucham…", R.color.accent) } }
            override fun onFinished(result: VoiceRecorder.Result) {
                runOnUiThread {
                    if (g != gen) return@runOnUiThread
                    recorder = null
                    if (!result.speechDetected) {
                        status("Nie usłyszałem głosu – spróbuj jeszcze raz, bliżej telefonu.", R.color.warn)
                        onPcm(null); return@runOnUiThread
                    }
                    val f = File(cacheDir, "po_udarze.wav")
                    runCatching { f.writeBytes(RecordingStore.wav(result.pcm)) }
                    lastWav = f
                    status("⏳ Sprawdzam…")
                    onPcm(result.pcm)
                }
            }
        }, end, if (long) 90_000 else 20_000, noSpeech)
        if (!rec.start()) { status("Nie udało się włączyć mikrofonu.", R.color.bad); return }
        recorder = rec
        status("🎤 Mów teraz… (nagrywanie skończy się samo po chwili ciszy)", R.color.accent)
    }

    private val emptyHyp get() = VoskEngine.Hypothesis("", null, emptyList(), emptyList())

    /** Nagranie + rozpoznanie: swobodne i (opcjonalnie) z ograniczonym słownikiem. null = brak głosu. */
    private fun hear(long: Boolean = false, grammar: Collection<String>? = null,
                     cb: (free: VoskEngine.Hypothesis, limited: VoskEngine.Hypothesis?) -> Unit) {
        listen(long) { pcm ->
            if (pcm == null) return@listen
            val g = gen
            exec.execute {
                val free = runCatching { VoskEngine.recognizeFree(pcm) }.getOrElse { emptyHyp }
                val lim = grammar?.let { gr -> runCatching { VoskEngine.recognize(pcm, gr) }.getOrNull() }
                main.post { if (g == gen) { status(""); cb(free, lim) } }
            }
        }
    }

    private fun words(h: VoskEngine.Hypothesis) = h.words.filter { it.isNotBlank() && !it.contains("[unk]") }

    /** Ocena odczytanego tekstu słowo po słowie (0..100). */
    private fun sentenceScore(target: String, h: VoskEngine.Hypothesis, checkable: (String) -> Boolean = { true }): Double {
        if (words(h).isEmpty()) return 0.0
        return SentenceMatcher.evaluate(target, h.words, h.wordConfidences, checkable).score * 100.0
    }

    private fun containsAny(h: VoskEngine.Hypothesis, forms: List<String>): Boolean {
        val heard = WordMatcher.normalize(h.text)
        return forms.any { f ->
            val n = WordMatcher.normalize(f)
            n.isNotEmpty() && (" $heard ".contains(" $n ") || words(h).any { WordMatcher.similarity(it, f) >= 0.8f })
        }
    }

    private fun heardLine(h: VoskEngine.Hypothesis, into: LinearLayout = root) {
        val t = words(h).joinToString(" ")
        hint(if (t.isBlank()) "Usłyszałem: (nic wyraźnego)" else "Usłyszałem: „$t”", 4, into)
    }

    /**
     * Wynik próby: automatyczny werdykt z komunikatem; w trybie opiekuna ostatnie słowo ma opiekun.
     */
    private fun judge(into: LinearLayout, auto: Boolean, msg: String, next: (Boolean) -> Unit) {
        text((if (auto) "✅ " else "🟠 ") + msg, 18f, if (auto) R.color.good else R.color.warn, bold = true, top = 6, into = into)
        if (caregiver) {
            hint("Opiekun – oceń, czy było dobrze (rozpoznawanie mowy może się mylić):", 4, into)
            row("✓ Dobrze" to { next(true) }, "✗ Jeszcze nie" to { next(false) }, into = into)
        } else {
            button("Dalej ▶", primary = true, into = into) { next(auto) }
        }
    }

    private fun save(key: String, values: Map<String, Double?>, detail: String) {
        runCatching { SpontaneousHistory.appendGeneric(this, key, values, detail) }
    }

    private fun playTones(pattern: List<Boolean>, ms: Int = 480) {
        track?.let { runCatching { it.stop() }; it.release() }
        val base = SpontaneousHistory.load(this).lastOrNull { it.task == "TREMOR" }?.value("pitch")?.coerceIn(85.0, 300.0) ?: 150.0
        val high = base * Math.pow(2.0, 4 / 12.0)
        track = runCatching { SoundSynth.tones(pattern.map { (if (it) high else base) to ms }).also { it.play() } }.getOrNull()
    }

    private fun vibrate(ms: Long = 70) {
        runCatching {
            @Suppress("DEPRECATION")
            (getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator)
                .vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun playLast() {
        val f = lastWav ?: return
        player?.let { runCatching { it.stop() }; it.release() }
        player = runCatching { MediaPlayer().apply { setDataSource(f.absolutePath); prepare(); start() } }.getOrNull()
    }

    private fun summary(title: String, lines: List<String>, again: () -> Unit, back: () -> Unit) {
        clear(title, back)
        header("🏁 $title – podsumowanie")
        lines.forEach { text(it, 17f, top = 4) }
        hint("Wynik zapisał się w „📈 Postępy” i w raporcie dla logopedy.", 10)
        button("🔁 Jeszcze raz", primary = true) { again() }
        button("☰ Wróć") { back() }
    }

    // ================================================================== ekran główny modułu

    private fun showHub() {
        clear("Po udarze", null)
        mirrorOff()
        text("🧠 Po udarze", 26f, R.color.accent_dark, bold = true)
        hint("Ćwiczenia przy afazji, apraksji mowy i dyzartrii po udarze. Ćwicz krótko i często – " +
            "jeśli coś męczy, zrób przerwę. Ustal z logopedą, które ćwiczenia są dla Ciebie.", 2)

        text("Szukanie słów", 19f, R.color.accent, bold = true, top = 12)
        button("🖼  Nazywanie z podpowiedziami", primary = true) { startNaming() }
        button("🧩  Cechy znaczenia (do czego, gdzie, jak wygląda)") { startSfa() }
        button("🔤  Cechy brzmienia (głoska, sylaby)") { startPca() }

        text("Czasowniki i zdania", 19f, R.color.accent, bold = true, top = 12)
        button("🔗  Sieć czasownika: kto? co?") { startVnest() }
        button("➕  Rozbudowuj zdanie: kto? gdzie? dlaczego?") { startRet() }
        button("🔄  Odmiana: czas, osoba, liczba, przypadek") { startInflect() }

        text("Planowanie ruchów mowy (apraksja)", 19f, R.color.accent, bold = true, top = 12)
        button("🥁  Drille – 10 słów bez zatrzymywania") { chooseDrillSound() }
        button("👀  Patrz, słuchaj, mów razem") { startImitate() }
        button("🎶  Terapia melodyczna (śpiewaj i stukaj)") { startMit() }
        button("🔁  Mowa automatyczna (dni, liczby, przysłowia)") { startAuto() }

        text("Mowa w codziennych sytuacjach", 19f, R.color.accent, bold = true, top = 12)
        button("📜  Moje skrypty (wyuczone wypowiedzi)") { showScripts() }
        button("🗂  Tablica komunikacyjna i karta „Mam afazję”") { showBoard() }
        button("🤝  Dla opiekuna – porady") { showCaregiver() }

        text("Rozumienie, czytanie, pisanie", 19f, R.color.accent, bold = true, top = 12)
        button("👂  Rozumienie ze słuchu") { chooseComprehension() }
        button("📖  Czytanie") { chooseReading() }
        button("✏️  Pisanie") { chooseWriting() }

        text("Wyraźna mowa (dyzartria)", 19f, R.color.accent, bold = true, top = 12)
        button("🪜  Wyraźna mowa krok po kroku") { showClearStairs() }

        text("Ustawienia i wyniki", 19f, R.color.accent, bold = true, top = 12)
        button("⚙️  Tryb „po udarze” – ustawienia") { showSettings() }
        button("📋  Raport dla logopedy") { showReport() }
        button("📈  Postępy (wykresy)") { startActivity(Intent(this, ProgressActivity::class.java)) }
        statusLine()
    }

    private fun mirrorOff() { if (mirror.isOn) mirror.stop(); mirror.visibility = View.GONE }
    private fun mirrorOn() { mirror.visibility = View.VISIBLE; if (!mirror.isOn) mirror.start() }

    // ================================================================== 1. nazywanie z drabinką podpowiedzi

    private class NameRes(val pic: Pic, val cue: Int, val err: String)

    private var nItems: List<Pic> = emptyList()
    private var nIdx = 0
    private var nCue = 0
    private var nFirstErr = ""
    private val nRes = ArrayList<NameRes>()

    private val cueNames = listOf("bez podpowiedzi", "znaczenie", "pierwsza sylaba", "zdanie do dokończenia", "powtórzenie")

    private fun startNaming(items: List<Pic>? = null): Unit = needModel {
        nItems = items ?: StrokeContent.PICS.shuffled().take(sessionLen)
        nIdx = 0; nCue = 0; nFirstErr = ""; nRes.clear()
        showNaming(null)
    }

    private fun cueText(p: Pic, level: Int) = when (level) {
        1 -> "💡 To ${p.cat.title}. ${p.use.cap()}."
        2 -> "💡 Zaczyna się na: „${p.firstSyllable}…”"
        3 -> "💡 ${p.sentence.replace("___", "…")}"
        else -> "💡 Powiedz za mną: ${p.name}"
    }

    private fun speakCue(p: Pic, level: Int): Unit = speak(when (level) {
        1 -> "To ${p.cat.title}. ${p.use}."
        2 -> p.firstSyllable
        3 -> p.sentence.substringBefore("___").trim()
        else -> p.name
    })

    private fun showNaming(msg: String?) {
        val p = nItems[nIdx]
        clear("Nazywanie", { showHub() })
        header("🖼 Nazywanie · ${nIdx + 1} z ${nItems.size}")
        emoji(p.emoji)
        text("Jak to się nazywa?", 22f, bold = true, center = true)
        for (l in 1..nCue) text(cueText(p, l), 18f, R.color.accent_dark, top = 2)
        if (msg != null) text(msg, 16f, R.color.warn, top = 4)
        val fb = box()
        button("🎤 Powiedz nazwę", primary = true) { attemptName(p, fb) }
        row("💡 Podpowiedź" to { if (nCue < 4) { nCue++; showNaming(null); speakCue(p, nCue) } },
            "⏭ Pomiń" to { finishName(p, -1, nFirstErr.ifEmpty { "pominięte" }) })
        hint("Nie spiesz się. Jeśli słowo nie przychodzi – weź podpowiedź. Kolejne podpowiedzi są coraz mocniejsze: " +
            "znaczenie → pierwsza sylaba → zdanie → powtórzenie.")
        statusLine()
    }

    private fun attemptName(p: Pic, fb: LinearLayout) {
        fb.removeAllViews()
        hear(grammar = StrokeContent.ALL_NAMES) { free, lim ->
            val limWords = lim?.let { words(it) }.orEmpty()
            val ok = limWords.any { w -> p.names.any { WordMatcher.normalize(it) == WordMatcher.normalize(w) } } &&
                ((lim?.confidence ?: 1f) >= 0.5f) ||
                p.names.any { n -> words(free).any { WordMatcher.normalize(it) == WordMatcher.normalize(n) } }
            val err = if (ok) "" else errorType(p, free, limWords)
            if (!ok && nFirstErr.isEmpty()) nFirstErr = err
            heardLine(free, fb)
            judge(fb, ok, if (ok) "Brawo – to ${p.name}!" else "Jeszcze nie ($err)") { good ->
                if (good) { speak(p.name); finishName(p, nCue, nFirstErr) }
                else if (nCue < 4) { nCue++; showNaming("Spróbuj jeszcze raz – posłuchaj podpowiedzi."); speakCue(p, nCue) }
                else finishName(p, -1, nFirstErr.ifEmpty { err })
            }
        }
    }

    /** Rodzaj błędu: znaczeniowy (inna rzecz z tej samej grupy), brzmieniowy (podobne brzmienie), inny. */
    private fun errorType(p: Pic, free: VoskEngine.Hypothesis, limWords: List<String>): String {
        val other = (limWords + words(free)).mapNotNull { StrokeContent.picByName(it) }.firstOrNull { it !== p }
        val close = words(free).firstOrNull { w -> p.names.any { WordMatcher.similarity(it, w) >= 0.5f } }
        return when {
            words(free).isEmpty() && limWords.isEmpty() -> "brak odpowiedzi"
            close != null -> "błąd brzmieniowy: „$close”"
            other != null && other.cat == p.cat -> "błąd znaczeniowy: „${other.name}”"
            other != null -> "inne słowo: „${other.name}”"
            else -> "inne słowo: „${words(free).joinToString(" ")}”"
        }
    }

    private fun finishName(p: Pic, cue: Int, err: String) {
        nRes.add(NameRes(p, cue, err))
        nIdx++; nCue = 0; nFirstErr = ""
        if (nIdx < nItems.size) { showNaming(null); return }
        val n = nRes.size
        val ok = nRes.filter { it.cue >= 0 }
        save(StrokeContent.K_NAMING, mapOf(
            "noCue" to pct(nRes.count { it.cue == 0 }, n),
            "passed" to pct(ok.size, n),
            "cue" to (if (ok.isEmpty()) null else ok.map { it.cue.toDouble() }.average()),
            "sem" to nRes.count { it.err.startsWith("błąd znacz") }.toDouble(),
            "phon" to nRes.count { it.err.startsWith("błąd brzm") }.toDouble(),
            "items" to n.toDouble()
        ), nRes.joinToString("; ") { "${it.pic.name}:${it.cue}:${it.err}" })
        val lines = ArrayList<String>()
        lines.add("Nazwane bez podpowiedzi: ${nRes.count { it.cue == 0 }} z $n")
        lines.add("Nazwane z podpowiedzią: ${ok.count { it.cue > 0 }} z $n")
        lines.add("")
        nRes.forEach { r ->
            lines.add("${r.pic.emoji} ${r.pic.name} – " + (if (r.cue >= 0) "✅ ${cueNames[r.cue]}" else "❌") +
                (if (r.err.isNotEmpty() && r.err != "pominięte") "  ·  ${r.err}" else ""))
        }
        val failed = nRes.filter { it.cue != 0 }.map { it.pic }
        summary("Nazywanie", lines, { startNaming(if (failed.isNotEmpty()) failed else null) }, { showHub() })
        if (failed.isNotEmpty()) hint("„Jeszcze raz” powtórzy słowa, które wymagały podpowiedzi.", 4)
    }

    // ================================================================== 2. cechy znaczenia (SFA)

    private var sfaPic: Pic? = null
    private var sfaStep = 0
    private var sfaAnswered = 0
    private var sfaNamed = 0
    private var sfaCount = 0

    private val sfaQuestions = listOf(
        "Do jakiej grupy to należy?", "Do czego to służy? Co to robi?", "Gdzie to można spotkać?",
        "Jak to wygląda?", "Z czym ci się to kojarzy?")

    private fun sfaExample(p: Pic, step: Int) = when (step) {
        0 -> "To ${p.cat.title}."; 1 -> p.use.cap() + "."; 2 -> p.place.cap() + "."; 3 -> p.look.cap() + "."
        else -> "Na przykład: " + p.sentence.replace("___", p.name)
    }

    private fun startSfa(): Unit = needModel {
        sfaCount = 0; sfaAnswered = 0; sfaNamed = 0
        nextSfa()
    }

    private fun nextSfa() {
        if (sfaCount >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_SFA, mapOf("named" to pct(sfaNamed, sfaCount), "features" to sfaAnswered.toDouble() / sfaCount,
                "items" to sfaCount.toDouble()), "")
            summary("Cechy znaczenia", listOf("Obrazki: $sfaCount", "Nazwane po opisaniu cech: $sfaNamed z $sfaCount",
                "Średnio opisanych cech: ${"%.1f".format(sfaAnswered.toDouble() / sfaCount)} z 5"),
                { startSfa() }, { showHub() })
            return
        }
        sfaPic = StrokeContent.PICS.random(); sfaStep = 0; sfaCount++
        showSfa()
    }

    private fun showSfa() {
        val p = sfaPic ?: return
        clear("Cechy znaczenia", { showHub() })
        header("🧩 Cechy znaczenia · obrazek $sfaCount")
        emoji(p.emoji)
        if (sfaStep < sfaQuestions.size) {
            text("${sfaStep + 1}/5  ${sfaQuestions[sfaStep]}", 22f, bold = true, center = true)
            for (s in 0 until sfaStep) hint("✔ ${sfaExample(p, s)}", 0)
            val fb = box()
            button("🎤 Odpowiedz", primary = true) {
                fb.removeAllViews()
                hear { free, _ ->
                    heardLine(free, fb)
                    val ok = words(free).isNotEmpty()
                    if (ok) sfaAnswered++
                    text("Przykładowa odpowiedź: ${sfaExample(p, sfaStep)}", 16f, R.color.accent_dark, top = 4, into = fb)
                    button("Dalej ▶", primary = true, into = fb) { sfaStep++; showSfa() }
                }
                speak(sfaQuestions[sfaStep])
            }
            row("🔊 Przeczytaj pytanie" to { speak(sfaQuestions[sfaStep]) },
                "🤷 Nie wiem" to { text("Przykład: ${sfaExample(p, sfaStep)}", 16f, R.color.accent_dark); speak(sfaExample(p, sfaStep)) })
            button("⏭ Następne pytanie") { sfaStep++; showSfa() }
        } else {
            text("Teraz powiedz, co to jest.", 22f, bold = true, center = true)
            for (s in 0 until 5) hint("✔ ${sfaExample(p, s)}", 0)
            val fb = box()
            button("🎤 Powiedz nazwę", primary = true) {
                fb.removeAllViews()
                hear(grammar = StrokeContent.ALL_NAMES) { free, lim ->
                    val ok = containsAny(free, p.names) || lim?.let { containsAny(it, p.names) } == true
                    heardLine(free, fb)
                    judge(fb, ok, if (ok) "Tak – to ${p.name}!" else "To ${p.name}. Powiedz to jeszcze raz na głos.") { good ->
                        if (good) sfaNamed++
                        speak(p.name); nextSfa()
                    }
                }
            }
            button("💡 Pokaż nazwę") { text(p.name, 30f, R.color.accent_dark, bold = true, center = true); speak(p.name) }
        }
        statusLine()
    }

    // ================================================================== 3. cechy brzmienia (PCA)

    private var pcaPic: Pic? = null
    private var pcaStep = 0
    private var pcaGood = 0
    private var pcaTotal = 0
    private var pcaNamed = 0
    private var pcaCount = 0

    private fun startPca(): Unit = needModel {
        pcaGood = 0; pcaTotal = 0; pcaNamed = 0; pcaCount = 0
        nextPca()
    }

    private fun nextPca() {
        if (pcaCount >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_PCA, mapOf("features" to pct(pcaGood, pcaTotal), "named" to pct(pcaNamed, pcaCount),
                "items" to pcaCount.toDouble()), "")
            summary("Cechy brzmienia", listOf("Trafione cechy brzmienia: $pcaGood z $pcaTotal", "Nazwane: $pcaNamed z $pcaCount"),
                { startPca() }, { showHub() })
            return
        }
        pcaPic = StrokeContent.PICS.random(); pcaStep = 0; pcaCount++
        showPca()
    }

    private fun firstSound(w: String): String {
        val l = w.lowercase()
        for (d in listOf("ch", "cz", "sz", "rz", "dz", "dż", "dź")) if (l.startsWith(d)) return d
        return l.take(1)
    }

    private fun lastSound(w: String) = w.lowercase().takeLast(1)

    private fun choice(options: List<String>, correct: String, onDone: (Boolean) -> Unit) {
        val fb = box()
        val shuffled = options.distinct().shuffled()
        shuffled.chunked(2).forEach { pair ->
            row(*pair.map { o -> o to {
                val ok = o == correct
                fb.removeAllViews()
                text(if (ok) "✅ Dobrze!" else "🟠 Nie – poprawnie: $correct", 18f, if (ok) R.color.good else R.color.warn, bold = true, into = fb)
                button("Dalej ▶", primary = true, into = fb) { onDone(ok) }
                Unit
            } }.toTypedArray(), tall = true)
        }
        root.removeView(fb); root.addView(fb)
    }

    private fun showPca() {
        val p = pcaPic ?: return
        clear("Cechy brzmienia", { showHub() })
        header("🔤 Cechy brzmienia · obrazek $pcaCount")
        emoji(p.emoji)
        val letters = "abcdefghijklmnoprstuwz".map { it.toString() }
        fun next(ok: Boolean) { pcaTotal++; if (ok) pcaGood++; pcaStep++; showPca() }
        when (pcaStep) {
            0 -> {
                text("Na jaką głoskę zaczyna się nazwa?", 22f, bold = true, center = true)
                val c = firstSound(p.name)
                choice((listOf(c) + letters.filter { it != c }.shuffled().take(3)), c) { next(it) }
            }
            1 -> {
                text("Ile sylab ma nazwa?", 22f, bold = true, center = true)
                hint("Możesz wystukać sylaby palcem na stole.")
                choice(listOf("1", "2", "3", "4"), p.syllables.coerceAtMost(4).toString()) { next(it) }
            }
            2 -> {
                text("Na jaką głoskę się kończy?", 22f, bold = true, center = true)
                val c = lastSound(p.name)
                choice((listOf(c) + "aeiouykmnrszt".map { it.toString() }.filter { it != c }.shuffled().take(3)), c) { next(it) }
            }
            3 -> {
                text("Powiedz inne słowo, które zaczyna się tak samo („${firstSound(p.name)}…”).", 20f, bold = true, center = true)
                val fb = box()
                button("🎤 Powiedz słowo", primary = true) {
                    fb.removeAllViews()
                    hear { free, _ ->
                        heardLine(free, fb)
                        val ok = words(free).any { w ->
                            firstSound(w) == firstSound(p.name) && p.names.none { WordMatcher.normalize(it) == WordMatcher.normalize(w) }
                        }
                        judge(fb, ok, if (ok) "Dobrze!" else "Spróbuj słowa na „${firstSound(p.name)}”") { next(it) }
                    }
                }
                button("⏭ Pomiń") { next(false) }
            }
            else -> {
                text("Teraz powiedz nazwę.", 22f, bold = true, center = true)
                hint("Zaczyna się na „${firstSound(p.name)}”, ma ${p.syllables} syl., kończy się na „${lastSound(p.name)}”.", 2)
                val fb = box()
                button("🎤 Powiedz nazwę", primary = true) {
                    fb.removeAllViews()
                    hear(grammar = StrokeContent.ALL_NAMES) { free, lim ->
                        val ok = containsAny(free, p.names) || lim?.let { containsAny(it, p.names) } == true
                        heardLine(free, fb)
                        judge(fb, ok, if (ok) "Tak – to ${p.name}!" else "To ${p.name}.") { good ->
                            if (good) pcaNamed++
                            speak(p.name); nextPca()
                        }
                    }
                }
                button("💡 Pokaż nazwę") { text(p.name, 30f, R.color.accent_dark, bold = true, center = true); speak(p.name) }
            }
        }
        statusLine()
    }

    // ================================================================== 5. sieć czasownika (VNeST)

    private var vVerb: StrokeContent.Verb? = null
    private var vStep = 0
    private var vAnswers = 0
    private var vSentOk = 0
    private var vSentTotal = 0
    private var vWho = ""

    private fun startVnest(): Unit = needModel {
        vVerb = StrokeContent.VERBS.random(); vStep = 0; vAnswers = 0; vSentOk = 0; vSentTotal = 0
        showVnest()
    }

    private fun showVnest() {
        val v = vVerb ?: return
        clear("Sieć czasownika", { showHub() })
        header("🔗 Sieć czasownika: ${v.verb.uppercase()}")
        emoji(v.emoji)
        text(v.verb, 32f, R.color.accent_dark, bold = true, center = true)
        val fb = box()
        when {
            vStep < 6 -> {
                val round = vStep / 2 + 1
                val q = if (vStep % 2 == 0) "Kto ${v.form}? (pomysł $round z 3)" else "Co ${v.form} ${vWho.ifBlank { "ta osoba" }}?"
                text(q, 22f, bold = true, center = true)
                hint("Mów jedno–dwa słowa. Każdy sensowny pomysł jest dobry.", 2)
                button("🎤 Odpowiedz", primary = true) {
                    fb.removeAllViews()
                    hear { free, _ ->
                        heardLine(free, fb)
                        val w = words(free)
                        if (w.isNotEmpty()) vAnswers++
                        val ex = v.pairs[(round - 1) % v.pairs.size]
                        if (vStep % 2 == 0) vWho = if (w.isNotEmpty()) w.joinToString(" ") else ex.first
                        text("Przykład: ${if (vStep % 2 == 0) ex.first else ex.second}", 16f, R.color.accent_dark, top = 4, into = fb)
                        button("Dalej ▶", primary = true, into = fb) { vStep++; showVnest() }
                    }
                    speak(q.substringBefore(" ("))
                }
                button("🤷 Podpowiedz") {
                    val ex = v.pairs[(round - 1) % v.pairs.size]
                    val t = if (vStep % 2 == 0) ex.first else ex.second
                    if (vStep % 2 == 0) vWho = ex.first
                    text("Na przykład: $t", 18f, R.color.accent_dark, into = fb); speak(t)
                }
            }
            vStep < 9 -> {
                val pair = v.pairs[vStep - 6]
                val s = "${pair.first.cap()} ${v.form} ${pair.second}."
                text("Przeczytaj zdanie:", 18f, top = 4)
                text(s, 26f, bold = true, center = true)
                button("🔊 Posłuchaj") { speak(s) }
                button("🎤 Przeczytaj na głos", primary = true) { readSentence(s, fb) { vStep++; showVnest() } }
            }
            vStep == 9 -> {
                val pair = v.pairs[0]
                text("Gdzie ${pair.first} ${v.form} ${pair.second}?  Dlaczego?", 22f, bold = true, center = true)
                button("🎤 Odpowiedz", primary = true) {
                    fb.removeAllViews()
                    hear(long = true) { free, _ ->
                        heardLine(free, fb)
                        if (words(free).isNotEmpty()) vAnswers++
                        text("Przykład: ${v.where.cap()}, ${v.why}.", 16f, R.color.accent_dark, into = fb)
                        button("Dalej ▶", primary = true, into = fb) { vStep++; showVnest() }
                    }
                }
            }
            vStep == 10 -> {
                val pair = v.pairs[0]
                val s = "${pair.first.cap()} ${v.form} ${pair.second} ${v.where}, ${v.why}."
                text("Powiedz całe zdanie:", 18f, top = 4)
                text(s, 24f, bold = true, center = true)
                button("🔊 Posłuchaj") { speak(s) }
                button("🎤 Powiedz", primary = true) { readSentence(s, fb) { vStep++; showVnest() } }
            }
            else -> {
                save(StrokeContent.K_VNEST, mapOf("answers" to vAnswers.toDouble(), "sentences" to pct(vSentOk, vSentTotal)), v.verb)
                summary("Sieć czasownika", listOf("Czasownik: ${v.verb}", "Twoje pomysły: $vAnswers z 7",
                    "Zdania przeczytane dobrze: $vSentOk z $vSentTotal"), { startVnest() }, { showHub() })
                return
            }
        }
        statusLine()
    }

    private fun readSentence(s: String, fb: LinearLayout, next: () -> Unit) {
        fb.removeAllViews()
        hear(long = true) { free, _ ->
            val sc = sentenceScore(s, free)
            heardLine(free, fb)
            val ok = sc >= SentenceMatcher.PASS_SCORE * 100
            judge(fb, ok, "Zgodność: ${sc.roundToInt()}%") { good -> vSentTotal++; if (good) vSentOk++; next() }
        }
    }

    // ================================================================== 6. rozbudowywanie odpowiedzi (RET)

    private var rScene: StrokeContent.Scene? = null
    private var rStep = 0
    private var rStartWords = 0
    private var rEndWords = 0
    private var rFull = false
    private var rCount = 0
    private var rSumStart = 0
    private var rSumEnd = 0
    private var rFullCount = 0

    private fun startRet(): Unit = needModel { rCount = 0; rSumStart = 0; rSumEnd = 0; rFullCount = 0; nextRet() }

    private fun nextRet() {
        if (rCount >= minOf(sessionLen, 4)) {
            save(StrokeContent.K_RET, mapOf("wordsStart" to rSumStart.toDouble() / rCount, "wordsEnd" to rSumEnd.toDouble() / rCount,
                "full" to pct(rFullCount, rCount)), "")
            summary("Rozbudowuj zdanie", listOf("Obrazki: $rCount",
                "Średnia długość na początku: ${"%.1f".format(rSumStart.toDouble() / rCount)} słów",
                "Średnia długość na końcu: ${"%.1f".format(rSumEnd.toDouble() / rCount)} słów",
                "Pełne zdanie samodzielnie: $rFullCount z $rCount"), { startRet() }, { showHub() })
            return
        }
        rScene = StrokeContent.SCENES.random(); rStep = 0; rStartWords = 0; rEndWords = 0; rFull = false; rCount++
        showRet()
    }

    private fun showRet() {
        val sc = rScene ?: return
        clear("Rozbudowuj zdanie", { showHub() })
        header("➕ Rozbudowuj zdanie · obrazek $rCount")
        emoji(sc.emoji)
        val fb = box()
        fun ask(q: String, pair: Pair<String, String>, model: String) {
            text(q, 24f, bold = true, center = true)
            button("🎤 Odpowiedz", primary = true) {
                fb.removeAllViews()
                hear { free, _ ->
                    heardLine(free, fb)
                    val ok = containsAny(free, pair.first.split(" ").filter { it.length > 2 })
                    if (ok) { retModel(model, fb) } else {
                        text("Wybierz:", 18f, bold = true, into = fb)
                        retChoice(pair, model, fb)
                    }
                }
                speak(q)
            }
            button("🤷 Pokaż możliwości") { fb.removeAllViews(); retChoice(pair, model, fb) }
        }
        when (rStep) {
            0 -> {
                text("Co się dzieje na obrazku?", 24f, bold = true, center = true)
                button("🎤 Powiedz", primary = true) {
                    fb.removeAllViews()
                    hear(long = true) { free, _ ->
                        heardLine(free, fb)
                        rStartWords = words(free).size
                        text("Dobrze! Teraz zrobimy to zdanie dłuższe.", 17f, R.color.good, into = fb)
                        button("Dalej ▶", primary = true, into = fb) { rStep = 1; showRet() }
                    }
                    speak("Co się dzieje na obrazku?")
                }
            }
            1 -> ask("Kto?", sc.who, sc.step1)
            2 -> { hint("Masz: ${sc.step1}", 0); ask("Gdzie?", sc.where, sc.step2) }
            3 -> { hint("Masz: ${sc.step2}", 0); ask("Dlaczego?", sc.why, sc.step3) }
            else -> {
                text("Teraz powiedz całe zdanie sam – bez patrzenia.", 22f, bold = true, center = true)
                button("👀 Podejrzyj zdanie") { text(sc.step3, 20f, R.color.accent_dark, into = fb) }
                button("🎤 Powiedz całe zdanie", primary = true) {
                    fb.removeAllViews()
                    hear(long = true) { free, _ ->
                        heardLine(free, fb)
                        rEndWords = words(free).size
                        val s = sentenceScore(sc.step3, free)
                        rFull = s >= 70
                        judge(fb, rFull, "Słów: $rEndWords (na początku: $rStartWords) · zgodność ${s.roundToInt()}%") { good ->
                            rSumStart += rStartWords; rSumEnd += rEndWords; if (good) rFullCount++
                            nextRet()
                        }
                    }
                }
            }
        }
        statusLine()
    }

    private fun retChoice(pair: Pair<String, String>, model: String, fb: LinearLayout) {
        val opts = listOf(pair.first, pair.second).shuffled()
        speak(opts.joinToString(" czy ") + "?")
        opts.forEach { o -> button(o, into = fb) {
            if (o == pair.first) { fb.removeAllViews(); retModel(model, fb) }
            else { text("Nie – spróbuj drugiej możliwości.", 16f, R.color.warn, into = fb) }
        } }
    }

    private fun retModel(model: String, fb: LinearLayout) {
        text("Powiedz za mną:", 16f, top = 6, into = fb)
        text(model, 22f, R.color.accent_dark, bold = true, into = fb)
        speak(model)
        button("🎤 Powtórz zdanie", primary = true, into = fb) {
            hear(long = true) { free, _ ->
                val s = sentenceScore(model, free)
                heardLine(free, fb)
                judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { rStep++; showRet() }
            }
        }
    }

    // ================================================================== 7. odmiana

    private var iItems: List<StrokeContent.Inflect> = emptyList()
    private var iIdx = 0
    private var iGood = 0
    private var iWrongForm = 0

    private fun startInflect(): Unit = needModel {
        iItems = StrokeContent.INFLECT.shuffled().take(sessionLen); iIdx = 0; iGood = 0; iWrongForm = 0
        showInflect()
    }

    private fun showInflect() {
        if (iIdx >= iItems.size) {
            save(StrokeContent.K_INFLECT, mapOf("correct" to pct(iGood, iItems.size), "wrongForm" to iWrongForm.toDouble()), "")
            summary("Odmiana", listOf("Poprawnie: $iGood z ${iItems.size}", "Inna forma tego słowa: $iWrongForm"),
                { startInflect() }, { showHub() })
            return
        }
        val it0 = iItems[iIdx]
        clear("Odmiana", { showHub() })
        header("🔄 Odmiana – ${it0.group.lowercase()} · ${iIdx + 1} z ${iItems.size}")
        text(it0.prompt, 28f, bold = true, center = true, top = 20)
        hint("Dokończ jednym słowem (albo dwoma).", 4)
        val fb = box()
        speak(it0.prompt)
        fun done(ok: Boolean) { if (ok) iGood++; iIdx++; showInflect() }
        button("🎤 Dokończ", primary = true) {
            fb.removeAllViews()
            hear { free, _ ->
                heardLine(free, fb)
                val ok = containsAny(free, it0.answers)
                val wrong = !ok && containsAny(free, it0.wrong)
                if (wrong) iWrongForm++
                judge(fb, ok, if (ok) "Dobrze!" else if (wrong) "To inna forma – poprawnie: ${it0.answers.first()}"
                    else "Poprawnie: ${it0.answers.joinToString(" / ")}") { good -> speak(it0.answers.first()); done(good) }
            }
        }
        button("🤷 Pokaż możliwości") {
            fb.removeAllViews()
            val opts = (listOf(it0.answers.first()) + it0.wrong.take(2)).shuffled()
            opts.forEach { o -> button(o, into = fb) {
                val ok = o == it0.answers.first()
                fb.removeAllViews()
                text(if (ok) "✅ Dobrze! Teraz powiedz to na głos." else "🟠 Poprawnie: ${it0.answers.first()}", 18f,
                    if (ok) R.color.good else R.color.warn, bold = true, into = fb)
                speak(it0.prompt.substringAfterLast(".").trim().trimEnd('…') + " " + it0.answers.first())
                button("Dalej ▶", primary = true, into = fb) { done(false) }
            } }
        }
        statusLine()
    }

    // ================================================================== 8. drille

    private var dSound = "p"
    private var dSets: List<List<String>> = emptyList()
    private var dIdx = 0

    private fun chooseDrillSound() {
        val sounds = StrokeContent.DRILL_SOUNDS
        AlertDialog.Builder(this).setTitle("Pierwsza głoska słów")
            .setItems(sounds.map { "„${it}…”" }.toTypedArray()) { _, w ->
                dSound = sounds[w]
                dSets = StrokeContent.drillSets(dSound)
                dIdx = prefs.getInt("drill_$dSound", 0).coerceIn(0, (dSets.size - 1).coerceAtLeast(0))
                if (dSets.isEmpty()) status("Brak słów dla tej głoski.") else needModel { showDrill() }
            }
            .setNegativeButton("Anuluj", null).show()
    }

    private fun showDrill() {
        val set = dSets[dIdx]
        clear("Drille", { showHub() })
        header("🥁 Drille „$dSound” · zestaw ${dIdx + 1} z ${dSets.size} (${StrokeContent.drillTitle(set)})")
        hint("Przeczytaj wszystkie 10 słów szybko, bez zatrzymywania. Jeśli słowo nie wychodzi – weź oddech i idź dalej. " +
            "Powtarzaj zestaw, aż wyjdzie w 100%.", 2)
        val wordsBox = box()
        set.forEach { text(it, 26f, bold = true, into = wordsBox) }
        val fb = box()
        row("🔊 Wzór" to { speak(set.joinToString(", ")) }, "🪞 Lusterko" to { if (mirror.isOn) mirrorOff() else mirrorOn() })
        button("🎤 Czytaj wszystkie", primary = true) {
            fb.removeAllViews()
            val t0 = System.currentTimeMillis()
            hear(long = true, grammar = set) { free, lim ->
                val h = lim ?: free
                val target = set.joinToString(" ")
                val ev = SentenceMatcher.evaluate(target, h.words, h.wordConfidences)
                wordsBox.removeAllViews()
                ev.words.forEach { wc ->
                    val c = when (wc.status) {
                        SentenceMatcher.WordStatus.OK -> R.color.good
                        SentenceMatcher.WordStatus.UNCLEAR -> R.color.warn
                        else -> R.color.bad
                    }
                    text(wc.word, 26f, c, bold = true, into = wordsBox)
                }
                val score = (ev.score * 100).roundToInt()
                val secs = (System.currentTimeMillis() - t0) / 1000.0
                save(StrokeContent.K_DRILL, mapOf("passed" to score.toDouble(), "time" to secs), "$dSound/${dIdx + 1}")
                val ok = score >= 100
                judge(fb, ok, "Wyraźne słowa: $score%") { good ->
                    if (good && dIdx < dSets.size - 1) {
                        dIdx++; prefs.edit().putInt("drill_$dSound", dIdx).apply()
                        text("🎉 Zestaw opanowany – przechodzimy do następnego.", 17f, R.color.good, into = fb)
                        main.postDelayed({ showDrill() }, 1200)
                    } else showDrill()
                }
            }
        }
        row("⏮ Poprzedni zestaw" to { if (dIdx > 0) { dIdx--; showDrill() } },
            "⏭ Następny zestaw" to { if (dIdx < dSets.size - 1) { dIdx++; prefs.edit().putInt("drill_$dSound", dIdx).apply(); showDrill() } })
        statusLine()
    }

    // ================================================================== 9. patrz, słuchaj, mów razem

    private var imItems: List<String> = emptyList()
    private var imIdx = 0
    private var imStep = 0
    private var imEcho = 0
    private var imAlone = 0

    private val imSteps = listOf(
        "👀 Patrz i słuchaj" to "Patrz na usta w lusterku i słuchaj lektora. Nic nie mów.",
        "🗣 Mów razem z lektorem" to "Mów jednocześnie z lektorem – tak, jakbyście śpiewali razem.",
        "🔁 Powtórz po lektorze" to "Lektor powie, potem mikrofon włączy się sam – powtórz.",
        "💪 Powiedz sam" to "Bez wzoru – powiedz sam.")

    private fun startImitate(): Unit = needModel {
        imItems = StrokeContent.IMITATE.shuffled().take(sessionLen); imIdx = 0; imStep = 0; imEcho = 0; imAlone = 0
        mirrorOn()
        showImitate()
    }

    private fun showImitate() {
        if (imIdx >= imItems.size) {
            mirrorOff()
            save(StrokeContent.K_IMITATE, mapOf("echo" to pct(imEcho, imItems.size), "alone" to pct(imAlone, imItems.size)), "")
            summary("Patrz, słuchaj, mów razem", listOf("Powtórzone po lektorze: $imEcho z ${imItems.size}",
                "Powiedziane samodzielnie: $imAlone z ${imItems.size}"), { startImitate() }, { showHub() })
            return
        }
        val item = imItems[imIdx]
        clear("Patrz, słuchaj, mów razem", { mirrorOff(); showHub() })
        header("👀 ${imIdx + 1} z ${imItems.size} · krok ${imStep + 1} z 4: ${imSteps[imStep].first}")
        text(item, 36f, bold = true, center = true, top = 8)
        hint(imSteps[imStep].second, 2)
        val fb = box()
        fun nextStep() { imStep++; if (imStep >= imSteps.size) { imStep = 0; imIdx++ }; showImitate() }
        when (imStep) {
            0 -> {
                button("▶ Pokaż wzór (2 razy)", primary = true) { val g = gen; speak(item) { main.postDelayed({ if (g == gen) speak(item) }, 700) } }
                button("Dalej ▶") { nextStep() }
            }
            1 -> {
                button("▶ Mówimy razem", primary = true) { speak(item) }
                hint("Możesz powtórzyć kilka razy. Lektor mówi wolno – trzymaj jego tempo.")
                button("Dalej ▶") { nextStep() }
            }
            2, 3 -> {
                button(if (imStep == 2) "▶ Lektor mówi, potem Ty" else "🎤 Powiedz", primary = true) {
                    fb.removeAllViews()
                    val go = {
                        hear(grammar = null) { free, _ ->
                            val s = sentenceScore(item, free)
                            heardLine(free, fb)
                            judge(fb, s >= 80, "Zgodność ${s.roundToInt()}%") { good ->
                                if (good) { if (imStep == 2) imEcho++ else imAlone++ }
                                nextStep()
                            }
                            button("▶ Odsłuchaj siebie", into = fb) { playLast() }
                        }
                    }
                    if (imStep == 2) speak(item) { go() } else go()
                }
            }
        }
        statusLine()
    }

    // ================================================================== 10. terapia melodyczna

    private var mItems: List<StrokeContent.MitPhrase> = emptyList()
    private var mIdx = 0
    private var mStep = 0
    private var mAlone = 0
    private var mAnswer = 0
    private var mTaps = 0

    private val mSteps = listOf(
        "Posłuchaj i stukaj" to "Słuchaj melodii. Lewą ręką stukaj w duży przycisk przy każdej sylabie.",
        "Nuć razem" to "Nuć „mmm” razem z melodią i dalej stukaj.",
        "Śpiewaj ze słowami" to "Śpiewaj słowa razem z melodią: wyższe sylaby wyżej, reszta niżej.",
        "Melodia zaczyna, Ty kończysz" to "Melodia zagra początek – zaśpiewaj cały zwrot.",
        "Zaśpiewaj sam" to "Bez melodii – zaśpiewaj zwrot sam, stukając sylaby.",
        "Powiedz zwyczajnie" to "Powiedz zwrot zwykłym głosem, ale dalej powoli i z rytmem.",
        "Odpowiedz na pytanie" to "Lektor zada pytanie – odpowiedz tym zwrotem.")

    private fun startMit(): Unit = needModel {
        mItems = StrokeContent.MIT.shuffled().take(minOf(sessionLen, 5)); mIdx = 0; mStep = 0; mAlone = 0; mAnswer = 0
        showMit()
    }

    private fun showMit() {
        if (mIdx >= mItems.size) {
            save(StrokeContent.K_MIT, mapOf("alone" to pct(mAlone, mItems.size), "answer" to pct(mAnswer, mItems.size)), "")
            summary("Terapia melodyczna", listOf("Zwroty: ${mItems.size}", "Zaśpiewane / powiedziane samodzielnie: $mAlone",
                "Odpowiedzi na pytanie: $mAnswer"), { startMit() }, { showHub() })
            return
        }
        val m = mItems[mIdx]
        val pattern = VoiceContent.melodicPattern(m.phrase)
        clear("Terapia melodyczna", { showHub() })
        header("🎶 ${mIdx + 1} z ${mItems.size} · krok ${mStep + 1} z ${mSteps.size}: ${mSteps[mStep].first}")
        // sylaby: wysokie wyżej
        val high = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val low = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val views = pattern.map { (syl, hi) ->
            val tv = TextView(this).apply { text = syl; textSize = 26f * scale; setPadding(dp(4), 0, dp(4), 0); setTextColor(color(R.color.text)) }
            val ghost = TextView(this).apply { text = syl; textSize = 26f * scale; setPadding(dp(4), 0, dp(4), 0); visibility = View.INVISIBLE }
            if (hi) { high.addView(tv); low.addView(ghost) } else { high.addView(ghost); low.addView(tv) }
            tv
        }
        if (mStep < 6) { root.addView(high); root.addView(low) }
        hint(mSteps[mStep].second, 6)
        val fb = box()
        fun animate(count: Int = pattern.size) {
            views.forEach { it.setTextColor(color(R.color.text)) }
            val g = gen
            for (i in 0 until count) main.postDelayed({
                if (g != gen) return@postDelayed
                views.forEachIndexed { j, v -> v.setTextColor(color(if (j == i) R.color.accent else R.color.text)) }
                vibrate()
            }, i * 600L)
        }
        fun nextStep() { mStep++; if (mStep >= mSteps.size) { mStep = 0; mIdx++ }; showMit() }
        mTaps = 0
        val tapBtn: Button? = if (mStep <= 4) Button(this).apply {
            text = "👋 Stukaj"; textSize = 26f * scale; isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)).apply { topMargin = dp(8) }
            setOnClickListener { mTaps++; text = "👋 Stukaj ($mTaps / ${pattern.size})"; vibrate(40) }
        } else null
        when (mStep) {
            0, 1, 2 -> {
                button("▶ Zagraj melodię", primary = true) {
                    mTaps = 0; tapBtn?.text = "👋 Stukaj"
                    playTones(pattern.map { it.second }, 480); animate()
                }
                if (mStep == 2) button("🔊 Posłuchaj słów") { speak(m.phrase) }
                button("Dalej ▶") { nextStep() }
            }
            3, 4 -> {
                button(if (mStep == 3) "▶ Melodia zaczyna, potem Ty" else "🎤 Zaśpiewaj", primary = true) {
                    fb.removeAllViews()
                    val go = {
                        hear(long = true) { free, _ ->
                            val s = sentenceScore(m.phrase, free)
                            heardLine(free, fb)
                            judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { good -> if (good && mStep == 4) mAlone++; nextStep() }
                        }
                    }
                    if (mStep == 3) {
                        val half = (pattern.size / 2).coerceAtLeast(1)
                        playTones(pattern.take(half).map { it.second }, 480); animate(half)
                        val g = gen
                        main.postDelayed({ if (g == gen) go() }, half * 600L + 200)
                    } else go()
                }
            }
            5 -> {
                text(m.phrase, 30f, bold = true, center = true)
                button("🎤 Powiedz", primary = true) {
                    fb.removeAllViews()
                    hear { free, _ ->
                        val s = sentenceScore(m.phrase, free)
                        heardLine(free, fb)
                        judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { nextStep() }
                    }
                }
            }
            else -> {
                text(m.question, 24f, bold = true, center = true, top = 10)
                speak(m.question)
                button("🔊 Pytanie jeszcze raz") { speak(m.question) }
                button("🎤 Odpowiedz", primary = true) {
                    fb.removeAllViews()
                    hear { free, _ ->
                        val s = sentenceScore(m.phrase, free)
                        heardLine(free, fb)
                        judge(fb, s >= 70, if (s >= 70) "Dobrze!" else "Odpowiedź: „${m.phrase}”") { good -> if (good) mAnswer++; nextStep() }
                    }
                }
                button("💡 Podpowiedź (melodia)") { playTones(pattern.map { it.second }, 480) }
            }
        }
        tapBtn?.let { root.addView(it) }
        statusLine()
    }

    // ================================================================== 11. mowa automatyczna

    private var aIdx = 0
    private var aItems: List<SpontaneousContent.Series> = emptyList()
    private var aScores = ArrayList<Double>()

    private fun startAuto(): Unit = needModel {
        aItems = SpontaneousContent.SERIES.shuffled().take(minOf(sessionLen, 5)); aIdx = 0; aScores = ArrayList()
        showAuto()
    }

    private fun showAuto() {
        if (aIdx >= aItems.size) {
            val avg = aScores.average().takeIf { !it.isNaN() } ?: 0.0
            save(StrokeContent.K_AUTO, mapOf("passed" to avg), "")
            summary("Mowa automatyczna", listOf("Średnia zgodność: ${avg.roundToInt()}%"), { startAuto() }, { showHub() })
            return
        }
        val s = aItems[aIdx]
        clear("Mowa automatyczna", { showHub() })
        header("🔁 ${aIdx + 1} z ${aItems.size}")
        text(s.prompt, 26f, bold = true, center = true, top = 10)
        val starter = if (s.proverb) "" else s.expected.split(" ").take(2).joinToString(" ")
        hint(if (s.proverb) "Lektor zacznie przysłowie – dokończ je." else "Lektor powie początek: „$starter…” – mów dalej, równo, jak piosenkę.", 4)
        val fb = box()
        button("▶ Zaczynamy", primary = true) {
            fb.removeAllViews()
            speak(if (s.proverb) s.prompt.trimEnd('…') else starter) {
                hear(long = true) { free, _ ->
                    val sc = sentenceScore(s.expected, free)
                    heardLine(free, fb)
                    judge(fb, sc >= 70, "Zgodność ${sc.roundToInt()}%") { good -> aScores.add(if (good) maxOf(sc, 70.0) else sc); aIdx++; showAuto() }
                }
            }
        }
        button("💡 Pokaż całość") { text(s.expected, 18f, R.color.accent_dark, into = fb) }
        statusLine()
    }

    // ================================================================== 12. skrypty

    private fun loadScripts(): MutableList<StrokeContent.Script> {
        val raw = prefs.getString("scripts", null) ?: return StrokeContent.DEFAULT_SCRIPTS.toMutableList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it).let { o -> StrokeContent.Script(o.getString("t"), o.getString("x")) } }.toMutableList()
        }.getOrElse { StrokeContent.DEFAULT_SCRIPTS.toMutableList() }
    }

    private fun storeScripts(list: List<StrokeContent.Script>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.title).put("x", it.text)) }
        prefs.edit().putString("scripts", a.toString()).apply()
    }

    private fun showScripts() {
        clear("Moje skrypty", { showHub() })
        header("📜 Moje skrypty")
        hint("Skrypt to krótka wypowiedź na typową sytuację. Ćwiczysz ją w 5 etapach – od czytania z lektorem do mówienia z pamięci. " +
            "Zmień skrypty na swoje (imię, adres, ulubione zakupy) – przytrzymaj, żeby edytować.", 2)
        val list = loadScripts()
        list.forEachIndexed { i, s ->
            val stage = prefs.getInt("script_stage_$i", 0)
            button("${s.title}  ·  etap ${stage + 1}/5") { needModel { practiceScript(i, stage) } }.setOnLongClickListener {
                editScript(i); true
            }
        }
        button("➕ Nowy skrypt", primary = true) { editScript(-1) }
    }

    private fun editScript(index: Int) {
        val list = loadScripts()
        val cur = list.getOrNull(index)
        clear("Edycja skryptu", { showScripts() })
        header(if (cur == null) "➕ Nowy skrypt" else "✏️ Edycja skryptu")
        val t = editField("Tytuł, np. „U lekarza”", value = cur?.title ?: "")
        val x = editField("Treść: 2–4 krótkie zdania", multi = true, value = cur?.text ?: "")
        hint("Słowa w nawiasach kwadratowych, np. [imię], nie są sprawdzane – wpisz w nie swoje dane.", 4)
        button("💾 Zapisz", primary = true) {
            val title = t.text.toString().trim(); val body = x.text.toString().trim()
            if (title.isEmpty() || body.isEmpty()) return@button
            if (cur == null) list.add(StrokeContent.Script(title, body)) else {
                list[index] = StrokeContent.Script(title, body); prefs.edit().putInt("script_stage_$index", 0).apply()
            }
            storeScripts(list); showScripts()
        }
        if (cur != null) button("🗑 Usuń") {
            list.removeAt(index)
            val e = prefs.edit()
            for (j in index until list.size + 1) e.putInt("script_stage_$j", prefs.getInt("script_stage_${j + 1}", 0))
            e.apply()
            storeScripts(list); showScripts()
        }
    }

    private val scriptStages = listOf("Czytaj z lektorem", "Czytaj sam", "Z lukami", "Z większymi lukami", "Z pamięci")

    private fun gapped(text: String, stage: Int): String {
        if (stage <= 1) return text
        if (stage >= 4) return "(z pamięci)"
        var n = 0
        return text.split(" ").joinToString(" ") { w ->
            n++
            val core = w.trimEnd('.', ',', '?', '!')
            val punct = w.substring(core.length)
            val hide = if (stage == 2) n % 3 == 0 else n % 2 == 0
            if (hide && core.length > 2 && !core.startsWith("[")) core.take(1) + "…" + punct else w
        }
    }

    private fun practiceScript(index: Int, stage: Int) {
        val s = loadScripts().getOrNull(index) ?: return
        clear("Skrypt", { showScripts() })
        header("📜 ${s.title} · etap ${stage + 1}/5: ${scriptStages[stage]}")
        text(gapped(s.text, stage), 22f, bold = true, top = 6)
        val fb = box()
        val checkable: (String) -> Boolean = { !it.contains("[") && !it.contains("]") }
        val go = {
            hear(long = true) { free, _ ->
                val sc = sentenceScore(s.text.replace(Regex("\\[[^\\]]*\\]"), " "), free, checkable)
                heardLine(free, fb)
                val ok = sc >= 85
                save(StrokeContent.K_SCRIPT, mapOf("score" to sc, "stage" to (stage + 1).toDouble()), s.title)
                judge(fb, ok, "Zgodność ${sc.roundToInt()}%" + if (ok && stage < 4) " – możesz przejść do etapu ${stage + 2}" else "") { good ->
                    val next = if (good) (stage + 1).coerceAtMost(4) else stage
                    prefs.edit().putInt("script_stage_$index", next).apply()
                    practiceScript(index, next)
                }
            }
        }
        if (stage == 0) {
            button("▶ Lektor czyta, potem Ty", primary = true) { fb.removeAllViews(); speak(s.text) { go() } }
        } else {
            button("🎤 Powiedz skrypt", primary = true) { fb.removeAllViews(); go() }
            if (stage >= 2) button("👀 Podejrzyj całość") { text(s.text, 17f, R.color.accent_dark, into = fb) }
        }
        row("⏮ Etap niżej" to { practiceScript(index, (stage - 1).coerceAtLeast(0)) },
            "⏭ Etap wyżej" to { practiceScript(index, (stage + 1).coerceAtMost(4)) })
        statusLine()
    }

    // ================================================================== 13. tablica komunikacyjna

    private fun ownPhrases(): MutableList<String> =
        (prefs.getString("board", "") ?: "").split("\n").filter { it.isNotBlank() }.toMutableList()

    private fun showBoard() {
        clear("Tablica komunikacyjna", { showHub() })
        header("🗂 Tablica – dotknij, a lektor powie")
        button("🪪 Karta „Mam afazję”", primary = true) { showCard() }
        val all = StrokeContent.BOARD + ownPhrases().map { "⭐" to it }
        all.chunked(2).forEach { pair ->
            row(*pair.map { (e, t) -> "$e\n$t" to { speak(t) } }.toTypedArray(), wrap = true)
        }
        hint("Własne zwroty (⭐) – dodaj poniżej. Usuwanie: przycisk „Usuń własne”.", 10)
        val f = editField("Nowy zwrot, np. „Chcę zadzwonić do Ani”")
        row("➕ Dodaj" to {
            val t = f.text.toString().trim()
            if (t.isNotEmpty()) { prefs.edit().putString("board", (ownPhrases() + t).joinToString("\n")).apply(); showBoard() }
        }, "🗑 Usuń własne" to { deleteOwnPhrase() })
    }

    private fun deleteOwnPhrase() {
        val own = ownPhrases()
        if (own.isEmpty()) return
        AlertDialog.Builder(this).setTitle("Usuń zwrot")
            .setItems(own.toTypedArray()) { _, w -> own.removeAt(w); prefs.edit().putString("board", own.joinToString("\n")).apply(); showBoard() }
            .setNegativeButton("Anuluj", null).show()
    }

    private fun showCard() {
        clear("Karta", { showBoard() })
        text("🪪", 60f, center = true)
        text(StrokeContent.CARD_TEXT, 26f, bold = true, top = 10)
        button("🔊 Przeczytaj na głos", primary = true) { speak(StrokeContent.CARD_TEXT.replace("\n", " ")) }
        hint("Pokaż ekran rozmówcy albo zrób zrzut ekranu i miej go zawsze pod ręką.", 8)
    }

    // ================================================================== 14. dla opiekuna

    private fun showCaregiver() {
        clear("Dla opiekuna", { showHub() })
        header("🤝 Jak rozmawiać z osobą z afazją")
        StrokeContent.CAREGIVER_TIPS.forEach { text(it, 17f, top = 6) }
        text("Ocena przez opiekuna", 19f, R.color.accent, bold = true, top = 14)
        hint("Gdy mowa jest bardzo niewyraźna, rozpoznawanie w telefonie może się mylić. Po włączeniu tej opcji po każdej próbie " +
            "pojawią się przyciski „✓ Dobrze / ✗ Jeszcze nie” – ostateczną ocenę daje opiekun.", 2)
        CheckBox(this).apply {
            text = "Ocena przez opiekuna"; textSize = 18f * scale; isChecked = caregiver
            setOnCheckedChangeListener { _, b -> prefs.edit().putBoolean("caregiver", b).apply() }
            root.addView(this)
        }
    }

    // ================================================================== 15. rozumienie

    private var cMode = 0
    private var cIdx = 0
    private var cGood = 0
    private var cTotal = 0
    private var cTarget: List<Pic> = emptyList()
    private var cTapped = ArrayList<Pic>()

    private val compModes = listOf("Słowo – wskaż obrazek", "Dwa słowa po kolei", "Do czego służy? – wskaż", "Pytania tak / nie")

    private fun chooseComprehension() {
        clear("Rozumienie ze słuchu", { showHub() })
        header("👂 Rozumienie ze słuchu")
        hint("Lektor mówi, a Ty wskazujesz. Nic nie trzeba mówić. Trudność rośnie z poziomem.", 2)
        compModes.forEachIndexed { i, t -> button("${i + 1}. $t", primary = i == 0) { cMode = i; cIdx = 0; cGood = 0; cTotal = 0; showComp() } }
    }

    private fun options(target: List<Pic>, n: Int = 4): List<Pic> {
        val sameCat = StrokeContent.PICS.filter { p -> target.none { it === p } && p.cat == target.first().cat }.shuffled().take(1)
        val rest = StrokeContent.PICS.filter { p -> target.none { it === p } && sameCat.none { it === p } }.shuffled()
        return (target + sameCat + rest).take(maxOf(n, target.size + 2)).shuffled()
    }

    private fun showComp() {
        if (cIdx >= sessionLen) {
            save(StrokeContent.K_COMPREHEND, mapOf("correct" to pct(cGood, cTotal), "level" to (cMode + 1).toDouble()), compModes[cMode])
            summary("Rozumienie", listOf("${compModes[cMode]}: $cGood z $cTotal"), { showComp0() }, { chooseComprehension() })
            return
        }
        clear("Rozumienie", { chooseComprehension() })
        header("👂 ${compModes[cMode]} · ${cIdx + 1} z $sessionLen")
        val fb = box()
        fun result(ok: Boolean, correct: String) {
            cTotal++; if (ok) cGood++
            fb.removeAllViews()
            text(if (ok) "✅ Dobrze!" else "🟠 Poprawnie: $correct", 20f, if (ok) R.color.good else R.color.warn, bold = true, into = fb)
            button("Dalej ▶", primary = true, into = fb) { cIdx++; showComp() }
        }
        if (cMode == 3) {
            val (q, ans) = StrokeContent.YES_NO.shuffled().first()
            val say = { speak(q) }
            say()
            button("🔊 Powtórz pytanie") { say() }
            row("👍 Tak" to { result(ans, if (ans) "Tak" else "Nie") }, "👎 Nie" to { result(!ans, if (ans) "Tak" else "Nie") }, tall = true)
            root.removeView(fb); root.addView(fb)
            return
        }
        cTarget = StrokeContent.PICS.shuffled().take(if (cMode == 1) 2 else 1)
        cTapped = ArrayList()
        val phrase = when (cMode) {
            0 -> cTarget[0].name
            1 -> "${cTarget[0].name}, a potem ${cTarget[1].name}"
            else -> "Pokaż to, co… ${cTarget[0].use}"
        }
        val say = { speak(phrase) }
        say()
        button("🔊 Powtórz") { say() }
        if (cMode == 1) hint("Dotknij obu obrazków w tej kolejności.", 2)
        val opts = options(cTarget, if (cMode == 1) 6 else 4)
        opts.chunked(2).forEach { pair ->
            row(*pair.map { p -> p.emoji to {
                if (cMode == 1) {
                    cTapped.add(p)
                    if (cTapped.size == 2) result(cTapped[0] === cTarget[0] && cTapped[1] === cTarget[1],
                        "${cTarget[0].emoji} ${cTarget[0].name}, ${cTarget[1].emoji} ${cTarget[1].name}")
                    else status("Wybrano: ${p.emoji} – teraz drugi")
                } else result(p === cTarget[0], "${cTarget[0].emoji} ${cTarget[0].name}")
            } }.toTypedArray(), tall = true)
        }
        root.removeView(fb); root.addView(fb)
        statusLine()
    }

    private fun showComp0() { cIdx = 0; cGood = 0; cTotal = 0; showComp() }

    // ================================================================== 16. czytanie

    private var rdMode = 0
    private var rdIdx = 0
    private var rdGood = 0
    private val readModes = listOf("Słowo – wskaż obrazek", "Opis – wskaż obrazek", "Która pisownia?")

    private fun chooseReading() {
        clear("Czytanie", { showHub() })
        header("📖 Czytanie (po cichu)")
        hint("Przeczytaj w myślach i wskaż odpowiedź. Lektor potem przeczyta poprawnie.", 2)
        readModes.forEachIndexed { i, t -> button("${i + 1}. $t", primary = i == 0) { rdMode = i; rdIdx = 0; rdGood = 0; showRead() } }
    }

    private fun showRead() {
        if (rdIdx >= sessionLen) {
            save(StrokeContent.K_READ, mapOf("correct" to pct(rdGood, rdIdx), "level" to (rdMode + 1).toDouble()), readModes[rdMode])
            summary("Czytanie", listOf("${readModes[rdMode]}: $rdGood z $rdIdx"), { rdIdx = 0; rdGood = 0; showRead() }, { chooseReading() })
            return
        }
        clear("Czytanie", { chooseReading() })
        header("📖 ${readModes[rdMode]} · ${rdIdx + 1} z $sessionLen")
        val fb = box()
        fun result(ok: Boolean, read: String, correct: String) {
            if (ok) rdGood++
            fb.removeAllViews()
            text(if (ok) "✅ Dobrze!" else "🟠 Poprawnie: $correct", 20f, if (ok) R.color.good else R.color.warn, bold = true, into = fb)
            speak(read)
            button("Dalej ▶", primary = true, into = fb) { rdIdx++; showRead() }
        }
        if (rdMode == 2) {
            val (sent, good, bad) = StrokeContent.HOMOPHONES.random()
            text(sent, 26f, bold = true, center = true, top = 10)
            row(*listOf(good, bad).shuffled().map { o -> o to { result(o == good, sent.replace("___", good), good) } }.toTypedArray(), tall = true)
            root.removeView(fb); root.addView(fb)
            return
        }
        val target = StrokeContent.PICS.random()
        val shown = if (rdMode == 0) target.name else "${target.use.cap()}. ${target.look.cap()}."
        text(shown, if (rdMode == 0) 36f else 24f, bold = true, center = true, top = 10)
        options(listOf(target)).chunked(2).forEach { pair ->
            row(*pair.map { p -> p.emoji to { result(p === target, shown, "${target.emoji} ${target.name}") } }.toTypedArray(), tall = true)
        }
        root.removeView(fb); root.addView(fb)
    }

    // ================================================================== 17. pisanie

    private var wMode = 0
    private var wIdx = 0
    private var wGood = 0
    private var wPic: Pic? = null
    private var wCopies = 0
    private var wBuilt = StringBuilder()
    private val writeModes = listOf("Przepisz i zapamiętaj", "Ułóż słowo z liter", "Dyktando")

    private fun chooseWriting() {
        clear("Pisanie", { showHub() })
        header("✏️ Pisanie")
        hint("Przepisz i zapamiętaj: słowo przepisujesz 3 razy, potem piszesz je z pamięci. " +
            "Ułóż z liter: dotykaj liter po kolei. Dyktando: lektor mówi słowo, Ty je piszesz.", 2)
        writeModes.forEachIndexed { i, t -> button("${i + 1}. $t", primary = i == 0) { wMode = i; wIdx = 0; wGood = 0; nextWrite() } }
    }

    private fun nextWrite() {
        if (wIdx >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_WRITE, mapOf("correct" to pct(wGood, wIdx), "level" to (wMode + 1).toDouble()), writeModes[wMode])
            summary("Pisanie", listOf("${writeModes[wMode]}: $wGood z $wIdx"), { wIdx = 0; wGood = 0; nextWrite() }, { chooseWriting() })
            return
        }
        wPic = StrokeContent.PICS.filter { it.name.length <= 9 }.random(); wCopies = 0; wBuilt = StringBuilder()
        showWrite()
    }

    private fun sameWord(a: String, b: String) = a.trim().lowercase(Locale("pl")) == b.trim().lowercase(Locale("pl"))

    private fun showWrite() {
        val p = wPic ?: return
        clear("Pisanie", { chooseWriting() })
        header("✏️ ${writeModes[wMode]} · ${wIdx + 1}")
        val fb = box()
        fun done(ok: Boolean) {
            if (ok) wGood++
            fb.removeAllViews()
            text(if (ok) "✅ Dobrze: ${p.name}" else "🟠 Poprawnie: ${p.name}", 22f, if (ok) R.color.good else R.color.warn, bold = true, into = fb)
            speak(p.name)
            button("Dalej ▶", primary = true, into = fb) { wIdx++; nextWrite() }
        }
        when (wMode) {
            0 -> {
                emoji(p.emoji)
                if (wCopies < 3) {
                    text(p.name, 36f, bold = true, center = true)
                    hint("Przepisz słowo (${wCopies + 1} z 3).", 2)
                    val f = editField("tu wpisz")
                    button("✔ Sprawdź", primary = true) {
                        if (sameWord(f.text.toString(), p.name)) { wCopies++; showWrite() }
                        else { fb.removeAllViews(); text("Sprawdź litery i popraw.", 17f, R.color.warn, into = fb) }
                    }
                } else {
                    hint("Teraz napisz to słowo z pamięci.", 2)
                    val f = editField("tu wpisz")
                    button("✔ Sprawdź", primary = true) { done(sameWord(f.text.toString(), p.name)) }
                }
            }
            1 -> {
                emoji(p.emoji)
                text(if (wBuilt.isEmpty()) "…" else wBuilt.toString(), 34f, R.color.accent_dark, bold = true, center = true)
                val letters = p.name.toList().map { it.toString() }.shuffled()
                letters.chunked(4).forEach { ch -> row(*ch.map { l -> l to { wBuilt.append(l); if (wBuilt.length == p.name.length) done(sameWord(wBuilt.toString(), p.name)) else showWrite() } }.toTypedArray()) }
                row("⌫ Cofnij" to { if (wBuilt.isNotEmpty()) wBuilt.setLength(wBuilt.length - 1); showWrite() })
            }
            else -> {
                text("🔊", 60f, center = true)
                speak(p.name)
                button("🔊 Powtórz słowo") { speak(p.name) }
                button("🖼 Pokaż obrazek") { text(p.emoji, 60f, center = true, into = fb) }
                val f = editField("napisz, co słyszysz")
                button("✔ Sprawdź", primary = true) { done(sameWord(f.text.toString(), p.name)) }
            }
        }
        root.removeView(fb); root.addView(fb)
    }

    // ================================================================== 18. ustawienia

    private fun showSettings() {
        clear("Ustawienia", { showHub() })
        header("⚙️ Tryb „po udarze”")
        fun check(label: String, key: String, def: Boolean, desc: String) {
            CheckBox(this).apply {
                text = label; textSize = 18f * scale; isChecked = prefs.getBoolean(key, def)
                setOnCheckedChangeListener { _, b -> prefs.edit().putBoolean(key, b).apply(); if (key == "slow") applyRate(); if (key == "big") showSettings() }
                root.addView(this)
            }
            hint(desc, 0)
        }
        check("Duże litery i przyciski", "big", true, "Łatwiej trafić palcem, także lewą ręką.")
        check("Dłuższy czas na odpowiedź", "longWait", true, "Mikrofon czeka do 15 s na początek mowy i dłużej na koniec.")
        check("Wolniejszy lektor", "slow", true, "Lektor mówi wolniej i wyraźniej.")
        check("Ocena przez opiekuna", "caregiver", false, "Po każdej próbie opiekun zatwierdza: dobrze / jeszcze nie.")
        text("Długość sesji", 18f, bold = true, top = 12)
        row(*listOf(5, 8, 12, 20).map { n -> (if (n == sessionLen) "● $n" else "$n") to { prefs.edit().putInt("session", n).apply(); showSettings() } }.toTypedArray())
        hint("Tyle obrazków / pytań w jednej serii. Przy zmęczeniu wybierz mniej.", 0)
        button("🔊 Głos lektora") { LectorVoiceDialog.show(this) { tts.shutdown(); ttsReady = false; tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this)) } }
    }

    // ================================================================== 19. wyraźna mowa krok po kroku

    private fun showClearStairs() {
        clear("Wyraźna mowa", { showHub() })
        mirrorOff()
        header("🪜 Wyraźna mowa krok po kroku")
        hint("Mów wolniej, głośniej i wyraźniej niż zwykle – „przesadnie wyraźnie”. Idź po kolei: poziom jest zaliczony " +
            "przy ${StrokeContent.CLEAR_PASS_PCT.roundToInt()}%. Opis obrazka i rozmowę oceniasz sam po odsłuchaniu nagrania.", 2)
        val all = SpontaneousHistory.load(this)
        fun last(lv: ClearLevel) = all.lastOrNull { it.task == StrokeContent.clearKey(lv) }?.value("passed")
        val current = ClearLevel.values().firstOrNull { (last(it) ?: 0.0) < StrokeContent.CLEAR_PASS_PCT } ?: ClearLevel.TALK
        ClearLevel.values().forEachIndexed { i, lv ->
            val p = last(lv)
            val mark = when { p != null && p >= StrokeContent.CLEAR_PASS_PCT -> "✅"; lv == current -> "▶"; else -> "○" }
            button("$mark  ${i + 1}. ${lv.icon} ${lv.title}" + (p?.let { "  ·  ${it.roundToInt()}%" } ?: ""), primary = lv == current) { openClear(lv) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (title == "Wyraźna mowa") showClearStairs()
    }

    private fun openClear(lv: ClearLevel) {
        val items = StrokeContent.CLEAR_ITEMS[lv].orEmpty()
        if (lv.selfCheck) { selfItems = items.shuffled().take(3); selfIdx = 0; selfGood = 0; selfLevel = lv; showSelf(); return }
        startActivity(Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_MODE, if (lv.sentences) ExerciseLists.MODE_SENTENCES else ExerciseLists.MODE_WORDS)
            .putStringArrayListExtra(MainActivity.EXTRA_WORDS, ArrayList(items.shuffled()))
            .putExtra(MainActivity.EXTRA_LIST_NAME, "Wyraźna mowa – ${lv.title.lowercase()}")
            .putExtra(MainActivity.EXTRA_HISTORY_KEY, StrokeContent.clearKey(lv)))
    }

    private var selfItems: List<String> = emptyList()
    private var selfIdx = 0
    private var selfGood = 0
    private var selfLevel: ClearLevel? = null

    private fun showSelf() {
        val lv = selfLevel ?: return
        if (selfIdx >= selfItems.size) {
            val p = pct(selfGood, selfItems.size)
            save(StrokeContent.clearKey(lv), mapOf("passed" to p), "samoocena")
            summary("Wyraźna mowa – ${lv.title.lowercase()}", listOf("Wyszło: $selfGood z ${selfItems.size} (${p.roundToInt()}%)"),
                { openClear(lv) }, { showClearStairs() })
            return
        }
        val item = selfItems[selfIdx]
        clear("Wyraźna mowa – ${lv.title.lowercase()}", { showClearStairs() })
        header("${lv.icon} ${lv.title} · ${selfIdx + 1} z ${selfItems.size}")
        if (lv == ClearLevel.PICTURE) { emoji(item); text("Opowiedz, co widzisz – 2–3 zdania.", 20f, bold = true, center = true) }
        else text(item, 22f, bold = true)
        hint("Wolno, głośno, wyraźnie. Na końcu odsłuchaj nagranie i oceń, czy obcy człowiek by Cię zrozumiał.", 4)
        val fb = box()
        row("🎤 Nagraj" to {
            listen(true) { pcm -> if (pcm != null) { status("Nagrane – odsłuchaj i oceń.", R.color.text); playLast() } }
        }, "▶ Odsłuchaj" to { playLast() })
        text("Czy było wyraźnie?", 18f, bold = true, top = 10)
        row("👍 Tak" to { selfGood++; selfIdx++; showSelf() }, "👎 Jeszcze nie" to { selfIdx++; showSelf() })
        root.removeView(fb); root.addView(fb)
        statusLine()
    }

    // ================================================================== 20. raport dla logopedy

    private fun showReport() {
        clear("Raport", { showHub() })
        header("📋 Raport dla logopedy (ostatnie 14 dni)")
        val report = buildReport()
        text(report, 15f, top = 6)
        button("📤 Udostępnij (e-mail, komunikator)", primary = true) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Lepsza Mowa – raport po udarze")
                putExtra(Intent.EXTRA_TEXT, report)
            }, "Udostępnij raport"))
        }
    }

    private fun buildReport(): String {
        val since = System.currentTimeMillis() - 14L * 24 * 3600 * 1000
        val all = SpontaneousHistory.load(this).filter { it.task.startsWith("STROKE_") && it.time >= since }
        if (all.isEmpty()) return "Brak ćwiczeń z modułu „Po udarze” w ostatnich 14 dniach."
        val sb = StringBuilder()
        val days = all.map { SpontaneousHistory.dayStart(it.time) }.toSet().size
        sb.append("Dni z ćwiczeniami: $days, serii ćwiczeń: ${all.size}\n")
        val tryb = mutableListOf<String>()
        if (caregiver) tryb.add("ocena przez opiekuna")
        if (longWait) tryb.add("dłuższy czas na odpowiedź")
        if (tryb.isNotEmpty()) sb.append("Ustawienia: ${tryb.joinToString(", ")}\n")
        for ((key, list) in all.groupBy { it.task }) {
            val info = ExerciseRegistry.get(key)
            sb.append("\n${info?.icon ?: "•"} ${info?.title ?: key} – serii: ${list.size}\n")
            info?.metrics?.forEach { m ->
                val v = list.mapNotNull { it.value(m.key) }
                if (v.isNotEmpty()) sb.append("   ${m.label}: pierwsza ${fmt(v.first())}, ostatnia ${fmt(v.last())}, średnio ${fmt(v.average())} ${m.unit}\n")
            }
            if (key == StrokeContent.K_NAMING) {
                val items = list.flatMap { e -> e.json.optString("detail").split("; ").filter { it.contains(":") } }
                val hard = items.filter { it.split(":").getOrNull(1)?.toIntOrNull()?.let { c -> c != 0 } ?: false }
                    .map { it.substringBefore(":") }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(10)
                if (hard.isNotEmpty()) sb.append("   Słowa sprawiające trudność: ${hard.joinToString(", ") { "${it.key} (${it.value}×)" }}\n")
                val cues = items.mapNotNull { it.split(":").getOrNull(1)?.toIntOrNull() }
                if (cues.isNotEmpty()) sb.append("   Potrzebne podpowiedzi: " + (0..4).joinToString(", ") { c -> "${cueNames[c]} ${cues.count { it == c }}" } +
                    ", nienazwane ${cues.count { it < 0 }}\n")
            }
        }
        return sb.toString()
    }

    private fun fmt(v: Double) = if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else "%.1f".format(v)
}
