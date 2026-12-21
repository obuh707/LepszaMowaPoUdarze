package pl.lepszamowa.desktop

import pl.treningwymowy.app.ExerciseLists
import pl.treningwymowy.app.SentenceMatcher
import pl.treningwymowy.app.SpontaneousAnalyzer
import pl.treningwymowy.app.SpontaneousAnalyzer.Analysis
import pl.treningwymowy.app.SpontaneousContent
import pl.treningwymowy.app.SpontaneousContent.Task
import pl.treningwymowy.app.SpontaneousHistory
import pl.treningwymowy.app.RateDefinition
import pl.treningwymowy.app.SpeechLlm
import pl.treningwymowy.app.Unsplash
import pl.treningwymowy.app.WordMatcher
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Dimension
import java.awt.Image
import java.io.File
import javax.imageio.ImageIO
import javax.swing.ImageIcon
import javax.swing.JFileChooser
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.SwingConstants
import javax.swing.Timer
import javax.swing.filechooser.FileNameExtensionFilter

/** Mowa spontaniczna – wszystkie zadania z telefonu; ocena i wyniki ze wspólnego kodu. */
class SpontaneousScreen(private val win: MainWindow) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    companion object {
        private const val MAX_MS = 120_000
        private const val FREE_MAX_MS = 300_000
        private const val FREE_SILENCE_MS = 12_000
        private const val CATEGORY_MS = 60_000
        private const val OPENING_MS = 30_000
        private const val THINK_SILENCE_MS = 8_000
    }

    private val prefs = App.getSharedPreferences("spontaneous", 0)
    private val body = JPanel(BorderLayout()).apply { background = Palette.bg }
    private var task = Task.QUESTION
    private var freeTopic = ""
    private var pub: SpontaneousContent.Pub? = null

    /** Wolny temat: użytkownik wpisuje własny temat (puste – dowolny). null – anulowano. */
    private fun askFreeTopic(): String? =
        (JOptionPane.showInputDialog(this, "O czym chcesz opowiedzieć?\n(zostaw puste – temat dowolny)",
            "Wolny temat (free style)", JOptionPane.QUESTION_MESSAGE, null, null, freeTopic) as String?)?.trim()
    private var recording = false
    private var analyzing = false
    private var recorder: Recorder? = null
    private var token = 0
    private var recordStart = 0L
    private var userStopped = false
    private var lastRaw: ShortArray? = null

    // treści zadań
    private var question = ""
    private var words3 = listOf<String>()
    private var category = ""
    private var story: SpontaneousContent.Story? = null
    private var textVisible = false
    private var photo: File? = null
    private var useUnsplash = false
    private var unsplashPhoto: Unsplash.Photo? = null
    private var photoToken = 0
    private var scenario: SpontaneousContent.Scenario? = null
    private var sellText = ""
    private var spineHero = ""
    private var steps: List<String> = emptyList()
    private var stepIndex = 0
    private val stepTimes = ArrayList<Long>()
    private var brevityTopic = ""
    private var brevityRound = 0
    private val brevityCounts = ArrayList<Int>()
    private var yesAnd = ""
    private var ramble: SpontaneousContent.Story? = null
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
    private var letter = "K"
    private var spanLen = 3
    private var spanFails = 0
    private var spanBest = 0
    private var spanSentence = ""
    private val spanUsed = HashSet<String>()
    private val spanLog = ArrayList<Triple<String, Boolean, String>>()
    private var series: SpontaneousContent.Series? = null
    // zła nazwa
    private var wnCurrent: SpontaneousContent.Thing? = null
    private var wnPool = ArrayDeque<SpontaneousContent.Thing>()
    private val wnShown = ArrayList<SpontaneousContent.Thing>()
    private val wnReactions = ArrayList<Long>()
    private var wnSkipped = 0
    private var wnAwaiting = false
    private var wnShownAt = 0L
    private var wnTimer: Timer? = null

    // widoki zadania
    private val prompt = WrapLabel(" ").apply { horizontalAlignment = SwingConstants.CENTER; font = Fonts.bold(28); foreground = Palette.text; alignmentX = Component.LEFT_ALIGNMENT }
    private val image = JLabel().apply { alignmentX = Component.LEFT_ALIGNMENT }
    private val credit = row()
    private val status = wrapLabel(" ", 17, Palette.textSecondary)
    private val timer = JLabel(" ").apply { font = Fonts.bold(26); foreground = Palette.accent; alignmentX = Component.LEFT_ALIGNMENT }
    private val meter = LiveMeter().apply { preferredSize = Dimension(700, 46); maximumSize = Dimension(Int.MAX_VALUE, 46); alignmentX = Component.LEFT_ALIGNMENT }
    private val mainBtn = RoundButton("●  Zaczynam mówić", primary = true, size = 18)
    private val listenBtn = RoundButton("▶  Posłuchaj")
    private val textBtn = RoundButton("Pokaż tekst")
    private val playBtn = RoundButton("▶  Odsłuchaj siebie")

    init {
        background = Palette.bg
        add(header("Mowa spontaniczna") { if (inTask) showMenu() else win.showHome() }, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
        mainBtn.addActionListener { onMain() }
        listenBtn.addActionListener { if (!recording) readTask(true) }
        textBtn.addActionListener { textVisible = !textVisible; showPrompt() }
        playBtn.addActionListener { lastRaw?.let { Sound.play(it) } }
        showMenu()
    }

    private var inTask = false

    // ------------------------------------------------------------ menu

    private fun showMenu() {
        stopAll()
        inTask = false
        body.removeAll()
        val col = column()
        val sections = Task.values().map { it.section }.distinct()
        sections.forEachIndexed { i, section ->
            val sec = SpontaneousContent.SECTIONS[section]!!
            val hue = Hues.ALL[i % Hues.ALL.size]
            if (i > 0) col.add(gap(18))
            col.add(sectionHeader(sec.title, sec.info, hue))
            col.add(TileGrid(minTile = 290, maxCols = 4, tileHeight = 118).apply {
                for (t in Task.values().filter { it.section == section })
                    add(Tile(t.icon, plain(t.title), t.instruction, hue, big = false) { open(t) })
            })
        }
        col.add(gap(18))
        col.add(row(RoundButton("Zdjęcia z dysku do „Opisu obrazka”…").apply { addActionListener { choosePhotos() } },
            RoundButton("Losowe zdjęcia z Unsplash: " + if (Unsplash.enabled(App)) "włączone" else "wyłączone").apply {
                addActionListener { unsplashSettings(); showMenu() }
            }))
        col.add(gap(6))
        val llm = SpeechLlm.config(App)
        col.add(row(RoundButton("Składnia i sens (AI): " +
            if (llm.ready) "włączona – ${llm.provider.label.substringBefore(" (")}" else "wyłączona").apply {
                addActionListener { llmSettings(); showMenu() }
            },
            RoundButton("Dobre tempo: " + RateDefinition.current.label()).apply {
                addActionListener { rateSettings(); showMenu() }
            }))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    /** Co liczy się jako dobre tempo: miara, jednostka i zakres od–do – jak w telefonie. */
    private fun rateSettings() {
        var d = RateDefinition.current
        val measureBox = javax.swing.JComboBox(RateDefinition.Measure.values().map { it.label }.toTypedArray()).apply {
            font = Fonts.plain(15); selectedIndex = d.measure.ordinal }
        val unitBox = javax.swing.JComboBox(RateDefinition.Unit.values().map { it.label }.toTypedArray()).apply {
            font = Fonts.plain(15); selectedIndex = d.unit.ordinal }
        val minField = javax.swing.JTextField(8).apply { font = Fonts.plain(16) }
        val maxField = javax.swing.JTextField(8).apply { font = Fonts.plain(16) }
        fun fill() { minField.text = d.fmt(d.min); maxField.text = d.fmt(d.max) }
        val reset = java.awt.event.ActionListener {
            d = RateDefinition.defaults(RateDefinition.Measure.values()[measureBox.selectedIndex], RateDefinition.Unit.values()[unitBox.selectedIndex]); fill()
        }
        measureBox.addActionListener(reset); unitBox.addActionListener(reset)
        fill()
        val box = JPanel().apply { layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS) }
        fun lbl(t: String) = JLabel(t).apply { font = Fonts.plain(15); alignmentX = 0f }
        listOf(lbl("Co mierzyć:"), measureBox, gap(8), lbl("Jednostka:"), unitBox, gap(8), lbl("Dobre tempo – od:"), minField,
            gap(4), lbl("do:"), maxField, gap(8)).forEach { (it as java.awt.Component).let { c -> (c as? javax.swing.JComponent)?.alignmentX = 0f; box.add(c) } }
        box.add(wrapLabel("„Z przerwami” liczy całą wypowiedź razem z pauzami, „bez przerw” – samo mówienie. Zmiana miary albo jednostki " +
            "wpisuje typowy zakres; możesz go poprawić, np. zgodnie z zaleceniem logopedy.", 14, width = 420))
        val r = JOptionPane.showOptionDialog(this, box, "Definicja dobrego tempa", JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, arrayOf("Zapisz", "Domyślne", "Anuluj"), "Zapisz")
        when (r) {
            0 -> {
                val min = RateDefinition.parse(minField.text); val max = RateDefinition.parse(maxField.text)
                if (min == null || max == null || min <= 0 || max <= min)
                    JOptionPane.showMessageDialog(this, "Wpisz dwie liczby: „od” mniejsze niż „do”.")
                else RateDefinition.save(App, RateDefinition.Def(RateDefinition.Measure.values()[measureBox.selectedIndex],
                    RateDefinition.Unit.values()[unitBox.selectedIndex], min, max))
            }
            1 -> RateDefinition.save(App, RateDefinition.DEFAULT)
        }
    }

    /** Klucz Unsplash (Access Key) i włączenie losowych zdjęć – jak w telefonie. */
    private fun unsplashSettings() {
        val keyField = javax.swing.JTextField(Unsplash.key(App), 32).apply { font = Fonts.plain(15) }
        val on = javax.swing.JCheckBox("Używaj losowych zdjęć z Unsplash").apply {
            font = Fonts.plain(15); isSelected = Unsplash.enabled(App) || Unsplash.key(App).isEmpty()
        }
        val box = JPanel().apply { layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS) }
        box.add(wrapLabel("Wklej klucz „Access Key” ze strony unsplash.com/developers (Your apps → Twoja aplikacja). " +
            "Możesz użyć tego samego klucza co w telefonie. Klucz zostaje tylko na tym komputerze. Potrzebny jest internet – " +
            "gdy Unsplash nie odpowie, pokażę Twoje zdjęcia z dysku.", 15, width = 440))
        box.add(gap(8)); box.add(keyField); box.add(gap(6)); box.add(on)
        val r = JOptionPane.showOptionDialog(this, box, "Zdjęcia z Unsplash", JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, arrayOf("Zapisz", "Anuluj"), "Zapisz")
        if (r == 0) Unsplash.save(App, keyField.text, on.isSelected)
    }

    /** Dostawca modelu językowego, klucz API, model i włączenie oceny składni i sensu – jak w telefonie. */
    private fun llmSettings() {
        val cfg = SpeechLlm.config(App)
        val providers = SpeechLlm.Provider.values()
        val providerBox = javax.swing.JComboBox(providers.map { it.label }.toTypedArray()).apply {
            font = Fonts.plain(15); selectedIndex = providers.indexOf(cfg.provider)
        }
        val keyField = javax.swing.JPasswordField(32).apply { font = Fonts.plain(15) }
        val modelField = javax.swing.JTextField(32).apply { font = Fonts.plain(15) }
        val urlField = javax.swing.JTextField(cfg.url, 32).apply { font = Fonts.plain(15) }
        val keyLabel = wrapLabel(" ", 14, Palette.textSecondary, width = 460)
        val urlLabel = wrapLabel("Adres serwera (np. https://openrouter.ai/api/v1, a dla Ollama: http://localhost:11434/v1):",
            14, Palette.textSecondary, width = 460)
        val on = javax.swing.JCheckBox("Oceniaj składnię i sens po każdej wypowiedzi").apply {
            font = Fonts.plain(15); isSelected = cfg.on || cfg.key.isEmpty()
        }
        fun current() = providers[providerBox.selectedIndex.coerceAtLeast(0)]
        fun showProvider() {
            val p = current()
            keyLabel.setHtml("Klucz API (${escape(p.keyHint)}):", 460)
            keyField.text = SpeechLlm.keyFor(App, p)
            modelField.text = SpeechLlm.modelFor(App, p)
            urlLabel.isVisible = p == SpeechLlm.Provider.OPENAI
            urlField.isVisible = p == SpeechLlm.Provider.OPENAI
            javax.swing.SwingUtilities.getWindowAncestor(providerBox)?.pack()
        }
        providerBox.addActionListener { showProvider() }
        val testBtn = RoundButton("Sprawdź połączenie", size = 14)
        testBtn.addActionListener {
            testBtn.isEnabled = false
            val p = current()
            val test = SpeechLlm.Config(p, String(keyField.password).trim(), modelField.text.trim().ifEmpty { p.defaultModel },
                urlField.text.trim().ifEmpty { SpeechLlm.DEFAULT_OPENAI_URL }, true)
            Thread {
                val r = runCatching { SpeechLlm.test(test) }
                App.ui {
                    testBtn.isEnabled = true
                    r.onSuccess { JOptionPane.showMessageDialog(testBtn, "Działa ✓ – model ${test.model} odpowiedział: „${it.take(60)}”") }
                        .onFailure { JOptionPane.showMessageDialog(testBtn, "Nie działa: ${it.message ?: "brak połączenia"}") }
                }
            }.apply { isDaemon = true }.start()
        }
        val box = JPanel().apply { layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS) }
        fun left(c: javax.swing.JComponent) = c.apply { alignmentX = Component.LEFT_ALIGNMENT }
        box.add(left(wrapLabel("Po wypowiedzi rozpoznany TEKST (bez nagrania) jest wysyłany do wybranego modelu językowego, " +
            "który ocenia budowę zdań, logikę i zgodność z zadaniem oraz podpowiada, jak powiedzieć to lepiej. " +
            "Działa w zadaniach z mówieniem pełnymi zdaniami. Klucz zostaje tylko na tym komputerze. " +
            "Z lokalnym modelem (Ollama, LM Studio) nic nie wychodzi poza komputer.", 15, width = 460)))
        box.add(gap(10)); box.add(left(providerBox))
        box.add(gap(8)); box.add(left(keyLabel)); box.add(left(keyField))
        box.add(gap(6)); box.add(left(wrapLabel("Model:", 14, Palette.textSecondary))); box.add(left(modelField))
        box.add(gap(6)); box.add(left(urlLabel)); box.add(left(urlField))
        box.add(gap(6)); box.add(left(on)); box.add(gap(6)); box.add(left(testBtn))
        showProvider()
        val r = JOptionPane.showOptionDialog(this, box, "Analiza składni i sensu (AI)", JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, arrayOf("Zapisz", "Anuluj"), "Zapisz")
        if (r == 0) SpeechLlm.save(App, current(), String(keyField.password), modelField.text, urlField.text, on.isSelected)
    }

    private fun photos(): List<File> = (prefs.getString("photos", "") ?: "").split("\n").filter { it.isNotBlank() }.map { File(it) }.filter { it.exists() }

    private fun choosePhotos(): Boolean {
        val fc = JFileChooser().apply {
            isMultiSelectionEnabled = true
            dialogTitle = "Wybierz zdjęcia do opisywania"
            fileFilter = FileNameExtensionFilter("Zdjęcia", "jpg", "jpeg", "png", "bmp", "gif")
        }
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return false
        val all = (photos().map { it.absolutePath } + fc.selectedFiles.map { it.absolutePath }).distinct()
        prefs.edit().putString("photos", all.joinToString("\n")).apply()
        JOptionPane.showMessageDialog(this, "Zdjęć do opisywania: ${all.size}.")
        return all.isNotEmpty()
    }

    private fun open(t: Task) {
        if (!ModelState.ready) {
            JOptionPane.showMessageDialog(this, ModelState.message.ifEmpty { "Rozpoznawanie mowy jeszcze się przygotowuje – chwilę." }); return
        }
        if (t == Task.FREE) freeTopic = askFreeTopic() ?: return
        task = t
        if (t == Task.PICTURE && !Unsplash.enabled(App) && photos().isEmpty() && !choosePhotos()) return
        inTask = true
        newContent()
        showTask()
    }

    // ------------------------------------------------------------ treść

    private fun newContent() {
        when (task) {
            Task.QUESTION -> question = SpontaneousContent.QUESTIONS.filter { it != question }.random()
            Task.STORY3 -> words3 = ExerciseLists.load(App, ExerciseLists.MODE_WORDS).let { if (it.size >= 3) it else ExerciseLists.DEFAULT_WORDS }
                .shuffled().distinctBy { WordMatcher.normalize(it) }.take(3)
            Task.PICTURE -> {
                useUnsplash = Unsplash.enabled(App)
                unsplashPhoto = null
                photo = photos().filter { it != photo }.ifEmpty { photos() }.randomOrNull()
            }
            Task.CATEGORY -> category = SpontaneousContent.CATEGORIES.filter { it != category }.random()
            Task.RETELL -> { story = SpontaneousContent.STORIES.filter { it != story }.random(); textVisible = false }
            Task.STRUCTURE -> { scenario = SpontaneousContent.SCENARIOS.filter { it != scenario }.random(); steps = scenario!!.plan.steps }
            Task.SELL -> {
                sellText = "Sprzedaj ${SpontaneousContent.PRODUCTS.random()} ${SpontaneousContent.BUYERS.random()}."
                steps = SpontaneousContent.PLAN_PSB.steps
            }
            Task.SPINE -> { spineHero = SpontaneousContent.SPINE_HEROES.filter { it != spineHero }.random(); steps = SpontaneousContent.SPINE_STEPS }
            Task.BREVITY -> brevityTopic = SpontaneousContent.BREVITY_TOPICS.filter { it != brevityTopic }.random()
            Task.YES_AND -> yesAnd = SpontaneousContent.YES_AND_PROMPTS.filter { it != yesAnd }.random()
            Task.SUMMARY -> { ramble = SpontaneousContent.RAMBLES.filter { it != ramble }.random(); textVisible = false }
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
            Task.FREE -> {}
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> pub = SpontaneousContent.pubPick(task, pub)
            Task.FLOW -> {}
            Task.EXPLAIN -> explainTopic = SpontaneousContent.EXPLAIN_TOPICS.filter { it != explainTopic }.random()
            Task.COMPLIMENT -> compliment = SpontaneousContent.COMPLIMENTS.filter { it != compliment }.random()
            Task.PRAISE -> praiseSit = SpontaneousContent.PRAISE_SITUATIONS.filter { it != praiseSit }.random()
            Task.NAME -> nameIntro = SpontaneousContent.NAME_INTROS.filter { it != nameIntro }.random()
            Task.JOIN -> { joinSit = SpontaneousContent.JOIN_SITUATIONS.filter { it != joinSit }.random(); steps = SpontaneousContent.JOIN_STEPS }
            Task.GOODBYE -> { byeSit = SpontaneousContent.GOODBYE_SITUATIONS.filter { it != byeSit }.random(); steps = SpontaneousContent.GOODBYE_STEPS }
            Task.OPEN_QUESTION -> openQ = SpontaneousContent.OPEN_QUESTIONS.filter { it != openQ }.random()
            Task.CALM_REPLY -> { complaint = SpontaneousContent.COMPLAINTS.filter { it != complaint }.random(); steps = SpontaneousContent.CALM_STEPS }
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

    private fun pickSpanSentence() {
        val pool = SpontaneousContent.SPAN_SENTENCES[spanLen] ?: SpontaneousContent.SPAN_SENTENCES.values.flatten()
        spanSentence = pool.filter { it !in spanUsed }.ifEmpty { pool }.random()
        spanUsed += spanSentence
    }

    /** „Niespodziewane słowo”: temat, aktualne słowo (wyróżnione) i wcześniejsze (szare). */
    private fun injectHtml(): String {
        val sb = StringBuilder("<html><div style='text-align:center'>Temat: ${escape(injectTopic)}<br><br>")
        if (injectShown == 0) sb.append("<span style='font-size:16pt'>Słowa pojawią się po starcie.</span>")
        else {
            sb.append("<span style='font-size:13pt'>Wpleć słowo:</span><br>")
            sb.append("<span style='font-size:34pt;color:${Palette.hex(Palette.accent)}'><b>${escape(injectWords[injectShown - 1])}</b></span>")
            if (injectShown > 1) sb.append("<br><span style='font-size:13pt;color:${Palette.hex(Palette.textSecondary)}'>wcześniej: " +
                escape(injectWords.take(injectShown - 1).joinToString(", ")) + "</span>")
        }
        return sb.append("</div></html>").toString()
    }

    private fun isSteps() = task in SpontaneousContent.STEP_TASKS
    private fun shortStep(s: String) = SpontaneousAnalyzer.shortStep(s)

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

    private fun showTask() {
        stopAll()
        brevityRound = 0; brevityCounts.clear(); stepIndex = 0; wnCurrent = null
        if (task == Task.SPAN) { spanLen = 3; spanFails = 0; spanBest = 0; spanLog.clear(); spanUsed.clear(); pickSpanSentence() }
        body.removeAll()
        val col = column()
        col.add(wrapLabel(plain(task.title), 24, Palette.accent, bold = true))
        col.add(wrapLabel(task.instruction, 16, width = 760))
        col.add(gap(12))
        col.add(prompt)
        col.add(image)
        col.add(credit)
        col.add(gap(8))
        col.add(timer)
        col.add(meter)
        col.add(gap(6))
        col.add(status)
        col.add(gap(10))
        val btns = arrayListOf<Component>(mainBtn, listenBtn)
        if (task == Task.RETELL || task == Task.SUMMARY) btns += textBtn
        btns += RoundButton("Inne").apply { addActionListener { if (!recording && !analyzing) { newContent(); showTask() } } }
        btns += RoundButton("‹  Lista zadań").apply { addActionListener { showMenu() } }
        col.add(row(*btns.toTypedArray()))
        body.add(scroll(col), BorderLayout.CENTER)
        showPrompt()
        setReady()
        body.revalidate(); body.repaint()
        readTask(false)
    }

    private fun html(t: String, size: Int = 0, width: Int = 740, center: Boolean = false) =
        "<html><div style='${if (center) "text-align:left;" else ""}${if (size > 0) "font-size:${size}pt" else ""}'>" +
            escape(t).replace("\n", "<br>") + "</div></html>"

    private fun showPrompt() {
        prompt.font = Fonts.bold(26)
        prompt.horizontalAlignment = SwingConstants.LEFT
        image.icon = null
        if (task != Task.PICTURE) {
            // podpis zdjęcia (autor / Unsplash) tylko przy „Opisie obrazka”; przerywa też trwające pobieranie
            photoToken++
            credit.removeAll(); credit.revalidate(); credit.repaint()
        }
        textBtn.text = if (textVisible) "Ukryj tekst" else "Pokaż tekst"
        prompt.text = when (task) {
            Task.QUESTION -> html(question)
            Task.STORY3 -> words3.joinToString("   ·   ")
            Task.PICTURE -> { showPhoto(); "" }
            Task.CATEGORY -> html("Kategoria:\n$category")
            Task.RETELL -> if (textVisible) { prompt.font = Fonts.plain(19); html(story!!.text) } else "„${story!!.title}”"
            Task.SUMMARY -> if (textVisible) { prompt.font = Fonts.plain(19); html(ramble!!.text) } else "„${ramble!!.title}”"
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE -> stepsHtml()
            Task.INTRODUCE -> html("${intro!!.kind}\n\n${intro!!.situation}")
            Task.PARAPHRASE -> html("„$paraLine”")
            Task.BREATH -> html(question)
            Task.MORAL, Task.JOIN, Task.GOODBYE -> stepsHtml()
            Task.NAME -> html("„${nameIntro.second}”")
            Task.WORD_INJECT -> injectHtml()
            Task.STORY_START -> html("„$storyStart”")
            Task.SIMILAR -> html("Co łączy:\n$similarPair?")
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> html(SpontaneousContent.pubPrompt(task, pub ?: SpontaneousContent.pubPick(task, null).also { pub = it }))
            Task.FREE -> html(if (freeTopic.isBlank()) "Temat dowolny\n– opowiadaj, o czym chcesz" else "Temat:\n$freeTopic")
            Task.FLOW -> html("Rozejrzyj się i mów:\nco widzisz, słyszysz, czujesz, myślisz…")
            Task.EXPLAIN -> html(explainTopic)
            Task.COMPLIMENT -> html("„$compliment”")
            Task.PRAISE -> html(praiseSit)
            Task.BREVITY -> html("$brevityTopic\n\nRunda ${brevityRound + 1} z 3:  ok. ${SpontaneousContent.BREVITY_TARGETS[brevityRound]} słów")
            Task.YES_AND -> html("„$yesAnd”")
            Task.WRONG_NAME -> wnCurrent?.let { prompt.font = Fonts.bold(54); "<html>${wnLabel(it)}</html>" }
                ?: html("Po starcie pojawi się pierwszy przedmiot.\nMasz ${SpontaneousContent.WRONG_NAME_MS / 1000} sekund.")
            Task.OPENING -> html(openingTopic)
            Task.SENSES -> html("$sensesTopic\n\nwzrok · słuch · węch · smak · dotyk")
            Task.SMALL_TALK -> html("„$smallTalk”")
            Task.OPEN_QUESTION -> html("Zamiast:\n„${openQ!!.closed}”\n\nzapytaj tak, żeby ktoś opowiedział historię.")
            Task.PUNCHLINE -> "<html><div>${escape(joke!!.setup)} … <span style='color:${Palette.hex(Palette.accent)}'><b>${escape(joke!!.punch)}</b></span></div></html>"
            Task.LETTER -> html("Litera:  $letter")
            Task.SPAN -> html("Posłuchaj i powtórz\n\nZdanie z $spanLen słów" + if (spanBest > 0) "\n(najlepiej: $spanBest)" else "")
            Task.AUTOMATIC -> series!!.let { if (it.proverb) html("„${it.prompt}”\n\nDokończ przysłowie") else html(it.prompt) }
        }
    }

    /** Zła nazwa: przedmiot pokazany słowem, ale „wymazany” – trzeba powiedzieć cokolwiek innego. */
    private fun wnLabel(t: SpontaneousContent.Thing) =
        "<div style='text-align:center'>${escape(t.name.uppercase())}<br><span style='font-size:14pt;color:${Palette.hex(Palette.textSecondary)}'>powiedz coś innego!</span></div>"

    private fun setImage(img: java.awt.image.BufferedImage) {
        val maxW = 720; val maxH = 420
        val sc = minOf(maxW.toDouble() / img.width, maxH.toDouble() / img.height, 1.0)
        image.icon = ImageIcon(img.getScaledInstance((img.width * sc).toInt(), (img.height * sc).toInt(), Image.SCALE_SMOOTH))
    }

    private fun showPhoto() {
        credit.removeAll(); credit.revalidate()
        if (useUnsplash) {
            unsplashPhoto?.let { p -> loadUnsplash(p); return }
            fetchUnsplash(); return
        }
        val f = photo ?: run { image.text = "Brak zdjęć – wybierz je z dysku w menu."; return }
        image.text = null
        runCatching { ImageIO.read(f)?.let { setImage(it) } }
    }

    /** Losuje zdjęcie z Unsplash (w tle); przy błędzie – zdjęcie z dysku. */
    private fun fetchUnsplash() {
        val my = ++photoToken
        image.icon = null
        image.text = "Pobieram zdjęcie z Unsplash…"
        image.font = Fonts.plain(16); image.foreground = Palette.textSecondary
        val key = Unsplash.key(App)
        Thread {
            val res = runCatching { Unsplash.randomScene(key) }
            App.ui {
                if (my != photoToken) return@ui
                res.onSuccess { p -> unsplashPhoto = p; loadUnsplash(p) }
                    .onFailure { e -> unsplashFailed(e.message ?: e.javaClass.simpleName) }
            }
        }.apply { isDaemon = true }.start()
    }

    private fun loadUnsplash(p: Unsplash.Photo) {
        val my = ++photoToken
        image.text = "Pobieram zdjęcie z Unsplash…"
        Thread {
            val img = runCatching { ImageIO.read(java.io.ByteArrayInputStream(Unsplash.loadBytes(p.imageUrl))) }.getOrNull()
            if (img != null) runCatching { Unsplash.trackDownload(Unsplash.key(App), p) }
            App.ui {
                if (my != photoToken) return@ui
                if (img == null) { unsplashFailed("nie udało się pobrać zdjęcia"); return@ui }
                image.text = null
                setImage(img)
                credit.removeAll()
                credit.add(JLabel("Zdjęcie:").apply { font = Fonts.plain(14); foreground = Palette.textSecondary })
                credit.add(link(p.author, p.authorUrl))
                credit.add(JLabel("/").apply { font = Fonts.plain(14); foreground = Palette.textSecondary })
                credit.add(link("Unsplash", "https://unsplash.com/?" + Unsplash.UTM))
                credit.revalidate(); credit.repaint()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun link(text: String, url: String) = JLabel("<html><u>${escape(text)}</u></html>").apply {
        font = Fonts.plain(14); foreground = Palette.accent
        cursor = java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR)
        addMouseListener(object : java.awt.event.MouseAdapter() {
            override fun mouseClicked(e: java.awt.event.MouseEvent) { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) } }
        })
    }

    private fun unsplashFailed(why: String) {
        useUnsplash = false
        unsplashPhoto = null
        if (photo == null) photo = photos().randomOrNull()
        val hint = if (why.contains("401") || why.contains("klucz", true)) " Sprawdź klucz w menu (przycisk pod listą zadań)." else " Sprawdź internet albo spróbuj „Inne”."
        if (photo == null) {
            image.icon = null
            image.text = "Brak zdjęć z dysku – możesz je dodać w menu (przycisk pod listą zadań)."
            setStatus("Unsplash nie odpowiedział ($why).$hint", Palette.warn)
        } else {
            setStatus("Unsplash nie odpowiedział ($why) – pokazuję zdjęcie z dysku.$hint", Palette.warn)
            showPhoto()
        }
    }

    private fun stepsHtml(): String {
        val sb = StringBuilder("<html><div>")
        sb.append("<span style='font-size:20pt'>${escape(stepHeader())}</span>")
        if (task == Task.STRUCTURE) sb.append("<br><span style='font-size:13pt;color:${Palette.hex(Palette.textSecondary)}'>Plan: ${escape(scenario!!.plan.name)}</span>")
        sb.append("<br>")
        steps.forEachIndexed { i, st ->
            val (mark, color, weight) = when {
                recording && i < stepIndex -> Triple("✓ ", Palette.textSecondary, "normal")
                recording && i == stepIndex -> Triple("➜ ", Palette.accent, "bold")
                else -> Triple("${i + 1}. ", Palette.text, "normal")
            }
            sb.append("<br><span style='font-size:16pt;font-weight:$weight;color:${Palette.hex(color)}'>$mark${escape(st)}</span>")
        }
        return sb.append("</div></html>").toString()
    }

    private fun setStatus(t: String, c: Color = Palette.textSecondary) { status.foreground = c; status.setHtml(t, 740) }

    private fun setReady(keepStatus: Boolean = false) {
        recording = false; analyzing = false
        mainBtn.isEnabled = true
        mainBtn.text = "●  Zaczynam mówić"
        timer.text = " "
        if (keepStatus) return
        setStatus(when (task) {
            Task.CATEGORY, Task.LETTER -> "Gdy naciśniesz przycisk, ruszy minuta."
            Task.SPAN -> "Posłuchaj zdania (możesz odtworzyć jeszcze raz), potem naciśnij przycisk i powtórz."
            Task.AUTOMATIC -> "Mów płynnie, bez pośpiechu – jak piosenkę, którą znasz na pamięć."
            Task.OPENING -> "Pierwsze zdanie = miejsce, czas albo akcja. Np. „Była trzecia w nocy, gdy…”"
            Task.SENSES -> "Mów o tym, co było widać, słychać, czuć – zapachy, smaki, ciepło i zimno."
            Task.SMALL_TALK -> "Odpowiedz, dorzuć coś od siebie i zapytaj o coś, co zaprasza do opowieści."
            Task.OPEN_QUESTION -> "Zacznij od „Co…”, „Jak…”, „Dlaczego…” albo „Opowiedz…”."
            Task.INTRODUCE -> "Podpowiedź: ${intro!!.tip}"
            Task.PARAPHRASE -> "Zacznij od „Jeśli dobrze rozumiem…”, oddaj sens własnymi słowami i zadaj jedno pytanie."
            Task.BREATH -> "Naciśnij przycisk, weź spokojny wdech nosem (1–2 sekundy) i dopiero wtedy zacznij mówić."
            Task.WORD_INJECT -> "Zacznij opowiadać. Co ${SpontaneousContent.INJECT_EVERY_S} s pojawi się nowe słowo do wplecenia."
            Task.SIMILAR -> "Zaczynaj od „Oba…”, „Tak samo jak…”, „Też…” – im więcej podobieństw, tym lepiej."
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> SpontaneousContent.pubHint(task, pub ?: SpontaneousContent.Pub())
            Task.FREE -> "Zacznij od tematu, potem rozwinięcie i krótkie zakończenie. Możesz mówić do 5 minut – „Skończyłem” kończy nagranie."
            Task.FLOW -> "Mów bez zatrzymywania przez ok. minutę. Gdy brakuje słów – opisz to, co masz najbliżej."
            Task.EXPLAIN -> "Najpierw jedno zdanie, o co chodzi. Potem kroki: „najpierw…, potem…, na koniec…”."
            Task.COMPLIMENT -> "Podziękuj, nie zbywaj i dopowiedz coś od siebie."
            Task.PRAISE -> "Powiedz, co dokładnie ktoś zrobił i co to dla Ciebie znaczyło."
            Task.NAME -> "Posłuchaj, jak się przedstawia. Odpowiedz z imieniem, nawiąż do tego, co usłyszałeś, i zapytaj o coś."
            Task.STORY_START -> "Opowiadaj dalej: co się stało, kto się pojawił, jak się skończyło."
            Task.PUNCHLINE -> "Przeczytaj na głos. Przed wyróżnioną puentą – krótka pauza."
            Task.YES_AND -> "Zacznij od „Tak, i…” – rozwiń pomysł, dorzuć coś od siebie."
            Task.WRONG_NAME -> "Nie zastanawiaj się – mów pierwsze, co przyjdzie do głowy. Pomyłki są tu celem!"
            Task.BREVITY -> "Mów, a gdy skończysz – naciśnij „Skończyłem”."
            else -> if (isSteps()) "Przejrzyj plan. W trakcie mówienia naciskaj przycisk przy każdym kolejnym kroku."
                else "Zastanów się chwilę, potem naciśnij przycisk i mów. Skończ przyciskiem „Skończyłem” (albo po 8 s ciszy)."
        })
    }

    /** Lektor: czyta polecenie (zawsze – przy zadaniach „ze słuchu”, w pozostałych tylko po naciśnięciu „Posłuchaj”). */
    private fun readTask(force: Boolean) {
        val always = task in setOf(Task.RETELL, Task.SUMMARY, Task.YES_AND, Task.SMALL_TALK, Task.CALM_REPLY, Task.SPAN, Task.AUTOMATIC,
            Task.RALLY, Task.PARAPHRASE, Task.BREATH, Task.COMPLIMENT, Task.NAME, Task.AUDIENCE_Q)
        if (!force && !always) return
        if (!Tts.available) {
            if (task == Task.RETELL || task == Task.SUMMARY) { textVisible = true; showPrompt() }
            if (task == Task.SPAN) { prompt.text = html("Zdanie do powtórzenia (brak lektora – przeczytaj, potem powiedz z pamięci):\n\n$spanSentence") }
            return
        }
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
        Tts.speak(text, rate = if (task == Task.SPAN) -2 else -1)
    }

    // ------------------------------------------------------------ nagrywanie

    private fun onMain() {
        when {
            analyzing -> {}
            recording && isSteps() && stepIndex < steps.size - 1 -> nextStep()
            recording -> { userStopped = true; recorder?.stop() }
            else -> startRecording()
        }
    }

    private fun nextStep() {
        stepIndex++
        stepTimes.add(System.currentTimeMillis() - recordStart)
        prompt.text = stepsHtml()
        mainBtn.text = if (stepIndex < steps.size - 1) "➜  Dalej: ${shortStep(steps[stepIndex + 1])}" else "■  Skończyłem"
    }

    private fun startRecording() {
        Tts.stop(); Sound.stop()
        val my = ++token
        val timed = task == Task.CATEGORY || task == Task.LETTER
        val isWrong = task == Task.WRONG_NAME
        val vad = if (isWrong) LiveVad(onStart = { App.ui { if (my == token) wnSpeechStart() } }, onEnd = { App.ui { if (my == token) wnSpeechEnd() } }) else null
        userStopped = false
        val rec = Recorder(
            endSilenceMs = when { timed -> CATEGORY_MS + 1000; isWrong -> SpontaneousContent.WRONG_NAME_MS + 1000; task == Task.FREE -> FREE_SILENCE_MS; else -> THINK_SILENCE_MS },
            maxMs = when { timed -> CATEGORY_MS; isWrong -> SpontaneousContent.WRONG_NAME_MS; task == Task.OPENING -> OPENING_MS; task == Task.FREE -> FREE_MAX_MS; task == Task.MAIN_MESSAGE -> 180_000; else -> MAX_MS },
            noSpeechMs = 10_000,
            onFrame = { db, _ -> vad?.feed(db); App.ui { if (my == token) meter.setLevel(db) } },
            onDone = { r -> App.ui { if (my == token) onRecorded(r) } })
        recorder = rec
        if (!rec.start()) return
        recording = true
        recordStart = System.currentTimeMillis()
        mainBtn.text = "■  Skończyłem"
        setStatus(when {
            timed -> "Wymieniaj słowa!"
            isWrong -> "Szybko, źle, dalej!"
            isSteps() -> "Mów… Przycisk = następny krok."
            else -> "Mów… Naciśnij „Skończyłem”, gdy zakończysz."
        }, Palette.accent)
        if (isSteps()) {
            stepIndex = 0; stepTimes.clear(); stepTimes.add(0L)
            prompt.text = stepsHtml()
            mainBtn.text = "➜  Dalej: ${shortStep(steps[1])}"
        }
        if (task == Task.WORD_INJECT) { injectShown = 1; prompt.text = injectHtml() }
        if (isWrong) {
            wnPool = ArrayDeque(SpontaneousContent.THINGS.shuffled())
            wnShown.clear(); wnReactions.clear(); wnSkipped = 0
            wnNext()
        }
        Timer(200) { t ->
            if (my != token || !recording) { (t.source as Timer).stop(); return@Timer }
            val sec = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
            if (task == Task.WORD_INJECT) {
                val n = (sec / SpontaneousContent.INJECT_EVERY_S + 1).coerceAtMost(injectWords.size)
                if (n > injectShown) { injectShown = n; prompt.text = injectHtml() }
            }
            timer.text = when {
                timed -> "${(CATEGORY_MS / 1000 - sec).coerceAtLeast(0)} s"
                isWrong -> "${(SpontaneousContent.WRONG_NAME_MS / 1000 - sec).coerceAtLeast(0)} s"
                task == Task.OPENING -> "${(OPENING_MS / 1000 - sec).coerceAtLeast(0)} s"
                else -> "%d:%02d".format(sec / 60, sec % 60)
            }
        }.start()
    }

    private fun onRecorded(r: Recording) {
        recorder = null
        val endMs = System.currentTimeMillis() - recordStart
        wnTimer?.stop()
        wnAwaiting = false
        val shownThings = wnShown.toList()
        if (task == Task.WRONG_NAME) { wnCurrent = null; showPrompt() }
        if (r.error != null) { setReady(); setStatus("Błąd mikrofonu: ${r.error.message}", Palette.bad); return }
        if (!r.speechDetected) {
            setReady(); showPrompt()
            setStatus("Nie usłyszałem głosu. Mów głośniej albo bliżej mikrofonu i spróbuj jeszcze raz.", Palette.warn); return
        }
        lastRaw = r.raw
        recording = false
        analyzing = true
        mainBtn.isEnabled = false
        timer.text = " "
        setStatus("Analizuję…")
        val t = task
        val ctx = Analysis(t, question, words3, category, story)
        when (t) {
            Task.INTRODUCE -> { ctx.header = intro!!.situation; ctx.introKind = intro!!.kind; ctx.example = intro!!.tip }
            Task.PARAPHRASE -> ctx.header = paraLine
            Task.WORD_INJECT -> { ctx.header = injectTopic; ctx.words3 = injectWords.take(injectShown.coerceAtLeast(1)) }
            Task.STORY_START -> ctx.header = storyStart
            Task.SIMILAR -> ctx.header = similarPair
            Task.EXPLAIN -> ctx.header = explainTopic
            Task.FREE -> ctx.header = freeTopic
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> { ctx.pub = pub; ctx.header = SpontaneousContent.pubHeader(task, pub ?: SpontaneousContent.Pub()) }
            Task.COMPLIMENT -> ctx.header = compliment
            Task.PRAISE -> ctx.header = praiseSit
            Task.NAME -> { ctx.header = nameIntro.second; ctx.name = nameIntro.first }
            Task.BREATH -> if (r.speechStartSec >= 0) ctx.breathDelay = r.speechStartSec
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE, Task.MORAL, Task.JOIN, Task.GOODBYE -> {
                ctx.header = when (t) { Task.RALLY -> rallyLine; Task.MORAL -> moralTopic; else -> stepHeader() }
                ctx.planName = if (t == Task.STRUCTURE) scenario!!.plan.name else if (t == Task.SELL) SpontaneousContent.PLAN_PSB.name else ""
                ctx.steps = steps
                val end = (if (userStopped) endMs else endMs - THINK_SILENCE_MS).coerceAtLeast(stepTimes.last() + 1)
                ctx.stepSec = (stepTimes + end).zipWithNext { a, b -> (b - a) / 1000.0 }
            }
            Task.BREVITY -> { ctx.header = brevityTopic; ctx.brevityPrev = brevityCounts.toList() }
            Task.YES_AND -> ctx.header = yesAnd
            Task.SUMMARY -> { ctx.header = ramble!!.title; ctx.story = ramble }
            Task.OPENING -> ctx.header = openingTopic
            Task.SENSES -> ctx.header = sensesTopic
            Task.SMALL_TALK -> ctx.header = smallTalk
            Task.OPEN_QUESTION -> { ctx.header = openQ!!.closed; ctx.example = openQ!!.example }
            Task.PUNCHLINE -> { ctx.header = joke!!.setup + " … " + joke!!.punch; ctx.joke = joke }
            Task.LETTER -> ctx.header = letter
            Task.SPAN -> ctx.header = spanSentence
            Task.AUTOMATIC -> { ctx.header = series!!.prompt; ctx.series = series }
            Task.WRONG_NAME -> { ctx.things = shownThings; ctx.reactions = wnReactions.toList(); ctx.skipped = wnSkipped }
            Task.PICTURE -> ctx.pictureCredit = unsplashPhoto?.takeIf { useUnsplash }?.let { "Unsplash: ${it.author} (${it.query})" } ?: photo?.name
            else -> {}
        }
        val interim = t == Task.BREVITY && brevityRound < SpontaneousContent.BREVITY_TARGETS.size - 1
        val zone = App.getSharedPreferences("voice", 0).getFloat("zone", -26f).toDouble()
        val my = token
        App.worker.execute {
            val a = runCatching { SpontaneousAnalyzer.analyze(ctx, r.pcmForVosk, r.raw, zone) }.getOrNull()
            if (a != null && !interim && t != Task.SPAN) {
                a.historyTime = runCatching { SpontaneousHistory.append(App, t, a.metrics, a.score, a.detail) }.getOrNull()
                a.llmSlot = SpeechLlm.enabled(App) && SpeechLlm.applies(a)
            }
            App.ui {
                if (my != token) return@ui
                when {
                    a == null -> { setReady(); setStatus("Błąd analizy. Spróbuj jeszcze raz.", Palette.warn) }
                    interim -> brevityNextRound(a.metrics.wordCount)
                    t == Task.SPAN -> spanAfter(a)
                    else -> showResults(a)
                }
            }
        }
    }

    private fun brevityNextRound(words: Int) {
        val target = SpontaneousContent.BREVITY_TARGETS[brevityRound]
        brevityCounts.add(words)
        brevityRound++
        showPrompt()
        setReady(keepStatus = true)
        val next = SpontaneousContent.BREVITY_TARGETS[brevityRound]
        val ok = kotlin.math.abs(words - target) <= maxOf(3, target / 4)
        setStatus("Runda $brevityRound: $words słów (cel ok. $target) ${if (ok) "✓" else ""}\nTeraz to samo w ok. $next słowach.", if (ok) Palette.good else Palette.warn)
        Tts.speak("Teraz to samo w około $next słowach.")
    }

    private fun spanAfter(a: Analysis) {
        val ok = a.spanScore >= 0.8
        spanLog.add(Triple(spanSentence, ok, a.heard))
        var finished = false
        if (ok) { spanBest = maxOf(spanBest, spanLen); spanFails = 0; if (spanLen >= 12) finished = true else spanLen++ }
        else { spanFails++; if (spanFails >= 2) finished = true }
        if (finished) {
            a.score = spanBest.toDouble()
            a.spanLog = spanLog.toList()
            a.detail = "najdłuższe: $spanBest słów"
            App.worker.execute { runCatching { SpontaneousHistory.append(App, Task.SPAN, a.metrics, a.score, a.detail) } }
            showResults(a)
            return
        }
        pickSpanSentence()
        showPrompt()
        setReady(keepStatus = true)
        setStatus(if (ok) "✓ Dobrze! Teraz zdanie z $spanLen słów." else "Nie całkiem. Jeszcze jedna próba – zdanie z $spanLen słów.",
            if (ok) Palette.good else Palette.warn)
        val my = token
        Timer(1500) { if (my == token && !recording) readTask(true) }.apply { isRepeats = false; start() }
    }

    // ------------------------------------------------------------ zła nazwa

    private fun wnNext() {
        if (!recording) return
        if (wnPool.isEmpty()) wnPool = ArrayDeque(SpontaneousContent.THINGS.shuffled())
        val t = wnPool.removeFirst()
        wnCurrent = t
        wnShown.add(t)
        wnShownAt = System.currentTimeMillis()
        wnAwaiting = true
        showPrompt()
        wnTimer?.stop()
        wnTimer = Timer(5000) { if (recording && wnAwaiting && wnCurrent === t) { wnSkipped++; wnNext() } }.apply { isRepeats = false; start() }
    }

    private fun wnSpeechStart() {
        if (!recording || !wnAwaiting) return
        wnAwaiting = false
        wnTimer?.stop()
        wnReactions.add(System.currentTimeMillis() - wnShownAt)
    }

    private fun wnSpeechEnd() {
        if (!recording || wnAwaiting) return
        val my = wnCurrent
        Timer(150) { if (wnCurrent === my) wnNext() }.apply { isRepeats = false; start() }
    }

    /** Wykrywanie mowy na żywo (ramki 20 ms) – próg względem szumu tła. */
    private class LiveVad(val onStart: () -> Unit, val onEnd: () -> Unit) {
        private var n = 0; private var acc = 0.0; private var noise = -60.0
        private var on = false; private var run = 0; private var sil = 0
        fun feed(db: Double) {
            n++
            if (n <= 10) { acc += db; if (n == 10) noise = (acc / 10).coerceIn(-80.0, -42.0); return }
            if (!on) {
                if (db > noise + 12) { if (++run >= 3) { on = true; run = 0; sil = 0; onStart() } }
                else { run = 0; if (db < noise + 6) noise = (noise * 0.98 + db * 0.02).coerceIn(-80.0, -42.0) }
            } else {
                if (db < noise + 8) { if (++sil >= 15) { on = false; sil = 0; onEnd() } } else sil = 0
            }
        }
    }

    // ------------------------------------------------------------ wyniki

    private fun showResults(a: Analysis) {
        analyzing = false
        body.removeAll()
        val col = column()
        var grid: CardGrid? = null
        for (item in SpontaneousAnalyzer.report(a)) {
            if (item is SpontaneousAnalyzer.Item.Slot) {
                grid = null
                val box = JPanel().apply {
                    layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS)
                    isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
                }
                col.add(box)
                startLlm(a, box)
            } else grid = addItem(col, item, grid)
        }
        col.add(gap(14))
        playBtn.isEnabled = lastRaw != null
        col.add(row(playBtn,
            RoundButton("Powtórz", primary = true).apply { addActionListener { showTask() } },
            RoundButton("Następne").apply { addActionListener { newContent(); showTask() } },
            RoundButton("‹  Lista zadań").apply { addActionListener { showMenu() } }))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    /** Dodaje element raportu. Kolejne karty trafiają do wspólnej siatki – zwraca ją (albo null po innym elemencie). */
    private fun addItem(col: JPanel, item: SpontaneousAnalyzer.Item, grid: CardGrid? = null): CardGrid? {
        when (item) {
            is SpontaneousAnalyzer.Item.Line -> {
                if (item.top > 0) col.add(gap(item.top))
                col.add(wrapLabel(plain(item.text), item.size.toInt(), toneColor(item.tone), item.bold, width = 760))
            }
            is SpontaneousAnalyzer.Item.Segs -> {
                if (item.top > 0) col.add(gap(item.top))
                col.add(htmlLabel(segsHtml(item.segs), item.size.toInt(), width = 760))
            }
            is SpontaneousAnalyzer.Item.Card -> {
                val g = grid ?: CardGrid().also { col.add(gap(8)); col.add(it) }
                g.addCard(resultCard(item.label, plain(item.value), plain(item.comment), toneColor(item.tone)))
                return g
            }
            SpontaneousAnalyzer.Item.Slot -> {}
        }
        return null
    }

    /** Ocena składni i sensu przez model językowy – w osobnym wątku (sieć), wynik trafia do [box]. */
    private fun startLlm(a: Analysis, box: JPanel) {
        SpeechLlm.waitingItems().forEach { addItem(box, it) }
        val my = token
        val cfg = SpeechLlm.config(App)
        Thread {
            val r = runCatching { SpeechLlm.analyze(cfg, a) }
            r.getOrNull()?.let { fb ->
                a.historyTime?.let { tm -> runCatching { SpontaneousHistory.amend(App, tm, a.task.name, SpeechLlm.historyValues(fb)) } }
            }
            App.ui {
                if (my != token) return@ui
                box.removeAll()
                var g: CardGrid? = null
                r.onSuccess { fb -> SpeechLlm.items(fb).forEach { g = addItem(box, it, g) } }
                    .onFailure { e -> SpeechLlm.errorItems(e.message ?: "brak połączenia").forEach { g = addItem(box, it, g) } }
                box.revalidate(); box.repaint()
                body.revalidate(); body.repaint()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun stopAll() {
        token++
        recorder?.cancel(); recorder = null
        recording = false; analyzing = false
        wnTimer?.stop()
        Tts.stop(); Sound.stop()
    }

    override fun close() { stopAll() }
}

fun toneColor(t: pl.treningwymowy.app.Tone): Color = when (t) {
    pl.treningwymowy.app.Tone.TEXT -> Palette.text
    pl.treningwymowy.app.Tone.SECONDARY -> Palette.textSecondary
    pl.treningwymowy.app.Tone.GOOD -> Palette.good
    pl.treningwymowy.app.Tone.WARN -> Palette.warn
    pl.treningwymowy.app.Tone.BAD -> Palette.bad
    pl.treningwymowy.app.Tone.ACCENT -> Palette.accent
}

/** Kolorowane fragmenty tekstu → HTML. */
fun segsHtml(segs: List<pl.treningwymowy.app.Seg>): String = segs.joinToString("") { g ->
    val txt = plain(g.text)
    val core = txt.trimEnd()
    var t = escape(core)
    if (g.bold) t = "<b>$t</b>"
    if (g.underline) t = "<u>$t</u>"
    "<span style='color:${Palette.hex(toneColor(g.tone))}'>$t</span>" + txt.substring(core.length)
}

/**
 * Okna Javy nie pokazują kolorowych emoji – zamieniamy popularne znaczki na zwykłe symbole, resztę emoji pomijamy.
 */
fun plain(s: String): String {
    val r = arrows(s).replace("✅", "✓").replace("❌", "✗").replace("➖", "–").replace("🎉", "").replace("⏸", "")
    val sb = StringBuilder()
    var i = 0
    while (i < r.length) {
        val cp = r.codePointAt(i)
        val skip = cp >= 0x1F000 || cp in 0x2600..0x27BF && cp != 0x2713 && cp != 0x2717 || cp == 0xFE0F || cp == 0x200D || cp in 0x2B00..0x2BFF
        if (!skip) sb.appendCodePoint(cp)
        i += Character.charCount(cp)
    }
    return sb.toString().replace(Regex("^\\s+"), "").replace(Regex(" {3,}"), "  ")
}

/** Ukośnych strzałek ↗ ↘ nie ma w czcionce Segoe UI (wychodzi pusty kwadrat) – zamieniamy na ↑ ↓. */
fun arrows(s: String): String = s.replace("↗", "↑").replace("↘", "↓")
