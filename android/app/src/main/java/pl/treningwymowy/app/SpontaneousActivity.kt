package pl.treningwymowy.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import pl.treningwymowy.app.SpontaneousContent.Task
import pl.treningwymowy.app.SpontaneousAnalyzer.Analysis
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class SpontaneousActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_TASK = "task"
        private const val PREFS_PHOTOS = "photos"
        private const val KEY_PHOTOS = "uris"
        private const val MAX_MS = 120_000
        private const val FREE_MAX_MS = 300_000
        private const val FREE_SILENCE_MS = 12_000
        private const val CATEGORY_MS = 60_000
        private const val OPENING_MS = 30_000
        private const val THINK_SILENCE_MS = 8_000
        private const val UTT_READY = "ready_"
    }

    private enum class State { MENU, READY, RECORDING, ANALYZING, RESULT }

    // --- widoki ---
    private lateinit var menuPanel: View
    private lateinit var menuList: LinearLayout
    private lateinit var menuInfo: TextView
    private lateinit var taskPanel: View
    private lateinit var taskTitle: TextView
    private lateinit var taskInstruction: TextView
    private lateinit var taskImage: ImageView
    private lateinit var taskPrompt: TextView
    private lateinit var toggleTextButton: Button
    private lateinit var timerText: TextView
    private lateinit var micLevel: View
    private lateinit var meter: LiveMeterView
    private lateinit var taskStatus: TextView
    private lateinit var mainButton: Button
    private lateinit var resultPanel: View
    private lateinit var resultContainer: LinearLayout
    private var photosButton: Button? = null
    private var unsplashButton: Button? = null
    private var llmButton: Button? = null
    private var rateButton: Button? = null
    private lateinit var taskCredit: TextView

    // --- stan ---
    private var state = State.MENU
    private var task = Task.QUESTION
    private var freeTopic = ""
    private var pub: SpontaneousContent.Pub? = null
    private var freeAsked = false
    private var question = ""
    private var words3: List<String> = emptyList()
    private var category = ""
    private var story: SpontaneousContent.Story? = null
    private var photo: Uri? = null
    private var useUnsplash = false                 // bieżące zdjęcie z Unsplash zamiast z galerii
    private var unsplashPhoto: Unsplash.Photo? = null
    private var storyTextVisible = false

    // --- zadania z planem (kroki zaznaczane przyciskiem) ---
    private var scenario: SpontaneousContent.Scenario? = null
    private var sellText = ""
    private var spineHero = ""
    private var steps: List<String> = emptyList()
    private var stepIndex = 0
    private val stepTimes = mutableListOf<Long>()   // ms od początku nagrania, w którym zaczął się krok
    private var userStopped = false
    // --- krócej i krócej ---
    private var brevityTopic = ""
    private var brevityRound = 0
    private val brevityCounts = mutableListOf<Int>()
    // --- tak, i… / krótko mówiąc ---
    private var yesAnd = ""
    private var ramble: SpontaneousContent.Story? = null
    // --- opowiadanie, rozmowa, humor ---
    private var openingTopic = ""
    private var sensesTopic = ""
    private var smallTalk = ""
    private var intro: SpontaneousContent.Intro? = null
    private var rallyLine = ""
    private var paraLine = ""
    private var iSituation = ""
    private var injectTopic = ""
    private var injectWords: List<String> = emptyList()
    private var injectShown = 0
    private var similarPair = ""
    private var storyStart = ""
    private var explainTopic = ""
    private var moralTopic = ""
    private var compliment = ""
    private var praiseSit = ""
    private var nameIntro = SpontaneousContent.NAME_INTROS.first()
    private var joinSit = ""
    private var byeSit = ""
    private var openQ: SpontaneousContent.OpenQ? = null
    private var complaint = ""
    private var humorTopic: SpontaneousContent.HTopic? = null
    private var joke: SpontaneousContent.Joke? = null
    // --- słowa i pamięć ---
    private var letter = "K"
    private var spanLen = 3
    private var spanFails = 0
    private var spanBest = 0
    private var spanSentence = ""
    private val spanUsed = mutableSetOf<String>()
    private val spanLog = mutableListOf<Triple<String, Boolean, String>>()   // (zdanie, udane, usłyszane)
    private var series: SpontaneousContent.Series? = null
    // --- zła nazwa ---
    private var wnCurrent: SpontaneousContent.Thing? = null
    private var wnPool = ArrayDeque<SpontaneousContent.Thing>()
    private val wnShown = mutableListOf<SpontaneousContent.Thing>()
    private val wnReactions = mutableListOf<Long>()
    private var wnSkipped = 0
    private var wnAwaiting = false
    private var wnShownAt = 0L
    private var wnTimeout: Runnable? = null

    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var lectorOn = true
    private var recorder: VoiceRecorder? = null
    private var recordStart = 0L
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var lastWav: File? = null
    private var token = 0

    private val pickPhotos = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val set = photoSet().toMutableSet()
        for (u in uris) {
            runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            set.add(u.toString())
        }
        savePhotos(set)
        updatePhotosButton()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_spontaneous)
        SystemBars.apply(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        title = getString(R.string.spontaneous_title)

        menuPanel = findViewById(R.id.menuPanel)
        menuList = findViewById(R.id.menuList)
        menuInfo = findViewById(R.id.menuInfo)
        taskPanel = findViewById(R.id.taskPanel)
        taskTitle = findViewById(R.id.taskTitle)
        taskInstruction = findViewById(R.id.taskInstruction)
        taskImage = findViewById(R.id.taskImage)
        taskCredit = findViewById(R.id.taskCredit)
        taskCredit.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        taskPrompt = findViewById(R.id.taskPrompt)
        toggleTextButton = findViewById(R.id.toggleTextButton)
        timerText = findViewById(R.id.timerText)
        micLevel = findViewById(R.id.spMicLevel)
        meter = LiveMeterView(this)
        (micLevel as android.widget.FrameLayout).addView(meter, android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        taskStatus = findViewById(R.id.taskStatus)
        mainButton = findViewById(R.id.mainButton)
        resultPanel = findViewById(R.id.resultPanel)
        resultContainer = findViewById(R.id.resultContainer)

        lectorOn = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("lector", true)
        buildMenu()

        mainButton.setOnClickListener {
            when (state) {
                State.READY -> startRecording()
                State.RECORDING -> {
                    if (task in SpontaneousContent.STEP_TASKS && stepIndex < steps.size - 1) nextStep()
                    else { userStopped = true; recorder?.stop() }
                }
                else -> {}
            }
        }
        findViewById<Button>(R.id.listenInstructionButton).setOnClickListener { readTask(force = true) }
        findViewById<Button>(R.id.otherTaskButton).setOnClickListener { stopEverything(); newContent(); showTask() }
        findViewById<Button>(R.id.taskMenuButton).setOnClickListener { showMenu() }
        toggleTextButton.setOnClickListener {
            storyTextVisible = !storyTextVisible
            showPromptForTask()
        }
        findViewById<Button>(R.id.playRecordingButton).setOnClickListener { playLast() }
        findViewById<Button>(R.id.againButton).setOnClickListener { showTask() }  // „Krócej i krócej” – od 1. rundy
        findViewById<Button>(R.id.nextButton).setOnClickListener { newContent(); showTask() }
        findViewById<Button>(R.id.resultMenuButton).setOnClickListener { showMenu() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (state == State.MENU) finish() else showMenu()
            }
        })

        tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this))
        intent.getStringExtra(EXTRA_TASK)?.let { key ->
            runCatching { Task.valueOf(key) }.getOrNull()?.let { t -> ensureModel { task = t; newContent(); showTask() } }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    // ------------------------------------------------------------------ menu

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildMenu() {
        var lastSection = "basic"
        for (t in Task.values()) {
            if (t.section != lastSection) {
                lastSection = t.section
                val sec = SpontaneousContent.SECTIONS[t.section]!!
                menuList.addView(TextView(this).apply {
                    text = sec.title
                    textSize = 19f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@SpontaneousActivity, R.color.accent))
                    setPadding(dp(4), dp(22), dp(4), 0)
                })
                menuList.addView(TextView(this).apply {
                    text = sec.info
                    textSize = 15f
                    setTextColor(ContextCompat.getColor(this@SpontaneousActivity, R.color.text_secondary))
                    setPadding(dp(4), dp(2), dp(4), dp(2))
                })
            }
            menuList.addView(Button(this).apply {
                text = "${t.icon}  ${t.title}"
                textSize = 21f
                isAllCaps = false
                gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(18), 0, dp(18), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(72))
                    .apply { topMargin = dp(8) }
                setOnClickListener { ensureModel { task = t; newContent(); showTask() } }
            })
            if (t == Task.PICTURE) {
                photosButton = Button(this).apply {
                    textSize = 15f
                    isAllCaps = false
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                    setOnClickListener { managePhotos() }
                }
                menuList.addView(photosButton)
                unsplashButton = Button(this).apply {
                    textSize = 15f
                    isAllCaps = false
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                        .apply { topMargin = dp(4) }
                    setOnClickListener { unsplashSettings() }
                }
                menuList.addView(unsplashButton)
                updatePhotosButton()
            }
        }
        llmButton = Button(this).apply {
            textSize = 17f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
                .apply { topMargin = dp(24) }
            setOnClickListener { llmSettings() }
        }
        menuList.addView(llmButton)
        updateLlmButton()
        rateButton = Button(this).apply {
            textSize = 17f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
                .apply { topMargin = dp(8) }
            setOnClickListener { rateSettings() }
        }
        menuList.addView(rateButton)
        updateRateButton()
        menuList.addView(Button(this).apply {
            text = getString(R.string.progress_button)
            textSize = 20f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68))
                .apply { topMargin = dp(24) }
            setOnClickListener { startActivity(Intent(this@SpontaneousActivity, ProgressActivity::class.java)) }
        })
    }

    private fun showMenu() {
        stopEverything()
        state = State.MENU
        menuPanel.visibility = View.VISIBLE
        taskPanel.visibility = View.GONE
        resultPanel.visibility = View.GONE
    }

    // --------------------------------------------------------------- zdjęcia

    private fun photoSet(): Set<String> =
        getSharedPreferences(PREFS_PHOTOS, MODE_PRIVATE).getStringSet(KEY_PHOTOS, emptySet()) ?: emptySet()

    private fun savePhotos(set: Set<String>) {
        getSharedPreferences(PREFS_PHOTOS, MODE_PRIVATE).edit().putStringSet(KEY_PHOTOS, HashSet(set)).apply()
    }

    private fun updatePhotosButton() {
        photosButton?.text = "Moje zdjęcia do opisu: ${photoSet().size} – dodaj / usuń"
        unsplashButton?.text = if (Unsplash.enabled(this)) "🌐 Losowe zdjęcia z Unsplash: włączone"
            else "🌐 Losowe zdjęcia z Unsplash: wyłączone"
    }

    /** Klucz Unsplash (Access Key) i włączenie losowych zdjęć. */
    private fun unsplashSettings() {
        val pad = dp(16)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, 0) }
        val keyEdit = android.widget.EditText(this).apply {
            hint = "Access Key"
            setText(Unsplash.key(this@SpontaneousActivity))
            isSingleLine = true
            textSize = 15f
        }
        val on = android.widget.CheckBox(this).apply {
            text = "Używaj losowych zdjęć z Unsplash"
            isChecked = Unsplash.enabled(this@SpontaneousActivity) || Unsplash.key(this@SpontaneousActivity).isEmpty()
        }
        box.addView(keyEdit); box.addView(on)
        AlertDialog.Builder(this)
            .setTitle("Zdjęcia z Unsplash")
            .setMessage("Wklej klucz „Access Key” ze strony unsplash.com/developers (Your apps → Twoja aplikacja). " +
                "Klucz zostaje tylko w telefonie. Potrzebny jest internet. Gdy Unsplash nie odpowie, pokażę Twoje zdjęcia.")
            .setView(box)
            .setPositiveButton("Zapisz") { _, _ ->
                Unsplash.save(this, keyEdit.text.toString(), on.isChecked)
                updatePhotosButton()
            }
            .setNegativeButton("Anuluj", null)
            .show()
    }

    // ------------------------------------------------------- definicja tempa

    private fun updateRateButton() {
        rateButton?.text = "⏱ Dobre tempo: " + RateDefinition.current.label()
    }

    /** Co liczy się jako dobre tempo: miara, jednostka i zakres od–do. */
    private fun rateSettings() {
        var d = RateDefinition.current
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 15f; setPadding(0, dp(10), 0, dp(2)) }
        val minEdit = android.widget.EditText(this).apply { textSize = 18f; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        val maxEdit = android.widget.EditText(this).apply { textSize = 18f; inputType = minEdit.inputType }
        fun fill() { minEdit.setText(d.fmt(d.min)); maxEdit.setText(d.fmt(d.max)) }
        val measureGroup = android.widget.RadioGroup(this)
        RateDefinition.Measure.values().forEach { m ->
            measureGroup.addView(android.widget.RadioButton(this).apply { text = m.label; textSize = 16f; id = View.generateViewId(); isChecked = m == d.measure; tag = m })
        }
        val unitGroup = android.widget.RadioGroup(this)
        RateDefinition.Unit.values().forEach { u ->
            unitGroup.addView(android.widget.RadioButton(this).apply { text = u.label; textSize = 16f; id = View.generateViewId(); isChecked = u == d.unit; tag = u })
        }
        fun picked(g: android.widget.RadioGroup) = g.findViewById<View>(g.checkedRadioButtonId)?.tag
        val reset = { d = RateDefinition.defaults(picked(measureGroup) as RateDefinition.Measure, picked(unitGroup) as RateDefinition.Unit); fill() }
        measureGroup.setOnCheckedChangeListener { _, _ -> reset() }
        unitGroup.setOnCheckedChangeListener { _, _ -> reset() }
        box.addView(label("Co mierzyć:")); box.addView(measureGroup)
        box.addView(label("Jednostka:")); box.addView(unitGroup)
        box.addView(label("Dobre tempo – od:")); box.addView(minEdit)
        box.addView(label("do:")); box.addView(maxEdit)
        box.addView(TextView(this).apply {
            text = "„Z przerwami” liczy całą wypowiedź razem z pauzami, „bez przerw” – samo mówienie. Zmiana miary albo jednostki wpisuje typowy zakres; możesz go poprawić, np. zgodnie z zaleceniem logopedy."
            textSize = 14f; setTextColor(ContextCompat.getColor(this@SpontaneousActivity, R.color.text_secondary)); setPadding(0, dp(10), 0, 0)
        })
        fill()
        AlertDialog.Builder(this)
            .setTitle("Definicja dobrego tempa")
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setPositiveButton("Zapisz") { _, _ ->
                val min = RateDefinition.parse(minEdit.text.toString())
                val max = RateDefinition.parse(maxEdit.text.toString())
                if (min == null || max == null || min <= 0 || max <= min) {
                    android.widget.Toast.makeText(this, "Wpisz dwie liczby: „od” mniejsze niż „do”.", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    RateDefinition.save(this, RateDefinition.Def(picked(measureGroup) as RateDefinition.Measure,
                        picked(unitGroup) as RateDefinition.Unit, min, max))
                    updateRateButton()
                }
            }
            .setNeutralButton("Domyślne") { _, _ -> RateDefinition.save(this, RateDefinition.DEFAULT); updateRateButton() }
            .setNegativeButton("Anuluj", null)
            .show()
    }

    // ------------------------------------------------------- analiza AI

    private fun updateLlmButton() {
        val cfg = SpeechLlm.config(this)
        llmButton?.text = "🤖 Składnia i sens (AI): " + if (cfg.ready) "włączona – ${cfg.provider.label.substringBefore(" (")}" else "wyłączona"
    }

    /** Wybór dostawcy modelu językowego, klucz API, model i włączenie analizy składni i sensu. */
    private fun llmSettings() {
        val cfg = SpeechLlm.config(this)
        val pad = dp(16)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, 0) }
        val group = android.widget.RadioGroup(this)
        val ids = HashMap<Int, SpeechLlm.Provider>()
        for (p in SpeechLlm.Provider.values()) {
            val rb = android.widget.RadioButton(this).apply { text = p.label; textSize = 15f; id = View.generateViewId() }
            ids[rb.id] = p
            group.addView(rb)
            if (p == cfg.provider) rb.isChecked = true
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 14f; setPadding(0, dp(10), 0, 0)
            setTextColor(ContextCompat.getColor(this@SpontaneousActivity, R.color.text_secondary)) }
        val keyLabel = label("")
        val keyEdit = android.widget.EditText(this).apply {
            isSingleLine = true; textSize = 15f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val modelEdit = android.widget.EditText(this).apply { isSingleLine = true; textSize = 15f }
        val urlLabel = label("Adres serwera (np. https://openrouter.ai/api/v1):")
        val urlEdit = android.widget.EditText(this).apply { isSingleLine = true; textSize = 15f; setText(cfg.url) }
        val on = android.widget.CheckBox(this).apply {
            text = "Oceniaj składnię i sens po każdej wypowiedzi"
            isChecked = cfg.on || cfg.key.isEmpty()
        }
        var current = cfg.provider
        fun showProvider(p: SpeechLlm.Provider) {
            current = p
            keyLabel.text = "Klucz API (${p.keyHint}):"
            keyEdit.setText(SpeechLlm.keyFor(this, p))
            modelEdit.setText(SpeechLlm.modelFor(this, p))
            val openai = p == SpeechLlm.Provider.OPENAI
            urlLabel.visibility = if (openai) View.VISIBLE else View.GONE
            urlEdit.visibility = if (openai) View.VISIBLE else View.GONE
        }
        group.setOnCheckedChangeListener { _, id -> ids[id]?.let { showProvider(it) } }
        box.addView(group)
        box.addView(keyLabel); box.addView(keyEdit)
        box.addView(label("Model:")); box.addView(modelEdit)
        box.addView(urlLabel); box.addView(urlEdit)
        box.addView(on)
        showProvider(cfg.provider)
        fun save() {
            SpeechLlm.save(this, current, keyEdit.text.toString(), modelEdit.text.toString(), urlEdit.text.toString(), on.isChecked)
            updateLlmButton()
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle("Analiza składni i sensu (AI)")
            .setMessage("Po wypowiedzi rozpoznany TEKST (bez nagrania) jest wysyłany do wybranego modelu językowego, " +
                "który ocenia budowę zdań, logikę i zgodność z zadaniem oraz podpowiada, jak powiedzieć to lepiej. " +
                "Działa w zadaniach z mówieniem pełnymi zdaniami. Potrzebny jest internet i własny klucz API – zostaje tylko w telefonie.")
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setPositiveButton("Zapisz") { _, _ -> save() }
            .setNeutralButton("Sprawdź", null)
            .setNegativeButton("Anuluj", null)
            .create()
        dlg.setOnShowListener {
            dlg.getButton(android.content.DialogInterface.BUTTON_NEUTRAL).setOnClickListener { btn ->
                btn.isEnabled = false
                val test = SpeechLlm.Config(current, keyEdit.text.toString().trim(),
                    modelEdit.text.toString().trim().ifEmpty { current.defaultModel },
                    urlEdit.text.toString().trim().ifEmpty { SpeechLlm.DEFAULT_OPENAI_URL }, true)
                Thread {
                    val r = runCatching { SpeechLlm.test(test) }
                    handler.post {
                        btn.isEnabled = true
                        if (isFinishing) return@post
                        r.onSuccess { info("Połączenie działa ✅", "Model ${test.model} odpowiedział: „${it.take(60)}”") }
                            .onFailure { info("Nie działa", it.message ?: "brak połączenia") }
                    }
                }.start()
            }
        }
        dlg.show()
    }

    private fun managePhotos() {
        val n = photoSet().size
        val b = AlertDialog.Builder(this)
            .setTitle("Zdjęcia do opisywania")
            .setMessage("Wybierz z galerii zdjęcia, które będziesz opisywać – najlepiej takie, na których coś się dzieje (rodzina, wycieczki, uroczystości). Teraz: $n.")
            .setPositiveButton("Dodaj zdjęcia") { _, _ -> pickPhotos.launch(arrayOf("image/*")) }
            .setNegativeButton("Zamknij", null)
        if (n > 0) b.setNeutralButton("Usuń wszystkie") { _, _ -> savePhotos(emptySet()); updatePhotosButton() }
        b.show()
    }

    /** Wczytuje zdjęcie pomniejszone i obrócone zgodnie z EXIF. */
    private fun loadBitmap(uri: Uri, maxDim: Int = 1400): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        val bmp = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        val rotation = contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (bmp != null && rotation != 0f)
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
        else bmp
    } catch (e: Exception) {
        null
    }

    // ------------------------------------------------------------ model mowy

    private fun ensureModel(then: () -> Unit) {
        when {
            VoskEngine.isLoaded -> then()
            VoskEngine.isInstalled(this) -> loadModel(then)
            else -> AlertDialog.Builder(this)
                .setTitle("Pobrać model mowy?")
                .setMessage("Mowa spontaniczna jest analizowana w telefonie. Potrzebny jest polski model mowy (ok. 50 MB) – pobiera się tylko raz.")
                .setPositiveButton("Pobierz") { _, _ -> downloadModel(then) }
                .setNegativeButton("Anuluj", null)
                .show()
        }
    }

    private fun downloadModel(then: () -> Unit) {
        menuInfo.text = "Pobieranie modelu…"
        worker.execute {
            try {
                VoskEngine.download(this) { pct ->
                    handler.post { menuInfo.text = if (pct in 0..99) "Pobieranie modelu… $pct%" else "Rozpakowywanie…" }
                }
                handler.post { loadModel(then) }
            } catch (e: Exception) {
                handler.post {
                    menuInfo.setText(R.string.spontaneous_info)
                    info("Błąd pobierania", "Sprawdź internet i spróbuj ponownie.\n(${e.message})")
                }
            }
        }
    }

    private fun loadModel(then: () -> Unit) {
        menuInfo.text = "Wczytywanie modelu mowy…"
        worker.execute {
            try {
                VoskEngine.load(this)
                handler.post { menuInfo.setText(R.string.spontaneous_info); then() }
            } catch (e: Throwable) {
                handler.post {
                    menuInfo.setText(R.string.spontaneous_info)
                    info("Błąd modelu", "Nie udało się wczytać modelu mowy.\n(${e.message})")
                }
            }
        }
    }

    // --------------------------------------------------------------- zadania

    /** Losuje nową treść dla bieżącego typu zadania. */
    private fun newContent() {
        when (task) {
            Task.QUESTION -> question = SpontaneousContent.QUESTIONS.filter { it != question }.random()
            Task.STORY3 -> {
                val pool = ExerciseLists.load(this, ExerciseLists.MODE_WORDS)
                    .let { if (it.size >= 3) it else ExerciseLists.DEFAULT_WORDS }
                words3 = pool.shuffled().distinctBy { WordMatcher.normalize(it) }.take(3)
            }
            Task.PICTURE -> {
                useUnsplash = Unsplash.enabled(this)
                unsplashPhoto = null
                val photos = photoSet().toList()
                photo = if (photos.isEmpty()) null
                    else Uri.parse(photos.filter { it != photo?.toString() }.ifEmpty { photos }.random())
            }
            Task.CATEGORY -> category = SpontaneousContent.CATEGORIES.filter { it != category }.random()
            Task.RETELL -> {
                story = SpontaneousContent.STORIES.filter { it != story }.random()
                storyTextVisible = false
            }
            Task.STRUCTURE -> {
                scenario = SpontaneousContent.SCENARIOS.filter { it != scenario }.random()
                steps = scenario!!.plan.steps
            }
            Task.SELL -> {
                sellText = "Sprzedaj ${SpontaneousContent.PRODUCTS.random()} ${SpontaneousContent.BUYERS.random()}."
                steps = SpontaneousContent.PLAN_PSB.steps
            }
            Task.SPINE -> {
                spineHero = SpontaneousContent.SPINE_HEROES.filter { it != spineHero }.random()
                steps = SpontaneousContent.SPINE_STEPS
            }
            Task.BREVITY -> brevityTopic = SpontaneousContent.BREVITY_TOPICS.filter { it != brevityTopic }.random()
            Task.YES_AND -> yesAnd = SpontaneousContent.YES_AND_PROMPTS.filter { it != yesAnd }.random()
            Task.SUMMARY -> {
                ramble = SpontaneousContent.RAMBLES.filter { it != ramble }.random()
                storyTextVisible = false
            }
            Task.WRONG_NAME -> {}
            Task.OPENING -> openingTopic = SpontaneousContent.OPENING_TOPICS.filter { it != openingTopic }.random()
            Task.SENSES -> sensesTopic = SpontaneousContent.SENSES_TOPICS.filter { it != sensesTopic }.random()
            Task.SMALL_TALK -> smallTalk = SpontaneousContent.SMALL_TALK_PROMPTS.filter { it != smallTalk }.random()
            Task.INTRODUCE -> intro = SpontaneousContent.INTROS.filter { it != intro }.random()
            Task.RALLY -> { rallyLine = SpontaneousContent.RALLY_LINES.filter { it != rallyLine }.random(); steps = SpontaneousContent.RALLY_STEPS }
            Task.PARAPHRASE -> paraLine = SpontaneousContent.PARAPHRASE_LINES.filter { it != paraLine }.random()
            Task.I_MESSAGE -> { iSituation = SpontaneousContent.I_SITUATIONS.filter { it != iSituation }.random(); steps = SpontaneousContent.I_STEPS }
            Task.BREATH -> question = SpontaneousContent.QUESTIONS.filter { it != question }.random()
            Task.WORD_INJECT -> {
                injectTopic = SpontaneousContent.INJECT_TOPICS.filter { it != injectTopic }.random()
                injectWords = SpontaneousContent.INJECT_WORDS.shuffled().take(SpontaneousContent.INJECT_MAX); injectShown = 0
            }
            Task.STORY_START -> storyStart = SpontaneousContent.STORY_STARTS.filter { it != storyStart }.random()
            Task.MORAL -> { moralTopic = SpontaneousContent.MORAL_TOPICS.filter { it != moralTopic }.random(); steps = SpontaneousContent.MORAL_STEPS }
            Task.SIMILAR -> similarPair = SpontaneousContent.SIMILAR_PAIRS.filter { it != similarPair }.random()
            Task.FREE -> freeAsked = false
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> pub = SpontaneousContent.pubPick(task, pub)
            Task.FLOW -> {}
            Task.EXPLAIN -> explainTopic = SpontaneousContent.EXPLAIN_TOPICS.filter { it != explainTopic }.random()
            Task.COMPLIMENT -> compliment = SpontaneousContent.COMPLIMENTS.filter { it != compliment }.random()
            Task.PRAISE -> praiseSit = SpontaneousContent.PRAISE_SITUATIONS.filter { it != praiseSit }.random()
            Task.NAME -> nameIntro = SpontaneousContent.NAME_INTROS.filter { it != nameIntro }.random()
            Task.JOIN -> { joinSit = SpontaneousContent.JOIN_SITUATIONS.filter { it != joinSit }.random(); steps = SpontaneousContent.JOIN_STEPS }
            Task.GOODBYE -> { byeSit = SpontaneousContent.GOODBYE_SITUATIONS.filter { it != byeSit }.random(); steps = SpontaneousContent.GOODBYE_STEPS }
            Task.OPEN_QUESTION -> openQ = SpontaneousContent.OPEN_QUESTIONS.filter { it != openQ }.random()
            Task.CALM_REPLY -> {
                complaint = SpontaneousContent.COMPLAINTS.filter { it != complaint }.random()
                steps = SpontaneousContent.CALM_STEPS
            }
            Task.HUMOR -> {
                val h = SpontaneousContent.HUMOR_TOPICS.filter { it != humorTopic }.random()
                humorTopic = h
                steps = listOf("Prawda – co każdy wie o: ${h.nom}", "Nie znoszę ${h.gen}, bo…", "Uwielbiam ${h.acc}, bo…")
            }
            Task.PUNCHLINE -> joke = SpontaneousContent.JOKES.filter { it != joke }.random()
            Task.LETTER -> letter = SpontaneousContent.LETTERS.filter { it != letter }.random()
            Task.SPAN -> {}
            Task.AUTOMATIC -> series = SpontaneousContent.SERIES.filter { it != series }.random()
        }
    }

    /** Nowe zdanie o bieżącej długości (unika powtórek w tej serii). */
    private fun pickSpanSentence() {
        val pool = SpontaneousContent.SPAN_SENTENCES[spanLen] ?: SpontaneousContent.SPAN_SENTENCES.values.flatten()
        spanSentence = (pool.filter { it !in spanUsed }.ifEmpty { pool }).random()
        spanUsed += spanSentence
    }

    /** Wolny temat: użytkownik sam wpisuje temat (może zostawić puste). */
    private fun askFreeTopic() {
        val edit = android.widget.EditText(this).apply {
            setText(freeTopic)
            hint = "np. Moja ostatnia wycieczka"
            textSize = 18f
            setSingleLine(false)
            maxLines = 3
        }
        val box = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(edit) }
        AlertDialog.Builder(this)
            .setTitle("O czym chcesz opowiedzieć?")
            .setMessage("Wpisz temat (albo zostaw puste – temat dowolny).")
            .setView(box)
            .setPositiveButton("Dalej") { _, _ ->
                freeTopic = edit.text.toString().trim()
                freeAsked = true
                showTask()
            }
            .setNegativeButton("Anuluj") { _, _ -> if (taskPanel.visibility != View.VISIBLE) showMenu() }
            .setCancelable(false)
            .show()
    }

    private fun showTask() {
        if (task == Task.FREE && !freeAsked) { askFreeTopic(); return }
        stopEverything()
        if (task == Task.PICTURE && photo == null && !useUnsplash) {
            showMenu()
            AlertDialog.Builder(this)
                .setTitle("Brak zdjęć")
                .setMessage("Najpierw dodaj z galerii kilka zdjęć do opisywania.")
                .setPositiveButton("Dodaj zdjęcia") { _, _ -> pickPhotos.launch(arrayOf("image/*")) }
                .setNegativeButton("Anuluj", null)
                .show()
            return
        }
        menuPanel.visibility = View.GONE
        resultPanel.visibility = View.GONE
        taskPanel.visibility = View.VISIBLE
        taskTitle.text = "${task.icon}  ${task.title}"
        taskInstruction.text = task.instruction
        brevityRound = 0
        brevityCounts.clear()
        if (task == Task.SPAN) {
            spanLen = 3; spanFails = 0; spanBest = 0; spanLog.clear(); spanUsed.clear()
            pickSpanSentence()
        }
        stepIndex = 0
        wnCurrent = null
        timerText.visibility = View.INVISIBLE
        micLevel.visibility = View.INVISIBLE

        taskImage.visibility = View.GONE
        toggleTextButton.visibility = View.GONE
        taskCredit.visibility = View.GONE
        if (task == Task.PICTURE && useUnsplash) {
            showUnsplashPicture()
            return
        }
        if (task == Task.PICTURE) {
            val bmp = photo?.let { loadBitmap(it) }
            if (bmp == null) {
                // zdjęcie usunięte z telefonu – wyrzuć z listy i spróbuj innego
                savePhotos(photoSet() - (photo?.toString() ?: ""))
                updatePhotosButton()
                photo = null
                newContent()
                showTask()
                return
            }
            taskImage.setImageBitmap(bmp)
            taskImage.visibility = View.VISIBLE
        }
        showPromptForTask()
        setReady(reading = true)
        readTask(force = false)
    }

    /** Pobiera losowe zdjęcie z Unsplash w tle; po błędzie wraca do zdjęć z galerii. */
    private fun showUnsplashPicture() {
        showPromptForTask()
        state = State.READY
        mainButton.isEnabled = false
        mainButton.text = "⏳"
        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        taskStatus.text = "⏳ Pobieram zdjęcie z Unsplash…"
        val my = token
        val key = Unsplash.key(this)
        worker.execute {
            val result = runCatching {
                val p = Unsplash.randomScene(key)
                val bmp = Unsplash.loadBitmap(p.imageUrl)
                Unsplash.trackDownload(key, p)
                p to bmp
            }
            handler.post {
                if (my != token || state == State.MENU) return@post
                result.onSuccess { (p, bmp) ->
                    unsplashPhoto = p
                    taskImage.setImageBitmap(bmp)
                    taskImage.visibility = View.VISIBLE
                    taskCredit.text = unsplashCredit(p)
                    taskCredit.visibility = View.VISIBLE
                    mainButton.isEnabled = true
                    setReady(reading = true)
                    readTask(force = false)
                }.onFailure { e ->
                    val msg = e.message ?: "brak połączenia"
                    if (photoSet().isNotEmpty()) {
                        useUnsplash = false
                        photo = Uri.parse(photoSet().random())
                        showTask()
                        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.warn))
                        taskStatus.text = "Unsplash: $msg Pokazuję Twoje zdjęcie."
                    } else {
                        mainButton.isEnabled = false
                        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.warn))
                        taskStatus.text = "Nie udało się pobrać zdjęcia: $msg Naciśnij „Inne”, aby spróbować ponownie, albo dodaj swoje zdjęcia."
                    }
                }
            }
        }
    }

    /** „Zdjęcie: Autor / Unsplash” – oba z linkami (wymóg wytycznych Unsplash). */
    private fun unsplashCredit(p: Unsplash.Photo): CharSequence {
        val sb = android.text.SpannableStringBuilder("Zdjęcie: ")
        fun link(text: String, url: String) {
            val s = sb.length
            sb.append(text)
            sb.setSpan(object : android.text.style.ClickableSpan() {
                override fun onClick(widget: View) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }
            }, s, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        link(p.author, p.authorUrl)
        sb.append(" / ")
        link("Unsplash", "https://unsplash.com/?" + Unsplash.UTM)
        return sb
    }

    private fun showPromptForTask() {
        taskPrompt.textSize = 28f
        taskPrompt.text = when (task) {
            Task.QUESTION -> question
            Task.STORY3 -> words3.joinToString("   ·   ")
            Task.PICTURE -> ""
            Task.CATEGORY -> "Kategoria:\n$category"
            Task.RETELL -> {
                toggleTextButton.visibility = View.VISIBLE
                toggleTextButton.setText(if (storyTextVisible) R.string.hide_text else R.string.show_text)
                if (storyTextVisible) {
                    taskPrompt.textSize = 20f
                    story!!.text
                } else "„${story!!.title}”"
            }
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE -> stepsPrompt()
            Task.INTRODUCE -> { taskPrompt.textSize = 22f; "${intro!!.kind}\n\n${intro!!.situation}" }
            Task.PARAPHRASE -> { taskPrompt.textSize = 22f; "„$paraLine”" }
            Task.BREATH -> question
            Task.MORAL, Task.JOIN, Task.GOODBYE -> stepsPrompt()
            Task.NAME -> { taskPrompt.textSize = 22f; "„${nameIntro.second}”" }
            Task.WORD_INJECT -> { taskPrompt.textSize = 22f; injectPrompt() }
            Task.STORY_START -> { taskPrompt.textSize = 22f; "„$storyStart”" }
            Task.SIMILAR -> "Co łączy:\n$similarPair?"
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> { taskPrompt.textSize = 22f; SpontaneousContent.pubPrompt(task, pub ?: SpontaneousContent.pubPick(task, null).also { pub = it }) }
            Task.FREE -> { taskPrompt.textSize = 24f; if (freeTopic.isBlank()) "Temat dowolny\n– opowiadaj, o czym chcesz" else "Temat:\n$freeTopic" }
            Task.FLOW -> { taskPrompt.textSize = 22f; "Rozejrzyj się i mów:\nco widzisz, słyszysz, czujesz, myślisz…" }
            Task.EXPLAIN -> explainTopic
            Task.COMPLIMENT -> "„$compliment”"
            Task.PRAISE -> { taskPrompt.textSize = 22f; praiseSit }
            Task.LETTER -> { taskPrompt.textSize = 30f; "Litera:\n$letter" }
            Task.SPAN -> { taskPrompt.textSize = 24f; "🔊 Posłuchaj i powtórz\n\nZdanie z $spanLen słów" +
                (if (spanBest > 0) "\n(najlepiej: $spanBest)" else "") }
            Task.AUTOMATIC -> {
                taskPrompt.textSize = 26f
                val sr = series!!
                if (sr.proverb) "„${sr.prompt}”\n\nDokończ przysłowie" else sr.prompt
            }
            Task.OPENING -> { taskPrompt.textSize = 24f; openingTopic }
            Task.SENSES -> { taskPrompt.textSize = 24f; "$sensesTopic\n\n👁  👂  👃  👅  ✋" }
            Task.SMALL_TALK -> "„$smallTalk”"
            Task.OPEN_QUESTION -> {
                taskPrompt.textSize = 24f
                "Zamiast:\n„${openQ!!.closed}”\n\nzapytaj tak, żeby ktoś opowiedział historię."
            }
            Task.PUNCHLINE -> {
                taskPrompt.textSize = 24f
                val sb = SpannableStringBuilder(joke!!.setup + " … ")
                val st = sb.length
                sb.append(joke!!.punch)
                sb.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, R.color.accent)), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(android.text.style.RelativeSizeSpan(1.25f), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb
            }
            Task.BREVITY -> {
                taskPrompt.textSize = 24f
                "$brevityTopic\n\nRunda ${brevityRound + 1} z 3:  ok. ${SpontaneousContent.BREVITY_TARGETS[brevityRound]} słów"
            }
            Task.YES_AND -> "„$yesAnd”"
            Task.SUMMARY -> {
                toggleTextButton.visibility = View.VISIBLE
                toggleTextButton.setText(if (storyTextVisible) R.string.hide_text else R.string.show_text)
                if (storyTextVisible) {
                    taskPrompt.textSize = 20f
                    ramble!!.text
                } else "„${ramble!!.title}”"
            }
            Task.WRONG_NAME -> wnCurrent?.let {
                taskPrompt.textSize = 110f
                it.emoji
            } ?: run {
                taskPrompt.textSize = 22f
                "Po starcie pojawi się pierwszy przedmiot.\nMasz ${SpontaneousContent.WRONG_NAME_MS / 1000} sekund."
            }
        }
    }

    /** Sytuacja i plan wypowiedzi – bieżący krok wyróżniony, zrobione wyszarzone. */
    private fun stepsPrompt(): CharSequence {
        taskPrompt.textSize = 19f
        val header = stepHeader()
        val sb = SpannableStringBuilder()
        sb.append(header)
        sb.setSpan(android.text.style.RelativeSizeSpan(1.2f), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (task == Task.STRUCTURE) {
            val s = sb.length
            sb.append("\nPlan: ${scenario!!.plan.name}")
            sb.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, R.color.text_secondary)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(StyleSpan(Typeface.NORMAL), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        sb.append("\n")
        val recording = state == State.RECORDING
        steps.forEachIndexed { i, st ->
            sb.append("\n")
            val s = sb.length
            val mark = when {
                recording && i < stepIndex -> "✓ "
                recording && i == stepIndex -> "➜ "
                else -> "${i + 1}. "
            }
            sb.append(mark + st)
            val c = when {
                recording && i < stepIndex -> R.color.text_secondary
                recording && i == stepIndex -> R.color.accent
                else -> R.color.text
            }
            sb.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, c)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (!(recording && i == stepIndex)) sb.setSpan(StyleSpan(Typeface.NORMAL), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            else sb.setSpan(android.text.style.RelativeSizeSpan(1.15f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    /** „Niespodziewane słowo”: temat, aktualne słowo i wcześniejsze. */
    private fun injectPrompt(): CharSequence {
        if (injectShown == 0) return "Temat: $injectTopic\n\nSłowa pojawią się po starcie."
        val sb = SpannableStringBuilder("Temat: $injectTopic\n\nWpleć słowo:\n")
        val st = sb.length
        sb.append(injectWords[injectShown - 1])
        sb.setSpan(ForegroundColorSpan(ContextCompat.getColor(this, R.color.accent)), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(android.text.style.RelativeSizeSpan(1.6f), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (injectShown > 1) sb.append("\n\nwcześniej: " + injectWords.take(injectShown - 1).joinToString(", "))
        return sb
    }

    private fun stepHeader(): String = when (task) {
        Task.STRUCTURE -> scenario!!.text
        Task.SELL -> sellText
        Task.CALM_REPLY -> "„$complaint”"
        Task.RALLY -> "„$rallyLine”"
        Task.I_MESSAGE -> iSituation
        Task.MORAL -> "Temat: $moralTopic"
        Task.JOIN -> joinSit
        Task.GOODBYE -> byeSit
        Task.HUMOR -> "Temat: ${humorTopic!!.nom}"
        else -> "Bohater: $spineHero"
    }

    /** Krótka nazwa kroku na przycisk („Problem – co nie działa” → „Problem”). */
    private fun shortStep(st: String) = SpontaneousAnalyzer.shortStep(st)

    private fun nextStep() {
        stepIndex++
        stepTimes.add(System.currentTimeMillis() - recordStart)
        showPromptForTask()
        mainButton.text = if (stepIndex < steps.size - 1) "➜ Dalej: ${shortStep(steps[stepIndex + 1])}" else "■ Skończyłem"
    }

    private fun setReady(reading: Boolean = false) {
        state = State.READY
        mainButton.isEnabled = true
        mainButton.text = "🎤 Zaczynam mówić"
        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.text))
        taskStatus.text = when {
            reading && task == Task.RETELL -> "🔊 Posłuchaj historyjki…"
            reading && task == Task.SUMMARY -> "🔊 Posłuchaj…"
            task == Task.CATEGORY || task == Task.LETTER -> "Gdy naciśniesz przycisk, ruszy minuta."
            task == Task.SPAN && taskStatus.text.startsWith("✅") || task == Task.SPAN && taskStatus.text.startsWith("➖") -> taskStatus.text
            task == Task.SPAN -> "Posłuchaj zdania (🔊 – możesz odtworzyć jeszcze raz), potem naciśnij przycisk i powtórz."
            task == Task.AUTOMATIC -> "Mów płynnie, bez pośpiechu – jak piosenkę, którą znasz na pamięć."
            task in SpontaneousContent.STEP_TASKS -> "Przejrzyj plan. W trakcie mówienia naciskaj przycisk przy każdym kolejnym kroku."
            task == Task.BREVITY && brevityRound > 0 -> taskStatus.text   // zostaw wynik poprzedniej rundy
            task == Task.YES_AND -> "Zacznij od „Tak, i…” – rozwiń pomysł, dorzuć coś od siebie."
            task == Task.OPENING -> "Pierwsze zdanie = miejsce, czas albo akcja. Np. „Była trzecia w nocy, gdy…”"
            task == Task.SENSES -> "Mów o tym, co było widać, słychać, czuć – zapachy, smaki, ciepło i zimno."
            task == Task.SMALL_TALK -> "Odpowiedz, dorzuć coś od siebie i zapytaj o coś, co zaprasza do opowieści."
            task == Task.OPEN_QUESTION -> "Zacznij od „Co…”, „Jak…”, „Dlaczego…” albo „Opowiedz…”."
            task == Task.INTRODUCE -> "Podpowiedź: ${intro!!.tip}"
            task == Task.PARAPHRASE -> "Zacznij od „Jeśli dobrze rozumiem…”, oddaj sens własnymi słowami i zadaj jedno pytanie."
            task == Task.BREATH -> "Naciśnij przycisk, weź spokojny wdech nosem (1–2 sekundy) i dopiero wtedy zacznij mówić."
            task == Task.WORD_INJECT -> "Zacznij opowiadać. Co ${SpontaneousContent.INJECT_EVERY_S} s pojawi się nowe słowo do wplecenia."
            task == Task.SIMILAR -> "Zaczynaj od „Oba…”, „Tak samo jak…”, „Też…” – im więcej podobieństw, tym lepiej."
            task in SpontaneousContent.PUBLIC_TASKS && pub != null -> SpontaneousContent.pubHint(task, pub!!)
            task == Task.FREE -> "Zacznij od tematu, potem rozwinięcie i krótkie zakończenie. Możesz mówić do 5 minut – „Skończyłem” kończy nagranie."
            task == Task.FLOW -> "Mów bez zatrzymywania przez ok. minutę. Gdy brakuje słów – opisz to, co masz najbliżej."
            task == Task.EXPLAIN -> "Najpierw jedno zdanie, o co chodzi. Potem kroki: „najpierw…, potem…, na koniec…”."
            task == Task.COMPLIMENT -> "Podziękuj, nie zbywaj i dopowiedz coś od siebie."
            task == Task.PRAISE -> "Powiedz, co dokładnie ktoś zrobił i co to dla Ciebie znaczyło."
            task == Task.NAME -> "Posłuchaj, jak się przedstawia. Odpowiedz z imieniem, nawiąż do tego, co usłyszałeś, i zapytaj o coś."
            task == Task.STORY_START -> "Opowiadaj dalej: co się stało, kto się pojawił, jak się skończyło."
            task == Task.PUNCHLINE -> "Przeczytaj na głos. Przed pogrubioną puentą – krótka pauza."
            task == Task.WRONG_NAME -> "Nie zastanawiaj się – mów pierwsze, co przyjdzie do głowy. Pomyłki są tu celem!"
            else -> "Zastanów się chwilę, potem naciśnij przycisk i mów."
        }
    }

    /** Lektor czyta polecenie (historyjkę – zawsze, pozostałe – gdy lektor włączony lub na żądanie). */
    private fun readTask(force: Boolean) {
        if (!ttsReady) {
            if ((task == Task.RETELL || task == Task.SUMMARY) && !force) { storyTextVisible = true; showPromptForTask(); setReady() }
            return
        }
        if (!force && !lectorOn && task !in setOf(Task.RETELL, Task.SUMMARY, Task.YES_AND, Task.SMALL_TALK, Task.CALM_REPLY,
                Task.RALLY, Task.PARAPHRASE, Task.BREATH, Task.COMPLIMENT, Task.NAME,
                Task.SPAN, Task.AUTOMATIC, Task.AUDIENCE_Q)) return
        stopPlayer()
        val text = when (task) {
            Task.QUESTION -> question
            Task.STORY3 -> "Wymyśl historyjkę ze słowami: ${words3.joinToString(", ")}."
            Task.PICTURE -> "Opisz, co widzisz na zdjęciu."
            Task.CATEGORY -> "Wymień jak najwięcej słów z kategorii: $category."
            Task.RETELL -> "Posłuchaj historyjki. ${story!!.text} Teraz opowiedz ją własnymi słowami."
            Task.STRUCTURE -> "${scenario!!.text} Plan: ${steps.joinToString(". ") { shortStep(it) }}."
            Task.SELL -> "$sellText Problem, rozwiązanie, korzyść."
            Task.SPINE -> "Opowiedz bajkę. Bohater: $spineHero."
            Task.BREVITY -> "$brevityTopic Odpowiedz w około ${SpontaneousContent.BREVITY_TARGETS[brevityRound]} słowach."
            Task.YES_AND -> yesAnd
            Task.SUMMARY -> "Posłuchaj. ${ramble!!.text} Teraz powiedz krótko, o co chodziło."
            Task.WRONG_NAME -> "Nazywaj przedmioty źle. Jak najszybciej."
            Task.OPENING -> "Zacznij opowieść od razu od sceny. Temat: $openingTopic."
            Task.SENSES -> sensesTopic
            Task.SMALL_TALK -> smallTalk
            Task.OPEN_QUESTION -> "Zamiast pytać: ${openQ!!.closed} Zapytaj ciekawiej."
            Task.CALM_REPLY -> complaint
            Task.INTRODUCE -> intro!!.situation
            Task.RALLY -> rallyLine
            Task.PARAPHRASE -> paraLine
            Task.I_MESSAGE -> iSituation
            Task.BREATH -> question
            Task.WORD_INJECT -> "Opowiedz historię. Temat: $injectTopic."
            Task.STORY_START -> storyStart
            Task.MORAL -> "Opowiedz historię z morałem. Temat: $moralTopic"
            Task.SIMILAR -> "Co łączy $similarPair?"
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> SpontaneousContent.pubRead(task, pub ?: SpontaneousContent.Pub())
            Task.FREE -> if (freeTopic.isBlank()) "Opowiedz o czym chcesz." else "Opowiedz o tym: $freeTopic"
            Task.FLOW -> "Mów o tym, co widzisz i myślisz, bez zatrzymywania."
            Task.EXPLAIN -> explainTopic
            Task.COMPLIMENT -> compliment
            Task.PRAISE -> praiseSit
            Task.NAME -> nameIntro.second
            Task.JOIN -> joinSit
            Task.GOODBYE -> byeSit
            Task.HUMOR -> "Powiedz coś zabawnego. Temat: ${humorTopic!!.nom}."
            Task.PUNCHLINE -> "Przeczytaj żart. Przed puentą zrób krótką pauzę."
            Task.LETTER -> "Słowa na literę $letter."
            Task.SPAN -> spanSentence
            Task.AUTOMATIC -> series!!.prompt.trimEnd('…', '.') 
        }
        if (task == Task.SPAN) tts.setSpeechRate(0.8f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTT_READY + (token++))
        tts.setSpeechRate(0.9f)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        val r = tts.setLanguage(Locale("pl", "PL"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return
        tts.setSpeechRate(0.9f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                handler.post { if (state == State.READY) setReady() }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {}
        })
        ttsReady = true
    }

    // ------------------------------------------------------------- nagrywanie

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        if (ttsReady) tts.stop()
        stopPlayer()
        val myToken = ++token
        val isCategory = task == Task.CATEGORY || task == Task.LETTER
        val isWrong = task == Task.WRONG_NAME
        val vad = if (isWrong) LiveVad(
            onStart = { handler.post { if (myToken == token) wnSpeechStart() } },
            onEnd = { handler.post { if (myToken == token) wnSpeechEnd() } }) else null
        userStopped = false
        val rec = VoiceRecorder(object : VoiceRecorder.Listener {
            override fun onLevel(level: Float) {}
            override fun onSpeechStart() {
                if (myToken == token) {
                    taskStatus.setTextColor(ContextCompat.getColor(this@SpontaneousActivity, R.color.accent))
                    taskStatus.text = when {
                        isCategory -> "🎤 Wymieniaj…"
                        isWrong -> "🎤 Szybko, źle, dalej!"
                        task in SpontaneousContent.STEP_TASKS -> "🎤 Słucham… Przycisk = następny krok."
                        else -> "🎤 Słucham… Naciśnij „Skończyłem”, gdy zakończysz."
                    }
                }
            }
            override fun onFinished(result: VoiceRecorder.Result) {
                if (myToken != token) return
                recorder = null
                onRecorded(result)
            }
        },
            endSilenceMs = when { isCategory -> CATEGORY_MS + 1000; isWrong -> SpontaneousContent.WRONG_NAME_MS + 1000; task == Task.FREE -> FREE_SILENCE_MS; else -> THINK_SILENCE_MS },
            maxMs = when { isCategory -> CATEGORY_MS; isWrong -> SpontaneousContent.WRONG_NAME_MS; task == Task.OPENING -> OPENING_MS; task == Task.FREE -> FREE_MAX_MS; task == Task.MAIN_MESSAGE -> 180_000; else -> MAX_MS },
            noSpeechTimeoutMs = 10_000,
            frameListener = { _, db ->
                vad?.feed(db)
                handler.post { if (myToken == token) meter.setLevel(db) }
            })
        meter.reset()
        meter.setZone(getSharedPreferences("voice", MODE_PRIVATE).getFloat("zone", -26f).toDouble())
        if (!rec.start()) {
            taskStatus.text = "Nie udało się włączyć mikrofonu."
            return
        }
        recorder = rec
        state = State.RECORDING
        recordStart = System.currentTimeMillis()
        mainButton.text = "■ Skończyłem"
        micLevel.visibility = View.VISIBLE
        timerText.visibility = View.VISIBLE
        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.accent))
        taskStatus.text = if (isCategory) "🎤 Wymieniaj słowa!" else "🎤 Mów…"
        if (task in SpontaneousContent.STEP_TASKS) {
            stepIndex = 0
            stepTimes.clear()
            stepTimes.add(0L)
            showPromptForTask()
            mainButton.text = "➜ Dalej: ${shortStep(steps[1])}"
        }
        if (task == Task.WORD_INJECT) { injectShown = 1; showPromptForTask() }
        if (isWrong) {
            wnPool = ArrayDeque(SpontaneousContent.THINGS.shuffled())
            wnShown.clear(); wnReactions.clear(); wnSkipped = 0
            wnNext()
        }
        tick()
    }

    private fun tick() {
        if (state != State.RECORDING) return
        val sec = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
        if (task == Task.WORD_INJECT) {
            val n = (sec / SpontaneousContent.INJECT_EVERY_S + 1).coerceAtMost(injectWords.size)
            if (n > injectShown) {
                injectShown = n; showPromptForTask()
                runCatching { (getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator)
                    .vibrate(android.os.VibrationEffect.createOneShot(120, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) }
            }
        }
        timerText.text = if (task == Task.CATEGORY || task == Task.LETTER) "${(CATEGORY_MS / 1000 - sec).coerceAtLeast(0)} s"
            else if (task == Task.WRONG_NAME) "${(SpontaneousContent.WRONG_NAME_MS / 1000 - sec).coerceAtLeast(0)} s"
            else if (task == Task.OPENING) "${(OPENING_MS / 1000 - sec).coerceAtLeast(0)} s"
            else "%d:%02d".format(sec / 60, sec % 60)
        handler.postDelayed({ tick() }, 250)
    }

    private fun onRecorded(result: VoiceRecorder.Result) {
        micLevel.visibility = View.INVISIBLE
        timerText.visibility = View.INVISIBLE
        val endMs = System.currentTimeMillis() - recordStart
        wnTimeout?.let { handler.removeCallbacks(it) }
        wnAwaiting = false
        val shownThings = wnShown.toList()
        if (task == Task.WRONG_NAME) { wnCurrent = null; showPromptForTask() }
        if (!result.speechDetected) {
            setReady()
            showPromptForTask()
            taskStatus.setTextColor(ContextCompat.getColor(this, R.color.warn))
            taskStatus.text = if (result.peak < 1500) "Nie usłyszałem głosu. Mów głośniej albo bliżej telefonu i spróbuj jeszcze raz."
                else "Nie wychwyciłem wypowiedzi. Spróbuj jeszcze raz."
            return
        }
        state = State.ANALYZING
        mainButton.isEnabled = false
        mainButton.text = "⏳"
        taskStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        taskStatus.text = "⏳ Analizuję wypowiedź…"

        val t = task
        val myToken = token
        val saveRec = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("record", true)
        val ctx = Analysis(t, question, words3, category, story)
        when (t) {
            Task.INTRODUCE -> { ctx.header = intro!!.situation; ctx.introKind = intro!!.kind; ctx.example = intro!!.tip }
            Task.PARAPHRASE -> ctx.header = paraLine
            Task.WORD_INJECT -> { ctx.header = injectTopic; ctx.words3 = injectWords.take(injectShown.coerceAtLeast(1)) }
            Task.STORY_START -> ctx.header = storyStart
            Task.SIMILAR -> ctx.header = similarPair
            Task.EXPLAIN -> ctx.header = explainTopic
            Task.FREE -> ctx.header = freeTopic
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> { ctx.pub = pub; ctx.header = SpontaneousContent.pubHeader(t, pub ?: SpontaneousContent.Pub()) }
            Task.COMPLIMENT -> ctx.header = compliment
            Task.PRAISE -> ctx.header = praiseSit
            Task.NAME -> { ctx.header = nameIntro.second; ctx.name = nameIntro.first }
            Task.BREATH -> if (result.speechStartSec >= 0) ctx.breathDelay = result.speechStartSec
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE, Task.MORAL, Task.JOIN, Task.GOODBYE -> {
                ctx.header = when (t) { Task.RALLY -> rallyLine; Task.MORAL -> moralTopic; else -> stepHeader() }
                ctx.planName = if (t == Task.STRUCTURE) scenario!!.plan.name else if (t == Task.SELL) SpontaneousContent.PLAN_PSB.name else ""
                ctx.steps = steps
                // ostatni krok kończy się z końcem nagrania (bez ciszy, po której nagranie stanęło samo)
                val end = (if (userStopped) endMs else endMs - THINK_SILENCE_MS).coerceAtLeast(stepTimes.last() + 1)
                ctx.stepSec = (stepTimes + end).zipWithNext { a, b -> (b - a) / 1000.0 }
            }
            Task.BREVITY -> { ctx.header = brevityTopic; ctx.brevityPrev = brevityCounts.toList() }
            Task.YES_AND -> ctx.header = yesAnd
            Task.SUMMARY -> { ctx.header = ramble!!.title; ctx.story = ramble }
            Task.OPENING -> ctx.header = openingTopic
            Task.LETTER -> ctx.header = letter
            Task.SPAN -> ctx.header = spanSentence
            Task.AUTOMATIC -> { ctx.header = series!!.prompt; ctx.series = series }
            Task.SENSES -> ctx.header = sensesTopic
            Task.SMALL_TALK -> ctx.header = smallTalk
            Task.OPEN_QUESTION -> { ctx.header = openQ!!.closed; ctx.example = openQ!!.example }
            Task.PUNCHLINE -> { ctx.header = joke!!.setup + " … " + joke!!.punch; ctx.joke = joke }
            Task.WRONG_NAME -> {
                ctx.things = shownThings
                ctx.reactions = wnReactions.toList()
                ctx.skipped = wnSkipped
            }
            else -> {}
        }
        val brevityInterim = t == Task.BREVITY && brevityRound < SpontaneousContent.BREVITY_TARGETS.size - 1
        if (t == Task.PICTURE && useUnsplash) unsplashPhoto?.let { ctx.pictureCredit = "Unsplash: ${it.author} (${it.query})" }
        worker.execute {
            val analysis = try {
                analyze(ctx, result)
            } catch (e: Exception) {
                null
            }
            // nagranie: do odsłuchu (plik tymczasowy) i ewentualnie do folderu Muzyka
            val wav = File(cacheDir, "ostatnia_wypowiedz.wav")
            runCatching { wav.writeBytes(RecordingStore.wav(result.pcm)) }
            if (saveRec && analysis != null) {
                val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
                RecordingStore.save(this, "Mowa_spontaniczna", "${stamp}_${t.name.lowercase()}", result.pcm)
            }
            if (analysis != null && !brevityInterim && t != Task.SPAN) {
                analysis.historyTime = runCatching {
                    SpontaneousHistory.append(this, t, analysis.metrics, analysis.score, analysis.detail)
                }.getOrNull()
                analysis.llmSlot = SpeechLlm.enabled(this) && SpeechLlm.applies(analysis)
            }
            handler.post {
                if (myToken != token) return@post
                lastWav = wav
                if (analysis == null) {
                    setReady()
                    taskStatus.text = "Błąd analizy. Spróbuj jeszcze raz."
                } else if (brevityInterim) brevityNextRound(analysis.metrics.wordCount)
                else if (t == Task.SPAN) spanAfter(analysis)
                else showResults(analysis)
            }
        }
    }

    // ---------------------------------------------------------------- analiza

    private val zoneDb: Double get() = getSharedPreferences("voice", MODE_PRIVATE).getFloat("zone", -26f).toDouble()

    private fun analyze(a: Analysis, result: VoiceRecorder.Result): Analysis =
        SpontaneousAnalyzer.analyze(a, result.pcm, SpeechMetrics.rawFromNormalized(result.pcm, result.gain), zoneDb)

    private fun toneColor(t: Tone) = when (t) {
        Tone.TEXT -> R.color.text
        Tone.SECONDARY -> R.color.text_secondary
        Tone.GOOD -> R.color.good
        Tone.WARN -> R.color.warn
        Tone.BAD -> R.color.bad
        Tone.ACCENT -> R.color.accent
    }

    private fun showResults(a: Analysis) {
        state = State.RESULT
        taskPanel.visibility = View.GONE
        resultPanel.visibility = View.VISIBLE
        resultContainer.removeAllViews()
        for (item in SpontaneousAnalyzer.report(a)) {
            if (item is SpontaneousAnalyzer.Item.Slot) {
                val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                resultContainer.addView(box)
                startLlm(a, box)
            } else addItem(resultContainer, item)
        }
        findViewById<Button>(R.id.playRecordingButton).isEnabled = lastWav?.exists() == true
    }




    private fun addItem(container: LinearLayout, item: SpontaneousAnalyzer.Item) {
        fun color(res: Int) = ContextCompat.getColor(this, res)
        when (item) {
            is SpontaneousAnalyzer.Item.Line -> container.addView(TextView(this).apply {
                text = item.text; textSize = item.size
                setTextColor(color(toneColor(item.tone)))
                if (item.bold) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(item.top), 0, dp(4))
                setTextIsSelectable(true)
            })
            is SpontaneousAnalyzer.Item.Segs -> container.addView(TextView(this).apply {
                val sb = SpannableStringBuilder()
                for (g in item.segs) {
                    val st = sb.length
                    sb.append(g.text)
                    val end = st + g.text.trimEnd().length
                    sb.setSpan(ForegroundColorSpan(color(toneColor(g.tone))), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (g.bold) sb.setSpan(StyleSpan(Typeface.BOLD), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (g.underline) sb.setSpan(UnderlineSpan(), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                text = sb; textSize = item.size
                setTextColor(color(R.color.text))
                setPadding(0, dp(item.top), 0, dp(4))
            })
            is SpontaneousAnalyzer.Item.Card -> {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    setBackgroundResource(R.drawable.bg_card)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                }
                card.addView(TextView(this).apply {
                    text = "${item.label}:  ${item.value}"; textSize = 19f
                    setTypeface(typeface, Typeface.BOLD); setTextColor(color(toneColor(item.tone)))
                })
                if (item.comment.isNotEmpty()) card.addView(TextView(this).apply {
                    text = item.comment; textSize = 16f; setTextColor(color(R.color.text))
                })
                container.addView(card)
            }
            SpontaneousAnalyzer.Item.Slot -> {}
        }
    }

    /** Ocena składni i sensu przez model językowy – w osobnym wątku (sieć), wynik trafia do [box]. */
    private fun startLlm(a: Analysis, box: LinearLayout) {
        SpeechLlm.waitingItems().forEach { addItem(box, it) }
        val my = token
        val cfg = SpeechLlm.config(this)
        Thread {
            val r = runCatching { SpeechLlm.analyze(cfg, a) }
            r.getOrNull()?.let { fb ->
                a.historyTime?.let { tm -> runCatching { SpontaneousHistory.amend(this, tm, a.task.name, SpeechLlm.historyValues(fb)) } }
            }
            handler.post {
                if (my != token || state != State.RESULT || isFinishing) return@post
                box.removeAllViews()
                r.onSuccess { fb -> SpeechLlm.items(fb).forEach { addItem(box, it) } }
                    .onFailure { e -> SpeechLlm.errorItems(e.message ?: "brak połączenia").forEach { addItem(box, it) } }
            }
        }.start()
    }

    // ---------------------------------------------------------------- wyniki


    /** „Coraz dłuższe zdania”: zaliczona próba wydłuża zdanie, dwie nieudane z rzędu kończą. */
    private fun spanAfter(a: Analysis) {
        val ok = a.spanScore >= 0.8
        spanLog.add(Triple(spanSentence, ok, a.heard))
        var finished = false
        if (ok) {
            spanBest = maxOf(spanBest, spanLen)
            spanFails = 0
            if (spanLen >= 12) finished = true else spanLen++
        } else {
            spanFails++
            if (spanFails >= 2) finished = true
        }
        if (finished) {
            a.score = spanBest.toDouble()
            a.spanLog = spanLog.toList()
            a.detail = "najdłuższe: $spanBest słów"
            worker.execute { runCatching { SpontaneousHistory.append(this, Task.SPAN, a.metrics, a.score, a.detail) } }
            showResults(a)
            return
        }
        pickSpanSentence()
        showPromptForTask()
        taskStatus.text = if (ok) "✅ Dobrze! Teraz zdanie z $spanLen słów." else "➖ Nie całkiem. Jeszcze jedna próba – zdanie z $spanLen słów."
        setReady()
        taskStatus.setTextColor(ContextCompat.getColor(this, if (ok) R.color.good else R.color.warn))
        handler.postDelayed({ if (state == State.READY && task == Task.SPAN) readTask(true) }, 1500)
    }

    /** „Krócej i krócej”: wynik rundy i przejście do następnej, krótszej. */
    private fun brevityNextRound(words: Int) {
        val target = SpontaneousContent.BREVITY_TARGETS[brevityRound]
        brevityCounts.add(words)
        brevityRound++
        showPromptForTask()
        setReady()
        val next = SpontaneousContent.BREVITY_TARGETS[brevityRound]
        val ok = kotlin.math.abs(words - target) <= maxOf(3, target / 4)
        taskStatus.setTextColor(ContextCompat.getColor(this, if (ok) R.color.good else R.color.warn))
        taskStatus.text = "Runda $brevityRound: $words słów (cel ok. $target) ${if (ok) "✓" else ""}\n" +
            "Teraz to samo w ok. $next słowach."
        if (lectorOn && ttsReady) tts.speak("Teraz to samo w około $next słowach.", TextToSpeech.QUEUE_FLUSH, null, UTT_READY + (token++))
    }

    // ------------------------------------------------------------ zła nazwa

    private fun wnNext() {
        if (state != State.RECORDING) return
        if (wnPool.isEmpty()) wnPool = ArrayDeque(SpontaneousContent.THINGS.shuffled())
        val t = wnPool.removeFirst()
        wnCurrent = t
        wnShown.add(t)
        wnShownAt = System.currentTimeMillis()
        wnAwaiting = true
        showPromptForTask()
        wnTimeout?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (state == State.RECORDING && wnAwaiting && wnCurrent === t) { wnSkipped++; wnNext() }
        }
        wnTimeout = r
        handler.postDelayed(r, 5000)
    }

    private fun wnSpeechStart() {
        if (state != State.RECORDING || !wnAwaiting) return
        wnAwaiting = false
        wnTimeout?.let { handler.removeCallbacks(it) }
        wnReactions.add(System.currentTimeMillis() - wnShownAt)
    }

    private fun wnSpeechEnd() {
        if (state != State.RECORDING || wnAwaiting) return
        val my = wnCurrent
        handler.postDelayed({ if (wnCurrent === my) wnNext() }, 150)
    }

    /** Prosty wykrywacz mowy na żywo (ramki 20 ms): próg względem szumu tła. Wołany w wątku nagrywania. */
    private class LiveVad(val onStart: () -> Unit, val onEnd: () -> Unit) {
        private var n = 0
        private var acc = 0.0
        private var noise = -60.0
        private var on = false
        private var run = 0
        private var sil = 0
        fun feed(db: Double) {
            n++
            if (n <= 10) {
                acc += db
                if (n == 10) noise = (acc / 10).coerceIn(-75.0, -42.0)
                return
            }
            if (!on) {
                if (db > noise + 12) {
                    if (++run >= 3) { on = true; run = 0; sil = 0; onStart() }
                } else {
                    run = 0
                    if (db < noise + 6) noise = (noise * 0.98 + db * 0.02).coerceIn(-75.0, -42.0)
                }
            } else {
                if (db < noise + 8) {
                    if (++sil >= 15) { on = false; sil = 0; onEnd() }
                } else sil = 0
            }
        }
    }

    // ---------------------------------------------------------- odtwarzanie

    private fun playLast() {
        val f = lastWav ?: return
        stopPlayer()
        try {
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { stopPlayer() }
                prepare()
                start()
            }
        } catch (e: Exception) {
            stopPlayer()
        }
    }

    private fun stopPlayer() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    private fun stopEverything() {
        token++
        handler.removeCallbacksAndMessages(null)
        recorder?.cancel()
        recorder = null
        if (ttsReady) tts.stop()
        stopPlayer()
    }

    private fun info(title: String, msg: String) {
        if (isFinishing) return
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show()
    }

    override fun onPause() {
        super.onPause()
        if (state == State.RECORDING) {
            stopEverything()
            setReady()
            timerText.visibility = View.INVISIBLE
            micLevel.visibility = View.INVISIBLE
        } else if (ttsReady) {
            tts.stop()
        }
    }

    override fun onDestroy() {
        stopEverything()
        worker.shutdown()
        tts.shutdown()
        super.onDestroy()
    }
}
