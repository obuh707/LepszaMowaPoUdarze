package pl.treningwymowy.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import pl.treningwymowy.app.SentenceMatcher.WordStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_WORDS = "words"
        const val EXTRA_MODE = "mode"
        /** Nazwa listy pokazywana na starcie (np. „Łamańce językowe”) – zamiast „Powtórka”. */
        const val EXTRA_LIST_NAME = "list_name"
        /** Klucz do historii (np. TWISTERS) – domyślnie WORDS/SENTENCES/STRESS. */
        const val EXTRA_HISTORY_KEY = "history_key"
        const val MAX_ATTEMPTS = 3
        private const val REQ_AUDIO = 1
        private const val UTT_LISTEN = "listen_"
        private const val UTT_INFO = "info_"
        private const val PREFS = "settings"
        private const val PREF_SHUFFLE = "shuffle"
        private const val PREF_RECORD = "record"
        private const val PREF_ENGINE_GOOGLE = "engine_google"
        private const val PREF_LECTOR = "lector"
        private const val PREF_MODE = "mode"
        private const val PREF_STRESS = "stress"
        private const val PREF_WARMUP = "warmup"
        private const val PREF_CHECKLIST = "checklist"
        private const val PREF_MANUAL = "manualStart"
        private const val PREF_LENGTH = "sessionLength"
        /** Poniżej tego szczytu (0..32767) mówimy użytkownikowi, że było naprawdę cicho. */
        private const val QUIET_PEAK = 1500
    }

    /** Wspólny wynik oceny słowa lub zdania. */
    private class Outcome(
        val verdict: WordMatcher.Verdict,
        val heard: String?,
        val checks: List<SentenceMatcher.WordCheck>? = null,
        val reason: String? = null,                    // własny komunikat (np. o akcencie)
        val stress: ProsodyAnalyzer.Result? = null
    )

    // --- widoki ---
    private lateinit var startPanel: View
    private lateinit var homePanel: View
    private lateinit var greetingText: TextView
    private lateinit var streakPill: TextView
    private var openedDirectly = false
    private var manualStart = true
    private var warmedUp = false
    private var checklistDone = false
    private lateinit var mirror: MirrorView
    private val checklistLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) prepareAndStart() else checklistDone = false
    }
    private val warmupLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { prepareAndStart() }
    private lateinit var exercisePanel: View
    private lateinit var startInfo: TextView
    private lateinit var modeWords: RadioButton
    private lateinit var modeSentences: RadioButton
    private lateinit var stressCheck: CheckBox
    private lateinit var stressInfo: TextView
    private lateinit var lectorCheck: CheckBox
    private lateinit var shuffleCheck: CheckBox
    private lateinit var recordCheck: CheckBox
    private lateinit var recordInfo: TextView
    private lateinit var engineOffline: RadioButton
    private lateinit var engineGoogle: RadioButton
    private lateinit var engineInfo: TextView
    private lateinit var downloadProgress: ProgressBar
    private lateinit var startButton: Button
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var wordText: TextView
    private lateinit var sentenceText: TextView
    private lateinit var statusText: TextView
    private lateinit var micLevel: View
    private lateinit var meter: LiveMeterView
    private lateinit var listenButton: Button
    private lateinit var myRecordingButton: Button

    // --- synteza mowy ---
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var utteranceCounter = 0
    private var lectorOn = true

    // --- rozpoznawanie ---
    private var useOffline = true
    private var googleRecognizer: SpeechRecognizer? = null
    private var recorder: VoiceRecorder? = null
    private var isListening = false
    private var listenToken = 0
    private val worker = Executors.newSingleThreadExecutor()
    private var grammarWords: List<String> = ExerciseLists.DEFAULT_WORDS

    // --- nagrania ---
    private var recordEnabled = false
    private var sessionFolder = ""
    private var lastRecording: Uri? = null
    private var player: MediaPlayer? = null

    // --- stan sesji ---
    private var mode = ExerciseLists.MODE_WORDS
    private var retryItems: List<String>? = null
    private var listName: String? = null
    private var historyKey: String? = null
    private var items: List<String> = emptyList()
    private var index = 0
    private var attempt = 0
    private val heardThisItem = ArrayList<String>()
    private val recordingsThisItem = ArrayList<String>()
    private val results = ArrayList<WordResult>()
    private var sessionActive = false
    private var nothingHeardReason = ""

    // --- ćwiczenie akcentu ---
    private var stressMode = false
    private var stressTarget = 0                    // numer słowa (w SentenceMatcher.tokens)
    private var lastChecks: List<SentenceMatcher.WordCheck>? = null
    private var lastStress: ProsodyAnalyzer.Result? = null

    private val handler = Handler(Looper.getMainLooper())

    private val sentenceMode get() = mode == ExerciseLists.MODE_SENTENCES

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        SystemBars.apply(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        startPanel = findViewById(R.id.startPanel)
        exercisePanel = findViewById(R.id.exercisePanel)
        startInfo = findViewById(R.id.startInfo)
        modeWords = findViewById(R.id.modeWords)
        modeSentences = findViewById(R.id.modeSentences)
        stressCheck = findViewById(R.id.stressCheck)
        stressInfo = findViewById(R.id.stressInfo)
        lectorCheck = findViewById(R.id.lectorCheck)
        shuffleCheck = findViewById(R.id.shuffleCheck)
        recordCheck = findViewById(R.id.recordCheck)
        recordInfo = findViewById(R.id.recordInfo)
        engineOffline = findViewById(R.id.engineOffline)
        engineGoogle = findViewById(R.id.engineGoogle)
        engineInfo = findViewById(R.id.engineInfo)
        downloadProgress = findViewById(R.id.downloadProgress)
        startButton = findViewById(R.id.startButton)
        progressText = findViewById(R.id.progressText)
        progressBar = findViewById(R.id.progressBar)
        wordText = findViewById(R.id.wordText)
        sentenceText = findViewById(R.id.sentenceText)
        statusText = findViewById(R.id.statusText)
        micLevel = findViewById(R.id.micLevel)
        meter = LiveMeterView(this)
        (micLevel as android.widget.FrameLayout).addView(meter, android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        listenButton = findViewById(R.id.listenButton)
        myRecordingButton = findViewById(R.id.myRecordingButton)

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        shuffleCheck.isChecked = prefs.getBoolean(PREF_SHUFFLE, false)
        recordCheck.isChecked = prefs.getBoolean(PREF_RECORD, true)
        lectorCheck.isChecked = prefs.getBoolean(PREF_LECTOR, true)
        stressCheck.isChecked = prefs.getBoolean(PREF_STRESS, false)
        findViewById<CheckBox>(R.id.warmupCheck).isChecked = prefs.getBoolean(PREF_WARMUP, true)
        findViewById<CheckBox>(R.id.checklistCheck).isChecked = prefs.getBoolean(PREF_CHECKLIST, false)
        mirror = MirrorView(this)
        findViewById<android.widget.FrameLayout>(R.id.mirrorBox).addView(mirror, android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        findViewById<Button>(R.id.mirrorButton).setOnClickListener {
            mirror.toggle()
            findViewById<View>(R.id.mirrorBox).visibility = if (mirror.isOn) View.VISIBLE else View.GONE
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("mirror", mirror.isOn).apply()
        }
        findViewById<CheckBox>(R.id.manualCheck).isChecked = prefs.getBoolean(PREF_MANUAL, true)
        findViewById<RadioButton>(when (prefs.getInt(PREF_LENGTH, 10)) {
            20 -> R.id.len20; 0 -> R.id.lenAll; else -> R.id.len10
        }).isChecked = true
        sentenceText.movementMethod = LinkMovementMethod.getInstance()
        sentenceText.highlightColor = android.graphics.Color.TRANSPARENT
        if (prefs.getBoolean(PREF_ENGINE_GOOGLE, false)) engineGoogle.isChecked = true
        else engineOffline.isChecked = true

        // powtórka nieudanych pozycji z ekranu wyników
        val retry = intent.getStringArrayListExtra(EXTRA_WORDS)?.takeIf { it.isNotEmpty() }
        val startMode = intent.getStringExtra(EXTRA_MODE)
            ?: prefs.getString(PREF_MODE, ExerciseLists.MODE_WORDS)!!
        retryItems = retry
        listName = intent.getStringExtra(EXTRA_LIST_NAME)
        historyKey = intent.getStringExtra(EXTRA_HISTORY_KEY)
        if (startMode == ExerciseLists.MODE_SENTENCES) modeSentences.isChecked = true
        else modeWords.isChecked = true

        engineOffline.setOnCheckedChangeListener { _, _ -> updateStartInfo() }
        modeWords.setOnCheckedChangeListener { _, _ -> retryItems = null; listName = null; historyKey = null; updateStartInfo() }
        updateStartInfo()

        findViewById<Button>(R.id.editListButton).setOnClickListener { showListEditor() }
        findViewById<Button>(R.id.setButton).setOnClickListener { chooseSet() }
        startButton.setOnClickListener { prepareAndStart() }
        // --- ekran startowy (kafelki) ---
        homePanel = findViewById(R.id.homePanel)
        greetingText = findViewById(R.id.greetingText)
        streakPill = findViewById(R.id.streakPill)
        fun open(cls: Class<*>) = startActivity(Intent(this, cls))
        findViewById<View>(R.id.tileWords).setOnClickListener { showStartPanel() }
        findViewById<View>(R.id.tileSpontaneous).setOnClickListener { open(SpontaneousActivity::class.java) }
        findViewById<View>(R.id.tileVoice).setOnClickListener { open(VoiceExercisesActivity::class.java) }
        findViewById<View>(R.id.tileRelax).setOnClickListener { open(RelaxActivity::class.java) }
        findViewById<View>(R.id.tilePlan).setOnClickListener { open(DailyPlanActivity::class.java) }
        findViewById<View>(R.id.tileProgress).setOnClickListener { open(ProgressActivity::class.java) }
        findViewById<View>(R.id.tileCheckup).setOnClickListener { open(CheckupActivity::class.java) }
        findViewById<View>(R.id.tileSwallow).setOnClickListener { SwallowService.showDialog(this) }
        findViewById<View>(R.id.tileLadder).setOnClickListener { open(LadderActivity::class.java) }
        findViewById<View>(R.id.tileTalk).setOnClickListener { open(CommunicationActivity::class.java) }
        findViewById<View>(R.id.tileStroke).setOnClickListener { open(StrokeActivity::class.java) }
        findViewById<Button>(R.id.homePlanButton).setOnClickListener { open(DailyPlanActivity::class.java) }
        findViewById<Button>(R.id.materialsButton).setOnClickListener { open(MaterialsActivity::class.java) }
        findViewById<Button>(R.id.lectorVoiceButton).setOnClickListener { LectorVoiceDialog.show(this) { restartTts(sample = true) } }
        updateLectorButton()
        findViewById<Button>(R.id.backHomeButton).setOnClickListener { showHome() }
        supportActionBar?.hide()
        // z ekranu wyników / planu / łamańców – od razu ustawienia słów i zdań
        openedDirectly = retry != null || intent.hasExtra(EXTRA_MODE)
        if (openedDirectly) showStartPanel() else showHome()
        homePanel.post { equalizeTiles() }
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    exercisePanel.visibility == View.VISIBLE -> { stopAll(); sessionActive = false; showStartPanel() }
                    startPanel.visibility == View.VISIBLE && !openedDirectly -> showHome()
                    else -> finish()
                }
            }
        })
        listenButton.setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            stopPlayer()
            startListening()
        }
        findViewById<Button>(R.id.replayButton).setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            stopPlayer()
            // „Odsłuchaj” działa zawsze – także gdy lektor jest wyłączony
            speakItem(thenListen = true)
        }
        myRecordingButton.setOnClickListener { playMyRecording() }
        findViewById<Button>(R.id.skipButton).setOnClickListener {
            stopAll()
            recordResult(passed = false, skipped = true)
            nextItem()
        }
        findViewById<Button>(R.id.finishButton).setOnClickListener {
            stopAll()
            showSummary()
        }

        tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this))
        ensureAudioPermission()

        findViewById<TextView>(R.id.versionText).text = BuildConfigInfo.version(this)
        CrashLog.takeLast(this)?.let { report ->
            AlertDialog.Builder(this)
                .setTitle("Ostatnio wystąpił błąd")
                .setMessage("Aplikacja zamknęła się z powodu błędu. Wyślij mi ten opis – pomoże go naprawić.\n\n" + report.take(1500))
                .setPositiveButton("Udostępnij") { _, _ ->
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Mowa po udarze – błąd")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }, "Udostępnij opis błędu"))
                }
                .setNegativeButton("Zamknij", null)
                .show()
        }
    }

    private fun selectedMode() =
        if (modeSentences.isChecked) ExerciseLists.MODE_SENTENCES else ExerciseLists.MODE_WORDS

    private fun updateStartInfo() {
        val m = selectedMode()
        val setId = ExerciseLists.selectedSet(this)
        val list = retryItems ?: ExerciseLists.loadSet(this, m, setId)
        findViewById<Button>(R.id.setButton).text = "📚  Zestaw: ${ExerciseLists.setTitle(setId)}  ▾"
        val what = if (m == ExerciseLists.MODE_SENTENCES) "zdań" else "słów"
        startInfo.text = getString(
            if (m == ExerciseLists.MODE_SENTENCES) R.string.start_info_sentences else R.string.start_info_words) +
            "\n\n" + when {
                retryItems != null && listName != null -> "$listName: ${list.size} $what."
                retryItems != null -> "Powtórka: ${list.size} $what."
                else -> "Na liście: ${list.size} $what."
            }
        val offline = engineOffline.isChecked
        recordCheck.isEnabled = offline
        val stressAvailable = offline && m == ExerciseLists.MODE_SENTENCES
        stressCheck.isEnabled = stressAvailable
        stressInfo.setText(if (stressAvailable) R.string.stress_info_ok else R.string.stress_info_off)
        recordInfo.setText(if (offline) R.string.record_info_ok else R.string.record_info_google)
        engineInfo.text = when {
            !offline -> "Wymaga internetu i aplikacji Google."
            VoskEngine.isInstalled(this) -> "Działa bez internetu."
            else -> "Przy pierwszym uruchomieniu zostanie pobrany polski model mowy (ok. 50 MB)."
        }
    }

    // ------------------------------------------------------- edytor list

    /** Wybór zestawu: własna lista albo wbudowane zestawy wg głosek. */
    private fun chooseSet() {
        val ids = listOf(WordSets.ALL, WordSets.OWN) + WordSets.SETS.map { it.id }
        val labels = listOf(WordSets.ALL_LABEL, "Moja lista (edytowalna)") + WordSets.SETS.map { "${it.title} – ${it.hint}" }
        val current = ids.indexOf(ExerciseLists.selectedSet(this)).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Wybierz zestaw")
            .setSingleChoiceItems(labels.toTypedArray(), current) { d, which ->
                ExerciseLists.setSelectedSet(this, ids[which])
                retryItems = null; listName = null; historyKey = null
                updateStartInfo()
                d.dismiss()
            }
            .setNegativeButton("Anuluj", null)
            .show()
    }

    private fun showListEditor() {
        // edytujemy zawsze własną listę – po zapisie staje się wybranym zestawem
        ExerciseLists.setSelectedSet(this, WordSets.OWN)
        updateStartInfo()
        val m = selectedMode()
        val sentences = m == ExerciseLists.MODE_SENTENCES
        val pad = (16 * resources.displayMetrics.density).toInt()
        val edit = EditText(this).apply {
            setText(ExerciseLists.load(this@MainActivity, m).joinToString("\n"))
            gravity = Gravity.TOP
            minLines = 8
            maxLines = 14
            textSize = 18f
            setPadding(pad, pad, pad, pad)
        }
        AlertDialog.Builder(this)
            .setTitle(if (sentences) "Lista zdań" else "Lista słów")
            .setMessage(if (sentences) "Jedno zdanie w każdej linii." else "Jedno słowo w każdej linii.")
            .setView(edit)
            .setPositiveButton("Zapisz") { _, _ ->
                val list = ExerciseLists.parse(edit.text.toString())
                if (list.isEmpty()) ExerciseLists.reset(this, m) else ExerciseLists.save(this, m, list)
                retryItems = null
                updateStartInfo()
            }
            .setNeutralButton("Przywróć domyślne") { _, _ ->
                ExerciseLists.reset(this, m)
                retryItems = null
                updateStartInfo()
            }
            .setNegativeButton("Anuluj", null)
            .show()
    }

    // ------------------------------------------------------------------ TTS

    private var speakSampleOnInit = false

    private fun updateLectorButton() {
        findViewById<Button>(R.id.lectorVoiceButton).text =
            "🔊  Głos lektora: " + (PiperVoices.selected(this)?.name ?: "systemowy")
    }

    /** Po zmianie głosu: nowy lektor (silnik Piper albo systemowy) i – jeśli [sample] – próbka głosu. */
    private fun restartTts(sample: Boolean) {
        updateLectorButton()
        runCatching { tts.stop(); tts.shutdown() }
        ttsReady = false
        speakSampleOnInit = sample
        tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this))
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            showInfoDialog("Synteza mowy niedostępna",
                "Nie udało się uruchomić syntezy mowy. Słowa będą tylko wyświetlane.")
            return
        }
        val res = tts.setLanguage(Locale("pl", "PL"))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            AlertDialog.Builder(this)
                .setTitle("Brak polskiego głosu")
                .setMessage("Pobierz naturalny polski głos lektora (ok. 20 MB, potem działa bez internetu) albo zainstaluj " +
                    "polski głos w ustawieniach Androida (Ułatwienia dostępu → Zamiana tekstu na mowę).")
                .setPositiveButton("Pobierz głos") { _, _ -> LectorVoiceDialog.show(this) { restartTts(sample = true) } }
                .setNeutralButton("Ustawienia Androida") { _, _ ->
                    runCatching { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                }
                .setNegativeButton("Później", null)
                .show()
            return
        }
        tts.setSpeechRate(0.85f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith(UTT_LISTEN) == true) {
                    // chwila przerwy, żeby nie nagrać końcówki głosu z głośnika
                    handler.postDelayed({ if (sessionActive) { if (manualStart) waitForUser() else startListening() } }, 450)
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId?.startsWith(UTT_LISTEN) == true) {
                    handler.post { if (sessionActive) { if (manualStart) waitForUser() else startListening() } }
                }
            }
        })
        ttsReady = true
        if (speakSampleOnInit) {
            speakSampleOnInit = false
            tts.speak(PiperVoices.SAMPLE, TextToSpeech.QUEUE_FLUSH, null, UTT_INFO + (utteranceCounter++))
        }
    }

    /** Lektor czyta bieżące słowo/zdanie; jeśli thenListen – potem włącza mikrofon. */
    private fun speakItem(thenListen: Boolean, prefix: String? = null) {
        cancelListening()
        val item = items.getOrNull(index) ?: return
        if (!ttsReady) {
            if (thenListen) startListening()
            return
        }
        setStatus("🔊 Posłuchaj…", R.color.text)
        val last = (if (thenListen) UTT_LISTEN else UTT_INFO) + (utteranceCounter++)
        if (stressMode) {
            speakStressed(item, prefix, last)
            return
        }
        if (prefix != null) {
            tts.speak(prefix, TextToSpeech.QUEUE_FLUSH, null, UTT_INFO + (utteranceCounter++))
            tts.playSilentUtterance(300, TextToSpeech.QUEUE_ADD, UTT_INFO + (utteranceCounter++))
            tts.speak(item, TextToSpeech.QUEUE_ADD, null, last)
        } else {
            tts.speak(item, TextToSpeech.QUEUE_FLUSH, null, last)
        }
    }

    /**
     * Czyta zdanie, podkreślając słowo stressTarget: wyższy ton, wolniej i głośniej,
     * pozostałe części ciszej. Parametry są zapamiętywane przy każdym wywołaniu speak().
     */
    private fun speakStressed(item: String, prefix: String?, lastId: String) {
        val tokens = SentenceMatcher.tokens(item)
        val t = stressTarget.coerceIn(0, tokens.size - 1)
        val parts = listOf(
            tokens.take(t).joinToString(" ") to false,
            tokens[t] to true,
            tokens.drop(t + 1).joinToString(" ") to false
        ).filter { it.first.isNotBlank() }
        var first = true
        fun mode() = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (prefix != null) {
            tts.setSpeechRate(0.85f); tts.setPitch(1.0f)
            tts.speak(prefix, mode(), null, UTT_INFO + (utteranceCounter++)); first = false
            tts.playSilentUtterance(300, TextToSpeech.QUEUE_ADD, UTT_INFO + (utteranceCounter++))
        }
        for ((k, p) in parts.withIndex()) {
            val (text, emphasized) = p
            tts.setSpeechRate(if (emphasized) 0.65f else 0.85f)
            tts.setPitch(if (emphasized) 1.3f else 0.95f)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, if (emphasized) 1.0f else 0.7f)
            }
            val id = if (k == parts.size - 1) lastId else UTT_INFO + (utteranceCounter++)
            tts.speak(text, mode(), params, id)
            first = false
        }
        tts.setSpeechRate(0.85f)
        tts.setPitch(1.0f)
    }

    /** Początek próby: z lektorem albo od razu nagrywanie. */
    private fun beginAttempt(prefix: String? = null) {
        when {
            lectorOn -> speakItem(thenListen = true, prefix = prefix)
            manualStart -> waitForUser()
            else -> startListening()
        }
    }

    /** Bez presji czasu: mikrofon rusza dopiero po naciśnięciu „Mów teraz”. */
    private fun waitForUser() {
        if (!sessionActive) return
        listenButton.isEnabled = true
        val hint = if (stressMode) " Pamiętaj o akcencie na „${stressWord()}”." else ""
        setStatus("Gdy będziesz gotowy, naciśnij „🎤 Mów teraz”.$hint", R.color.text_secondary)
    }

    // ------------------------------------------------------- przygotowanie

    private fun ensureAudioPermission(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) return true
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_AUDIO)
        return false
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MirrorView.REQ_CAMERA) {
            mirror.onPermissionResult(requestCode, grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
            return
        }
        if (requestCode == REQ_AUDIO && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            showInfoDialog("Potrzebny mikrofon",
                "Bez dostępu do mikrofonu aplikacja nie może nagrać i ocenić wymowy.")
        }
    }

    private fun sessionLength() = when {
        findViewById<RadioButton>(R.id.len20).isChecked -> 20
        findViewById<RadioButton>(R.id.lenAll).isChecked -> 0
        else -> 10
    }

    private fun prepareAndStart() {
        if (!ensureAudioPermission()) return
        if (findViewById<CheckBox>(R.id.checklistCheck).isChecked && !checklistDone) {
            checklistDone = true
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(PREF_CHECKLIST, true).apply()
            checklistLauncher.launch(Intent(this, CommunicationActivity::class.java).putExtra(CommunicationActivity.EXTRA_CHECKLIST, true))
            return
        }
        if (findViewById<CheckBox>(R.id.warmupCheck).isChecked && !warmedUp) {
            warmedUp = true
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(PREF_WARMUP, true).apply()
            warmupLauncher.launch(Intent(this, RelaxActivity::class.java).putExtra(RelaxActivity.EXTRA_WARMUP, true))
            return
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean(PREF_SHUFFLE, shuffleCheck.isChecked)
            .putBoolean(PREF_RECORD, recordCheck.isChecked)
            .putBoolean(PREF_ENGINE_GOOGLE, engineGoogle.isChecked)
            .putBoolean(PREF_LECTOR, lectorCheck.isChecked)
            .putBoolean(PREF_STRESS, stressCheck.isChecked)
            .putBoolean(PREF_WARMUP, findViewById<CheckBox>(R.id.warmupCheck).isChecked)
            .putBoolean(PREF_CHECKLIST, findViewById<CheckBox>(R.id.checklistCheck).isChecked)
            .putBoolean(PREF_MANUAL, findViewById<CheckBox>(R.id.manualCheck).isChecked)
            .putInt(PREF_LENGTH, sessionLength())
            .putString(PREF_MODE, selectedMode())
            .apply()
        useOffline = engineOffline.isChecked
        if (!useOffline) {
            startSession()
            return
        }
        when {
            VoskEngine.isLoaded -> startSession()
            VoskEngine.isInstalled(this) -> loadModelThenStart()
            else -> AlertDialog.Builder(this)
                .setTitle("Pobrać model mowy?")
                .setMessage("Do rozpoznawania w telefonie potrzebny jest polski model mowy (ok. 50 MB). Pobiera się tylko raz – najlepiej przez Wi-Fi.")
                .setPositiveButton("Pobierz") { _, _ -> downloadModelThenStart() }
                .setNegativeButton("Anuluj", null)
                .show()
        }
    }

    private fun setStartBusy(busy: Boolean, info: String) {
        startButton.isEnabled = !busy
        engineOffline.isEnabled = !busy
        engineGoogle.isEnabled = !busy
        engineInfo.text = info
    }

    private fun downloadModelThenStart() {
        setStartBusy(true, "Pobieranie modelu…")
        downloadProgress.visibility = View.VISIBLE
        downloadProgress.isIndeterminate = true
        worker.execute {
            try {
                VoskEngine.download(this) { pct ->
                    handler.post {
                        if (pct >= 0) {
                            downloadProgress.isIndeterminate = false
                            downloadProgress.progress = pct
                            engineInfo.text = if (pct < 100) "Pobieranie modelu… $pct%" else "Rozpakowywanie…"
                        }
                    }
                }
                handler.post {
                    downloadProgress.visibility = View.GONE
                    loadModelThenStart()
                }
            } catch (e: Exception) {
                handler.post {
                    downloadProgress.visibility = View.GONE
                    setStartBusy(false, "Nie udało się pobrać modelu.")
                    showInfoDialog("Błąd pobierania",
                        "Sprawdź połączenie z internetem i spróbuj ponownie.\n(${e.message})")
                }
            }
        }
    }

    private fun loadModelThenStart() {
        setStartBusy(true, "Wczytywanie modelu mowy…")
        worker.execute {
            try {
                VoskEngine.load(this)
                handler.post {
                    setStartBusy(false, "Działa bez internetu.")
                    startSession()
                }
            } catch (e: Throwable) {
                handler.post {
                    setStartBusy(false, "Nie udało się wczytać modelu.")
                    showInfoDialog("Błąd modelu",
                        "Nie udało się wczytać modelu mowy. Możesz wybrać rozpoznawanie Google.\n(${e.message})")
                }
            }
        }
    }

    // ------------------------------------------------------- rozpoznawanie

    private fun checkable(normalizedWord: String) = VoskEngine.inVocabulary(normalizedWord)

    /** Offline, chyba że nic z danej pozycji nie ma w słowniku modelu – wtedy Google. */
    private fun offlineFor(item: String): Boolean {
        if (!useOffline || !VoskEngine.isLoaded) return false
        return if (sentenceMode)
            SentenceMatcher.tokens(item).any { checkable(WordMatcher.normalize(it)) }
        else VoskEngine.inVocabulary(item)
    }

    private fun startListening() {
        if (!sessionActive || index >= items.size) return
        if (!ensureAudioPermission()) return
        if (ttsReady) tts.stop()
        cancelListening()
        listenToken++
        if (offlineFor(items[index])) startOfflineListening(listenToken) else startGoogleListening()
    }

    private fun stressWord(): String =
        SentenceMatcher.tokens(items[index]).getOrNull(stressTarget)?.trim { !it.isLetterOrDigit() } ?: ""

    private fun promptText() = when {
        stressMode -> "🎤 Przeczytaj zdanie z naciskiem na „${stressWord()}”"
        sentenceMode -> "🎤 Teraz przeczytaj zdanie na głos"
        else -> "🎤 Teraz przeczytaj słowo na głos"
    }

    private fun startOfflineListening(token: Int) {
        val listener = object : VoiceRecorder.Listener {
            override fun onLevel(level: Float) {}
            override fun onSpeechStart() {
                if (token == listenToken) setStatus("🎤 Słucham…", R.color.accent)
            }
            override fun onFinished(result: VoiceRecorder.Result) {
                if (token != listenToken) return
                recorder = null
                onOfflineRecorded(token, result)
            }
        }
        // zdania: dłuższa cisza kończąca nagranie (przerwy między słowami) i dłuższy limit
        // pasek głośności na żywo: dB z każdej ramki
        val frames: (ShortArray, Double) -> Unit = { _, db -> handler.post { if (token == listenToken) meter.setLevel(db) } }
        val rec = if (sentenceMode) VoiceRecorder(listener, endSilenceMs = 1600, maxMs = 25000, frameListener = frames)
                  else VoiceRecorder(listener, frameListener = frames)
        meter.reset()
        meter.setZone(zoneTarget())
        if (!rec.start()) {
            setStatus("Nie udało się włączyć mikrofonu. Naciśnij „Mów teraz”.", R.color.bad)
            return
        }
        recorder = rec
        isListening = true
        micLevel.visibility = View.VISIBLE
        setListeningUi(true)
        setStatus(promptText(), R.color.accent)
    }

    private fun recordingName(item: String): String {
        val short = SentenceMatcher.tokens(item).take(4).joinToString("_")
            .let { RecordingStore.safeName(it) }.take(40)
        return "%02d_%s_proba%d".format(index + 1, short, attempt + 1)
    }

    private fun onOfflineRecorded(token: Int, result: VoiceRecorder.Result) {
        isListening = false
        micLevel.visibility = View.INVISIBLE
        if (!result.speechDetected) {
            setListeningUi(false)
            nothingHeardReason = if (result.peak < QUIET_PEAK)
                "Nie usłyszałem głosu. Spróbujmy jeszcze raz – trochę głośniej."
            else
                "Nie złapałem wypowiedzi. Spróbujmy jeszcze raz, spokojnie."
            handleOutcome(Outcome(WordMatcher.Verdict.NOTHING_HEARD, null))
            return
        }
        setStatus("⏳ Sprawdzam…", R.color.text_secondary)
        val item = items[index]
        val name = recordingName(item)
        val save = recordEnabled
        val folder = sessionFolder
        val sentences = sentenceMode
        val stressOn = stressMode
        val target = stressTarget
        worker.execute {
            val outcome = try {
                val hyp = VoskEngine.recognize(result.pcm, grammarWords)
                if (sentences) {
                    val ev = SentenceMatcher.evaluate(item, hyp.words, hyp.wordConfidences) { checkable(it) }
                    if (stressOn) evaluateStress(ev, hyp, result.pcm, target)
                    else Outcome(ev.verdict, ev.heardText.ifEmpty { null }, ev.words)
                } else {
                    val text = hyp.text.replace("[unk]", "").trim()
                    if (WordMatcher.normalize(text).isEmpty()) {
                        Outcome(WordMatcher.Verdict.UNCLEAR, null)
                    } else {
                        val ev = WordMatcher.evaluate(item, listOf(text),
                            hyp.confidence?.let { floatArrayOf(it) }, WordMatcher.VOSK_LOW_CONFIDENCE)
                        Outcome(ev.verdict, ev.heard)
                    }
                }
            } catch (e: Exception) {
                null
            }
            val uri = if (save) RecordingStore.save(this, folder, name, result.pcm) else null
            handler.post {
                if (token != listenToken || !sessionActive) return@post
                setListeningUi(false)
                if (outcome == null) {
                    setStatus("Błąd rozpoznawania. Naciśnij „Mów teraz”.", R.color.bad)
                } else {
                    handleOutcome(outcome, uri)
                }
            }
        }
    }

    /** Łączy ocenę wymowy zdania z oceną akcentu (wywoływane w tle). */
    private fun evaluateStress(
        ev: SentenceMatcher.Evaluation,
        hyp: VoskEngine.Hypothesis,
        pcm: ByteArray,
        target: Int
    ): Outcome {
        val heard = ev.heardText.ifEmpty { null }
        val targetWord = ev.words.getOrNull(target)?.word?.trim { !it.isLetterOrDigit() } ?: ""
        if (ev.verdict == WordMatcher.Verdict.NOTHING_HEARD || ev.verdict == WordMatcher.Verdict.WRONG)
            return Outcome(ev.verdict, heard, ev.words)

        // przedziały czasowe dopasowanych słów
        val spans = ev.words.mapIndexedNotNull { k, c ->
            val h = c.hypIndex ?: return@mapIndexedNotNull null
            if (c.status == SentenceMatcher.WordStatus.MISSING) return@mapIndexedNotNull null
            val st = hyp.starts.getOrNull(h) ?: return@mapIndexedNotNull null
            val en = hyp.ends.getOrNull(h) ?: return@mapIndexedNotNull null
            ProsodyAnalyzer.Span(k, WordMatcher.normalize(c.word), st, en)
        }
        if (spans.none { it.wordIndex == target }) {
            return Outcome(WordMatcher.Verdict.UNCLEAR, heard, ev.words,
                reason = "Nie rozpoznałem słowa „$targetWord”, więc nie mogę ocenić akcentu.")
        }
        val r = ProsodyAnalyzer.analyze(ProsodyAnalyzer.bytesToShorts(pcm), spans, target)
            ?: return Outcome(WordMatcher.Verdict.UNCLEAR, heard, ev.words,
                reason = "Za mało rozpoznanych słów, by ocenić akcent.")
        val strongestWord = ev.words.getOrNull(r.strongest.wordIndex)?.word?.trim { !it.isLetterOrDigit() } ?: ""
        val heardWithStress = (heard ?: "") + " · akcent: $strongestWord"
        return when (r.verdict) {
            ProsodyAnalyzer.StressVerdict.CORRECT ->
                Outcome(WordMatcher.Verdict.CORRECT, heardWithStress, ev.words,
                    reason = "Akcent na „$targetWord” – dobrze!", stress = r)
            ProsodyAnalyzer.StressVerdict.WEAK ->
                Outcome(WordMatcher.Verdict.UNCLEAR, heardWithStress, ev.words,
                    reason = "Akcent za słaby. Mocniej podkreśl „$targetWord” – wyżej, głośniej i trochę dłużej.",
                    stress = r)
            ProsodyAnalyzer.StressVerdict.WRONG ->
                Outcome(WordMatcher.Verdict.WRONG, heardWithStress, ev.words,
                    reason = "Akcent padł na „$strongestWord”, a powinien na „$targetWord”.", stress = r)
        }
    }

    private fun startGoogleListening() {
        if (googleRecognizer == null) {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                showInfoDialog("Brak rozpoznawania mowy",
                    "Na tym telefonie nie ma usługi rozpoznawania mowy Google. Wybierz rozpoznawanie w telefonie.")
                return
            }
            googleRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(googleListener)
            }
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pl-PL")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (sentenceMode) 2000L else 1200L)
        }
        isListening = true
        setListeningUi(true)
        setStatus(promptText(), R.color.accent)
        googleRecognizer?.startListening(intent)
    }

    private val googleListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            meter.reset(); meter.setZone(null); micLevel.visibility = View.VISIBLE
        }
        override fun onBeginningOfSpeech() { setStatus("🎤 Słucham…", R.color.accent) }
        override fun onRmsChanged(rmsdB: Float) {
            // Google podaje własną skalę (ok. −2…10) – przeliczenie przybliżone, bez strefy
            meter.setLevel(-58.0 + rmsdB.coerceIn(-2f, 12f) * 4.0)
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { setStatus("⏳ Sprawdzam…", R.color.text_secondary) }
        override fun onError(error: Int) {
            isListening = false
            micLevel.visibility = View.INVISIBLE
            setListeningUi(false)
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    nothingHeardReason = "Rozpoznawanie Google nie wychwyciło wypowiedzi. Przeczytaj wyraźnie po sygnale."
                    handleOutcome(Outcome(WordMatcher.Verdict.NOTHING_HEARD, null))
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> setStatus(
                    "Brak połączenia z Google. Sprawdź internet i naciśnij „Mów teraz”.", R.color.bad)
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ensureAudioPermission()
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT -> {
                    googleRecognizer?.destroy()
                    googleRecognizer = null
                    setStatus("Naciśnij „Mów teraz”, aby spróbować ponownie.", R.color.text_secondary)
                }
                else -> setStatus("Błąd rozpoznawania ($error). Naciśnij „Mów teraz”.", R.color.bad)
            }
        }
        override fun onResults(results: Bundle?) {
            isListening = false
            micLevel.visibility = View.INVISIBLE
            setListeningUi(false)
            val item = items.getOrNull(index) ?: return
            val hyps = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val conf = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
            nothingHeardReason = "Rozpoznawanie Google nie wychwyciło wypowiedzi. Przeczytaj wyraźnie po sygnale."
            if (sentenceMode) {
                // wybieramy tę z hipotez Google, która najlepiej pasuje do zdania
                val best = hyps.map { h -> SentenceMatcher.evaluate(item, h.split(" ")) }
                    .maxByOrNull { it.score }
                if (best == null) handleOutcome(Outcome(WordMatcher.Verdict.NOTHING_HEARD, null))
                else handleOutcome(Outcome(best.verdict, best.heardText.ifEmpty { null }, best.words))
            } else {
                val ev = WordMatcher.evaluate(item, hyps, conf)
                handleOutcome(Outcome(ev.verdict, ev.heard))
            }
        }
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun setListeningUi(listening: Boolean) {
        listenButton.isEnabled = !listening
        myRecordingButton.isEnabled = !listening
    }

    private fun cancelListening() {
        listenToken++
        recorder?.cancel()
        recorder = null
        if (isListening) googleRecognizer?.cancel()
        isListening = false
        micLevel.visibility = View.INVISIBLE
        setListeningUi(false)
    }

    private fun stopAll() {
        handler.removeCallbacksAndMessages(null)
        if (ttsReady) tts.stop()
        stopPlayer()
        cancelListening()
    }

    // ------------------------------------------------------- odtwarzanie

    private fun playMyRecording() {
        val uri = lastRecording ?: return
        stopAll()
        try {
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, uri)
                setOnCompletionListener {
                    stopPlayer()
                    setStatus("Naciśnij „Odsłuchaj”, żeby porównać z wzorcem, albo „Mów teraz”.",
                        R.color.text_secondary)
                }
                prepare()
                start()
            }
            setStatus("▶ Twoje nagranie…", R.color.accent)
        } catch (e: Exception) {
            stopPlayer()
            setStatus("Nie udało się odtworzyć nagrania.", R.color.bad)
        }
    }

    private fun stopPlayer() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    // ---------------------------------------------------------- przebieg

    private fun startSession() {
        mode = selectedMode()
        lectorOn = lectorCheck.isChecked
        stressMode = mode == ExerciseLists.MODE_SENTENCES && useOffline && stressCheck.isChecked
        recordEnabled = useOffline && recordCheck.isChecked
        sessionFolder = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val source = retryItems ?: ExerciseLists.loadSet(this, mode, ExerciseLists.selectedSet(this))
        manualStart = findViewById<CheckBox>(R.id.manualCheck).isChecked
        val len = sessionLength()
        // kolejne sesje nie zaczynają się od tych samych pozycji:
        // po kolei – start tam, gdzie skończyła się poprzednia sesja; losowo – ostatnio ćwiczone na koniec
        val rot = getSharedPreferences("rotation", MODE_PRIVATE)
        val rotKey = "${mode}_${ExerciseLists.selectedSet(this)}_${source.size}"
        val offset = if (source.isEmpty()) 0 else rot.getInt(rotKey, 0) % source.size
        val ordered = when {
            retryItems != null -> source
            ExerciseLists.selectedSet(this) == WordSets.ALL -> source
            shuffleCheck.isChecked -> {
                val last = rot.getStringSet(rotKey + "_last", emptySet()) ?: emptySet()
                source.shuffled().sortedBy { it in last }
            }
            else -> source.drop(offset) + source.take(offset)
        }
        // powtórka nieudanych / lista z planu – zawsze w całości
        items = if (len > 0 && retryItems == null) ordered.take(len) else ordered
        if (retryItems == null && len > 0 && source.size > len && ExerciseLists.selectedSet(this) != WordSets.ALL) {
            rot.edit().putInt(rotKey, (offset + len) % source.size)
                .putStringSet(rotKey + "_last", items.toSet()).apply()
        }
        // słowa, spośród których wybiera rozpoznawanie offline:
        // wszystkie słowa z list słów i zdań (także przy powtórce)
        grammarWords = buildList {
            addAll(ExerciseLists.load(this@MainActivity, ExerciseLists.MODE_WORDS))
            addAll(ExerciseLists.DEFAULT_WORDS)
            // słowa ze wszystkich zestawów – lepsze rozróżnianie podobnych słów
            WordSets.SETS.forEach { set -> addAll(set.words); set.sentences.forEach { s -> SentenceMatcher.tokens(s).forEach { add(WordMatcher.normalize(it)) } } }
            (ExerciseLists.load(this@MainActivity, ExerciseLists.MODE_SENTENCES) + source)
                .forEach { s -> SentenceMatcher.tokens(s).forEach { add(WordMatcher.normalize(it)) } }
        }.map { WordMatcher.normalize(it) }.filter { it.isNotEmpty() }.distinct()

        wordText.visibility = if (sentenceMode) View.GONE else View.VISIBLE
        sentenceText.visibility = if (sentenceMode) View.VISIBLE else View.GONE
        index = 0
        results.clear()
        sessionActive = true
        startPanel.visibility = View.GONE
        exercisePanel.visibility = View.VISIBLE
        if (getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("mirror", false) && !mirror.isOn) {
            mirror.start()
            findViewById<View>(R.id.mirrorBox).visibility = View.VISIBLE
        }
        progressBar.max = items.size
        presentItem()
    }

    private fun presentItem() {
        attempt = 0
        heardThisItem.clear()
        recordingsThisItem.clear()
        lastRecording = null
        myRecordingButton.visibility = View.GONE
        val item = items[index]
        lastChecks = null
        lastStress = null
        if (stressMode) {
            stressTarget = pickStressTarget(item)
            showStressSentence()
        } else {
            showItem(item, R.color.text)
        }
        val label = if (sentenceMode) "Zdanie" else "Słowo"
        progressText.text = "$label ${index + 1} z ${items.size}" +
            if (useOffline && VoskEngine.isLoaded && !offlineFor(item)) "  (ocena: Google)" else ""
        progressBar.progress = index
        if (lectorOn) {
            handler.postDelayed({ beginAttempt() }, 500)
        } else {
            if (manualStart) waitForUser()
            else {
                setStatus(if (stressMode) "Przygotuj się – akcent na „${stressWord()}”…" else "Przygotuj się…",
                    R.color.text_secondary)
                // bez lektora: chwila na przeczytanie w myślach, potem mikrofon
                handler.postDelayed({ beginAttempt() }, if (sentenceMode) 2000L else 1000L)
            }
        }
    }

    /** Losuje słowo do zaakcentowania: dłuższe niż 2 litery i znane rozpoznawaniu. */
    private fun pickStressTarget(item: String): Int {
        val tokens = SentenceMatcher.tokens(item)
        val good = tokens.indices.filter {
            val n = WordMatcher.normalize(tokens[it])
            n.length >= 3 && checkable(n)
        }
        return (good.ifEmpty { tokens.indices.toList() }).random()
    }

    /** Zmiana słowa do akcentu po dotknięciu. */
    private fun selectStressTarget(k: Int) {
        if (!sessionActive || k == stressTarget) return
        stopAll()
        stressTarget = k
        lastStress = null
        showStressSentence()
        setStatus("Zmieniono akcent na „${SentenceMatcher.tokens(items[index])[k].trim { !it.isLetterOrDigit() }}”.",
            R.color.text_secondary)
        handler.postDelayed({ beginAttempt() }, 800)
    }

    /**
     * Zdanie w trybie akcentu: słowo docelowe pogrubione i podkreślone w kolorze akcentu.
     * Po próbie: kolory jak przy wymowie, wielkość słów według zmierzonej wyrazistości,
     * a słowo, które zabrzmiało najmocniej, pogrubione.
     */
    private fun showStressSentence() {
        val tokens = SentenceMatcher.tokens(items[index])
        val checks = lastChecks
        val stress = lastStress
        val (minP, maxP) = stress?.let { ProsodyAnalyzer.range(it) } ?: (0.0 to 0.0)
        val sb = SpannableStringBuilder()
        for ((k, w) in tokens.withIndex()) {
            if (k > 0) sb.append(" ")
            val start = sb.length
            sb.append(w)
            val end = sb.length
            fun span(o: Any) = sb.setSpan(o, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val status = checks?.getOrNull(k)?.status
            val colorRes = when (status) {
                null -> if (k == stressTarget) R.color.accent else R.color.text
                WordStatus.OK -> R.color.good
                WordStatus.UNCLEAR -> R.color.warn
                WordStatus.WRONG, WordStatus.MISSING -> R.color.bad
                WordStatus.SKIPPED -> R.color.text_secondary
            }
            span(ForegroundColorSpan(ContextCompat.getColor(this, colorRes)))
            if (k == stressTarget) {
                span(UnderlineSpan())
                if (stress == null) span(StyleSpan(Typeface.BOLD))
            }
            if (stress != null) {
                val p = stress.words.firstOrNull { it.wordIndex == k }?.prominence
                if (p != null && maxP > minP) span(RelativeSizeSpan((0.8 + 0.6 * (p - minP) / (maxP - minP)).toFloat()))
                if (stress.strongest.wordIndex == k) span(StyleSpan(Typeface.BOLD))
            }
            span(object : ClickableSpan() {
                override fun onClick(widget: View) { selectStressTarget(k) }
                override fun updateDrawState(ds: TextPaint) { /* bez wyglądu linku */ }
            })
        }
        sentenceText.setTextColor(ContextCompat.getColor(this, R.color.text))
        sentenceText.text = sb
    }

    private fun showItem(item: String, colorRes: Int) {
        val color = ContextCompat.getColor(this, colorRes)
        if (sentenceMode) {
            sentenceText.text = item
            sentenceText.setTextColor(color)
        } else {
            wordText.text = item
            wordText.setTextColor(color)
        }
    }

    /** Koloruje słowa zdania: zielone – dobrze, pomarańczowe – niewyraźne, czerwone – błędne/pominięte. */
    private fun showSentenceChecks(checks: List<SentenceMatcher.WordCheck>) {
        val sb = SpannableStringBuilder()
        for ((k, c) in checks.withIndex()) {
            if (k > 0) sb.append(" ")
            val start = sb.length
            sb.append(c.word)
            val colorRes = when (c.status) {
                WordStatus.OK -> R.color.good
                WordStatus.UNCLEAR -> R.color.warn
                WordStatus.WRONG, WordStatus.MISSING -> R.color.bad
                WordStatus.SKIPPED -> R.color.text_secondary
            }
            sb.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, colorRes)),
                start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (c.status != WordStatus.OK && c.status != WordStatus.SKIPPED) {
                sb.setSpan(UnderlineSpan(), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        sentenceText.setTextColor(ContextCompat.getColor(this, R.color.text))
        sentenceText.text = sb
    }

    private fun sentenceProblems(checks: List<SentenceMatcher.WordCheck>): String {
        fun clean(w: String) = w.trim { !it.isLetterOrDigit() }
        val unclear = checks.filter { it.status == WordStatus.UNCLEAR || it.status == WordStatus.WRONG }
            .joinToString(", ") { "„${clean(it.word)}”" }
        val missing = checks.filter { it.status == WordStatus.MISSING }
            .joinToString(", ") { "„${clean(it.word)}”" }
        return buildString {
            if (unclear.isNotEmpty()) append("Warto powtórzyć: $unclear. ")
            if (missing.isNotEmpty()) append("Zabrakło mi: $missing.")
        }.trim()
    }

    private fun handleOutcome(o: Outcome, recording: Uri? = null) {
        if (!sessionActive) return
        attempt++
        heardThisItem.add(o.heard ?: "—")
        recordingsThisItem.add(recording?.toString() ?: "")
        if (recording != null) {
            lastRecording = recording
            myRecordingButton.visibility = View.VISIBLE
        }
        if (stressMode) {
            if (o.verdict != WordMatcher.Verdict.NOTHING_HEARD) {
                lastChecks = o.checks
                lastStress = o.stress
                showStressSentence()
            }
        } else if (o.checks != null && o.verdict != WordMatcher.Verdict.NOTHING_HEARD) {
            showSentenceChecks(o.checks)
        }

        if (o.verdict == WordMatcher.Verdict.CORRECT) {
            if (!sentenceMode) showItem(items[index], R.color.good)
            setStatus(if (o.reason != null) "✅ ${o.reason}" else "✅ Dobrze!", R.color.good)
            recordResult(passed = true)
            handler.postDelayed({ nextItem() }, if (sentenceMode) 2200L else 1400L)
            return
        }

        val reason = when {
            o.verdict == WordMatcher.Verdict.NOTHING_HEARD -> nothingHeardReason
            o.reason != null -> o.reason
            o.checks != null -> sentenceProblems(o.checks).ifEmpty { "Prawie." }
            o.verdict == WordMatcher.Verdict.UNCLEAR -> if (o.heard != null)
                "Prawie! Brzmiało jak „${o.heard}”." else "Prawie!"
            else -> "Brzmiało jak „${o.heard}”."
        }

        if (attempt < MAX_ATTEMPTS) {
            if (!sentenceMode) showItem(items[index], R.color.warn)
            val next = "(próba ${attempt + 1} z $MAX_ATTEMPTS)"
            setStatus("$reason\nSpróbujmy jeszcze raz – trochę wolniej. $next", R.color.warn)
            // dłuższa pauza, gdy trzeba przeczytać, które słowa były niewyraźne
            val pause = if (o.checks != null) 3500L else if (lectorOn) 1800L else 2500L
            handler.postDelayed({
                if (lectorOn) {
                    beginAttempt(prefix = "Spróbujmy jeszcze raz, spokojnie.")
                    setStatus("$reason\n🔊 Posłuchaj i spróbuj jeszcze raz – trochę wolniej. $next", R.color.warn)
                } else {
                    beginAttempt()
                }
            }, pause)
        } else {
            if (!sentenceMode) showItem(items[index], R.color.text_secondary)
            setStatus("$reason\nNic nie szkodzi – wrócimy do tego później. Idziemy dalej.", R.color.text_secondary)
            recordResult(passed = false)
            handler.postDelayed({ nextItem() }, if (o.checks != null) 3500L else 2200L)
        }
    }

    private fun recordResult(passed: Boolean, skipped: Boolean = false) {
        val item = items.getOrNull(index) ?: return
        if (results.any { it.index == index }) return
        results.add(WordResult(index, item, attempt, passed, skipped,
            ArrayList(heardThisItem), ArrayList(recordingsThisItem)))
    }

    private fun nextItem() {
        index++
        if (index >= items.size) showSummary() else presentItem()
    }

    private fun showSummary() {
        sessionActive = false
        stopAll()
        if (results.isNotEmpty()) {
            val n = results.size.toDouble()
            val key = historyKey ?: when {
                stressMode -> "STRESS"
                sentenceMode -> "SENTENCES"
                else -> "WORDS"
            }
            runCatching {
                SpontaneousHistory.appendGeneric(this, key, mapOf(
                    "firstTry" to 100.0 * results.count { it.passed && it.attempts == 1 } / n,
                    "passed" to 100.0 * results.count { it.passed } / n,
                    "items" to n
                ), "${results.size} ${if (sentenceMode) "zdań" else "słów"}")
            }
        }
        val i = Intent(this, SummaryActivity::class.java)
        i.putExtra(SummaryActivity.EXTRA_RESULTS, WordResult.encode(results))
        i.putExtra(EXTRA_MODE, mode)
        if (results.any { r -> r.recordings.any { it.isNotEmpty() } }) {
            i.putExtra(SummaryActivity.EXTRA_FOLDER, RecordingStore.relativePath(sessionFolder))
        }
        startActivity(i)
        finish()
    }

    // ------------------------------------------------------------- pomocnicze

    private fun setStatus(text: String, colorRes: Int) {
        statusText.text = text
        statusText.setTextColor(ContextCompat.getColor(this, colorRes))
    }

    private fun showInfoDialog(title: String, msg: String) {
        if (isFinishing) return
        AlertDialog.Builder(this).setTitle(title).setMessage(msg)
            .setPositiveButton("OK", null).show()
    }

    /** Strefa docelowa głośności – ta sama, co w ćwiczeniu „Zielona strefa” (dB). */
    private fun zoneTarget(): Double =
        getSharedPreferences("voice", MODE_PRIVATE).getFloat("zone", -26f).toDouble()

    /**
     * Wszystkie kafelki tej samej wysokości – równej najwyższemu z nich.
     * Liczone przy rzeczywistej wielkości czcionki telefonu, więc nic się nie przycina.
     */
    private fun equalizeTiles() {
        val tiles = listOf(R.id.tileWords, R.id.tileSpontaneous, R.id.tileVoice,
            R.id.tileRelax, R.id.tilePlan, R.id.tileProgress, R.id.tileCheckup, R.id.tileSwallow,
            R.id.tileLadder, R.id.tileTalk).map { findViewById<View>(it) }
        if (tiles.any { it.width == 0 }) { homePanel.post { equalizeTiles() }; return }
        var max = 0
        for (t in tiles) {
            t.measure(View.MeasureSpec.makeMeasureSpec(t.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            max = maxOf(max, t.measuredHeight)
        }
        for (t in tiles) {
            t.layoutParams = t.layoutParams.apply { height = max }
        }
    }

    private fun showHome() {
        homePanel.visibility = View.VISIBLE
        startPanel.visibility = View.GONE
        exercisePanel.visibility = View.GONE
        refreshHome()
    }

    private fun showStartPanel() {
        if (::mirror.isInitialized && mirror.isOn) {
            mirror.stop()
            findViewById<View>(R.id.mirrorBox).visibility = View.GONE
        }
        homePanel.visibility = View.GONE
        exercisePanel.visibility = View.GONE
        startPanel.visibility = View.VISIBLE
        findViewById<Button>(R.id.backHomeButton).visibility = if (openedDirectly) View.GONE else View.VISIBLE
        updateStartInfo()
    }

    /** Powitanie wg pory dnia, seria dni i postęp planu dnia. */
    private fun refreshHome() {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        greetingText.text = when (hour) {
            in 5..10 -> "Dzień dobry"
            in 11..17 -> "Witaj"
            else -> "Dobry wieczór"
        }
        runCatching {
            val last = SpontaneousHistory.load(this).lastOrNull { it.task == CheckupActivity.KEY }
            val days = last?.let { ((System.currentTimeMillis() - it.time) / 86_400_000L).toInt() }
            findViewById<TextView>(R.id.tileCheckupSub).text = when {
                days == null -> "raport dla logopedy"
                days >= 7 -> "czas na test!"
                else -> "kolejny za ${7 - days} dni"
            }
            findViewById<TextView>(R.id.tileSwallowSub).text = if (SwallowService.running) "✅ włączone" else "przypomnienia"
        }
        val streak = SpontaneousHistory.streak(this)
        val (done, total) = SpontaneousHistory.planProgress(this)
        val streakText = when {
            streak == 0 -> "Zacznij dziś serię ćwiczeń"
            streak == 1 -> "🔥 1 dzień z rzędu"
            else -> "🔥 $streak dni z rzędu"
        }
        streakPill.text = "$streakText   ·   plan dnia: $done/$total"
        showWeek()
        findViewById<Button>(R.id.homePlanButton).text =
            if (done >= total) "✅  Plan dnia wykonany" else if (done > 0) "▶  Dokończ plan dnia" else "▶  Zacznij plan dnia"
    }

    /** Tydzień do tygodnia: średnia głośność i tempo z wszystkich ćwiczeń, które je mierzą. */
    private fun showWeek() {
        val view = findViewById<TextView>(R.id.weekText)
        val now = System.currentTimeMillis()
        val day = 24L * 3600 * 1000
        val all = SpontaneousHistory.load(this)
        fun avg(key: String, from: Long, to: Long) =
            all.filter { it.time in from until to }.mapNotNull { it.value(key) }.takeIf { it.isNotEmpty() }?.average()
        val lines = ArrayList<String>()
        val l1 = avg("loudness", now - 7 * day, now + 1)
        val l0 = avg("loudness", now - 14 * day, now - 7 * day)
        if (l1 != null) lines.add("🔊 Głośność: %.0f dB".format(l1) + (l0?.let {
            val d = l1 - it
            "  (tydzień wcześniej %.0f dB%s)".format(it, when { d >= 1.5 -> " – głośniej ↑"; d <= -1.5 -> " – ciszej"; else -> "" })
        } ?: ""))
        val r1 = avg("rate", now - 7 * day, now + 1)
        val r0 = avg("rate", now - 14 * day, now - 7 * day)
        if (r1 != null) lines.add("⏱ Tempo: %.1f syl/s".format(r1) + (r0?.let { "  (tydzień wcześniej %.1f)".format(it) } ?: ""))
        val n = all.count { it.time >= now - 7 * day }
        if (n > 0) lines.add("✔ Ćwiczeń w tym tygodniu: $n")
        view.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        view.text = lines.joinToString("\n")
    }

    override fun onResume() {
        super.onResume()
        if (::homePanel.isInitialized && homePanel.visibility == View.VISIBLE) refreshHome()
    }

    override fun onPause() {
        super.onPause()
        if (sessionActive) {
            stopAll()
            setStatus("Wstrzymano. Naciśnij „Odsłuchaj” lub „Mów teraz”, aby kontynuować.", R.color.text_secondary)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recorder?.cancel()
        stopPlayer()
        googleRecognizer?.destroy()
        worker.shutdown()
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
