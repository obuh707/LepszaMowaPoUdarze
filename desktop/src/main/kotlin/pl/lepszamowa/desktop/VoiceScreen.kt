package pl.lepszamowa.desktop

import pl.treningwymowy.app.ExerciseLists
import pl.treningwymowy.app.SentenceMatcher
import pl.treningwymowy.app.SpontaneousHistory
import pl.treningwymowy.app.Tone
import pl.treningwymowy.app.VResult
import pl.treningwymowy.app.VoiceAnalysis
import pl.treningwymowy.app.VoiceContent
import pl.treningwymowy.app.VoiceContent.Exercise
import pl.treningwymowy.app.VoiceExerciseAnalyzer
import pl.treningwymowy.app.VoskEngine
import pl.treningwymowy.app.WordMatcher
import pl.treningwymowy.app.WordSets
import java.awt.BasicStroke
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.AbstractAction
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JSlider
import javax.swing.KeyStroke
import javax.swing.SwingConstants
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ćwiczenia i pomiary głosu – ocena wspólna z telefonem (VoiceExerciseAnalyzer). */
/** [start] – od razu otwórz to ćwiczenie (np. czytanie z ekranu „Rozmowa i porady”). */
class VoiceScreen(private val win: MainWindow, start: Exercise? = null) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    /** Na komputerze bez: scenek (na razie tylko telefon) i mówienia w ruchu (czujnik ruchu w telefonie). */
    private val available = Exercise.values().filter { it != Exercise.SCENE && it != Exercise.WALK }

    private val prefs = App.getSharedPreferences("voice", 0)
    private val body = JPanel(BorderLayout()).apply { background = Palette.bg }
    private var ex = Exercise.VOWEL
    private var inExercise = false
    private var recorder: Recorder? = null
    private var token = 0
    private var recording = false
    private var speechStart = 0L
    private var lastRaw: ShortArray? = null

    private var zone = prefs.getFloat("zone", -26f).toDouble()
    private var reading = VoiceContent.READING_TEXTS.first()
    private var intonation = VoiceContent.intonationItems().first()
    private var ddkVariant = prefs.getString("ddk", "pa-ta-ka") ?: "pa-ta-ka"
    private var glideMode = prefs.getString("glide", "a") ?: "a"
    private var glideSound = if (glideMode == VoiceContent.GLIDE_RANDOM) VoiceContent.GLIDE_SOUNDS.random() else VoiceContent.glideSound(glideMode)
    private var logoPattern = VoiceContent.LogoPattern.CV
    private var logo = "pa  po  pe  pu  pi  py" to 6
    private var emoSentence = VoiceContent.EMOTION_SENTENCES.first()
    private var meaning = VoiceContent.MEANING_PAIRS.random()
    private var growing = VoiceContent.GROWING_SENTENCES.random()
    private var loudWord = VoiceContent.LOUD_STEP_WORDS.random()
    private var pitchVowel = VoiceContent.PITCH_STEP_VOWELS.random()
    private var tempoUp = false
    private var emoList = VoiceContent.EMOTIONS.take(3)
    private val emoTakes = ArrayList<ShortArray>()
    private var noiseType = prefs.getString("noiseType", "cafe") ?: "cafe"
    private var noiseLevel = prefs.getFloat("noiseLevel", VoiceContent.NOISE_DEFAULT.toFloat()).toDouble()
        .takeIf { lv -> VoiceContent.NOISE_LEVELS.any { abs(it.second - lv) < 0.005 } } ?: VoiceContent.NOISE_DEFAULT
    private val liveDb = ArrayList<Double>()
    private var noiseFloor: Double? = null
    private var melodicPhrase = VoiceContent.MELODIC_PHRASES.first()
    private var melodic = VoiceContent.melodicPattern(melodicPhrase)
    private var pacingSentence = ""
    private val pacingTaps = ArrayList<Long>()
    private var rhythmSentence = ""
    private var rhythmSyl: List<Pair<String, Boolean>> = emptyList()
    private var rhythmRate = prefs.getFloat("rhythm", 2.5f).toDouble()
    private var rhythmFree = false
    private var lastCuedRate: Double? = null
    // czytanie z „/” i „dużo · głośno · krótko”, szeregi, pół wdechu, pchanie, miękki start
    private var breathMarksOn = prefs.getBoolean("breathMarks", false)
    private var clearSpeechOn = prefs.getBoolean("clearSpeech", false)
    private var readingGroups: List<String> = emptyList()
    private var series = VoiceContent.series(prefs.getString("series", "days") ?: "days")
    private var halfIdx = prefs.getInt("halfIdx", 0).coerceIn(0, VoiceContent.HALF_BREATH_PHRASES.size - 1)
    private var softIdx = 0
    private var stSetKey = prefs.getString("stSet", "six") ?: "six"
    private var stTempo = runCatching { VoiceContent.StaccatoTempo.valueOf(prefs.getString("stTempo", "CALM") ?: "CALM") }
        .getOrDefault(VoiceContent.StaccatoTempo.CALM)
    private var stStep = 0
    private var exhaleSound = (prefs.getString("exhaleSound", "f") ?: "f").takeIf { it in VoiceContent.EXHALE_SOUNDS } ?: "f"
    private var puffSound = (prefs.getString("puffSound", "f") ?: "f").takeIf { it in VoiceContent.PUFF_SOUNDS } ?: "f"
    private var stRow: List<String> = VoiceContent.staccatoRow(VoiceContent.vowelRowSet(stSetKey), 0)
    private var myName = prefs.getString("myName", "") ?: ""
    private var concGrid = VoiceContent.concentrationGrid()
    private var concQs = VoiceContent.concentrationQuestions()
    private val concShown = ArrayList<VoiceContent.ConcQuestion>()
    private var emoV = VoiceContent.EMO_VOWELS.random()
    private val pushTakes = ArrayList<ShortArray>()
    private var guiding = false

    private val prompt = WrapLabel(" ").apply { font = Fonts.bold(32); foreground = Palette.text; alignmentX = Component.LEFT_ALIGNMENT }
    private val bigNumber = JLabel(" ").apply { font = Fonts.bold(30); foreground = Palette.accent; alignmentX = Component.LEFT_ALIGNMENT }
    private val status = wrapLabel(" ", 17, Palette.textSecondary)
    private val meter = LiveMeter()
    private val mainBtn = RoundButton("●  Start", primary = true, size = 19)
    private val sampleBtn = RoundButton("▶  Wzór")
    private val playBtn = RoundButton("▶  Odsłuchaj nagranie")
    private val results = Compact(java.awt.FlowLayout()).apply { layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS); isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
    private val options = row()
    private val board = PacingBoard()
    private val clickSound = JCheckBox("dźwięk (najlepiej w słuchawkach)").apply { font = Fonts.plain(15); isOpaque = false; isSelected = prefs.getBoolean("rhythmSound", false) }

    init {
        background = Palette.bg
        add(header("Ćwiczenia głosu") { if (inExercise) showMenu() else win.showHome() }, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
        mainBtn.addActionListener { onMain() }
        sampleBtn.addActionListener { playSample() }
        playBtn.addActionListener { lastRaw?.let { Sound.play(it) } }
        clickSound.addActionListener { prefs.edit().putBoolean("rhythmSound", clickSound.isSelected).apply() }
        board.onTap = { k -> pacingTaps.add(System.currentTimeMillis()); if (k >= board.count) later(900) { recorder?.stop() } }
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "tap")
        actionMap.put("tap", object : AbstractAction() { override fun actionPerformed(e: java.awt.event.ActionEvent?) { if (ex == Exercise.PACING) board.tap() } })
        showMenu()
        if (start != null) open(start)
    }

    // ------------------------------------------------------------ menu

    private fun showMenu() {
        stopAll()
        inExercise = false
        body.removeAll()
        val col = column()
        val sections = available.map { it.section }.distinct()
        sections.forEachIndexed { i, section ->
            val hue = Hues.ALL[(i + 2) % Hues.ALL.size]
            if (i > 0) col.add(gap(18))
            col.add(sectionHeader(VoiceContent.SECTIONS[section] ?: "", "", hue))
            col.add(TileGrid(minTile = 290, maxCols = 4, tileHeight = 118).apply {
                for (e in available.filter { it.section == section })
                    add(Tile(e.icon, plain(e.title), desktopText(e.instruction), hue, big = false) { open(e) })
            })
        }
        col.add(gap(14))
        col.add(wrapLabel("Pomiary z mikrofonu komputera są orientacyjne. Najlepiej używać zawsze tego samego mikrofonu " +
            "(np. słuchawek z mikrofonem) i ćwiczyć w cichym pomieszczeniu – wtedy wyniki można porównywać. " +
            "Scenki i mówienie w ruchu są w aplikacji na telefonie.", 14, Palette.textSecondary, width = 720))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    private val needsModel = setOf(Exercise.COUNT, Exercise.RHYTHM, Exercise.LONG_READ, Exercise.BREATH_WORDS, Exercise.GROWING,
        Exercise.PACING, Exercise.FATIGUE, Exercise.TWISTERS, Exercise.SERIES, Exercise.HALF_BREATH, Exercise.CONCENTRATION)

    /** „Przedstaw się samogłoskami” – imię i nazwisko zapisywane w ustawieniach. */
    private fun askName() {
        val r = javax.swing.JOptionPane.showInputDialog(this, "Twoje imię i nazwisko:", myName) ?: return
        myName = r.trim()
        prefs.edit().putString("myName", myName).apply()
        showExercise()
    }

    private fun open(e: Exercise) {
        if (e in needsModel && !ModelState.ready) {
            javax.swing.JOptionPane.showMessageDialog(this, ModelState.message.ifEmpty { "Rozpoznawanie mowy jeszcze się przygotowuje – chwilę." }); return
        }
        if (e == Exercise.TWISTERS) {
            win.open(WordsScreen(win, preset = "Łamańce językowe" to VoiceContent.TONGUE_TWISTERS, historyKey = "TWISTERS")); return
        }
        if ((e == Exercise.PUSH || e == Exercise.SOFT_ONSET) && !VoiceTypeDesktop.check(this, e)) return
        ex = e
        inExercise = true
        newContent()
        showExercise()
        if (e == Exercise.NAME_VOWELS && myName.isBlank()) askName()
    }

    private fun newContent() {
        when (ex) {
            Exercise.ZONE, Exercise.LONG_READ, Exercise.NOISE -> reading = VoiceContent.READING_TEXTS.filter { it != reading }.random()
            Exercise.INTONATION -> intonation = VoiceContent.intonationItems().filter { it.text != intonation.text }.random()
            Exercise.MEANING -> meaning = VoiceContent.MEANING_PAIRS.filter { it != meaning }.random()
            Exercise.GROWING -> growing = VoiceContent.GROWING_SENTENCES.filter { it != growing }.random()
            Exercise.LOUD_STEPS -> loudWord = VoiceContent.LOUD_STEP_WORDS.filter { it != loudWord }.random()
            Exercise.PITCH_STEPS -> pitchVowel = VoiceContent.PITCH_STEP_VOWELS.filter { it != pitchVowel }.random()
            Exercise.TEMPO_CHANGE -> tempoUp = !tempoUp
            Exercise.PUSH -> pushTakes.clear()
            Exercise.STACCATO -> { if (lastRaw != null) stStep++; stRow = VoiceContent.staccatoRow(VoiceContent.vowelRowSet(stSetKey), stStep) }
            Exercise.CONCENTRATION -> { concGrid = VoiceContent.concentrationGrid(); concQs = VoiceContent.concentrationQuestions() }
            Exercise.EMO_VOWEL -> emoV = VoiceContent.EMO_VOWELS.filter { it != emoV }.random()
            Exercise.LOGOTOMY -> logo = VoiceContent.logotomy(logoPattern)
            Exercise.EMOTION -> {
                emoSentence = VoiceContent.EMOTION_SENTENCES.filter { it != emoSentence }.random()
                emoList = VoiceContent.EMOTIONS.shuffled().take(3); emoTakes.clear()
            }
            Exercise.GLIDE -> if (glideMode == VoiceContent.GLIDE_RANDOM)
                glideSound = VoiceContent.GLIDE_SOUNDS.filter { it != glideSound }.random()
            Exercise.MELODIC -> {
                melodicPhrase = VoiceContent.MELODIC_PHRASES.filter { it != melodicPhrase }.random()
                melodic = VoiceContent.melodicPattern(melodicPhrase)
            }
            Exercise.PACING -> pacingSentence = (WordSets.SETS.flatMap { it.sentences } + ExerciseLists.DEFAULT_SENTENCES)
                .filter { it != pacingSentence && SentenceMatcher.tokens(it).size in 4..9 }.random()
            Exercise.RHYTHM -> {
                rhythmSentence = (ExerciseLists.load(App, ExerciseLists.MODE_SENTENCES) + WordSets.SETS.flatMap { it.sentences })
                    .filter { it != rhythmSentence && SentenceMatcher.tokens(it).size <= 8 }.random()
                rhythmSyl = SentenceMatcher.tokens(rhythmSentence).flatMap { w ->
                    val s = VoiceAnalysis.syllabify(w); s.mapIndexed { i, syl -> syl to (i == s.size - 1) }
                }
                rhythmFree = false; lastCuedRate = null
            }
            else -> {}
        }
    }

    private fun showExercise() {
        stopAll()
        if (ex == Exercise.EMOTION) emoTakes.clear()
        if (ex == Exercise.PUSH) pushTakes.clear()
        readingGroups = if (ex == Exercise.LONG_READ && (breathMarksOn || clearSpeechOn))
            VoiceContent.breathGroups(reading.second, if (clearSpeechOn) 5 else 6) else emptyList()
        body.removeAll()
        val col = column()
        col.add(wrapLabel(plain(ex.title), 24, Palette.accent, bold = true))
        col.add(gap(4))
        col.add(wrapLabel(desktopText(if (ex == Exercise.GLIDE) glideSound.instruction else ex.instruction), 16, width = 760))
        col.add(gap(6))
        buildOptions()
        col.add(options)
        col.add(gap(10))
        updatePrompt(-1)
        col.add(prompt)
        if (ex == Exercise.PACING) {
            board.count = SentenceMatcher.tokens(pacingSentence).size
            board.enabledTaps = false
            board.preferredSize = Dimension(760, if (board.count > 6) 150 else 90)
            board.maximumSize = Dimension(Int.MAX_VALUE, board.preferredSize.height)
            col.add(gap(8)); col.add(board)
        }
        col.add(gap(6))
        col.add(bigNumber)
        meter.reset()
        meter.showPitch = ex in setOf(Exercise.VOWEL, Exercise.GLIDE, Exercise.INTONATION, Exercise.EMOTION, Exercise.TREMOR, Exercise.MELODIC,
            Exercise.SINGSONG, Exercise.MEANING, Exercise.PITCH_STEPS)
        meter.zoneDb = if (ex == Exercise.ZONE || ex == Exercise.NOISE) zone else null
        val mh = if (meter.showPitch) 140 else 46
        meter.preferredSize = Dimension(700, mh); meter.maximumSize = Dimension(Int.MAX_VALUE, mh); meter.alignmentX = Component.LEFT_ALIGNMENT
        col.add(meter)
        col.add(gap(6))
        col.add(status)
        col.add(gap(10))
        playBtn.isEnabled = false
        mainBtn.isEnabled = true
        mainBtn.text = startLabel()
        val btns = arrayListOf<Component>(mainBtn)
        if (ex in setOf(Exercise.INTONATION, Exercise.RHYTHM, Exercise.LOGOTOMY, Exercise.EMOTION, Exercise.MELODIC, Exercise.PACING,
                Exercise.SERIES, Exercise.HALF_BREATH, Exercise.SOFT_ONSET)) btns += sampleBtn
        btns += playBtn
        btns += RoundButton("Inne").apply { addActionListener { if (!recording) { newContent(); showExercise() } } }
        btns += RoundButton("‹  Lista ćwiczeń").apply { addActionListener { showMenu() } }
        col.add(row(*btns.toTypedArray()))
        col.add(gap(14))
        results.removeAll()
        col.add(results)
        setStatus(bestText() ?: when (ex) {
            Exercise.RHYTHM -> "Najpierw 3 uderzenia na wejście, potem po jednej sylabie na uderzenie (podświetlenie)."
            Exercise.MELODIC -> "Posłuchaj wzoru. Po starcie: 3 sygnały na wejście, potem jedna sylaba na podświetlenie."
            Exercise.PACING -> "Naciśnij Start, potem czytaj – przy każdym słowie kliknij kolejne pole (albo naciśnij spację)."
            Exercise.NOISE -> "Zacznij od cichego szumu i podnoś poziom, gdy będzie łatwo."
            Exercise.LONG_READ -> when {
                clearSpeechOn -> VoiceContent.CLEAR_SPEECH_RULES.joinToString("\n") { "${it.first} – ${it.second}" }
                breathMarksOn -> "Czytaj grupę do „/” jednym ciągiem, przy „/” krótka pauza i oddech."
                else -> "Naciśnij Start, gdy będziesz gotowy."
            }
            Exercise.HALF_BREATH -> "Po naciśnięciu Start poprowadzę pełny oddech, potem pół wdechu i zdanie."
            Exercise.SOFT_ONSET -> "Słowo – przerwa – słowo… Pomyśl ciche „h” przed każdym słowem."
            Exercise.STACCATO -> VoiceContent.vowelRowSet(stSetKey).how.ifBlank { "Wdech, rząd osobno, krótka pauza, ten sam rząd płynnie." } +
                " Tempo części osobnej: ${stTempo.how}."
            Exercise.NAME_VOWELS -> "Każdą samogłoskę wydłuż, między nimi krótka przerwa."
            Exercise.CONCENTRATION -> "Czytaj rzędami. Gdy na dole pojawi się pytanie – odpowiedz i wróć do samogłosek."
            Exercise.EMO_VOWEL -> "Jak: ${VoiceContent.EMO_HOW[emoV.emotion]}."
            Exercise.PUSH -> "Trzy nagrania „aaa” po ok. 3 s – nagrywanie zatrzyma się samo."
            else -> "Naciśnij Start, gdy będziesz gotowy."
        })
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    private fun startLabel() = when {
        ex == Exercise.EMOTION -> "●  Nagraj: ${emoList[emoTakes.size.coerceAtMost(2)].first}"
        ex == Exercise.PUSH -> "●  Próba ${pushTakes.size.coerceAtMost(2) + 1}: ${VoiceContent.PUSH_TAKES[pushTakes.size.coerceAtMost(2)].first}"
        ex == Exercise.HALF_BREATH -> "●  Start: oddech i zdanie"
        ex == Exercise.RHYTHM && rhythmFree -> "●  Start bez rytmu"
        else -> "●  Start"
    }

    private fun chip(label: String, selected: Boolean, onClick: () -> Unit) =
        RoundButton(label, primary = selected, size = 14).apply { addActionListener { onClick() } }

    private fun buildOptions() {
        options.removeAll()
        when (ex) {
            Exercise.ZONE -> {
                options.add(chip("− ciszej", false) { setZone(zone - 2) })
                options.add(JLabel("Strefa: ${zone.roundToInt()} dB").apply { font = Fonts.bold(16); foreground = Palette.accentDark })
                options.add(chip("+ głośniej", false) { setZone(zone + 2) })
            }
            Exercise.DDK -> VoiceContent.DDK_VARIANTS.forEach { v -> options.add(chip(v, v == ddkVariant) {
                ddkVariant = v; prefs.edit().putString("ddk", v).apply(); showExercise() }) }
            Exercise.GLIDE -> {
                VoiceContent.GLIDE_SOUNDS.forEach { g -> options.add(chip(g.label, glideMode == g.key) {
                    glideMode = g.key; glideSound = g; prefs.edit().putString("glide", g.key).apply(); showExercise() }) }
                options.add(chip("losowo", glideMode == VoiceContent.GLIDE_RANDOM) {
                    glideMode = VoiceContent.GLIDE_RANDOM; glideSound = VoiceContent.GLIDE_SOUNDS.random()
                    prefs.edit().putString("glide", glideMode).apply(); showExercise() })
            }
            Exercise.LOGOTOMY -> VoiceContent.LogoPattern.values().forEach { p -> options.add(chip(p.label, p == logoPattern) {
                logoPattern = p; newContent(); showExercise() }) }
            Exercise.NOISE -> {
                VoiceContent.NOISES.forEach { n -> options.add(chip(plain(n.label), n.key == noiseType) {
                    noiseType = n.key; prefs.edit().putString("noiseType", n.key).apply(); buildOptions() }) }
                VoiceContent.NOISE_LEVELS.forEach { (label, lv) -> options.add(chip(label, abs(lv - noiseLevel) < 0.005) {
                    noiseLevel = lv; prefs.edit().putFloat("noiseLevel", lv.toFloat()).apply(); buildOptions() }) }
                options.add(chip("▶ posłuchaj szumu", false) {
                    if (!recording) { Synth.playNoise(noiseType, noiseLevel); later(3000) { if (!recording) Synth.stop() } }
                })
            }
            Exercise.LONG_READ -> {
                options.add(chip(if (breathMarksOn) "/ znaczniki oddechu ✓" else "/ znaczniki oddechu", breathMarksOn) {
                    breathMarksOn = !breathMarksOn
                    if (!breathMarksOn) clearSpeechOn = false
                    prefs.edit().putBoolean("breathMarks", breathMarksOn).putBoolean("clearSpeech", clearSpeechOn).apply(); showExercise()
                })
                options.add(chip(if (clearSpeechOn) "dużo · głośno · krótko ✓" else "dużo · głośno · krótko", clearSpeechOn) {
                    clearSpeechOn = !clearSpeechOn
                    if (clearSpeechOn) breathMarksOn = true
                    prefs.edit().putBoolean("breathMarks", breathMarksOn).putBoolean("clearSpeech", clearSpeechOn).apply(); showExercise()
                })
            }
            Exercise.SERIES -> VoiceContent.SERIES_LIST.forEach { sr -> options.add(chip(sr.label, sr.key == series.key) {
                series = sr; prefs.edit().putString("series", sr.key).apply(); showExercise() }) }
            Exercise.HALF_BREATH -> {
                options.add(chip("‹ krótsze", false) { setHalf(halfIdx - 1); showExercise() })
                options.add(JLabel("Zdanie ${halfIdx + 1} z ${VoiceContent.HALF_BREATH_PHRASES.size}").apply { font = Fonts.bold(16); foreground = Palette.accentDark })
                options.add(chip("dłuższe ›", false) { setHalf(halfIdx + 1); showExercise() })
            }
            Exercise.SOFT_ONSET -> VoiceContent.SOFT_ONSET_SETS.forEachIndexed { i, set ->
                options.add(chip(set.take(2).joinToString(", ") + "…", i == softIdx) { softIdx = i; showExercise() })
            }
            Exercise.EXHALE -> VoiceContent.EXHALE_SOUNDS.forEach { s ->
                options.add(chip(s + if (s in VoiceContent.VOICED_SOUNDS) " (z głosem)" else "", s == exhaleSound) {
                    exhaleSound = s; prefs.edit().putString("exhaleSound", s).apply(); showExercise() }) }
            Exercise.PUFFS -> VoiceContent.PUFF_SOUNDS.forEach { s ->
                options.add(chip(s, s == puffSound) { puffSound = s; prefs.edit().putString("puffSound", s).apply(); showExercise() }) }
            Exercise.STACCATO -> {
                VoiceContent.vowelRowSets().forEach { s -> options.add(chip(s.title, s.key == stSetKey) {
                    stSetKey = s.key; stStep = 0; prefs.edit().putString("stSet", s.key).apply()
                    stRow = VoiceContent.staccatoRow(s, 0); showExercise() }) }
                VoiceContent.StaccatoTempo.values().forEach { t -> options.add(chip("⏱ ${t.label}", t == stTempo) {
                    stTempo = t; prefs.edit().putString("stTempo", t.name).apply(); showExercise() }) }
                options.add(chip("Inny rząd ›", false) { stStep++; stRow = VoiceContent.staccatoRow(VoiceContent.vowelRowSet(stSetKey), stStep); showExercise() })
            }
            Exercise.NAME_VOWELS -> options.add(chip("✏ " + myName.ifBlank { "Wpisz imię" }, true) { askName() })
            Exercise.EMO_VOWEL -> VoiceContent.EMO_VOWELS.forEach { v -> options.add(chip("${v.icon} ${v.emotion}", v == emoV) { emoV = v; showExercise() }) }
            Exercise.PUSH -> options.add(chip("Typ głosu: ${VoiceTypeDesktop.label()}", false) { VoiceTypeDesktop.choose(this) { buildOptions() } })
            Exercise.RHYTHM -> {
                val label = JLabel("Tempo: %.1f syl/s".format(rhythmRate)).apply { font = Fonts.plain(16) }
                val slider = JSlider(15, 40, (rhythmRate * 10).roundToInt().coerceIn(15, 40)).apply {
                    isOpaque = false; preferredSize = Dimension(260, 40)
                    addChangeListener {
                        rhythmRate = value / 10.0; label.text = "Tempo: %.1f syl/s".format(rhythmRate)
                        if (!valueIsAdjusting) prefs.edit().putFloat("rhythm", rhythmRate.toFloat()).apply()
                    }
                }
                options.add(label); options.add(slider); options.add(clickSound)
            }
            else -> {}
        }
        options.revalidate(); options.repaint()
    }

    private fun setZone(v: Double) {
        zone = v.coerceIn(-50.0, -8.0)
        prefs.edit().putFloat("zone", zone.toFloat()).apply()
        meter.zoneDb = zone
        buildOptions()
    }

    private fun setHalf(i: Int) {
        val n = VoiceContent.HALF_BREATH_PHRASES.size
        halfIdx = ((i % n) + n) % n
        prefs.edit().putInt("halfIdx", halfIdx).apply()
    }

    /** Tekst z zaznaczonymi miejscami na oddech „/”. */
    private fun markedHtml(groups: List<String>) = "<html><div>" + groups.joinToString(
        "&nbsp;&nbsp;<b><span style='color:${Palette.hex(Palette.accent)}'>/</span></b>&nbsp;&nbsp; ") { escape(it) } + "</div></html>"

    private fun html(t: String, w: Int = 760) = "<html><div>${escape(t).replace("\n", "<br>")}</div></html>"

    private fun updatePrompt(current: Int) {
        prompt.font = Fonts.bold(32)
        prompt.text = when (ex) {
            Exercise.VOWEL -> "aaaaaa…"
            Exercise.TREMOR -> "aaaaaa…  (ok. 7 s)"
            Exercise.COUNT -> "1, 2, 3, 4, 5…"
            Exercise.SINGSONG -> { prompt.font = Fonts.bold(22); "<html>" + escape("1 · 2 · 3 · 4 · 5   (zwyczajnie)\n1 · 2 · 3 · 4 · 5   (śpiewnie, wysoko i nisko)\n1 · 2 · 3 · 4 · 5   (zwyczajnie)").replace("\n", "<br>") + "</html>" }
            Exercise.MEANING -> "<html>„${escape(meaning.first)}”   …   „${escape(meaning.second)}”<br><span style='font-size:14pt'>pierwsze ${meaning.dim.label}</span></html>"
            Exercise.GLIDE -> { if (glideSound.isGroup) prompt.font = Fonts.bold(26); "<html><div style='text-align:center'>" +
                escape(arrows(glideSound.prompt)).replace("\n", "<br>") + "</div></html>" }
            Exercise.FATIGUE -> "1, 2, 3 … 50"
            Exercise.EXHALE -> VoiceContent.exhalePrompt(exhaleSound)
            Exercise.PUFFS -> VoiceContent.puffPrompt(puffSound)
            Exercise.DDK -> ddkVariant
            Exercise.LOGOTOMY -> logo.first
            Exercise.INTONATION -> "<html><span style='font-size:14pt;color:${Palette.hex(Palette.accent)}'>" +
                (if (intonation.question) "PYTANIE ↑" else "STWIERDZENIE ↓") + "</span><br>${escape(intonation.text)}</html>"
            Exercise.EMOTION -> {
                val k = emoTakes.size.coerceAtMost(2)
                "<html><span style='font-size:14pt;color:${Palette.hex(Palette.accent)}'>Wersja ${k + 1} z 3: " +
                    "${escape(emoList[k].first.uppercase())}</span><br>„${escape(emoSentence)}”</html>"
            }
            Exercise.ZONE, Exercise.LONG_READ, Exercise.NOISE -> { prompt.font = Fonts.plain(20)
                if (readingGroups.isNotEmpty()) markedHtml(readingGroups) else html(reading.second) }
            Exercise.SERIES -> { prompt.font = Fonts.plain(24); markedHtml(VoiceContent.seriesGroups(series)) }
            Exercise.HALF_BREATH -> { prompt.font = Fonts.bold(28); html(VoiceContent.HALF_BREATH_PHRASES[halfIdx]) }
            Exercise.PUSH -> {
                val k = pushTakes.size.coerceAtMost(2)
                val (label, how) = VoiceContent.PUSH_TAKES[k]
                "<html><span style='font-size:14pt;color:${Palette.hex(Palette.accent)}'>Próba ${k + 1} z 3: ${escape(label.uppercase())}</span>" +
                    "<br>aaaaa…<br><span style='font-size:14pt'>${escape(how)}</span></html>"
            }
            Exercise.SOFT_ONSET -> "(h) " + VoiceContent.SOFT_ONSET_SETS[softIdx].joinToString("   ·   ")
            Exercise.NAME_VOWELS -> VoiceContent.nameVowels(myName).let { v ->
                if (v.isEmpty()) html("Wpisz swoje imię i nazwisko (✏)") else html("$myName\n" + v.joinToString(" – ")) }
            Exercise.CONCENTRATION -> html(concGrid.joinToString("\n") { it.joinToString("     ") })
            Exercise.EMO_VOWEL -> html("${emoV.vowel}\n${emoV.icon} ${emoV.emotion}")
            Exercise.BREATH_WORDS -> { prompt.font = Fonts.plain(19); "<html><div>${segsHtml(VoiceExerciseAnalyzer.breathWordsSegs(-1))}</div></html>" }
            Exercise.GROWING -> { prompt.font = Fonts.plain(22); "<html><div>${segsHtml(VoiceExerciseAnalyzer.growingSegs(growing, -1))}</div></html>" }
            Exercise.LOUD_STEPS -> "<html><div style='text-align:center'>„${escape(loudWord)}” × 4<br><span style='font-size:14pt'>${escape(VoiceContent.LOUD_STEP_LABELS.joinToString(" → "))}</span></div></html>"
            Exercise.STACCATO -> "<html><div style='text-align:center'>${stRow.joinToString(" &nbsp;·&nbsp; ")}<br>${stRow.joinToString("") { it + it }}</div></html>"
            Exercise.PITCH_STEPS -> "<html><div style='text-align:center'>${escape(pitchVowel)}: ↗ 1 · 2 · 3 · 4 ↘ 3 · 2 · 1</div></html>"
            Exercise.TEMPO_CHANGE -> "<html><div style='text-align:center'>1 2 3 4 5 6 7 8 9 10<br><span style='font-size:16pt'>" +
                (if (tempoUp) "bardzo wolno → bardzo szybko" else "bardzo szybko → bardzo wolno") + "</span></div></html>"
            Exercise.MELODIC -> "<html>" + melodic.mapIndexed { i, (syl, high) ->
                val c = when { i == current -> Palette.accent; i < current -> Palette.textSecondary; else -> Palette.text }
                val t = (if (high) "↑" else "") + escape(syl)
                "<span style='color:${Palette.hex(c)}'>${if (high) "<b><sup>$t</sup></b>" else t}</span>"
            }.joinToString("&nbsp;&nbsp;") + "</html>"
            Exercise.PACING -> { prompt.font = Fonts.bold(26); html(pacingSentence) }
            Exercise.RHYTHM -> "<html><div>" + rhythmSyl.mapIndexed { i, (syl, end) ->
                val c = when { i == current -> Palette.accent; i < current -> Palette.textSecondary; else -> Palette.text }
                val t = if (i == current) "<u>${escape(syl)}</u>" else escape(syl)
                "<span style='color:${Palette.hex(c)}'>$t</span>" + if (i < rhythmSyl.size - 1) (if (end) "&nbsp;&nbsp; " else "·") else ""
            }.joinToString("") + "</div></html>"
            else -> ""
        }
    }

    private fun setStatus(t: String, c: Color = Palette.textSecondary) { status.foreground = c; status.setHtml(t, 760) }

    private fun bestText(): String? {
        val (key, label, unit) = when (ex) {
            Exercise.VOWEL -> Triple("duration", "Rekord", "s")
            Exercise.COUNT -> Triple("count", "Rekord: doliczono do", "")
            Exercise.GLIDE -> Triple("range", "Rekord", "półtonów")
            Exercise.DDK -> Triple("rate", "Rekord", "sylaby/s")
            Exercise.BREATH_WORDS -> Triple("count", "Rekord: słów na jednym oddechu", "")
            Exercise.GROWING -> Triple("parts", "Rekord: kawałków na jednym oddechu", "")
            Exercise.EXHALE -> Triple("duration", "Rekord wydechu", "s")
            Exercise.PUFFS -> Triple("puffs", "Rekord: wydechów", "")
            else -> return null
        }
        val v = SpontaneousHistory.load(App).filter { it.task == ex.name }.mapNotNull { it.value(key) }
        return if (v.isEmpty()) null else "$label: ${"%.1f".format(v.max()).removeSuffix(",0").removeSuffix(".0")} $unit"
    }

    private fun playSample() {
        if (recording) return
        when (ex) {
            Exercise.INTONATION -> Tts.speak(intonation.text, -2)
            Exercise.RHYTHM -> Tts.speak(rhythmSentence, -4)
            Exercise.LOGOTOMY -> Tts.speak(logo.first.replace("  ", ", "), -4)
            Exercise.EMOTION -> Tts.speak(emoSentence)
            Exercise.PACING -> Tts.speak(pacingSentence, -4)
            Exercise.SERIES -> Tts.speak(series.items.joinToString(", "), -2)
            Exercise.HALF_BREATH -> Tts.speak(VoiceContent.HALF_BREATH_PHRASES[halfIdx], -1)
            Exercise.SOFT_ONSET -> Tts.speak(VoiceContent.SOFT_ONSET_SETS[softIdx].joinToString(". "), -4)
            Exercise.STACCATO -> Tts.speak(stRow.joinToString(". ") + ". " + stRow.joinToString(" "), -4)
            Exercise.NAME_VOWELS -> Tts.speak(VoiceContent.nameVowels(myName).joinToString(". "), -4)
            Exercise.MELODIC -> {
                val base = melodicBaseHz(); val high = base * Math.pow(2.0, 4 / 12.0)
                Synth.playTones(melodic.map { (if (it.second) high else base) to 480 })
            }
            else -> {}
        }
    }

    private fun melodicBaseHz(): Double =
        SpontaneousHistory.load(App).lastOrNull { it.task == "TREMOR" }?.value("pitch")?.coerceIn(85.0, 300.0) ?: 150.0

    // ------------------------------------------------------------ nagrywanie

    private fun onMain() {
        if (guiding) { stopAll(); mainBtn.text = startLabel(); setStatus("Przerwano."); return }
        if (recording) { recorder?.stop(); return }
        when (ex) {
            Exercise.HALF_BREATH -> startHalfBreath()
            Exercise.MELODIC -> startMelodic()
            Exercise.PACING -> startPacing()
            Exercise.RHYTHM -> if (rhythmFree) startRhythmFree() else startRhythm()
            else -> startSimple()
        }
    }

    private fun record(endSilence: Int, maxMs: Int, noSpeech: Int, pitch: Boolean,
                       onFrameDb: ((Double) -> Unit)? = null, onDone: (Recording) -> Unit): Boolean {
        Tts.stop(); Sound.stop()
        val my = ++token
        meter.reset()
        speechStart = 0
        val rec = Recorder(endSilence, maxMs, noSpeech, pitch,
            onFrame = { db, hz -> App.ui { if (my == token) { meter.setLevel(db); if (hz >= 0) meter.addPitch(hz); onFrameDb?.invoke(db) } } },
            onSpeechStart = { App.ui { if (my == token) speechStart = System.currentTimeMillis() } },
            onDone = { r -> App.ui { if (my == token) { recorder = null; recording = false; mainBtn.text = startLabel(); bigNumber.text = " "; onDone(r) } } })
        recorder = rec
        if (!rec.start()) return false
        recording = true
        mainBtn.text = "■  Stop"
        return true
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
            Exercise.DDK -> Triple(1_500, 15_000, false)
            Exercise.LONG_READ -> Triple(5_000, 240_000, false)
            Exercise.BREATH_WORDS -> Triple(1_200, 120_000, false)
            Exercise.EXHALE -> Triple(1_500, 90_000, false)
            Exercise.PUFFS -> Triple(2_500, 20_000, false)
            Exercise.LOGOTOMY -> Triple(1_500, 20_000, false)
            Exercise.EMOTION -> Triple(1_200, 12_000, true)
            Exercise.TREMOR -> Triple(1_000, 15_000, true)
            Exercise.FATIGUE -> Triple(4_000, 120_000, false)
            Exercise.NOISE -> Triple(600_000, 180_000, false)
            Exercise.SERIES -> Triple(1_500, 60_000, false)
            Exercise.HALF_BREATH -> Triple(1_200, 20_000, false)
            Exercise.PUSH -> Triple(700, 15_000, false)
            Exercise.SOFT_ONSET -> Triple(2_500, 40_000, false)
            Exercise.NAME_VOWELS -> Triple(2_000, 30_000, false)
            Exercise.CONCENTRATION -> Triple(6_000, 90_000, false)
            Exercise.EMO_VOWEL -> Triple(900, 8_000, true)
            else -> Triple(1_500, 30_000, false)
        }
        liveDb.clear(); noiseFloor = null
        concShown.clear()
        if (ex == Exercise.NOISE) Synth.playNoise(noiseType, noiseLevel)
        val hook: ((Double) -> Unit)? = if (ex == Exercise.NOISE) { db -> onNoiseFrame(db) } else null
        if (!record(endSilence, maxMs, if (ex == Exercise.NOISE) 30_000 else 10_000, pitch, hook) { onRecorded(it) }) { Synth.stop(); return }
        setStatus(when (ex) {
            Exercise.VOWEL -> "Weź oddech i mów „aaaa”…"
            Exercise.GLIDE -> if (glideSound.isGroup) "W górę: ${glideSound.label}, w dół na odwrót…"
                else "„${glideSound.vowels[0].repeat(3)}” – od najniższego do najwyższego tonu…"
            Exercise.COUNT -> "Weź oddech i licz…"
            Exercise.SINGSONG -> "Do 5 zwyczajnie – przerwa – śpiewnie – przerwa – zwyczajnie…"
            Exercise.MEANING -> "„${meaning.first}” – krótka przerwa – „${meaning.second}”…"
            Exercise.GROWING -> "Weź wdech i czytaj na jednym oddechu jak najdalej…"
            Exercise.LOUD_STEPS -> "„${loudWord}” cztery razy: cicho – półgłosem – zwyczajnie – mocno…"
            Exercise.STACCATO -> "${stRow.joinToString(", ")} osobno… pauza… potem płynnie ${stRow.joinToString("")}"
            Exercise.PITCH_STEPS -> "„$pitchVowel” – 4 stopnie w górę, 3 w dół, krótkie przerwy…"
            Exercise.TEMPO_CHANGE -> "Licz do 10 – " + (if (tempoUp) "od bardzo wolno do bardzo szybko…" else "od bardzo szybko do bardzo wolno…")
            Exercise.DDK -> "Powtarzaj „$ddkVariant” przez 8 sekund…"
            Exercise.ZONE -> "Czytaj – trzymaj pasek w zielonym polu. Stop na końcu."
            Exercise.LONG_READ -> "Czytaj cały tekst – naciśnij Stop na końcu."
            Exercise.BREATH_WORDS -> "Weź wdech i czytaj na jednym oddechu…"
            Exercise.EXHALE -> "Wdech nosem i długie, równe „${exhaleSound.repeat(3)}”…"
            Exercise.PUFFS -> "Krótkie wydechy na „$puffSound” przez 10 sekund…"
            Exercise.LOGOTOMY -> "Czytaj sylaby – każdą osobno, równo…"
            Exercise.EMOTION -> "Powiedz zdanie ${emoList[emoTakes.size].first}…"
            Exercise.TREMOR -> "Spokojne, równe „aaaa”…"
            Exercise.FATIGUE -> "Licz od 1 do 50… Naciśnij Stop po pięćdziesięciu."
            Exercise.NOISE -> "Cisza – mierzę szum tła (2 s)…"
            Exercise.SERIES -> "${series.label}: spokojnie i głośno do końca…"
            Exercise.HALF_BREATH -> "Pół wdechu – i mów zdanie…"
            Exercise.PUSH -> "„aaa” ok. 3 s – ${VoiceContent.PUSH_TAKES[pushTakes.size.coerceAtMost(2)].second}…"
            Exercise.SOFT_ONSET -> "Słowo – przerwa – słowo… miękko, jak z cichym „h”"
            Exercise.NAME_VOWELS -> "${VoiceContent.nameVowels(myName).joinToString(" – ")}…"
            Exercise.CONCENTRATION -> "Czytaj samogłoski rzędami…"
            Exercise.EMO_VOWEL -> "„${emoV.vowel}” – ${emoV.emotion}…"
            else -> "Mów…"
        }, Palette.accent)
        val my = token
        val startAt = System.currentTimeMillis()
        Timer(100) { t ->
            if (my != token || !recording) { (t.source as Timer).stop(); return@Timer }
            val since = if (speechStart > 0) (System.currentTimeMillis() - speechStart) / 1000.0 else 0.0
            if (ex == Exercise.CONCENTRATION) {
                val s = ((System.currentTimeMillis() - startAt) / 1000).toInt()
                val k = VoiceContent.CONC_TIMES.indexOfFirst { s >= it && s < it + VoiceContent.CONC_SHOW_S }
                if (k >= 0 && k < concQs.size) {
                    if (concQs[k] !in concShown) concShown.add(concQs[k])
                    setStatus("🙋 ${concQs[k].text}", Palette.accent)
                } else setStatus("Czytaj samogłoski dalej…", Palette.accent)
            }
            val limit = when (ex) { Exercise.PUFFS -> 10.0; Exercise.DDK -> 8.0; Exercise.TREMOR -> 7.5; Exercise.PUSH -> 3.5; else -> 0.0 }
            bigNumber.text = when {
                limit > 0 -> if (speechStart > 0) "${(limit - since).coerceAtLeast(0.0).roundToInt()} s" else " "
                ex == Exercise.VOWEL || ex == Exercise.EXHALE -> if (speechStart > 0) "%.1f s".format(since) else " "
                ex in setOf(Exercise.ZONE, Exercise.LONG_READ, Exercise.NOISE, Exercise.FATIGUE, Exercise.CONCENTRATION) ->
                    ((System.currentTimeMillis() - startAt) / 1000).toInt().let { "%d:%02d".format(it / 60, it % 60) }
                else -> " "
            }
            if (limit > 0 && speechStart > 0 && since >= limit) recorder?.stop()
        }.start()
    }

    private fun onNoiseFrame(db: Double) {
        if (!recording) return
        liveDb.add(db)
        if (liveDb.size == 100) {
            noiseFloor = liveDb.subList(10, 100).sorted()[45]
            setStatus("Teraz czytaj – przebij się przez gwar. Stop na końcu.", Palette.accent)
        }
    }

    private fun onRecorded(r: Recording) {
        Synth.stop()
        if (r.error != null) { setStatus("Błąd mikrofonu: ${r.error.message}", Palette.bad); return }
        if (!r.speechDetected) { setStatus("Nie usłyszałem głosu. Mów głośniej albo bliżej mikrofonu i spróbuj jeszcze raz.", Palette.warn); return }
        lastRaw = r.raw
        playBtn.isEnabled = true
        if (ex == Exercise.PUSH) {
            pushTakes.add(r.raw)
            if (pushTakes.size < VoiceContent.PUSH_TAKES.size) {
                updatePrompt(-1)
                mainBtn.text = startLabel()
                setStatus(if (pushTakes.size == 1) "Teraz złącz dłonie przed klatką piersiową, pchaj je mocno do siebie i jednocześnie „aaa”."
                    else "Rozluźnij dłonie. „aaa” bez pchania, ale z tą samą mocą co przed chwilą.", Palette.text)
                return
            }
        }
        if (ex == Exercise.EMOTION) {
            emoTakes.add(r.raw)
            if (emoTakes.size < emoList.size) {
                updatePrompt(-1)
                mainBtn.text = startLabel()
                setStatus("Dobrze. Teraz to samo zdanie ${emoList[emoTakes.size].first}.", Palette.text)
                return
            }
        }
        analyzeShared(r)
    }

    private fun analyzeShared(r: Recording) {
        mainBtn.isEnabled = false
        setStatus("Analizuję…")
        val ctx = VoiceExerciseAnalyzer.Ctx(ex, reading, intonation, ddkVariant, zone)
        ctx.meaning = meaning
        ctx.growing = growing
        ctx.loudWord = loudWord
        ctx.tempoUp = tempoUp
        ctx.logo = logo
        ctx.emotions = emoList.map { it.second }
        ctx.emoTakes = ArrayList(emoTakes)
        ctx.emoSentence = emoSentence
        ctx.noiseDb = noiseFloor
        ctx.liveDb = ArrayList(liveDb)
        ctx.melodic = melodic
        ctx.pacingSentence = pacingSentence
        ctx.pacingTaps = ArrayList(pacingTaps)
        ctx.noiseType = noiseType
        ctx.noiseLevel = noiseLevel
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
        val my = token
        val e = ex
        App.worker.execute {
            val out = runCatching { VoiceExerciseAnalyzer.analyze(App, ctx, r.pcmForVosk, r.raw) }.getOrNull()
            if (out != null && out.values.isNotEmpty()) runCatching { SpontaneousHistory.appendGeneric(App, e.name, out.values, out.detail) }
            App.ui {
                if (my != token) return@ui
                mainBtn.isEnabled = true
                if (e == Exercise.EMOTION) { emoTakes.clear(); mainBtn.text = startLabel(); updatePrompt(-1) }
                if (e == Exercise.PUSH) { pushTakes.clear(); mainBtn.text = startLabel(); updatePrompt(-1) }
                if (out == null) setStatus("Nie udało się przeanalizować – spróbuj jeszcze raz (dłużej / wyraźniej).", Palette.warn)
                else showResult(out)
            }
        }
    }

    private fun showResult(o: VResult, extra: (() -> Unit)? = null) {
        setStatus("Gotowe. Wyniki poniżej – zapisane w „Postępach”.", Palette.good)
        results.removeAll()
        results.add(wrapLabel(plain(o.headline), 24, toneColor(o.headlineTone), bold = true, width = 760))
        results.add(gap(8))
        if (o.cards.isNotEmpty()) {
            results.add(CardGrid().apply { o.cards.forEach { addCard(resultCard(it.label, plain(it.value), plain(it.comment), toneColor(it.tone))) } })
            results.add(gap(8))
        }
        o.colored?.let {
            results.add(wrapLabel(when (ex) {
                Exercise.BREATH_WORDS, Exercise.GROWING -> "Przeczytane słowa (zielone), niewyraźne (pomarańczowe):"
                Exercise.MELODIC -> "Sylaby (zielone – właściwa wysokość):"
                Exercise.SOFT_ONSET -> "Start głosu w kolejnych słowach (zielone – miękko, czerwone – twardo):"
                else -> "Tekst (zielone – dobrze, podkreślone – niewyraźne):"
            }, 16, bold = true))
            results.add(htmlLabel(segsHtml(it), 18, width = 760))
            results.add(gap(8))
        }
        o.chart?.takeIf { it.size >= 2 }?.let {
            results.add(wrapLabel(o.chartTitle.trimEnd(':'), 16, bold = true))
            results.add(gap(6))
            results.add(LineChart(it, o.chartUnit, listOf("początek", "koniec")))
        }
        extra?.invoke()
        if (ex == Exercise.HALF_BREATH && o.values["ok"] == 100.0 && halfIdx < VoiceContent.HALF_BREATH_PHRASES.size - 1) {
            results.add(gap(8))
            results.add(row(RoundButton("Dłuższe zdanie  ›", primary = true).apply {
                addActionListener { setHalf(halfIdx + 1); showExercise() }
            }))
        }
        bestText()?.let { results.add(gap(8)); results.add(wrapLabel(it, 15, Palette.textSecondary)) }
        results.revalidate(); results.repaint()
    }

    // ------------------------------------------------------------ pół wdechu

    /** Prowadzony pełny oddech (wdech – zatrzymanie – wydech), potem pół wdechu i nagranie zdania. */
    private fun startHalfBreath() {
        Tts.stop(); Sound.stop()
        guiding = true
        mainBtn.text = "■  Stop"
        val my = ++token
        val steps = VoiceContent.FULL_BREATH_STEPS
        var step = 0
        var left = 0
        Timer(1000) { t ->
            if (my != token || !guiding) { (t.source as Timer).stop(); return@Timer }
            if (left <= 0) {
                if (step >= steps.size) {
                    (t.source as Timer).stop()
                    guiding = false
                    bigNumber.text = " "
                    startSimple()
                    return@Timer
                }
                val (msg, sec) = steps[step++]
                setStatus(msg, Palette.accent)
                left = sec
            }
            bigNumber.text = "$left s"
            left--
        }.apply { initialDelay = 0 }.start()
    }

    // ------------------------------------------------------------ mowa śpiewana

    private fun startMelodic() {
        Synth.stop()
        val beat = 650
        val total = (3 + melodic.size) * beat + 1600
        if (!record(60_000, total + 2000, 15_000, true) { r -> updatePrompt(-1); onRecorded(r) }) return
        setStatus("Wejście: 3…", Palette.accent)
        val my = token
        var k = 0
        Timer(beat) { t ->
            if (my != token || !recording) { (t.source as Timer).stop(); return@Timer }
            when {
                k < 3 -> { bigNumber.text = "${3 - k}"; setStatus("Przygotuj się…") }
                k - 3 < melodic.size -> {
                    val i = k - 3
                    bigNumber.text = " "
                    updatePrompt(i)
                    setStatus(if (melodic[i].second) "↑ wyżej" else "niżej", Palette.accent)
                }
                else -> { (t.source as Timer).stop(); later(1200) { recorder?.stop() } }
            }
            k++
        }.apply { initialDelay = 0 }.start()
    }

    // ------------------------------------------------------------ tablica tempa

    private fun startPacing() {
        pacingTaps.clear()
        board.reset()
        if (!record(60_000, 60_000, 15_000, false) { r -> board.enabledTaps = false; board.repaint(); onRecorded(r) }) return
        setStatus("Czytaj – przy każdym słowie kliknij kolejne pole (albo spacja).", Palette.accent)
        board.enabledTaps = true
        board.repaint()
        board.requestFocusInWindow()
    }

    // ------------------------------------------------------------ mówienie w rytm

    private fun startRhythm() {
        val beatMs = (1000 / rhythmRate).toInt()
        val total = rhythmSyl.size
        val maxMs = (3 + total + 4) * beatMs + 3000
        if (!record(600_000, maxMs, maxMs, false) { r -> onRhythmRecorded(r, free = false) }) return
        val my = token
        var beat = 0
        Timer(beatMs) { t ->
            if (my != token || !recording) { (t.source as Timer).stop(); return@Timer }
            if (beat < 3) {
                if (clickSound.isSelected) Synth.click(false)
                bigNumber.text = "${3 - beat}"; setStatus("Przygotuj się…")
            } else {
                val i = beat - 3
                bigNumber.text = " "
                setStatus("Jedna sylaba na uderzenie", Palette.accent)
                if (i < total) { if (clickSound.isSelected) Synth.click(false); updatePrompt(i) }
                else if (i >= total + 1) { updatePrompt(total); (t.source as Timer).stop(); recorder?.stop() }
            }
            beat++
        }.apply { initialDelay = 0 }.start()
    }

    private fun startRhythmFree() {
        if (!record(1_500, 25_000, 10_000, false) { r -> onRhythmRecorded(r, free = true) }) return
        setStatus("Czytaj spokojnie, bez rytmu…", Palette.accent)
    }

    private fun onRhythmRecorded(r: Recording, free: Boolean) {
        if (r.error != null || !r.speechDetected) { setStatus("Nie usłyszałem głosu – spróbuj jeszcze raz, trochę głośniej.", Palette.warn); return }
        lastRaw = r.raw
        playBtn.isEnabled = true
        mainBtn.isEnabled = false
        setStatus("Analizuję…")
        val sentence = rhythmSentence; val target = rhythmRate; val sylCount = rhythmSyl.size; val cued = lastCuedRate
        val my = token
        App.worker.execute {
            var measured: Double? = null
            val o = runCatching {
                val grammar = (SentenceMatcher.tokens(sentence) + ExerciseLists.DEFAULT_WORDS +
                    ExerciseLists.load(App, ExerciseLists.MODE_SENTENCES).flatMap { SentenceMatcher.tokens(it) })
                    .map { WordMatcher.normalize(it) }.filter { it.isNotEmpty() }.distinct()
                val hyp = VoskEngine.recognize(r.pcmForVosk, grammar)
                val ev = SentenceMatcher.evaluate(sentence, hyp.words, hyp.wordConfidences) { VoskEngine.inVocabulary(it) }
                val starts = hyp.starts.filterNotNull(); val ends = hyp.ends.filterNotNull()
                val o = VResult(Exercise.RHYTHM)
                o.colored = VoiceExerciseAnalyzer.coloredText(ev.words)
                val acc = (ev.score * 100).roundToInt()
                if (starts.isNotEmpty() && ends.isNotEmpty() && ends.last() > starts.first()) {
                    val rate = sylCount / (ends.last() - starts.first())
                    measured = rate
                    if (!free) {
                        val dev = 100 * abs(rate - target) / target
                        o.headline = if (dev <= 15) "✓ Tempo zgodne z rytmem" else if (rate > target) "Trochę szybciej niż rytm" else "Trochę wolniej niż rytm"
                        o.headlineTone = if (dev <= 15) Tone.GOOD else Tone.WARN
                        o.card("Twoje tempo", "%.1f syl/s (rytm: %.1f)".format(rate, target),
                            "Odchylenie: ${dev.roundToInt()}%. " + if (dev <= 15) "Dobrze trzymasz rytm." else "Spokojnie – dopasuj się do podświetleń.",
                            if (dev <= 15) Tone.GOOD else Tone.WARN)
                        o.values = mapOf("deviation" to dev, "accuracy" to acc.toDouble())
                    } else {
                        val base = cued ?: target
                        val change = 100 * (rate - base) / base
                        o.headline = when { abs(change) <= 15 -> "✓ Tempo utrzymane bez podpowiedzi"; change > 0 -> "Bez rytmu mowa przyspieszyła"; else -> "Bez rytmu mówiłeś wolniej" }
                        o.headlineTone = if (abs(change) <= 15) Tone.GOOD else Tone.WARN
                        o.card("Z rytmem → bez rytmu", "%.1f → %.1f syl/s".format(base, rate), when {
                            abs(change) <= 15 -> "Świetnie – rytm został „w głowie”."
                            change > 0 -> "Przyspieszenie o ${change.roundToInt()}%. Poćwicz jeszcze raz z rytmem, potem znów bez."
                            else -> "Zwolnienie o ${(-change).roundToInt()}%. Spokojne tempo jest w porządku."
                        }, if (abs(change) <= 15) Tone.GOOD else Tone.WARN)
                        o.values = mapOf("accuracy" to acc.toDouble(), "freeRate" to rate, "fadeChange" to change)
                    }
                } else {
                    o.headline = "Nie udało się zmierzyć tempa – spróbujmy jeszcze raz"
                    o.headlineTone = Tone.WARN
                    o.values = mapOf("accuracy" to acc.toDouble())
                }
                o.card("Wyraźne słowa", "$acc%", if (acc >= 85) "Wyraźnie." else "Kilka słów warto powtórzyć – są podkreślone.",
                    if (acc >= 85) Tone.GOOD else Tone.WARN)
                o.detail = (if (free) "bez rytmu: " else "%.1f syl/s: ".format(target)) + sentence
                o
            }.getOrNull()
            if (o != null) runCatching { SpontaneousHistory.appendGeneric(App, "RHYTHM", o.values, o.detail) }
            App.ui {
                if (my != token) return@ui
                mainBtn.isEnabled = true
                if (!free) lastCuedRate = measured
                rhythmFree = false
                mainBtn.text = startLabel()
                if (o == null) { setStatus("Nie udało się przeanalizować – spróbujmy jeszcze raz.", Palette.warn); return@ui }
                showResult(o) {
                    if (!free && lastCuedRate != null) {
                        results.add(gap(8))
                        results.add(row(RoundButton("Teraz to samo zdanie bez rytmu", primary = true).apply {
                            addActionListener {
                                rhythmFree = true
                                results.removeAll(); results.revalidate(); results.repaint()
                                updatePrompt(-1)
                                mainBtn.text = startLabel()
                                setStatus("Teraz bez podpowiedzi. Postaraj się mówić w tym samym spokojnym tempie.", Palette.text)
                            }
                        }))
                        results.add(wrapLabel("Wygaszanie podpowiedzi: sprawdzimy, czy spokojne tempo zostanie bez metronomu.", 14, Palette.textSecondary))
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ różne

    private fun later(ms: Int, block: () -> Unit) {
        val my = token
        Timer(ms) { if (my == token) block() }.apply { isRepeats = false; start() }
    }

    private fun stopAll() {
        token++
        guiding = false
        recorder?.cancel(); recorder = null
        recording = false
        board.enabledTaps = false
        Tts.stop(); Sound.stop(); Synth.stop()
        mainBtn.isEnabled = true
    }

    override fun close() { stopAll() }
}

/** Tablica tempa: pola zapalane kliknięciem (albo spacją) – jedno na słowo. */
class PacingBoard : JComponent() {
    var count = 5
        set(v) { field = v; tapped = 0; repaint() }
    var tapped = 0
        private set
    var enabledTaps = false
    var onTap: ((Int) -> Unit)? = null

    init {
        alignmentX = Component.LEFT_ALIGNMENT
        isFocusable = true
        addMouseListener(object : MouseAdapter() { override fun mousePressed(e: MouseEvent) = tap() })
    }

    fun reset() { tapped = 0; repaint() }

    fun tap() {
        if (!enabledTaps || tapped >= count) return
        tapped++
        repaint()
        onTap?.invoke(tapped)
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        if (count <= 0) return
        val perRow = minOf(count, 6)
        val rows = (count + perRow - 1) / perRow
        val gap = 10
        val w = (width - gap * (perRow + 1)) / perRow
        val h = (height - gap * (rows + 1)) / rows
        g2.font = Fonts.bold(18)
        for (i in 0 until count) {
            val x = gap + (i % perRow) * (w + gap); val y = gap + (i / perRow) * (h + gap)
            g2.color = when { i < tapped -> Palette.accent; i == tapped && enabledTaps -> Palette.accentLight; else -> Palette.surface }
            g2.fillRoundRect(x, y, w, h, 16, 16)
            g2.color = if (i == tapped && enabledTaps) Palette.accent else Palette.cardBorder
            g2.stroke = BasicStroke(2.5f)
            g2.drawRoundRect(x, y, w, h, 16, 16)
            g2.color = if (i < tapped) Color.WHITE else Palette.textSecondary
            val s = "${i + 1}"
            g2.drawString(s, x + (w - g2.fontMetrics.stringWidth(s)) / 2, y + h / 2 + 6)
        }
    }
}

/** Polecenia pisane dla telefonu → wersja na komputer. */
fun desktopText(s: String): String = s.replace("Telefon wibracją podaje rytm", "Podświetlenie podaje rytm")
    .replace("Telefon ok. 20 cm", "Mikrofon ok. 20 cm").replace("Trzymaj telefon", "Trzymaj mikrofon")
    .replace("Telefon włączy", "Komputer włączy").replace("dotknij kolejnego pola", "kliknij kolejne pole (albo naciśnij spację)")
    .replace("Jedno słowo – jedno dotknięcie", "Jedno słowo – jedno kliknięcie")
