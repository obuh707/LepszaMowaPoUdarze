package pl.treningwymowy.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import pl.treningwymowy.app.SentenceMatcher.WordStatus
import pl.treningwymowy.app.VoiceContent.Exercise
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class VoiceExercisesActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_EXERCISE = "exercise"
        private const val PREFS = "voice"
        private const val UTT_SCENE = "scene_"
        private const val UTT_SAMPLE = "sample_"
        private const val DDK_SECONDS = 8
    }

    private enum class State { MENU, READY, COUNTIN, RECORDING, ANALYZING, SCENE, RESULT }

    // --- widoki ---
    private lateinit var menuPanel: View
    private lateinit var menuList: LinearLayout
    private lateinit var menuInfo: TextView
    private lateinit var exercisePanel: View
    private lateinit var titleView: TextView
    private lateinit var instruction: TextView
    private lateinit var options: LinearLayout
    private lateinit var prompt: TextView
    private lateinit var bigNumber: TextView
    private lateinit var meter: LiveMeterView
    private lateinit var status: TextView
    private lateinit var mainButton: Button
    private lateinit var resultPanel: View
    private lateinit var result: LinearLayout

    // --- stan ---
    private var state = State.MENU
    private var ex = Exercise.VOWEL
    private var token = 0
    private var recorder: VoiceRecorder? = null
    private var recordStart = 0L
    private var speechStart = 0L
    private var lastWav: File? = null
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var tone: ToneGenerator? = null

    // --- treści ćwiczeń ---
    private var readingText: Pair<String, String> = VoiceContent.READING_TEXTS.first()
    private var intonationItem = VoiceContent.intonationItems().first()
    private var ddkVariant = "pa-ta-ka"
    private var glideMode = "a"                       // klucz samogłoski/grupy albo „random”
    private var glideSound = VoiceContent.GLIDE_SOUNDS.first()
    private var rhythmRate = 2.5
    private var rhythmCue = "sound"            // sound / vibrate / visual
    private var rhythmStress = false           // sylaba akcentowana z mocniejszym impulsem
    private var rhythmStressIdx = -1
    private var rhythmFree = false             // próba „bez rytmu” (wygaszanie podpowiedzi)
    private var lastCuedRate: Double? = null   // tempo z próby z rytmem – do porównania
    private var rhythmSentence = ""
    private var rhythmSyllables: List<Pair<String, Boolean>> = emptyList()   // (sylaba, koniec słowa)
    private var zoneTarget = -26.0

    // --- sylaby (logotomy) ---
    private var logoPattern = VoiceContent.LogoPattern.CV
    private var logoText = "pa  po  pe  pu  pi  py"
    private var logoExpected = 6

    // --- interpretacja: to samo zdanie z trzema emocjami ---
    private var emoSentence = VoiceContent.EMOTION_SENTENCES.first()
    private var meaning = VoiceContent.MEANING_PAIRS.random()
    private var growing = VoiceContent.GROWING_SENTENCES.random()
    private var loudWord = VoiceContent.LOUD_STEP_WORDS.random()
    private var pitchVowel = VoiceContent.PITCH_STEP_VOWELS.random()
    private var tempoUp = false
    private var emoList: List<Pair<String, String>> = VoiceContent.EMOTIONS.take(3)
    private var emoIdx = 0
    private val emoTakes = ArrayList<ShortArray>()

    // --- mówienie w hałasie ---
    private var noiseType = "cafe"
    private var noiseLevel = VoiceContent.NOISE_DEFAULT
    private var noiseTrack: android.media.AudioTrack? = null
    private val liveDb = ArrayList<Double>()          // poziom co 20 ms (NOISE)
    private var noiseFloorDb: Double? = null

    // --- mówienie w ruchu ---
    private var walkTopic = VoiceContent.WALK_TOPICS.first()
    private var walkPhase = 0
    private val walkTakes = ArrayList<VoiceRecorder.Result>()
    private val walkMotion = ArrayList<Double>()       // odchylenie przyspieszenia w każdej próbie
    private val accel = ArrayList<Double>()
    private var accelListener: android.hardware.SensorEventListener? = null

    // --- mowa śpiewana ---
    private var melodicPhrase = VoiceContent.MELODIC_PHRASES.first()
    private var melodic: List<Pair<String, Boolean>> = emptyList()
    private var melodicCurrent = -1

    // --- tablica tempa ---
    private var pacingSentence = ""
    private var pacingBoard: PacingBoardView? = null
    private val pacingTaps = ArrayList<Long>()

    // --- czytanie z „/” i „mów dużo · głośno · krótko”, szeregi, pół wdechu, pchanie, miękki start ---
    private var breathMarksOn = false
    private var clearSpeechOn = false
    private var readingGroups: List<String> = emptyList()
    private var series = VoiceContent.SERIES_LIST.first()
    private var halfIdx = 0
    private var softIdx = 0
    // --- samogłoski: kwadrat, imię, koncentracja, emocja ---
    private var stSetKey = "six"
    private var stTempo = VoiceContent.StaccatoTempo.CALM
    private var stStep = 0
    private var exhaleSound = "f"
    private var puffSound = "f"
    private var stRow: List<String> = listOf("a", "e", "i", "o", "u", "y")
    private var myName = ""
    private var concGrid = VoiceContent.concentrationGrid()
    private var concQs = VoiceContent.concentrationQuestions()
    private val concShown = ArrayList<VoiceContent.ConcQuestion>()
    private var emoV = VoiceContent.EMO_VOWELS.random()
    private var pushIdx = 0
    private val pushTakes = ArrayList<ShortArray>()

    // --- scenki ---
    private var scene = VoiceContent.SCENES.first()
    private var turn = 0
    private var turnRetried = false
    private val sceneRaw = ArrayList<ShortArray>()
    private val sceneWords = ArrayList<List<SpeechMetrics.Word>>()
    private val dialog = SpannableStringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_voice)
        SystemBars.apply(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setTitle(getString(R.string.voice_title))

        menuPanel = findViewById(R.id.vMenuPanel)
        menuList = findViewById(R.id.vMenuList)
        menuInfo = findViewById(R.id.vMenuInfo)
        exercisePanel = findViewById(R.id.vExercisePanel)
        titleView = findViewById(R.id.vTitle)
        instruction = findViewById(R.id.vInstruction)
        options = findViewById(R.id.vOptions)
        prompt = findViewById(R.id.vPrompt)
        bigNumber = findViewById(R.id.vBigNumber)
        status = findViewById(R.id.vStatus)
        mainButton = findViewById(R.id.vMainButton)
        resultPanel = findViewById(R.id.vResultPanel)
        result = findViewById(R.id.vResultContainer)
        meter = LiveMeterView(this)
        findViewById<FrameLayout>(R.id.vMeterBox).addView(meter,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        zoneTarget = prefs.getFloat("zone", -26f).toDouble()
        rhythmRate = prefs.getFloat("rhythm", 2.5f).toDouble()
        rhythmCue = prefs.getString("rhythmCue", "sound") ?: "sound"
        rhythmStress = prefs.getBoolean("rhythmStress", false)
        ddkVariant = prefs.getString("ddk", "pa-ta-ka") ?: "pa-ta-ka"
        glideMode = prefs.getString("glide", "a") ?: "a"
        glideSound = if (glideMode == VoiceContent.GLIDE_RANDOM) VoiceContent.GLIDE_SOUNDS.random() else VoiceContent.glideSound(glideMode)
        noiseType = prefs.getString("noiseType", "cafe") ?: "cafe"
        // poziom zapisany w starszej wersji (głośniejsze poziomy) – zaczynamy od cichego
        noiseLevel = prefs.getFloat("noiseLevel", VoiceContent.NOISE_DEFAULT.toFloat()).toDouble()
            .takeIf { lv -> VoiceContent.NOISE_LEVELS.any { abs(it.second - lv) < 0.005 } } ?: VoiceContent.NOISE_DEFAULT
        breathMarksOn = prefs.getBoolean("breathMarks", false)
        clearSpeechOn = prefs.getBoolean("clearSpeech", false)
        series = VoiceContent.series(prefs.getString("series", "days") ?: "days")
        halfIdx = prefs.getInt("halfIdx", 0).coerceIn(0, VoiceContent.HALF_BREATH_PHRASES.size - 1)
        myName = prefs.getString("myName", "") ?: ""
        stSetKey = prefs.getString("stSet", "six") ?: "six"
        exhaleSound = (prefs.getString("exhaleSound", "f") ?: "f").takeIf { it in VoiceContent.EXHALE_SOUNDS } ?: "f"
        puffSound = (prefs.getString("puffSound", "f") ?: "f").takeIf { it in VoiceContent.PUFF_SOUNDS } ?: "f"
        stTempo = runCatching { VoiceContent.StaccatoTempo.valueOf(prefs.getString("stTempo", "CALM") ?: "CALM") }.getOrDefault(VoiceContent.StaccatoTempo.CALM)

        buildMenu()
        mainButton.setOnClickListener { onMain() }
        findViewById<Button>(R.id.vSampleButton).setOnClickListener { playSample() }
        findViewById<Button>(R.id.vOtherButton).setOnClickListener { newContent(); showExercise() }
        findViewById<Button>(R.id.vMenuButton).setOnClickListener { showMenu() }
        findViewById<Button>(R.id.vPlayButton).setOnClickListener { playLast() }
        findViewById<Button>(R.id.vAgainButton).setOnClickListener { showExercise() }
        findViewById<Button>(R.id.vNextButton).setOnClickListener { newContent(); showExercise() }
        findViewById<Button>(R.id.vResultMenuButton).setOnClickListener { showMenu() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (state == State.MENU) finish() else showMenu() }
        })

        tts = TextToSpeech(this, this, LectorVoiceDialog.engine(this))
        tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }.getOrNull()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        intent.getStringExtra(EXTRA_EXERCISE)?.let { key ->
            runCatching { Exercise.valueOf(key) }.getOrNull()?.let { open(it) }
        }
    }

    // ------------------------------------------------------------------ menu

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun color(r: Int) = ContextCompat.getColor(this, r)

    private fun buildMenu() {
        var section = ""
        for (e in Exercise.values()) {
            if (e.section != section) {
                section = e.section
                menuList.addView(TextView(this).apply {
                    text = VoiceContent.SECTIONS[section] ?: ""
                    textSize = 18f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(color(R.color.accent))
                    setPadding(dp(4), dp(18), dp(4), dp(2))
                })
            }
            menuList.addView(Button(this).apply {
                text = "${e.icon}  ${e.title}"
                textSize = 20f
                isAllCaps = false
                gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(18), 0, dp(18), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64))
                    .apply { topMargin = dp(6) }
                setOnClickListener { open(e) }
            })
        }
        menuList.addView(Button(this).apply {
            text = getString(R.string.progress_button)
            textSize = 19f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
                .apply { topMargin = dp(18) }
            setOnClickListener { startActivity(Intent(this@VoiceExercisesActivity, ProgressActivity::class.java)) }
        })
    }

    private fun needsModel(e: Exercise) =
        e in setOf(Exercise.COUNT, Exercise.RHYTHM, Exercise.SCENE, Exercise.LONG_READ, Exercise.BREATH_WORDS, Exercise.GROWING,
            Exercise.WALK, Exercise.PACING, Exercise.FATIGUE, Exercise.SERIES, Exercise.HALF_BREATH, Exercise.CONCENTRATION)

    private fun open(e: Exercise) {
        if (e == Exercise.TWISTERS) {
            startActivity(Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_MODE, ExerciseLists.MODE_SENTENCES)
                .putStringArrayListExtra(MainActivity.EXTRA_WORDS, ArrayList(VoiceContent.TONGUE_TWISTERS))
                .putExtra(MainActivity.EXTRA_LIST_NAME, "Łamańce językowe")
                .putExtra(MainActivity.EXTRA_HISTORY_KEY, "TWISTERS"))
            return
        }
        val go = { ex = e; newContent(); showExercise(); if (e == Exercise.NAME_VOWELS && myName.isBlank()) askName() }
        if (e == Exercise.PUSH || e == Exercise.SOFT_ONSET) { VoiceType.check(this, e, go); return }
        if (needsModel(e)) ModelGate.ensure(this, { s -> menuInfo.text = s.ifEmpty { getString(R.string.voice_info) } }, go)
        else go()
    }

    /** „Przedstaw się samogłoskami” – imię i nazwisko zapisywane w ustawieniach. */
    private fun askName() {
        val edit = android.widget.EditText(this).apply { setText(myName); hint = "np. Agnieszka Nowak"; textSize = 18f; setSingleLine() }
        val box = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(edit) }
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Twoje imię i nazwisko")
            .setView(box)
            .setPositiveButton("OK") { _, _ ->
                myName = edit.text.toString().trim()
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("myName", myName).apply()
                showExercise()
            }
            .setNegativeButton("Anuluj", null)
            .show()
    }

    private fun showMenu() {
        stopEverything()
        state = State.MENU
        menuPanel.visibility = View.VISIBLE
        exercisePanel.visibility = View.GONE
        resultPanel.visibility = View.GONE
    }

    // --------------------------------------------------------------- treści

    private fun newContent() {
        when (ex) {
            Exercise.ZONE, Exercise.LONG_READ, Exercise.NOISE ->
                readingText = VoiceContent.READING_TEXTS.filter { it != readingText }.random()
            Exercise.WALK -> {
                walkTopic = VoiceContent.WALK_TOPICS.filter { it != walkTopic }.random()
                walkPhase = 0; walkTakes.clear(); walkMotion.clear()
            }
            Exercise.GLIDE -> if (glideMode == VoiceContent.GLIDE_RANDOM)
                glideSound = VoiceContent.GLIDE_SOUNDS.filter { it != glideSound }.random()
            Exercise.MELODIC -> {
                melodicPhrase = VoiceContent.MELODIC_PHRASES.filter { it != melodicPhrase }.random()
                melodic = VoiceContent.melodicPattern(melodicPhrase)
            }
            Exercise.PACING -> {
                pacingSentence = (WordSets.SETS.flatMap { it.sentences } + ExerciseLists.DEFAULT_SENTENCES)
                    .filter { it != pacingSentence && SentenceMatcher.tokens(it).size in 4..9 }.random()
            }
            Exercise.INTONATION ->
                intonationItem = VoiceContent.intonationItems().filter { it.text != intonationItem.text }.random()
            Exercise.RHYTHM -> {
                rhythmSentence = (ExerciseLists.load(this, ExerciseLists.MODE_SENTENCES) + WordSets.SETS.flatMap { it.sentences })
                    .filter { it != rhythmSentence }.ifEmpty { ExerciseLists.DEFAULT_SENTENCES }.random()
                rhythmSyllables = SentenceMatcher.tokens(rhythmSentence).flatMap { w ->
                    val s = VoiceAnalysis.syllabify(w)
                    s.mapIndexed { i, syl -> syl to (i == s.size - 1) }
                }
                pickRhythmStress()
                lastCuedRate = null
                rhythmFree = false
            }
            Exercise.SCENE -> scene = VoiceContent.SCENES.filter { it != scene }.random()
            Exercise.HALF_BREATH -> if (state == State.RESULT) setHalf(halfIdx + 1)
            Exercise.SOFT_ONSET -> if (state == State.RESULT) softIdx = (softIdx + 1) % VoiceContent.SOFT_ONSET_SETS.size
            Exercise.STACCATO -> {
                if (state == State.RESULT) stStep++
                stRow = VoiceContent.staccatoRow(VoiceContent.vowelRowSet(stSetKey), stStep)
            }
            Exercise.CONCENTRATION -> { concGrid = VoiceContent.concentrationGrid(); concQs = VoiceContent.concentrationQuestions() }
            Exercise.EMO_VOWEL -> emoV = VoiceContent.EMO_VOWELS.filter { it != emoV }.random()
            Exercise.PUSH -> { pushIdx = 0; pushTakes.clear() }
            Exercise.MEANING -> meaning = VoiceContent.MEANING_PAIRS.filter { it != meaning }.random()
            Exercise.GROWING -> growing = VoiceContent.GROWING_SENTENCES.filter { it != growing }.random()
            Exercise.LOUD_STEPS -> loudWord = VoiceContent.LOUD_STEP_WORDS.filter { it != loudWord }.random()
            Exercise.PITCH_STEPS -> pitchVowel = VoiceContent.PITCH_STEP_VOWELS.filter { it != pitchVowel }.random()
            Exercise.TEMPO_CHANGE -> tempoUp = !tempoUp
            Exercise.LOGOTOMY -> {
                val (t, n) = VoiceContent.logotomy(logoPattern)
                logoText = t; logoExpected = n
            }
            Exercise.EMOTION -> {
                emoSentence = VoiceContent.EMOTION_SENTENCES.filter { it != emoSentence }.random()
                emoList = VoiceContent.EMOTIONS.shuffled().take(3)
                emoIdx = 0
                emoTakes.clear()
            }
            else -> {}
        }
    }

    private fun chip(label: String, selected: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 15f
        isAllCaps = false
        setTextColor(color(if (selected) R.color.accent else R.color.text))
        if (selected) setTypeface(typeface, Typeface.BOLD)
        setOnClickListener { onClick() }
    }

    private fun buildOptions() {
        options.removeAllViews()
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
        when (ex) {
            Exercise.LOGOTOMY -> for (pt in VoiceContent.LogoPattern.values()) options.addView(chip(pt.label, pt == logoPattern) {
                logoPattern = pt; newContent(); showExercise()
            })
            Exercise.DDK -> for (v in VoiceContent.DDK_VARIANTS) options.addView(chip(v, v == ddkVariant) {
                ddkVariant = v; prefs.putString("ddk", v).apply(); showExercise()
            })
            Exercise.GLIDE -> {
                for (g in VoiceContent.GLIDE_SOUNDS) options.addView(chip(g.label, glideMode == g.key) {
                    glideMode = g.key; glideSound = g; prefs.putString("glide", g.key).apply(); showExercise()
                })
                options.addView(chip("🎲 losowo", glideMode == VoiceContent.GLIDE_RANDOM) {
                    glideMode = VoiceContent.GLIDE_RANDOM; glideSound = VoiceContent.GLIDE_SOUNDS.random()
                    prefs.putString("glide", glideMode).apply(); showExercise()
                })
            }
            Exercise.RHYTHM -> {
                for ((key, label) in listOf("sound" to "🔔 dźwięk", "vibrate" to "📳 wibracja", "visual" to "👁 tylko światło"))
                    options.addView(chip(label, rhythmCue == key) {
                        rhythmCue = key; prefs.putString("rhythmCue", key).apply(); buildOptions()
                    })
                options.addView(chip(if (rhythmStress) "❗ z akcentem" else "bez akcentu", rhythmStress) {
                    rhythmStress = !rhythmStress; prefs.putBoolean("rhythmStress", rhythmStress).apply()
                    pickRhythmStress(); prompt.text = rhythmPrompt(-1); buildOptions()
                })
            }
            Exercise.NOISE -> {
                for (n in VoiceContent.NOISES) options.addView(chip(n.label, n.key == noiseType) {
                    noiseType = n.key; prefs.putString("noiseType", n.key).apply(); buildOptions()
                })
                for ((label, lv) in VoiceContent.NOISE_LEVELS) options.addView(chip(label, abs(lv - noiseLevel) < 0.005) {
                    noiseLevel = lv; prefs.putFloat("noiseLevel", lv.toFloat()).apply(); buildOptions()
                })
                options.addView(chip("▶ posłuchaj szumu", false) { previewNoise() })
            }
            Exercise.LONG_READ -> {
                options.addView(chip(if (breathMarksOn) "／ znaczniki oddechu ✓" else "／ znaczniki oddechu", breathMarksOn) {
                    breathMarksOn = !breathMarksOn
                    if (!breathMarksOn) clearSpeechOn = false
                    prefs.putBoolean("breathMarks", breathMarksOn).putBoolean("clearSpeech", clearSpeechOn).apply(); showExercise()
                })
                options.addView(chip(if (clearSpeechOn) "💪 dużo · głośno · krótko ✓" else "💪 dużo · głośno · krótko", clearSpeechOn) {
                    clearSpeechOn = !clearSpeechOn
                    if (clearSpeechOn) breathMarksOn = true
                    prefs.putBoolean("breathMarks", breathMarksOn).putBoolean("clearSpeech", clearSpeechOn).apply(); showExercise()
                })
            }
            Exercise.SERIES -> for (sr in VoiceContent.SERIES_LIST) options.addView(chip(sr.label, sr.key == series.key) {
                series = sr; prefs.putString("series", sr.key).apply(); showExercise()
            })
            Exercise.HALF_BREATH -> {
                options.addView(chip("◀ krótsze", false) { setHalf(halfIdx - 1); showExercise() })
                options.addView(chip("Zdanie ${halfIdx + 1} z ${VoiceContent.HALF_BREATH_PHRASES.size}", true) {})
                options.addView(chip("dłuższe ▶", false) { setHalf(halfIdx + 1); showExercise() })
            }
            Exercise.SOFT_ONSET -> VoiceContent.SOFT_ONSET_SETS.forEachIndexed { i, set ->
                options.addView(chip(set.take(2).joinToString(", ") + "…", i == softIdx) { softIdx = i; showExercise() })
            }
            Exercise.EXHALE -> VoiceContent.EXHALE_SOUNDS.forEach { s ->
                options.addView(chip(s + if (s in VoiceContent.VOICED_SOUNDS) " (z głosem)" else "", s == exhaleSound) {
                    exhaleSound = s; getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("exhaleSound", s).apply(); showExercise() })
            }
            Exercise.PUFFS -> VoiceContent.PUFF_SOUNDS.forEach { s ->
                options.addView(chip(s, s == puffSound) {
                    puffSound = s; getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("puffSound", s).apply(); showExercise() })
            }
            Exercise.STACCATO -> {
                VoiceContent.vowelRowSets().forEach { s ->
                    options.addView(chip(s.title, s.key == stSetKey) {
                        stSetKey = s.key; stStep = 0
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("stSet", s.key).apply()
                        stRow = VoiceContent.staccatoRow(s, 0); showExercise()
                    })
                }
                VoiceContent.StaccatoTempo.values().forEach { t ->
                    options.addView(chip("⏱ ${t.label}", t == stTempo) {
                        stTempo = t; getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("stTempo", t.name).apply(); showExercise()
                    })
                }
                options.addView(chip("Inny rząd ▶", false) { stStep++; stRow = VoiceContent.staccatoRow(VoiceContent.vowelRowSet(stSetKey), stStep); showExercise() })
            }
            Exercise.NAME_VOWELS -> options.addView(chip("✏️ " + myName.ifBlank { "Wpisz imię" }, true) { askName() })
            Exercise.EMO_VOWEL -> VoiceContent.EMO_VOWELS.forEach { v ->
                options.addView(chip("${v.icon} ${v.emotion}", v == emoV) { emoV = v; showExercise() })
            }
            Exercise.ZONE -> {
                options.addView(chip("− ciszej", false) { setZone(zoneTarget - 2) })
                options.addView(chip("Strefa: ${zoneTarget.roundToInt()} dB", true) {})
                options.addView(chip("+ głośniej", false) { setZone(zoneTarget + 2) })
            }
            else -> {}
        }
    }

    private var tempoBar: View? = null

    /** Suwak tempa 1,5–4,0 sylaby/s (krok 0,1) – tylko w ćwiczeniu „Mówienie w rytm”. */
    private fun updateTempoBar() {
        val box = options.parent.parent as LinearLayout
        tempoBar?.let { box.removeView(it) }
        tempoBar = null
        if (ex != Exercise.RHYTHM) return
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val label = TextView(this).apply {
            textSize = 16f; setTextColor(color(R.color.accent_dark))
            text = "Tempo: %.1f syl/s".format(rhythmRate)
            layoutParams = LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val bar = android.widget.SeekBar(this).apply {
            max = 25                                   // 1,5 … 4,0
            progress = ((rhythmRate - 1.5) * 10).roundToInt().coerceIn(0, 25)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                    rhythmRate = 1.5 + p / 10.0
                    label.text = "Tempo: %.1f syl/s".format(rhythmRate)
                }
                override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat("rhythm", rhythmRate.toFloat()).apply()
                }
            })
        }
        row.addView(label); row.addView(bar)
        val idx = box.indexOfChild(options.parent as View)
        box.addView(row, idx + 1)
        tempoBar = row
    }

    /** Sylaba akcentowana: przedostatnia sylaba losowego dłuższego słowa (akcent polski). */
    private fun pickRhythmStress() {
        rhythmStressIdx = -1
        if (!rhythmStress || rhythmSyllables.isEmpty()) return
        // granice słów w liście sylab
        val words = ArrayList<IntRange>()
        var start = 0
        rhythmSyllables.forEachIndexed { i, (_, end) -> if (end) { words.add(start..i); start = i + 1 } }
        val candidates = words.filter { r -> r.count() >= 2 || rhythmSyllables[r.first].first.length >= 4 }
        val w = (candidates.ifEmpty { words }).random()
        rhythmStressIdx = if (w.count() >= 2) w.last - 1 else w.first
    }

    private val vibrator: android.os.Vibrator? by lazy {
        if (android.os.Build.VERSION.SDK_INT >= 31)
            (getSystemService(android.os.VibratorManager::class.java))?.defaultVibrator
        else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator)
    }

    /** Impuls rytmu: dźwięk / wibracja / nic (tylko podświetlenie). Akcent – mocniej i dłużej. */
    private fun cue(strong: Boolean) {
        when (rhythmCue) {
            "sound" -> tone?.startTone(if (strong) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, if (strong) 110 else 40)
            "vibrate" -> runCatching {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(if (strong) 110L else 35L, if (strong) 255 else 120))
            }
        }
    }

    private fun setZone(v: Double) {
        zoneTarget = v.coerceIn(-45.0, -8.0)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat("zone", zoneTarget.toFloat()).apply()
        meter.setZone(zoneTarget)
        buildOptions()
    }

    private fun setHalf(i: Int) {
        halfIdx = ((i % VoiceContent.HALF_BREATH_PHRASES.size) + VoiceContent.HALF_BREATH_PHRASES.size) % VoiceContent.HALF_BREATH_PHRASES.size
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("halfIdx", halfIdx).apply()
    }

    /** Tekst z zaznaczonymi miejscami na oddech „/”. */
    private fun markedText(groups: List<String>): CharSequence {
        val sb = SpannableStringBuilder()
        groups.forEachIndexed { i, g ->
            sb.append(g)
            if (i < groups.size - 1) {
                val st = sb.length
                sb.append("  /  ")
                sb.setSpan(ForegroundColorSpan(color(R.color.accent)), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return sb
    }

    private fun pushPrompt(): CharSequence {
        val sb = SpannableStringBuilder()
        val (label, how) = VoiceContent.PUSH_TAKES[pushIdx.coerceAtMost(2)]
        sb.append("PRÓBA ${pushIdx + 1} z 3: ${label.uppercase()}")
        sb.setSpan(ForegroundColorSpan(color(R.color.accent)), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.62f), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\naaaaa…\n")
        val st = sb.length
        sb.append(how)
        sb.setSpan(RelativeSizeSpan(0.6f), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb
    }

    /** Dłuższy tekst do przeczytania: zmniejsza czcionkę, aż cały tekst zmieści się na ekranie (min. 14 sp). */
    private fun fitPrompt() {
        val box = findViewById<View>(R.id.vPromptScroll)
        box.post {
            if (box.height <= 0 || prompt.width <= 0) return@post
            val sd = resources.displayMetrics.scaledDensity
            var sp = prompt.textSize / sd
            val wSpec = View.MeasureSpec.makeMeasureSpec(prompt.width, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            prompt.measure(wSpec, hSpec)
            while (prompt.measuredHeight > box.height && sp > 14f) {
                sp -= 1f
                prompt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp)
                prompt.measure(wSpec, hSpec)
            }
            prompt.requestLayout()
            box.scrollTo(0, 0)
        }
    }

    private fun showExercise() {
        stopEverything()
        menuPanel.visibility = View.GONE
        resultPanel.visibility = View.GONE
        exercisePanel.visibility = View.VISIBLE
        titleView.text = "${ex.icon}  ${ex.title}"
        instruction.text = if (ex == Exercise.GLIDE) glideSound.instruction else ex.instruction
        buildOptions()
        updateTempoBar()
        updatePacingBoard()
        meter.reset()
        if (ex == Exercise.EMOTION) { emoIdx = 0; emoTakes.clear() }
        if (ex == Exercise.PUSH) { pushIdx = 0; pushTakes.clear() }
        readingGroups = if (ex == Exercise.LONG_READ && (breathMarksOn || clearSpeechOn))
            VoiceContent.breathGroups(readingText.second, if (clearSpeechOn) 5 else 6) else emptyList()
        meter.showPitch = ex in setOf(Exercise.VOWEL, Exercise.GLIDE, Exercise.INTONATION, Exercise.EMOTION,
            Exercise.TREMOR, Exercise.MELODIC, Exercise.SINGSONG, Exercise.MEANING, Exercise.PITCH_STEPS)
        meter.setZone(if (ex == Exercise.ZONE || ex == Exercise.NOISE) zoneTarget else null)
        (meter.parent as View).layoutParams.height = dp(if (meter.showPitch) 170 else 60)
        (meter.parent as View).requestLayout()
        bigNumber.text = ""
        prompt.textSize = 28f
        prompt.gravity = android.view.Gravity.CENTER
        prompt.text = when (ex) {
            Exercise.VOWEL -> "aaaaaaaa…"
            Exercise.COUNT -> "1, 2, 3, 4, 5…"
            Exercise.SINGSONG -> { prompt.textSize = 18f; "1 · 2 · 3 · 4 · 5   (zwyczajnie)\n1 · 2 · 3 · 4 · 5   (śpiewnie, wysoko i nisko)\n1 · 2 · 3 · 4 · 5   (zwyczajnie)" }
            Exercise.MEANING -> { prompt.textSize = 26f; "„${meaning.first}”  …  „${meaning.second}”\n\npierwsze ${meaning.dim.label}" }
            Exercise.GLIDE -> { prompt.textSize = if (glideSound.vowels.size > 3) 22f else 28f; glideSound.prompt }
            Exercise.INTONATION -> intonationPrompt()
            Exercise.DDK -> ddkVariant
            Exercise.RHYTHM -> rhythmPrompt(-1)
            Exercise.SCENE -> "🎭 ${scene.title}"
            Exercise.ZONE, Exercise.LONG_READ -> {
                prompt.textSize = 20f
                prompt.gravity = android.view.Gravity.START
                if (readingGroups.isNotEmpty()) markedText(readingGroups) else readingText.second
            }
            Exercise.SERIES -> { prompt.textSize = 22f; markedText(VoiceContent.seriesGroups(series)) }
            Exercise.HALF_BREATH -> { prompt.textSize = 26f; VoiceContent.HALF_BREATH_PHRASES[halfIdx] }
            Exercise.PUSH -> { prompt.textSize = 28f; pushPrompt() }
            Exercise.SOFT_ONSET -> { prompt.textSize = 28f; "(h) " + VoiceContent.SOFT_ONSET_SETS[softIdx].joinToString("   ·   ") }
            Exercise.TWISTERS -> ""
            Exercise.BREATH_WORDS -> {
                prompt.textSize = 20f
                prompt.gravity = android.view.Gravity.START
                breathWordsPrompt(-1)
            }
            Exercise.EXHALE -> VoiceContent.exhalePrompt(exhaleSound)
            Exercise.PUFFS -> VoiceContent.puffPrompt(puffSound)
            Exercise.GROWING -> {
                prompt.textSize = 21f
                prompt.gravity = android.view.Gravity.START
                spans(VoiceExerciseAnalyzer.growingSegs(growing, -1))
            }
            Exercise.LOUD_STEPS -> { prompt.textSize = 26f; "„$loudWord” × 4\n\n" + VoiceContent.LOUD_STEP_LABELS.joinToString(" →\n") }
            Exercise.STACCATO -> { prompt.textSize = 32f
                "${stRow.joinToString("  ·  ")}\n\n${stRow.joinToString("") { it + it }}" }
            Exercise.PITCH_STEPS -> { prompt.textSize = 26f; "$pitchVowel\n↗ 1 · 2 · 3 · 4\n↘ 3 · 2 · 1" }
            Exercise.TEMPO_CHANGE -> { prompt.textSize = 24f; "1 2 3 4 5 6 7 8 9 10\n\n" +
                (if (tempoUp) "bardzo wolno → bardzo szybko" else "bardzo szybko → bardzo wolno") }
            Exercise.LOGOTOMY -> { prompt.textSize = 34f; logoText }
            Exercise.EMOTION -> emotionPrompt()
            Exercise.NOISE -> {
                prompt.textSize = 20f
                prompt.gravity = android.view.Gravity.START
                readingText.second
            }
            Exercise.WALK -> { prompt.textSize = 22f; walkPrompt() }
            Exercise.TREMOR -> "aaaaaa…  (ok. 7 s)"
            Exercise.FATIGUE -> "1, 2, 3 … 50"
            Exercise.MELODIC -> melodicPrompt(-1)
            Exercise.PACING -> { prompt.textSize = 24f; pacingSentence }
            Exercise.NAME_VOWELS -> {
                val v = VoiceContent.nameVowels(myName)
                if (v.isEmpty()) { prompt.textSize = 22f; "Wpisz swoje imię i nazwisko (✏️)" }
                else { prompt.textSize = 30f; "$myName\n\n" + v.joinToString(" – ") }
            }
            Exercise.CONCENTRATION -> { prompt.textSize = 26f; concGrid.joinToString("\n") { it.joinToString("   ") } }
            Exercise.EMO_VOWEL -> { prompt.textSize = 40f; "${emoV.vowel}\n${emoV.icon} ${emoV.emotion}" }
        }
        if (ex in setOf(Exercise.ZONE, Exercise.LONG_READ, Exercise.NOISE, Exercise.SERIES)) fitPrompt()
        val best = bestText()
        setStatus(when {
            best != null -> best
            ex == Exercise.RHYTHM -> "Najpierw usłyszysz 3 uderzenia na wejście, potem mów po jednej sylabie na uderzenie."
            ex == Exercise.MELODIC -> "Posłuchaj wzoru (🔊). Po starcie: 3 wibracje na wejście, potem jedna sylaba na wibrację."
            ex == Exercise.PACING -> "Naciśnij Start, potem czytaj – przy każdym słowie dotknij kolejnego pola."
            ex == Exercise.WALK && walkPhase == 1 -> "Teraz wstań i idź spokojnym krokiem. Naciśnij Start i mów dalej na ten sam temat."
            ex == Exercise.TREMOR -> "Wygodna wysokość, zwykła głośność – bez wysiłku. Ważna jest cisza wokół."
            ex == Exercise.LONG_READ && clearSpeechOn -> VoiceContent.CLEAR_SPEECH_RULES.joinToString("\n") { "${it.first} – ${it.second}" }
            ex == Exercise.LONG_READ && breathMarksOn -> "Czytaj grupę do „/” jednym ciągiem, przy „/” krótka pauza i oddech."
            ex == Exercise.HALF_BREATH -> "Po naciśnięciu Start poprowadzę pełny oddech, potem pół wdechu i zdanie."
            ex == Exercise.SOFT_ONSET -> "Słowo – przerwa – słowo… Pomyśl ciche „h” przed każdym słowem."
            ex == Exercise.STACCATO -> VoiceContent.vowelRowSet(stSetKey).how.ifBlank { "Wdech, rząd osobno, krótka pauza, ten sam rząd płynnie." } +
                " Tempo części osobnej: ${stTempo.how}."
            ex == Exercise.NAME_VOWELS -> "Każdą samogłoskę wydłuż, między nimi krótka przerwa."
            ex == Exercise.CONCENTRATION -> "Czytaj rzędami. Gdy na dole pojawi się pytanie – odpowiedz i wróć do samogłosek."
            ex == Exercise.EMO_VOWEL -> "Jak: ${VoiceContent.EMO_HOW[emoV.emotion]}."
            else -> "Naciśnij przycisk, gdy będziesz gotowy."
        }, R.color.text_secondary)
        state = State.READY
        mainButton.isEnabled = true
        mainButton.text = when (ex) {
            Exercise.SCENE -> "▶ Zacznij rozmowę"
            Exercise.RHYTHM -> "▶ Start"
            Exercise.EMOTION -> "🎤 Nagraj: ${emoList[emoIdx].first}"
            Exercise.PUSH -> "🎤 Próba ${pushIdx + 1}: ${VoiceContent.PUSH_TAKES[pushIdx].first}"
            Exercise.HALF_BREATH -> "▶ Start: oddech i zdanie"
            Exercise.WALK -> if (walkPhase == 0) "🎤 Próba 1: na siedząco" else "🚶 Próba 2: w czasie chodzenia"
            else -> "🎤 Start"
        }
    }

    private fun walkPrompt(): CharSequence {
        val sb = SpannableStringBuilder()
        sb.append(if (walkPhase == 0) "PRÓBA 1 z 2: SIEDZĄC" else "PRÓBA 2 z 2: IDĄC 🚶")
        sb.setSpan(ForegroundColorSpan(color(R.color.accent)), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.75f), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n").append(walkTopic)
        return sb
    }

    /** Sylaby zwrotu: wysokie ↑ pogrubione; `current` – podświetlona w trakcie. */
    private fun melodicPrompt(current: Int): CharSequence {
        val sb = SpannableStringBuilder()
        melodic.forEachIndexed { i, (syl, high) ->
            val s = sb.length
            sb.append(if (high) "↑$syl" else syl)
            if (high) {
                sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(android.text.style.SuperscriptSpan(), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (i == current) {
                sb.setSpan(ForegroundColorSpan(color(R.color.accent)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.3f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(UnderlineSpan(), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (i < current) {
                sb.setSpan(ForegroundColorSpan(color(R.color.text_secondary)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (i < melodic.size - 1) sb.append("  ")
        }
        return sb
    }

    /** Tablica tempa pod tekstem – tylko w ćwiczeniu „Tablica tempa”. */
    private fun updatePacingBoard() {
        val box = exercisePanel as LinearLayout
        pacingBoard?.let { box.removeView(it) }
        pacingBoard = null
        if (ex != Exercise.PACING) return
        val n = SentenceMatcher.tokens(pacingSentence).size
        val board = PacingBoardView(this).apply {
            count = n
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(if (n > 6) 150 else 90))
        }
        val idx = box.indexOfChild(findViewById(R.id.vPromptScroll))
        box.addView(board, idx + 1)
        pacingBoard = board
    }

    /** Emocja do zagrania (duża) i zdanie, z numerem wersji. */
    private fun emotionPrompt(): CharSequence {
        val sb = SpannableStringBuilder()
        val head = "Wersja ${emoIdx + 1} z 3: ${emoList[emoIdx].first.uppercase()}"
        sb.append(head)
        sb.setSpan(ForegroundColorSpan(color(R.color.accent)), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.62f), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n„").append(emoSentence).append("”")
        return sb
    }

    private fun intonationPrompt(): CharSequence {
        val sb = SpannableStringBuilder()
        val label = if (intonationItem.question) "PYTANIE ↗" else "STWIERDZENIE ↘"
        sb.append(label)
        sb.setSpan(ForegroundColorSpan(color(R.color.accent)), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.6f), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n").append(intonationItem.text)
        return sb
    }

    /** Zdanie podzielone na sylaby; sylaba `current` wyróżniona. */
    private fun rhythmPrompt(current: Int): CharSequence {
        val sb = SpannableStringBuilder()
        rhythmSyllables.forEachIndexed { i, (syl, wordEnd) ->
            val s = sb.length
            sb.append(syl)
            if (i == rhythmStressIdx) {
                sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.45f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (i == current) {
                sb.setSpan(ForegroundColorSpan(color(R.color.accent)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(RelativeSizeSpan(1.35f), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(UnderlineSpan(), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (i < current) {
                sb.setSpan(ForegroundColorSpan(color(R.color.text_secondary)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (i < rhythmSyllables.size - 1) sb.append(if (wordEnd) "   " else "·")
        }
        return sb
    }

    private fun bestText(): String? {
        val (key, label, unit, higher) = when (ex) {
            Exercise.VOWEL -> listOf("duration", "Rekord", "s", true)
            Exercise.COUNT -> listOf("count", "Rekord: doliczono do", "", true)
            Exercise.GLIDE -> listOf("range", "Rekord", "półtonów", true)
            Exercise.DDK -> listOf("rate", "Rekord", "syl/s", true)
            Exercise.BREATH_WORDS -> listOf("count", "Rekord: słów na jednym oddechu", "", true)
            Exercise.GROWING -> listOf("parts", "Rekord: kawałków na jednym oddechu", "", true)
            Exercise.EXHALE -> listOf("duration", "Rekord wydechu", "s", true)
            Exercise.PUFFS -> listOf("puffs", "Rekord: wydechów", "", true)
            else -> return null
        }
        val v = SpontaneousHistory.load(this).filter { it.task == ex.name }.mapNotNull { it.value(key as String) }
        if (v.isEmpty()) return null
        val best = if (higher as Boolean) v.max() else v.min()
        return "$label: ${"%.1f".format(best).removeSuffix(",0").removeSuffix(".0")} $unit"
    }

    private fun setStatus(t: CharSequence, c: Int) {
        status.text = t
        status.setTextColor(color(c))
    }

    // ------------------------------------------------------------ TTS / wzorzec

    override fun onInit(s: Int) {
        if (s != TextToSpeech.SUCCESS) return
        val r = tts.setLanguage(Locale("pl", "PL"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return
        tts.setSpeechRate(0.9f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id?.startsWith(UTT_SCENE) == true) handler.post { if (state == State.SCENE) startSceneRecording() }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id?.startsWith(UTT_SCENE) == true) handler.post { if (state == State.SCENE) startSceneRecording() }
            }
        })
        ttsReady = true
    }

    private fun speak(text: String, id: String, rate: Float = 0.9f) {
        if (!ttsReady) return
        tts.setSpeechRate(rate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id + (token))
        tts.setSpeechRate(0.9f)
    }

    private fun playSample() {
        if (state == State.RECORDING || state == State.COUNTIN || state == State.ANALYZING || recorder != null) return
        stopPlayer()
        when (ex) {
            Exercise.INTONATION -> speak(intonationItem.text, UTT_SAMPLE, 0.8f)
            Exercise.RHYTHM -> speak(rhythmSentence, UTT_SAMPLE, 0.6f)
            Exercise.LOGOTOMY -> speak(logoText.replace("  ", ", "), UTT_SAMPLE, 0.6f)
            Exercise.EMOTION -> speak(emoSentence, UTT_SAMPLE)
            Exercise.MELODIC -> playMelodicModel()
            Exercise.PACING -> speak(pacingSentence, UTT_SAMPLE, 0.6f)
            Exercise.SERIES -> speak(series.items.joinToString(", "), UTT_SAMPLE, 0.8f)
            Exercise.HALF_BREATH -> speak(VoiceContent.HALF_BREATH_PHRASES[halfIdx], UTT_SAMPLE, 0.85f)
            Exercise.SOFT_ONSET -> speak(VoiceContent.SOFT_ONSET_SETS[softIdx].joinToString(". "), UTT_SAMPLE, 0.6f)
            Exercise.STACCATO -> speak(stRow.joinToString(". ") + ". " + stRow.joinToString(" "), UTT_SAMPLE, 0.6f)
            Exercise.NAME_VOWELS -> speak(VoiceContent.nameVowels(myName).joinToString(". "), UTT_SAMPLE, 0.6f)
            Exercise.WALK -> speak(walkTopic, UTT_SAMPLE)
            Exercise.SCENE -> if (state == State.SCENE && turn < scene.lines.size) speak(scene.lines[turn].first, UTT_SAMPLE)
                else speak(ex.instruction, UTT_SAMPLE)
            Exercise.GLIDE -> speak(glideSound.instruction, UTT_SAMPLE)
            else -> speak(ex.instruction, UTT_SAMPLE)
        }
    }

    // ------------------------------------------------------------- nagrywanie

    private fun onMain() {
        try {
            onMainUnsafe()
        } catch (t: Throwable) {
            runCatching { CrashLog.save(this, "start: ${ex.name}", t) }
            stopEverything()
            state = State.READY
            mainButton.text = "🎤 Start"
            setStatus("Błąd: ${t.javaClass.simpleName}: ${t.message}", R.color.bad)
        }
    }

    private fun onMainUnsafe() {
        when (state) {
            State.READY -> when (ex) {
                Exercise.SCENE -> startScene()
                Exercise.RHYTHM -> if (rhythmFree) startRhythmFree() else startRhythm()
                Exercise.MELODIC -> startMelodic()
                Exercise.PACING -> startPacing()
                Exercise.HALF_BREATH -> startHalfBreath()
                else -> startSimple()
            }
            State.RECORDING, State.SCENE, State.COUNTIN ->
                if (recorder == null && state == State.COUNTIN && ex == Exercise.HALF_BREATH) { token++; showExercise() }
                else recorder?.stop()
            else -> {}
        }
    }

    private fun hasMic(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return true
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        return false
    }

    /**
     * Startuje nagrywanie z podglądem na żywo. withPitch – liczy ton co 40 ms (w wątku nagrywania).
     */
    private fun record(
        endSilenceMs: Int, maxMs: Int, noSpeechMs: Int, withPitch: Boolean,
        unprocessed: Boolean = false,
        onFrameDb: ((Double) -> Unit)? = null,
        onDone: (VoiceRecorder.Result) -> Unit
    ): Boolean {
        if (!hasMic()) return false
        if (ttsReady) tts.stop()
        stopPlayer()
        val my = ++token
        val ring = ShortArray(640)
        var frames = 0
        val frameListener: (ShortArray, Double) -> Unit = { frame, db ->
            System.arraycopy(ring, 320, ring, 0, 320)
            System.arraycopy(frame, 0, ring, 320, minOf(320, frame.size))
            frames++
            var hz = -1.0
            if (withPitch && frames >= 2 && frames % 2 == 0) hz = if (db > -50) ProsodyAnalyzer.pitchOfWindow(ring) else 0.0
            handler.post {
                if (my == token) {
                    meter.setLevel(db)
                    if (hz >= 0) meter.addPitch(hz)
                    onFrameDb?.invoke(db)
                }
            }
        }
        val rec = VoiceRecorder(object : VoiceRecorder.Listener {
            override fun onLevel(level: Float) {}
            override fun onSpeechStart() { if (my == token) speechStart = System.currentTimeMillis() }
            override fun onFinished(result: VoiceRecorder.Result) {
                if (my != token) return
                recorder = null
                onDone(result)
            }
        }, endSilenceMs, maxMs, noSpeechMs, frameListener, unprocessed)
        if (!rec.start()) {
            setStatus("Nie udało się włączyć mikrofonu.", R.color.bad)
            return false
        }
        recorder = rec
        recordStart = System.currentTimeMillis()
        speechStart = 0L
        return true
    }

    /** Pół wdechu: najpierw prowadzony pełny oddech (wdech – zatrzymanie – wydech), potem nagranie zdania. */
    private fun startHalfBreath() {
        if (!hasMic()) return
        state = State.COUNTIN
        mainButton.text = "■ Stop"
        val my = ++token
        var delay = 0L
        for ((msg, sec) in VoiceContent.FULL_BREATH_STEPS) {
            handler.postDelayed({
                if (my != token || state != State.COUNTIN) return@postDelayed
                setStatus(msg, R.color.accent)
                bigNumber.text = if (sec > 1) "$sec s" else ""
                for (k in 1 until sec) handler.postDelayed({
                    if (my == token && state == State.COUNTIN) bigNumber.text = "${sec - k} s"
                }, k * 1000L)
            }, delay)
            delay += sec * 1000L
        }
        handler.postDelayed({ if (my == token && state == State.COUNTIN) { bigNumber.text = ""; startSimple() } }, delay)
    }

    private fun startSimple() {
        val (endSilence, maxMs, pitch) = when (ex) {
            Exercise.VOWEL -> Triple(700, 60_000, true)
            Exercise.COUNT -> Triple(1_500, 60_000, false)
            Exercise.ZONE -> Triple(5_000, 180_000, false)
            Exercise.GLIDE -> Triple(1_200, 20_000, true)
            Exercise.INTONATION -> Triple(1_000, 8_000, true)
            Exercise.SINGSONG -> Triple(3_500, 45_000, true)
            Exercise.MEANING -> Triple(3_000, 15_000, true)
            Exercise.GROWING -> Triple(1_200, 60_000, false)
            Exercise.LOUD_STEPS -> Triple(2_500, 25_000, false)
            Exercise.STACCATO -> Triple(2_000, 40_000, false)
            Exercise.PITCH_STEPS -> Triple(2_500, 40_000, true)
            Exercise.TEMPO_CHANGE -> Triple(2_000, 30_000, false)
            Exercise.DDK -> Triple(1_200, 15_000, false)
            Exercise.LONG_READ -> Triple(5_000, 240_000, false)
            Exercise.BREATH_WORDS -> Triple(1_200, 120_000, false)
            Exercise.EXHALE -> Triple(1_500, 90_000, false)
            Exercise.PUFFS -> Triple(2_500, 20_000, false)
            Exercise.LOGOTOMY -> Triple(1_500, 20_000, false)
            Exercise.EMOTION -> Triple(1_200, 12_000, true)
            Exercise.TREMOR -> Triple(1_000, 15_000, true)
            Exercise.FATIGUE -> Triple(4_000, 120_000, false)
            Exercise.NOISE -> Triple(600_000, 180_000, false)
            Exercise.WALK -> Triple(VoiceContent.WALK_MS + 5_000, VoiceContent.WALK_MS, false)
            Exercise.SERIES -> Triple(1_500, 60_000, false)
            Exercise.HALF_BREATH -> Triple(1_200, 20_000, false)
            Exercise.PUSH -> Triple(700, 15_000, false)
            Exercise.SOFT_ONSET -> Triple(2_500, 40_000, false)
            Exercise.NAME_VOWELS -> Triple(2_000, 30_000, false)
            Exercise.CONCENTRATION -> Triple(6_000, 90_000, false)
            Exercise.EMO_VOWEL -> Triple(900, 8_000, true)
            else -> Triple(1_500, 30_000, false)
        }
        // ćwiczenia z długim, równym dźwiękiem lub szumem oddechu – bez tłumienia szumów telefonu
        val raw = ex in setOf(Exercise.EXHALE, Exercise.PUFFS, Exercise.VOWEL, Exercise.GLIDE, Exercise.TREMOR, Exercise.NOISE,
            Exercise.PUSH, Exercise.SOFT_ONSET, Exercise.STACCATO, Exercise.NAME_VOWELS, Exercise.EMO_VOWEL)
        liveDb.clear()
        concShown.clear()
        noiseFloorDb = null
        val frameHook: ((Double) -> Unit)? = if (ex == Exercise.NOISE) { db -> onNoiseFrame(db) } else null
        val noSpeech = if (ex == Exercise.NOISE || ex == Exercise.WALK) 30_000 else 10_000
        if (ex == Exercise.NOISE) startNoise()
        if (ex == Exercise.WALK) startAccel()
        if (!record(endSilence, maxMs, noSpeech, pitch, unprocessed = raw, onFrameDb = frameHook) { onRecorded(it) }) {
            stopNoise(); stopAccel(); return
        }
        state = State.RECORDING
        mainButton.text = "■ Stop"
        setStatus(when (ex) {
            Exercise.VOWEL -> "🎤 Weź oddech i mów „aaaa”…"
            Exercise.COUNT -> "🎤 Weź oddech i licz…"
            Exercise.SINGSONG -> "🎤 Do 5 zwyczajnie – przerwa – śpiewnie – przerwa – zwyczajnie…"
            Exercise.MEANING -> "🎤 „${meaning.first}” – krótka przerwa – „${meaning.second}”…"
            Exercise.GROWING -> "🎤 Weź wdech i czytaj na jednym oddechu jak najdalej…"
            Exercise.LOUD_STEPS -> "🎤 „${loudWord}” cztery razy: cicho – półgłosem – zwyczajnie – mocno…"
            Exercise.STACCATO -> "🎤 ${stRow.joinToString(", ")} osobno… pauza… potem płynnie ${stRow.joinToString("")}"
            Exercise.PITCH_STEPS -> "🎤 „$pitchVowel” – 4 stopnie w górę, 3 w dół, krótkie przerwy…"
            Exercise.TEMPO_CHANGE -> "🎤 Licz do 10 – " + (if (tempoUp) "od bardzo wolno do bardzo szybko…" else "od bardzo szybko do bardzo wolno…")
            Exercise.DDK -> "🎤 Powtarzaj „$ddkVariant” przez $DDK_SECONDS sekund…"
            Exercise.GLIDE -> if (glideSound.isGroup) "🎤 W górę: ${glideSound.label}, w dół na odwrót…"
                else "🎤 „${glideSound.vowels[0].repeat(3)}” – od najniższego do najwyższego tonu…"
            Exercise.ZONE -> "🎤 Czytaj – trzymaj wskaźnik w zielonej strefie"
            Exercise.LONG_READ -> "🎤 Czytaj cały tekst – naciśnij Stop na końcu"
            Exercise.BREATH_WORDS -> "🎤 Weź wdech i czytaj na jednym oddechu…"
            Exercise.EXHALE -> "🎤 Wdech nosem i długie, równe „${exhaleSound.repeat(3)}”…"
            Exercise.PUFFS -> "🎤 Krótkie wydechy na „$puffSound” przez 10 sekund…"
            Exercise.LOGOTOMY -> "🎤 Czytaj sylaby – każdą osobno, równo…"
            Exercise.EMOTION -> "🎤 Powiedz zdanie ${emoList[emoIdx].first}…"
            Exercise.TREMOR -> "🎤 Spokojne, równe „aaaa”…"
            Exercise.FATIGUE -> "🎤 Licz od 1 do 50… Naciśnij Stop po pięćdziesięciu."
            Exercise.NOISE -> "🤫 Cisza – mierzę szum tła (2 s)…"
            Exercise.WALK -> if (walkPhase == 0) "🎤 Mów na siedząco…" else "🚶 Idź i mów…"
            Exercise.SERIES -> "🎤 ${series.label}: spokojnie i głośno do końca…"
            Exercise.HALF_BREATH -> "🎤 Pół wdechu – i mów zdanie…"
            Exercise.PUSH -> "🎤 „aaa” ok. 3 s – ${VoiceContent.PUSH_TAKES[pushIdx].second}…"
            Exercise.SOFT_ONSET -> "🎤 Słowo – przerwa – słowo… miękko, jak z cichym „h”"
            Exercise.NAME_VOWELS -> "🎤 ${VoiceContent.nameVowels(myName).joinToString(" – ")}…"
            Exercise.CONCENTRATION -> "🎤 Czytaj samogłoski rzędami…"
            Exercise.EMO_VOWEL -> "🎤 „${emoV.vowel}” – ${emoV.emotion}…"
            else -> "🎤 Mów…"
        }, R.color.accent)
        tick()
    }

    private fun tick() {
        if (state != State.RECORDING && state != State.SCENE) return
        val sinceSpeech = if (speechStart > 0) (System.currentTimeMillis() - speechStart) / 1000.0 else 0.0
        when (ex) {
            Exercise.VOWEL, Exercise.EXHALE -> bigNumber.text = if (speechStart > 0) "%.1f s".format(sinceSpeech) else ""
            Exercise.PUFFS -> {
                bigNumber.text = if (speechStart > 0) "${(10 - sinceSpeech).coerceAtLeast(0.0).roundToInt()} s" else ""
                if (speechStart > 0 && sinceSpeech >= 10) recorder?.stop()
            }
            Exercise.DDK -> {
                bigNumber.text = if (speechStart > 0) "${(DDK_SECONDS - sinceSpeech).coerceAtLeast(0.0).roundToInt()} s" else ""
                if (speechStart > 0 && sinceSpeech >= DDK_SECONDS) recorder?.stop()
            }
            Exercise.TREMOR -> {
                bigNumber.text = if (speechStart > 0) "%.1f s".format(sinceSpeech) else ""
                if (speechStart > 0 && sinceSpeech >= 7.5) recorder?.stop()
            }
            Exercise.PUSH -> {
                bigNumber.text = if (speechStart > 0) "%.1f s".format(sinceSpeech) else ""
                if (speechStart > 0 && sinceSpeech >= 3.5) recorder?.stop()
            }
            Exercise.WALK -> {
                val s = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
                bigNumber.text = "${(VoiceContent.WALK_MS / 1000 - s).coerceAtLeast(0)} s"
            }
            Exercise.CONCENTRATION -> {
                val s = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
                bigNumber.text = "%d:%02d".format(s / 60, s % 60)
                val k = VoiceContent.CONC_TIMES.indexOfFirst { s >= it && s < it + VoiceContent.CONC_SHOW_S }
                if (k >= 0 && k < concQs.size) {
                    val q = concQs[k]
                    if (q !in concShown) concShown.add(q)
                    setStatus("🙋 ${q.text}", R.color.accent)
                } else setStatus("🎤 Czytaj samogłoski dalej…", R.color.accent)
            }
            Exercise.ZONE, Exercise.LONG_READ, Exercise.SCENE, Exercise.NOISE, Exercise.FATIGUE -> {
                val s = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
                bigNumber.text = "%d:%02d".format(s / 60, s % 60)
            }
            else -> {}
        }
        handler.postDelayed({ tick() }, 100)
    }

    private fun recordError(r: VoiceRecorder.Result): Boolean {
        val e = r.error ?: return false
        runCatching { CrashLog.save(this, "nagrywanie: ${ex.name}", e) }
        state = State.READY
        mainButton.isEnabled = true
        mainButton.text = "🎤 Start"
        setStatus("Błąd nagrywania: ${e.javaClass.simpleName}: ${e.message}\n(szczegóły pokażą się na ekranie startowym)", R.color.bad)
        return true
    }

    private fun onRecorded(r: VoiceRecorder.Result) {
        bigNumber.text = ""
        stopNoise()
        val motion = stopAccel()
        if (recordError(r)) return
        if (ex == Exercise.WALK && r.speechDetected) {
            walkTakes.add(r)
            walkMotion.add(motion ?: 0.0)
            if (walkPhase == 0) {
                walkPhase = 1
                state = State.READY
                prompt.text = walkPrompt()
                meter.reset()
                mainButton.text = "🚶 Próba 2: w czasie chodzenia"
                setStatus("Dobrze. Teraz wstań i idź spokojnym krokiem – naciśnij Start i mów dalej na ten sam temat.", R.color.text)
                return
            }
        }
        if (!r.speechDetected) {
            state = State.READY
            mainButton.text = "🎤 Start"
            setStatus(if (r.peak < 1500) "Nie usłyszałem głosu. Mów głośniej albo bliżej telefonu i spróbuj jeszcze raz."
                else "Nie wychwyciłem głosu. Spróbuj jeszcze raz.", R.color.warn)
            return
        }
        if (ex == Exercise.PUSH) {
            pushTakes.add(SpeechMetrics.rawFromNormalized(r.pcm, r.gain))
            runCatching { File(cacheDir, "cwiczenie.wav").writeBytes(RecordingStore.wav(r.pcm)); lastWav = File(cacheDir, "cwiczenie.wav") }
            if (pushTakes.size < VoiceContent.PUSH_TAKES.size) {
                pushIdx = pushTakes.size
                state = State.READY
                prompt.text = pushPrompt()
                meter.reset()
                mainButton.text = "🎤 Próba ${pushIdx + 1}: ${VoiceContent.PUSH_TAKES[pushIdx].first}"
                setStatus(if (pushIdx == 1) "Teraz złącz dłonie przed klatką piersiową i pchaj je mocno do siebie – i jednocześnie „aaa”."
                    else "Rozluźnij dłonie. Powiedz „aaa” bez pchania, ale z tą samą mocą co przed chwilą.", R.color.text)
                return
            }
        }
        if (ex == Exercise.EMOTION) {
            emoTakes.add(SpeechMetrics.rawFromNormalized(r.pcm, r.gain))
            runCatching { File(cacheDir, "cwiczenie.wav").writeBytes(RecordingStore.wav(r.pcm)); lastWav = File(cacheDir, "cwiczenie.wav") }
            if (emoTakes.size < emoList.size) {
                emoIdx = emoTakes.size
                state = State.READY
                prompt.text = emotionPrompt()
                meter.reset()
                mainButton.text = "🎤 Nagraj: ${emoList[emoIdx].first}"
                setStatus("Dobrze. Teraz to samo zdanie ${emoList[emoIdx].first}.", R.color.text)
                return
            }
        }
        state = State.ANALYZING
        mainButton.isEnabled = false
        mainButton.text = "⏳"
        setStatus("⏳ Analizuję…", R.color.text_secondary)
        val e = ex
        val my = token
        val ctx = VoiceExerciseAnalyzer.Ctx(e, readingText, intonationItem, ddkVariant, zoneTarget)
        ctx.meaning = meaning
        ctx.growing = growing
        ctx.loudWord = loudWord
        ctx.tempoUp = tempoUp
        ctx.logo = logoText to logoExpected
        ctx.emotions = emoList.map { it.second }
        ctx.emoTakes = ArrayList(emoTakes)
        ctx.emoSentence = emoSentence
        ctx.noiseDb = noiseFloorDb
        ctx.melodic = melodic
        ctx.pacingSentence = pacingSentence
        ctx.pacingTaps = ArrayList(pacingTaps)
        ctx.noiseType = noiseType
        ctx.noiseLevel = noiseLevel
        ctx.liveDb = ArrayList(liveDb)
        ctx.walkTakes = walkTakes.map { it.pcm to SpeechMetrics.rawFromNormalized(it.pcm, it.gain) }
        ctx.walkMotion = ArrayList(walkMotion)
        ctx.breathGroups = readingGroups
        ctx.clearSpeech = clearSpeechOn && readingGroups.isNotEmpty()
        ctx.series = series
        ctx.halfPhrase = VoiceContent.HALF_BREATH_PHRASES[halfIdx]
        ctx.pushTakes = ArrayList(pushTakes)
        ctx.softWords = VoiceContent.SOFT_ONSET_SETS[softIdx]
        ctx.stRow = stRow
        ctx.breathSound = if (ex == Exercise.PUFFS) puffSound else exhaleSound
        ctx.stTempo = stTempo
        ctx.nameVowels = VoiceContent.nameVowels(myName)
        ctx.concAsked = concShown.toList()
        ctx.emoVowel = emoV
        if (e == Exercise.PUSH) { pushIdx = 0; pushTakes.clear() }
        if (e == Exercise.WALK) { walkPhase = 0; walkTakes.clear(); walkMotion.clear() }
        worker.execute {
            val wav = File(cacheDir, "cwiczenie.wav")
            runCatching { wav.writeBytes(RecordingStore.wav(r.pcm)) }
            val out = try { VoiceExerciseAnalyzer.analyze(this, ctx, r.pcm, SpeechMetrics.rawFromNormalized(r.pcm, r.gain))?.let { toOut(it) } } catch (t: Throwable) {
                runCatching { CrashLog.save(this, "analiza: ${e.name}", t) }
                null
            }
            handler.post {
                if (my != token) return@post
                lastWav = wav
                if (out == null) {
                    state = State.READY
                    mainButton.isEnabled = true
                    mainButton.text = "🎤 Start"
                    setStatus("Nie udało się przeanalizować nagrania – spróbuj jeszcze raz (mów dłużej / wyraźniej).", R.color.warn)
                } else showResult(out)
            }
        }
    }

    // ----------------------------------------------------------------- analizy


    /** Wynik do pokazania: nagłówek, karty miar, opcjonalnie kolorowany tekst i wykres. */
    private class Out(val ex: Exercise) {
        var headline = ""
        var headlineColor = R.color.good
        val cards = ArrayList<Triple<String, String, Pair<String, Int>>>()   // (miara, wartość, (komentarz, kolor))
        var colored: CharSequence? = null
        var chart: List<Double>? = null
        var chartTitle = "Głośność w kolejnych odcinkach nagrania:"
        var chartUnit = "dB"
        var values: Map<String, Double?> = emptyMap()
        var detail = ""
        var offerFade = false
        fun card(label: String, value: String, comment: String, c: Int) { cards.add(Triple(label, value, comment to c)) }
    }


    // ------------------------------------------------------------- hałas tła

    private fun startNoise() {
        stopNoise()
        noiseTrack = runCatching { SoundSynth.noise(noiseType, noiseLevel).also { it.play() } }.getOrNull()
    }

    private fun stopNoise() {
        noiseTrack?.let { runCatching { it.stop() }; runCatching { it.release() } }
        noiseTrack = null
    }

    private fun previewNoise() {
        if (state != State.READY) return
        startNoise()
        handler.postDelayed({ if (state == State.READY) stopNoise() }, 3000)
    }

    /** Poziom co 20 ms; pierwsze 2 s = pomiar szumu tła. */
    private fun onNoiseFrame(db: Double) {
        if (state != State.RECORDING) return
        liveDb.add(db)
        if (liveDb.size == 100) {
            noiseFloorDb = liveDb.subList(10, 100).sorted()[45]
            setStatus("🎤 Teraz czytaj – przebij się przez gwar. Stop na końcu.", R.color.accent)
        }
    }

    // ------------------------------------------------------------- ruch (akcelerometr)

    private fun startAccel() {
        stopAccel()
        accel.clear()
        val sm = getSystemService(SENSOR_SERVICE) as? android.hardware.SensorManager ?: return
        val sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) ?: return
        val l = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) {
                val (x, y, z) = Triple(e.values[0].toDouble(), e.values[1].toDouble(), e.values[2].toDouble())
                accel.add(kotlin.math.sqrt(x * x + y * y + z * z))
            }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        sm.registerListener(l, sensor, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        accelListener = l
    }

    /** Zatrzymuje pomiar i zwraca odchylenie standardowe przyspieszenia (m/s²). */
    private fun stopAccel(): Double? {
        val l = accelListener ?: return null
        (getSystemService(SENSOR_SERVICE) as? android.hardware.SensorManager)?.unregisterListener(l)
        accelListener = null
        if (accel.size < 10) return null
        val m = accel.average()
        return kotlin.math.sqrt(accel.sumOf { (it - m) * (it - m) } / accel.size)
    }

    // ------------------------------------------------------------- mowa śpiewana

    private fun melodicBaseHz(): Double =
        SpontaneousHistory.load(this).filter { it.task == "TREMOR" }.lastOrNull()?.value("pitch")?.coerceIn(85.0, 300.0) ?: 150.0

    private fun playMelodicModel() {
        val base = melodicBaseHz()
        val high = base * Math.pow(2.0, 4 / 12.0)
        stopNoise()
        noiseTrack = runCatching {
            SoundSynth.tones(melodic.map { (if (it.second) high else base) to 480 }).also { it.play() }
        }.getOrNull()
    }

    private val vib: android.os.Vibrator? get() = vibrator

    private fun startMelodic() {
        stopNoise()   // wzór (tony) nie może trafić do nagrania
        val beat = 650L
        val total = (3 + melodic.size) * beat + 1600
        if (!record(60_000, total.toInt() + 2000, 15_000, true) { r -> melodicCurrent = -1; prompt.text = melodicPrompt(-1); onRecorded(r) }) return
        state = State.RECORDING
        mainButton.text = "■ Stop"
        setStatus("Wejście: 3 wibracje…", R.color.accent)
        val my = token
        for (k in 0 until 3) handler.postDelayed({
            if (my == token) runCatching { vib?.vibrate(android.os.VibrationEffect.createOneShot(30L, 90)) }
        }, k * beat)
        melodic.forEachIndexed { i, (_, high) ->
            handler.postDelayed({
                if (my != token || state != State.RECORDING) return@postDelayed
                melodicCurrent = i
                prompt.text = melodicPrompt(i)
                setStatus(if (high) "↑ wyżej" else "niżej", R.color.accent)
                runCatching { vib?.vibrate(android.os.VibrationEffect.createOneShot(if (high) 120L else 50L, if (high) 255 else 140)) }
            }, (3 + i) * beat)
        }
        handler.postDelayed({ if (my == token && state == State.RECORDING) recorder?.stop() }, (3 + melodic.size) * beat + 1200)
    }

    // ------------------------------------------------------------- tablica tempa

    private fun startPacing() {
        val board = pacingBoard ?: return
        pacingTaps.clear()
        board.reset()
        if (!record(60_000, 60_000, 15_000, false) { r -> board.enabledTaps = false; board.invalidate(); onRecorded(r) }) return
        state = State.RECORDING
        mainButton.text = "■ Stop"
        setStatus("🎤 Czytaj – przy każdym słowie dotknij kolejnego pola.", R.color.accent)
        board.enabledTaps = true
        board.invalidate()
        val my = token
        board.onTap = { k ->
            pacingTaps.add(System.currentTimeMillis())
            runCatching { vib?.vibrate(android.os.VibrationEffect.createOneShot(20L, 80)) }
            if (k >= board.count) handler.postDelayed({ if (my == token && state == State.RECORDING) recorder?.stop() }, 900)
        }
        tick()
    }

    /** Lista słów do czytania; po próbie – przeczytane na zielono (niewyraźne na pomarańczowo), reszta szara. */
    private fun breathWordsPrompt(reached: Int, checks: List<SentenceMatcher.WordCheck>? = null): CharSequence {
        val sb = SpannableStringBuilder()
        RelaxContent.BREATH_WORDS.forEachIndexed { i, w ->
            if (i > 0) sb.append(", ")
            val s = sb.length
            sb.append(w)
            if (reached >= 0) {
                val st = checks?.getOrNull(i)?.status
                val col = when {
                    i >= reached -> R.color.text_secondary
                    st == SentenceMatcher.WordStatus.UNCLEAR || st == SentenceMatcher.WordStatus.WRONG ||
                        st == SentenceMatcher.WordStatus.MISSING -> R.color.warn
                    else -> R.color.good
                }
                sb.setSpan(ForegroundColorSpan(color(col)), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (i == reached - 1) sb.setSpan(StyleSpan(Typeface.BOLD), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return sb
    }

    private fun toneColor(t: Tone) = when (t) {
        Tone.TEXT -> R.color.text
        Tone.SECONDARY -> R.color.text_secondary
        Tone.GOOD -> R.color.good
        Tone.WARN -> R.color.warn
        Tone.BAD -> R.color.bad
        Tone.ACCENT -> R.color.accent
    }

    private fun spans(segs: List<Seg>): CharSequence {
        val sb = SpannableStringBuilder()
        for (g in segs) {
            val st = sb.length
            sb.append(g.text)
            val end = st + g.text.trimEnd().length
            sb.setSpan(ForegroundColorSpan(color(toneColor(g.tone))), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (g.bold) sb.setSpan(StyleSpan(Typeface.BOLD), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (g.underline) sb.setSpan(UnderlineSpan(), st, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    /** Wynik ze wspólnej oceny → widok wyników na telefonie. */
    private fun toOut(v: VResult): Out = Out(v.ex).also { o ->
        o.headline = v.headline
        o.headlineColor = toneColor(v.headlineTone)
        v.cards.forEach { o.card(it.label, it.value, it.comment, toneColor(it.tone)) }
        o.colored = v.colored?.let { spans(it) }
        o.chart = v.chart
        o.chartTitle = v.chartTitle
        o.chartUnit = v.chartUnit
        o.values = v.values
        o.detail = v.detail
    }

    private fun words(h: VoskEngine.Hypothesis) = VoiceExerciseAnalyzer.words(h)
    private fun speechCards(o: Out, m: SpeechMetrics.Result) {
        val v = VResult(o.ex)
        VoiceExerciseAnalyzer.speechCards(v, m)
        v.cards.forEach { o.card(it.label, it.value, it.comment, toneColor(it.tone)) }
    }
    private fun coloredText(checks: List<SentenceMatcher.WordCheck>) = spans(VoiceExerciseAnalyzer.coloredText(checks))
    private fun slowa(n: Int) = VoiceExerciseAnalyzer.slowa(n)
    private fun tremorLabel(level: Int) = VoiceExerciseAnalyzer.tremorLabel(level)

    // ------------------------------------------------------- mówienie w rytm

    private fun startRhythm() {
        if (!hasMic()) return
        val beatMs = (1000 / rhythmRate).toLong()
        val countIn = 3
        val total = rhythmSyllables.size
        val maxMs = ((countIn + total + 4) * beatMs + 3000).toInt()
        // dźwięk metronomu trafia do mikrofonu – wibracja i samo światło nie
        if (!record(600_000, maxMs, maxMs, false) { onRhythmRecorded(it, free = false) }) return
        state = State.COUNTIN
        mainButton.text = "■ Stop"
        var beat = 0
        val my = token
        val runnable = object : Runnable {
            override fun run() {
                if (my != token || (state != State.COUNTIN && state != State.RECORDING)) return
                if (beat < countIn) {
                    cue(false)
                    bigNumber.text = "${countIn - beat}"
                    setStatus("Przygotuj się…", R.color.text_secondary)
                } else {
                    state = State.RECORDING
                    val i = beat - countIn
                    bigNumber.text = ""
                    setStatus("🎤 Jedna sylaba na uderzenie", R.color.accent)
                    if (i < total) { cue(i == rhythmStressIdx); prompt.text = rhythmPrompt(i) }
                    else if (i >= total + 1) { prompt.text = rhythmPrompt(total); recorder?.stop(); return }
                }
                beat++
                handler.postDelayed(this, beatMs)
            }
        }
        handler.post(runnable)
    }

    /** Wygaszanie podpowiedzi: to samo zdanie bez rytmu, użytkownik sam włącza i kończy nagranie. */
    private fun offerFree() {
        showExercise()
        rhythmFree = true
        prompt.text = rhythmPrompt(-1)
        setStatus("Teraz to samo zdanie bez podpowiedzi. Postaraj się mówić w tym samym spokojnym tempie.", R.color.text)
        mainButton.text = "🎤 Start bez rytmu"
    }

    private fun startRhythmFree() {
        if (!record(1_500, 25_000, 10_000, false) { onRhythmRecorded(it, free = true) }) return
        state = State.RECORDING
        mainButton.text = "■ Stop"
        setStatus("🎤 Czytaj spokojnie, bez rytmu…", R.color.accent)
    }

    private fun onRhythmRecorded(r: VoiceRecorder.Result, free: Boolean) {
        bigNumber.text = ""
        if (recordError(r)) return
        if (!r.speechDetected) {
            state = State.READY; mainButton.text = if (free) "🎤 Start bez rytmu" else "▶ Start"
            setStatus("Nie usłyszałem głosu – spróbuj jeszcze raz, trochę głośniej.", R.color.warn)
            return
        }
        state = State.ANALYZING
        mainButton.isEnabled = false
        setStatus("⏳ Analizuję…", R.color.text_secondary)
        val sentence = rhythmSentence
        val target = rhythmRate
        val sylCount = rhythmSyllables.size
        val cued = lastCuedRate
        val my = token
        worker.execute {
            val wav = File(cacheDir, "cwiczenie.wav")
            runCatching { wav.writeBytes(RecordingStore.wav(r.pcm)) }
            var measured: Double? = null
            val out = try {
                val grammar = (SentenceMatcher.tokens(sentence).map { WordMatcher.normalize(it) } + ExerciseLists.DEFAULT_WORDS +
                    ExerciseLists.load(this, ExerciseLists.MODE_SENTENCES).flatMap { s -> SentenceMatcher.tokens(s).map { WordMatcher.normalize(it) } })
                    .filter { it.isNotEmpty() }.distinct()
                val hyp = VoskEngine.recognize(r.pcm, grammar)
                val ev = SentenceMatcher.evaluate(sentence, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val starts = hyp.starts.filterNotNull()
                val ends = hyp.ends.filterNotNull()
                val o = Out(Exercise.RHYTHM)
                o.colored = coloredText(ev.words)
                val acc = (ev.score * 100).roundToInt()
                if (starts.isNotEmpty() && ends.isNotEmpty() && ends.last() > starts.first()) {
                    val rate = sylCount / (ends.last() - starts.first())
                    measured = rate
                    if (!free) {
                        val dev = 100 * abs(rate - target) / target
                        o.headline = if (dev <= 15) "✅ Tempo zgodne z rytmem" else if (rate > target) "Trochę szybciej niż rytm" else "Trochę wolniej niż rytm"
                        o.headlineColor = if (dev <= 15) R.color.good else R.color.warn
                        o.card("Twoje tempo", "%.1f syl/s (rytm: %.1f)".format(rate, target),
                            "Odchylenie: ${dev.roundToInt()}%. " + if (dev <= 15) "Dobrze trzymasz rytm." else "Spokojnie – wsłuchaj się w uderzenia i dopasuj do nich.",
                            if (dev <= 15) R.color.good else R.color.warn)
                        o.values = mapOf("deviation" to dev, "accuracy" to acc.toDouble())
                        o.offerFade = true
                    } else {
                        val base = cued ?: target
                        val change = 100 * (rate - base) / base
                        o.headline = when {
                            abs(change) <= 15 -> "✅ Tempo utrzymane bez podpowiedzi"
                            change > 0 -> "Bez rytmu mowa przyspieszyła"
                            else -> "Bez rytmu mówiłeś wolniej"
                        }
                        o.headlineColor = if (abs(change) <= 15) R.color.good else R.color.warn
                        o.card("Z rytmem → bez rytmu", "%.1f → %.1f syl/s".format(base, rate),
                            when {
                                abs(change) <= 15 -> "Świetnie – rytm został „w głowie”. Możesz spróbować szybszego tempa."
                                change > 0 -> "Przyspieszenie o ${change.roundToInt()}%. Nic nie szkodzi – poćwicz jeszcze raz z rytmem, potem znów bez."
                                else -> "Zwolnienie o ${(-change).roundToInt()}%. Spokojne tempo jest w porządku."
                            }, if (abs(change) <= 15) R.color.good else R.color.warn)
                        o.values = mapOf("accuracy" to acc.toDouble(), "freeRate" to rate, "fadeChange" to change)
                    }
                } else {
                    o.headline = "Nie udało się zmierzyć tempa – spróbujmy jeszcze raz"
                    o.headlineColor = R.color.warn
                    o.values = mapOf("accuracy" to acc.toDouble())
                }
                o.card("Wyraźne słowa", "$acc%", if (acc >= 85) "Wyraźnie." else "Kilka słów warto powtórzyć – są podkreślone.",
                    if (acc >= 85) R.color.good else R.color.warn)
                o.detail = (if (free) "bez rytmu: " else "%.1f syl/s: ".format(target)) + sentence
                o
            } catch (t: Throwable) { null }
            handler.post {
                if (my != token) return@post
                lastWav = wav
                if (!free) lastCuedRate = measured
                rhythmFree = false
                if (out == null) { state = State.READY; mainButton.isEnabled = true; setStatus("Nie udało się przeanalizować – spróbujmy jeszcze raz.", R.color.warn) }
                else showResult(out)
            }
        }
    }

    // ------------------------------------------------------------------ scenki

    private fun startScene() {
        if (!hasMic()) return
        stopEverything()
        state = State.SCENE
        turn = 0
        turnRetried = false
        sceneRaw.clear()
        sceneWords.clear()
        dialog.clear()
        prompt.textSize = 19f
        prompt.gravity = android.view.Gravity.START
        mainButton.text = "■ Skończyłem"
        mainButton.isEnabled = false
        sceneTurn()
    }

    private fun appendDialog(who: String, text: String, colorRes: Int) {
        if (dialog.isNotEmpty()) dialog.append("\n\n")
        val s = dialog.length
        dialog.append(who).append(" ")
        dialog.setSpan(StyleSpan(Typeface.BOLD), s, dialog.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val t = dialog.length
        dialog.append(text)
        dialog.setSpan(ForegroundColorSpan(color(colorRes)), t, dialog.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        prompt.text = SpannableStringBuilder(dialog)
        (prompt.parent as? android.widget.ScrollView)?.post { (prompt.parent as android.widget.ScrollView).fullScroll(View.FOCUS_DOWN) }
    }

    private fun sceneTurn() {
        if (state != State.SCENE) return
        if (turn >= scene.lines.size) { finishScene(); return }
        val (line, hint) = scene.lines[turn]
        appendDialog("🗨", line, R.color.accent)
        setStatus("🔊 Słuchaj…  (podpowiedź: $hint)", R.color.text_secondary)
        mainButton.isEnabled = false
        if (ttsReady) speak(line, UTT_SCENE) else handler.postDelayed({ startSceneRecording() }, 1500)
    }

    private fun startSceneRecording() {
        if (state != State.SCENE) return
        val hint = scene.lines.getOrNull(turn)?.second ?: ""
        if (!record(2_500, 40_000, 10_000, false) { onSceneRecorded(it) }) return
        mainButton.isEnabled = true
        setStatus("🎤 Twoja kolej – $hint", R.color.accent)
        tick()
    }

    private fun onSceneRecorded(r: VoiceRecorder.Result) {
        bigNumber.text = ""
        if (recordError(r)) { state = State.READY; return }
        mainButton.isEnabled = false
        if (!r.speechDetected) {
            if (!turnRetried) {
                turnRetried = true
                setStatus("Nie usłyszałem odpowiedzi – powtórzę pytanie.", R.color.warn)
                handler.postDelayed({ if (state == State.SCENE && ttsReady) speak(scene.lines[turn].first, UTT_SCENE) else startSceneRecording() }, 1200)
            } else {
                turnRetried = false
                turn++
                handler.postDelayed({ sceneTurn() }, 800)
            }
            return
        }
        turnRetried = false
        setStatus("⏳ …", R.color.text_secondary)
        val my = token
        worker.execute {
            val hyp = runCatching { VoskEngine.recognizeFree(r.pcm) }.getOrNull()
            val raw = SpeechMetrics.rawFromNormalized(r.pcm, r.gain)
            handler.post {
                if (my != token || state != State.SCENE) return@post
                sceneRaw.add(raw)
                sceneWords.add(hyp?.let { words(it) } ?: emptyList())
                appendDialog("🙂", hyp?.text?.replace("[unk]", "…")?.ifEmpty { "(niezrozumiałe)" } ?: "(niezrozumiałe)", R.color.text)
                turn++
                handler.postDelayed({ sceneTurn() }, 600)
            }
        }
    }

    private fun finishScene() {
        state = State.ANALYZING
        setStatus("⏳ Analizuję rozmowę…", R.color.text_secondary)
        val raws = ArrayList(sceneRaw)
        val ws = ArrayList(sceneWords)
        val transcript = SpannableStringBuilder(dialog)
        val title = scene.title
        val my = token
        worker.execute {
            // łączymy odpowiedzi w jedno nagranie (z 0,5 s ciszy między nimi)
            val gap = ShortArray(8000)
            val total = raws.sumOf { it.size + gap.size }
            val all = ShortArray(total)
            val words = ArrayList<SpeechMetrics.Word>()
            var pos = 0
            for ((k, raw) in raws.withIndex()) {
                val off = pos / 16000.0
                System.arraycopy(raw, 0, all, pos, raw.size)
                ws[k].forEach { w -> words.add(w.copy(start = w.start + off, end = w.end + off)) }
                pos += raw.size + gap.size
            }
            val wav = File(cacheDir, "cwiczenie.wav")
            runCatching {
                val bytes = ByteArray(all.size * 2)
                for (i in all.indices) { bytes[2 * i] = (all[i].toInt() and 0xFF).toByte(); bytes[2 * i + 1] = ((all[i].toInt() shr 8) and 0xFF).toByte() }
                wav.writeBytes(RecordingStore.wav(bytes))
            }
            val o = Out(Exercise.SCENE)
            if (words.isEmpty()) {
                o.headline = "Nie rozpoznałem odpowiedzi"
                o.headlineColor = R.color.bad
            } else {
                val m = SpeechMetrics.compute(all, words)
                o.headline = "Scenka „$title” – ${m.wordCount} słów"
                speechCards(o, m)
                o.values = ExerciseRegistry.speechValues(m)
            }
            o.colored = transcript
            o.detail = title
            handler.post {
                if (my != token) return@post
                lastWav = wav
                showResult(o)
            }
        }
    }

    // ------------------------------------------------------------------ wyniki

    private fun showResult(o: Out) {
        state = State.RESULT
        exercisePanel.visibility = View.GONE
        resultPanel.visibility = View.VISIBLE
        result.removeAllViews()
        if (o.values.isNotEmpty()) runCatching { SpontaneousHistory.appendGeneric(this, o.ex.name, o.values, o.detail) }

        fun text(t: CharSequence, size: Float, c: Int = R.color.text, bold: Boolean = false, top: Int = 0) =
            TextView(this).apply {
                text = t; textSize = size; setTextColor(color(c))
                if (bold) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(top), 0, dp(4))
                result.addView(this)
            }
        text("${o.ex.icon}  ${o.ex.title}", 21f, R.color.accent, bold = true)
        text(o.headline, 24f, o.headlineColor, bold = true, top = 8)

        for ((label, value, cm) in o.cards) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundResource(R.drawable.bg_card)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            card.addView(TextView(this).apply {
                text = "$label:  $value"; textSize = 18f
                setTypeface(typeface, Typeface.BOLD); setTextColor(color(cm.second))
            })
            if (cm.first.isNotEmpty()) card.addView(TextView(this).apply {
                text = cm.first; textSize = 15f; setTextColor(color(R.color.text))
            })
            result.addView(card)
        }
        o.chart?.takeIf { it.size >= 2 }?.let { seg ->
            text(o.chartTitle, 16f, bold = true, top = 12)
            result.addView(ChartView(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190))
                setData(seg, listOf("początek", "koniec"), o.chartUnit)
            })
        }
        o.colored?.let {
            text(when (o.ex) {
                Exercise.SCENE -> "Rozmowa:"
                Exercise.BREATH_WORDS, Exercise.GROWING -> "Przeczytane słowa (zielone), niewyraźne (pomarańczowe):"
                Exercise.SOFT_ONSET -> "Start głosu w kolejnych słowach (zielone – miękko, czerwone – twardo):"
                else -> "Tekst (zielone – dobrze, podkreślone – niewyraźne):"
            }, 16f, bold = true, top = 12)
            text(it, 18f)
        }
        if (o.offerFade && lastCuedRate != null) {
            result.addView(Button(this, null, 0, R.style.PrimaryButton).apply {
                text = "🎯  Teraz to samo zdanie bez rytmu"
                textSize = 17f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(12) }
                setOnClickListener { offerFree() }
            })
            text("Wygaszanie podpowiedzi: sprawdzimy, czy spokojne tempo zostanie bez metronomu.", 14f, R.color.text_secondary)
        }
        val best = bestText()
        if (best != null) text(best, 15f, R.color.text_secondary, top = 10)
        findViewById<Button>(R.id.vPlayButton).isEnabled = lastWav?.exists() == true
    }

    // ------------------------------------------------------------------ różne

    private fun playLast() {
        val f = lastWav ?: return
        stopPlayer()
        try {
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { stopPlayer() }
                prepare(); start()
            }
        } catch (e: Exception) { stopPlayer() }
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
        stopNoise()
        stopAccel()
        pacingBoard?.enabledTaps = false
        if (ttsReady) tts.stop()
        stopPlayer()
        if (::bigNumber.isInitialized) bigNumber.text = ""
        if (::mainButton.isInitialized) mainButton.isEnabled = true
    }

    override fun onPause() {
        super.onPause()
        if (state == State.RECORDING || state == State.COUNTIN || state == State.SCENE) {
            showExercise()
            setStatus("Przerwano – naciśnij Start, aby zacząć od nowa.", R.color.text_secondary)
        } else if (ttsReady) tts.stop()
    }

    override fun onDestroy() {
        stopEverything()
        worker.shutdown()
        tts.shutdown()
        tone?.release()
        super.onDestroy()
    }
}
