package pl.lepszamowa.desktop

import pl.treningwymowy.app.SentenceMatcher
import pl.treningwymowy.app.SpontaneousContent
import pl.treningwymowy.app.SpontaneousHistory
import pl.treningwymowy.app.StrokeContent
import pl.treningwymowy.app.StrokeContent.ClearLevel
import pl.treningwymowy.app.StrokeContent.Pic
import pl.treningwymowy.app.VoiceContent
import pl.treningwymowy.app.VoskEngine
import pl.treningwymowy.app.WordMatcher
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Dimension
import java.awt.GridLayout
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.SwingConstants
import javax.swing.Timer
import kotlin.math.roundToInt

/**
 * „Po udarze” na Windows – te same ćwiczenia co w telefonie ([StrokeContent]): szukanie słów, czasowniki i zdania,
 * apraksja (drille, „patrz–słuchaj–mów”, terapia melodyczna, mowa automatyczna), skrypty, tablica, porady dla opiekuna,
 * rozumienie, czytanie, pisanie, wyraźna mowa krok po kroku, ustawienia i raport. Wyniki trafiają do tej samej historii
 * (te same klucze co w telefonie), więc działają „Postępy”, raport i wysyłanie na serwer.
 *
 * [startScreen] i [demo] – do zrzutów ekranu (otwarcie konkretnego ekranu bez sprawdzania modelu mowy).
 */
class StrokeScreen(
    private val win: MainWindow,
    private val startScreen: String? = null,
    private val demo: Boolean = false
) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    private val prefs = App.getSharedPreferences("stroke", 0)
    private val body = JPanel(BorderLayout()).apply { background = Palette.bg }
    private val titleLabel = JLabel("Po udarze", SwingConstants.CENTER).apply { font = Fonts.bold(22); foreground = Palette.accent }
    private var backAction: () -> Unit = { win.showHome() }
    private var gen = 0
    private var recorder: Recorder? = null
    private var lastRaw: ShortArray? = null
    private var status: JLabel = wrapLabel(" ", 16, Palette.textSecondary, width = W)
    private var timer: Timer? = null

    private val big get() = prefs.getBoolean("big", true)
    private val caregiver get() = prefs.getBoolean("caregiver", false)
    private val longWait get() = prefs.getBoolean("longWait", true)
    private val slow get() = prefs.getBoolean("slow", true)
    private val sessionLen get() = prefs.getInt("session", 8)
    private fun fs(n: Int) = if (big) (n * 1.2).roundToInt() else n

    companion object {
        private const val W = 820
        /** Emoji czcionką Windows (jednobarwne) – w etykietach i przyciskach HTML. */
        private val SUBST = mapOf("👍" to "✔", "👎" to "✘", "🤷" to "?")
        fun emo(e: String, px: Int): String {
            SUBST[e]?.let { return "<span style='font-family:\"Segoe UI Symbol\";font-size:${px}px'>$it</span>" }
            return "<span style='font-family:\"Segoe UI Emoji\";font-size:${px}px'>${escape(e)}</span>"
        }
    }

    init {
        background = Palette.bg
        add(JPanel(BorderLayout()).apply {
            background = Palette.bg
            border = BorderFactory.createEmptyBorder(12, 18, 4, 18)
            add(RoundButton("‹  Wróć", size = 15).apply { addActionListener { backAction() } }, BorderLayout.WEST)
            add(titleLabel, BorderLayout.CENTER)
            add(javax.swing.Box.createHorizontalStrut(110), BorderLayout.EAST)
        }, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
    }

    override fun close() { stopAudio() }

    // ================================================================== widoki

    private fun show(title: String, back: () -> Unit, build: (JPanel) -> Unit) {
        gen++
        stopAudio()
        backAction = back
        titleLabel.text = title
        status = wrapLabel(" ", fs(15), Palette.textSecondary, width = W)
        body.removeAll()
        val col = column()
        col.border = BorderFactory.createEmptyBorder(10, 40, 24, 40)
        build(col)
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    private fun JPanel.text(t: String, size: Int = 17, c: Color = Palette.text, bold: Boolean = false) =
        wrapLabel(t, fs(size), c, bold, W).also { add(it) }

    private fun JPanel.hint(t: String) = text(t, 14, Palette.textSecondary)
    private fun JPanel.head(t: String) = text(plain(t), 19, Palette.accent, bold = true)
    private fun JPanel.pic(e: String, px: Int = 110) = JLabel(EmojiIcon(e, px)).apply { alignmentX = Component.LEFT_ALIGNMENT }.also { add(it) }
    private fun JPanel.space(h: Int = 8) { add(gap(h)) }

    private fun btn(label: String, primary: Boolean = false, action: () -> Unit) =
        RoundButton(plain(label), primary, fs(17)).apply { addActionListener { action() } }

    private fun JPanel.buttons(vararg b: JComponent) { add(row(*b)) }

    /** Przycisk z obrazkiem (emoji) i opcjonalnym podpisem. */
    private fun picButton(e: String, label: String? = null, px: Int = 52, action: () -> Unit): JButton =
        RoundButton(label?.let { "<html><center>${escape(it)}</center></html>" } ?: "", size = fs(16)).apply {
            icon = EmojiIcon(e, px)
            horizontalTextPosition = SwingConstants.CENTER
            verticalTextPosition = SwingConstants.BOTTOM
            preferredSize = Dimension(if (label != null) 230 else 170, if (label != null) 140 else 120)
            addActionListener { action() }
        }

    private fun grid(cols: Int, items: List<JComponent>): JPanel = JPanel(GridLayout(0, cols, 12, 12)).apply {
        isOpaque = false
        alignmentX = Component.LEFT_ALIGNMENT
        items.forEach { add(it) }
        maximumSize = Dimension(Int.MAX_VALUE, preferredSize.height)
    }

    private fun box(col: JPanel): JPanel = column().apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT; col.add(this) }

    private fun JPanel.refresh() { revalidate(); repaint() }

    private fun setStatus(t: String, c: Color = Palette.textSecondary) { status.foreground = c; status.setHtml(t, W) }

    private fun String.cap() = replaceFirstChar { it.uppercase() }
    private fun pct(a: Int, n: Int) = if (n == 0) 0.0 else 100.0 * a / n

    // ================================================================== dźwięk i rozpoznawanie

    private fun speak(t: String, then: (() -> Unit)? = null) {
        val g = gen
        Tts.speak(t, if (slow) -4 else -1) { if (then != null) App.ui { if (g == gen) then() } }
    }

    private fun stopAudio() {
        recorder?.cancel(); recorder = null
        timer?.stop(); timer = null
        Tts.stop(); Sound.stop(); Synth.stop()
    }

    private fun needModel(then: () -> Unit) {
        if (demo || ModelState.ready) then()
        else JOptionPane.showMessageDialog(this, ModelState.message.ifEmpty { "Rozpoznawanie mowy jeszcze się przygotowuje – chwilę." })
    }

    private fun listen(long: Boolean, onRec: (Recording?) -> Unit) {
        Tts.stop(); Sound.stop()
        recorder?.cancel()
        val g = gen
        val end = if (long) 2500 else if (longWait) 2000 else 1200
        val rec = Recorder(end, if (long) 90_000 else 20_000, if (longWait) 15_000 else 8_000,
            onSpeechStart = { App.ui { if (g == gen) setStatus("Słucham…", Palette.accent) } },
            onDone = { r ->
                App.ui {
                    if (g == gen) {
                        recorder = null
                        when {
                            r.error != null -> { setStatus("Błąd mikrofonu: ${r.error.message}", Palette.bad); onRec(null) }
                            !r.speechDetected -> { setStatus("Nie usłyszałem głosu – spróbuj jeszcze raz, bliżej mikrofonu.", Palette.warn); onRec(null) }
                            else -> { lastRaw = r.raw; setStatus("Sprawdzam…"); onRec(r) }
                        }
                    }
                }
            })
        if (rec.start()) { recorder = rec; setStatus("Mów teraz… (nagrywanie skończy się samo po chwili ciszy)", Palette.accent) }
        else setStatus("Nie udało się włączyć mikrofonu.", Palette.bad)
    }

    private val emptyHyp get() = VoskEngine.Hypothesis("", null, emptyList(), emptyList())

    private fun hear(long: Boolean = false, grammar: Collection<String>? = null,
                     cb: (free: VoskEngine.Hypothesis, limited: VoskEngine.Hypothesis?) -> Unit) {
        listen(long) { r ->
            if (r == null) return@listen
            val g = gen
            App.worker.execute {
                val free = runCatching { VoskEngine.recognizeFree(r.pcmForVosk) }.getOrElse { emptyHyp }
                val lim = grammar?.let { gr -> runCatching { VoskEngine.recognize(r.pcmForVosk, gr) }.getOrNull() }
                App.ui { if (g == gen) { setStatus(" "); cb(free, lim) } }
            }
        }
    }

    private fun words(h: VoskEngine.Hypothesis) = h.words.filter { it.isNotBlank() && !it.contains("[unk]") }

    private fun sentenceScore(target: String, h: VoskEngine.Hypothesis): Double {
        if (words(h).isEmpty()) return 0.0
        return SentenceMatcher.evaluate(target, h.words, h.wordConfidences).score * 100.0
    }

    private fun containsAny(h: VoskEngine.Hypothesis, forms: List<String>): Boolean {
        val heard = WordMatcher.normalize(h.text)
        return forms.any { f ->
            val n = WordMatcher.normalize(f)
            n.isNotEmpty() && (" $heard ".contains(" $n ") || words(h).any { WordMatcher.similarity(it, f) >= 0.8f })
        }
    }

    private fun heardLine(h: VoskEngine.Hypothesis, into: JPanel) {
        val t = words(h).joinToString(" ")
        into.hint(if (t.isBlank()) "Usłyszałem: (nic wyraźnego)" else "Usłyszałem: „$t”")
    }

    /** Werdykt próby; w trybie opiekuna ostatnie słowo ma opiekun. */
    private fun judge(into: JPanel, auto: Boolean, msg: String, next: (Boolean) -> Unit) {
        into.text((if (auto) "✓ " else "• ") + msg, 18, if (auto) Palette.good else Palette.warn, bold = true)
        if (caregiver) {
            into.hint("Opiekun – oceń, czy było dobrze (rozpoznawanie mowy może się mylić):")
            into.buttons(btn("✓ Dobrze", true) { next(true) }, btn("✗ Jeszcze nie") { next(false) })
        } else into.buttons(btn("Dalej  ›", true) { next(auto) })
        into.buttons(btn("Odsłuchaj siebie") { lastRaw?.let { Sound.play(it) } })
        into.refresh()
    }

    private fun save(key: String, values: Map<String, Double?>, detail: String) {
        runCatching { SpontaneousHistory.appendGeneric(App, key, values, detail) }
    }

    private fun summary(title: String, lines: List<String>, again: () -> Unit, back: () -> Unit) =
        show(title, back) { col ->
            col.head("$title – podsumowanie")
            lines.forEach { col.text(it) }
            col.space()
            col.hint("Wynik zapisał się w „Postępach” i w raporcie dla logopedy.")
            col.space()
            col.buttons(btn("Jeszcze raz", true) { again() }, btn("Wróć") { back() })
        }

    // ================================================================== menu modułu

    private fun showHub(): Unit = show("Po udarze", { win.showHome() }) { col ->
        col.text("Ćwiczenia przy afazji, apraksji mowy i dyzartrii po udarze. Ćwicz krótko i często – jeśli coś męczy, " +
            "zrób przerwę. Ustal z logopedą, które ćwiczenia są dla Ciebie.", 15, Palette.textSecondary)
        fun section(name: String, hue: Pair<Color, Color>, vararg tiles: Triple<String, String, () -> Unit>) {
            col.space(12)
            col.add(sectionHeader(name, "", hue))
            col.space(6)
            col.add(TileGrid(minTile = 300, maxCols = 3, tileHeight = 112).apply {
                tiles.forEach { (icon, title, action) -> add(Tile(icon, title, "", hue, big = false) { action() }) }
            })
        }
        section("Szukanie słów", Hues.TEAL,
            Triple("🖼", "Nazywanie z podpowiedziami", ::startNaming),
            Triple("🧩", "Cechy znaczenia", ::startSfa),
            Triple("🔤", "Cechy brzmienia", ::startPca))
        section("Czasowniki i zdania", Hues.BLUE,
            Triple("🔗", "Sieć czasownika: kto? co?", ::startVnest),
            Triple("➕", "Rozbuduj zdanie", ::startRet),
            Triple("🔄", "Odmiana", ::startInflect))
        section("Planowanie ruchów mowy (apraksja)", Hues.VIOLET,
            Triple("🥁", "Drille – 10 słów", ::chooseDrillSound),
            Triple("👀", "Patrz, słuchaj, mów razem", ::startImitate),
            Triple("🎶", "Terapia melodyczna", ::startMit),
            Triple("🔁", "Mowa automatyczna", ::startAuto))
        section("Mowa w codziennych sytuacjach", Hues.AMBER,
            Triple("📜", "Moje skrypty", ::showScripts),
            Triple("🗂", "Tablica i karta „Mam afazję”", ::showBoard),
            Triple("🤝", "Dla opiekuna – porady", ::showCaregiver))
        section("Rozumienie, czytanie, pisanie", Hues.ROSE,
            Triple("👂", "Rozumienie ze słuchu", ::chooseComprehension),
            Triple("📖", "Czytanie", ::chooseReading),
            Triple("✏", "Pisanie", ::chooseWriting))
        section("Wyraźna mowa i wyniki", Hues.GREEN,
            Triple("🪜", "Wyraźna mowa krok po kroku", ::showClearStairs),
            Triple("⚙", "Tryb „po udarze” – ustawienia", ::showSettings),
            Triple("📋", "Raport dla logopedy", ::showReport))
    }

    /** Ekran z przykładowym stanem – do zrzutów ekranu. */
    private fun openScreen(screen: String) {
        fun pic(n: String) = StrokeContent.picByName(n) ?: StrokeContent.PICS.first()
        when (screen) {
            "naming" -> { nItems = listOf(pic("parasol"), pic("czajnik"), pic("rower")); nIdx = 0; nCue = 2; nRes.clear(); showNaming(null) }
            "mit" -> { mItems = listOf(StrokeContent.MIT[0]); mIdx = 0; mStep = 2; showMit() }
            "drill" -> { dSound = "p"; dSets = StrokeContent.drillSets("p"); dIdx = 0; showDrill() }
            "board" -> showBoard()
            "comp" -> { cMode = 0; cIdx = 0; cGood = 0; cTotal = 0; showComp() }
            "script" -> practiceScript(1, 2)
            "report" -> showReport()
            "settings" -> showSettings()
            else -> showHub()
        }
    }

    // ================================================================== nazywanie z drabinką podpowiedzi

    private class NameRes(val pic: Pic, val cue: Int, val err: String)

    private var nItems: List<Pic> = emptyList()
    private var nIdx = 0
    private var nCue = 0
    private var nFirstErr = ""
    private val nRes = ArrayList<NameRes>()
    private val cueNames = listOf("bez podpowiedzi", "znaczenie", "pierwsza sylaba", "zdanie do dokończenia", "powtórzenie")

    private fun startNaming(): Unit = startNamingWith(null)

    private fun startNamingWith(items: List<Pic>?): Unit = needModel {
        nItems = items ?: StrokeContent.PICS.shuffled().take(sessionLen)
        nIdx = 0; nCue = 0; nFirstErr = ""; nRes.clear()
        showNaming(null)
    }

    private fun cueText(p: Pic, level: Int) = when (level) {
        1 -> "Podpowiedź: to ${p.cat.title}. ${p.use.cap()}."
        2 -> "Podpowiedź: zaczyna się na „${p.firstSyllable}…”"
        3 -> "Podpowiedź: ${p.sentence.replace("___", "…")}"
        else -> "Podpowiedź: powiedz za mną – ${p.name}"
    }

    private fun speakCue(p: Pic, level: Int) = speak(when (level) {
        1 -> "To ${p.cat.title}. ${p.use}."
        2 -> p.firstSyllable
        3 -> p.sentence.substringBefore("___").trim()
        else -> p.name
    })

    private fun showNaming(msg: String?) {
        val p = nItems[nIdx]
        show("Nazywanie", ::showHub) { col ->
            col.head("Nazywanie · ${nIdx + 1} z ${nItems.size}")
            col.pic(p.emoji)
            col.text("Jak to się nazywa?", 24, bold = true)
            for (l in 1..nCue) col.text(cueText(p, l), 18, Palette.accentDark)
            if (msg != null) col.text(msg, 16, Palette.warn)
            col.space()
            val fb = box(col)
            col.buttons(
                btn("●  Powiedz nazwę", true) { attemptName(p, fb) },
                btn("Podpowiedź") { if (nCue < 4) { nCue++; showNaming(null); speakCue(p, nCue) } },
                btn("Pomiń") { finishName(p, -1, nFirstErr.ifEmpty { "pominięte" }) })
            col.hint("Nie spiesz się. Podpowiedzi są coraz mocniejsze: znaczenie → pierwsza sylaba → zdanie → powtórzenie.")
            col.add(status)
        }
    }

    private fun attemptName(p: Pic, fb: JPanel) {
        fb.removeAll(); fb.refresh()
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
        val lines = arrayListOf("Nazwane bez podpowiedzi: ${nRes.count { it.cue == 0 }} z $n",
            "Nazwane z podpowiedzią: ${ok.count { it.cue > 0 }} z $n", "")
        nRes.forEach { r ->
            lines.add("${r.pic.name} – " + (if (r.cue >= 0) "✓ ${cueNames[r.cue]}" else "✗") +
                (if (r.err.isNotEmpty() && r.err != "pominięte") "  ·  ${r.err}" else ""))
        }
        val failed = nRes.filter { it.cue != 0 }.map { it.pic }
        summary("Nazywanie", lines, { startNamingWith(failed.ifEmpty { null }) }, ::showHub)
    }

    // ================================================================== cechy znaczenia (SFA)

    private var sfaPic: Pic? = null
    private var sfaStep = 0
    private var sfaAnswered = 0
    private var sfaNamed = 0
    private var sfaCount = 0
    private val sfaQuestions = listOf("Do jakiej grupy to należy?", "Do czego to służy? Co to robi?", "Gdzie to można spotkać?",
        "Jak to wygląda?", "Z czym ci się to kojarzy?")

    private fun sfaExample(p: Pic, step: Int) = when (step) {
        0 -> "To ${p.cat.title}."; 1 -> p.use.cap() + "."; 2 -> p.place.cap() + "."; 3 -> p.look.cap() + "."
        else -> "Na przykład: " + p.sentence.replace("___", p.name)
    }

    private fun startSfa(): Unit = needModel { sfaCount = 0; sfaAnswered = 0; sfaNamed = 0; nextSfa() }

    private fun nextSfa() {
        if (sfaCount >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_SFA, mapOf("named" to pct(sfaNamed, sfaCount), "features" to sfaAnswered.toDouble() / sfaCount,
                "items" to sfaCount.toDouble()), "")
            summary("Cechy znaczenia", listOf("Obrazki: $sfaCount", "Nazwane po opisaniu cech: $sfaNamed z $sfaCount",
                "Średnio opisanych cech: ${"%.1f".format(sfaAnswered.toDouble() / sfaCount)} z 5"), ::startSfa, ::showHub)
            return
        }
        sfaPic = StrokeContent.PICS.random(); sfaStep = 0; sfaCount++
        showSfa()
    }

    private fun showSfa() {
        val p = sfaPic ?: return
        show("Cechy znaczenia", ::showHub) { col ->
            col.head("Cechy znaczenia · obrazek $sfaCount")
            col.pic(p.emoji)
            for (s in 0 until minOf(sfaStep, 5)) col.hint("✓ ${sfaExample(p, s)}")
            val fb = box(col)
            if (sfaStep < sfaQuestions.size) {
                val q = sfaQuestions[sfaStep]
                col.text("${sfaStep + 1}/5  $q", 24, bold = true)
                col.buttons(
                    btn("●  Odpowiedz", true) {
                        fb.removeAll()
                        hear { free, _ ->
                            heardLine(free, fb)
                            if (words(free).isNotEmpty()) sfaAnswered++
                            fb.text("Przykładowa odpowiedź: ${sfaExample(p, sfaStep)}", 16, Palette.accentDark)
                            fb.buttons(btn("Dalej  ›", true) { sfaStep++; showSfa() })
                            fb.refresh()
                        }
                    },
                    btn("Przeczytaj pytanie") { speak(q) },
                    btn("Nie wiem") { fb.text("Przykład: ${sfaExample(p, sfaStep)}", 16, Palette.accentDark); fb.refresh(); speak(sfaExample(p, sfaStep)) },
                    btn("Następne pytanie") { sfaStep++; showSfa() })
                speak(q)
            } else {
                col.text("Teraz powiedz, co to jest.", 24, bold = true)
                col.buttons(
                    btn("●  Powiedz nazwę", true) {
                        fb.removeAll()
                        hear(grammar = StrokeContent.ALL_NAMES) { free, lim ->
                            val ok = containsAny(free, p.names) || lim?.let { containsAny(it, p.names) } == true
                            heardLine(free, fb)
                            judge(fb, ok, if (ok) "Tak – to ${p.name}!" else "To ${p.name}. Powiedz to jeszcze raz na głos.") { good ->
                                if (good) sfaNamed++
                                speak(p.name); nextSfa()
                            }
                        }
                    },
                    btn("Pokaż nazwę") { fb.text(p.name, 30, Palette.accentDark, bold = true); fb.refresh(); speak(p.name) })
            }
            col.add(status)
        }
    }

    // ================================================================== cechy brzmienia (PCA)

    private var pcaPic: Pic? = null
    private var pcaStep = 0
    private var pcaGood = 0
    private var pcaTotal = 0
    private var pcaNamed = 0
    private var pcaCount = 0

    private fun startPca(): Unit = needModel { pcaGood = 0; pcaTotal = 0; pcaNamed = 0; pcaCount = 0; nextPca() }

    private fun nextPca() {
        if (pcaCount >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_PCA, mapOf("features" to pct(pcaGood, pcaTotal), "named" to pct(pcaNamed, pcaCount),
                "items" to pcaCount.toDouble()), "")
            summary("Cechy brzmienia", listOf("Trafione cechy brzmienia: $pcaGood z $pcaTotal", "Nazwane: $pcaNamed z $pcaCount"),
                ::startPca, ::showHub)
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

    private fun choice(col: JPanel, options: List<String>, correct: String, onDone: (Boolean) -> Unit) {
        val fb = column().apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
        col.add(grid(4, options.distinct().shuffled().map { o ->
            RoundButton(o, size = fs(30)).apply {
                preferredSize = Dimension(150, 90)
                addActionListener {
                    val ok = o == correct
                    fb.removeAll()
                    fb.text(if (ok) "✓ Dobrze!" else "• Nie – poprawnie: $correct", 20, if (ok) Palette.good else Palette.warn, bold = true)
                    fb.buttons(btn("Dalej  ›", true) { onDone(ok) })
                    fb.refresh()
                }
            }
        }))
        col.space()
        col.add(fb)
    }

    private fun showPca() {
        val p = pcaPic ?: return
        fun next(ok: Boolean) { pcaTotal++; if (ok) pcaGood++; pcaStep++; showPca() }
        show("Cechy brzmienia", ::showHub) { col ->
            col.head("Cechy brzmienia · obrazek $pcaCount")
            col.pic(p.emoji)
            val letters = "abcdefghijklmnoprstuwz".map { it.toString() }
            when (pcaStep) {
                0 -> {
                    col.text("Na jaką głoskę zaczyna się nazwa?", 24, bold = true)
                    val c = firstSound(p.name)
                    choice(col, listOf(c) + letters.filter { it != c }.shuffled().take(3), c) { next(it) }
                }
                1 -> {
                    col.text("Ile sylab ma nazwa?", 24, bold = true)
                    col.hint("Możesz wystukać sylaby palcem na stole.")
                    choice(col, listOf("1", "2", "3", "4"), p.syllables.coerceAtMost(4).toString()) { next(it) }
                }
                2 -> {
                    col.text("Na jaką głoskę się kończy?", 24, bold = true)
                    val c = lastSound(p.name)
                    choice(col, listOf(c) + "aeiouykmnrszt".map { it.toString() }.filter { it != c }.shuffled().take(3), c) { next(it) }
                }
                3 -> {
                    col.text("Powiedz inne słowo, które zaczyna się tak samo („${firstSound(p.name)}…”).", 22, bold = true)
                    val fb = box(col)
                    col.buttons(
                        btn("●  Powiedz słowo", true) {
                            fb.removeAll()
                            hear { free, _ ->
                                heardLine(free, fb)
                                val ok = words(free).any { w ->
                                    firstSound(w) == firstSound(p.name) && p.names.none { WordMatcher.normalize(it) == WordMatcher.normalize(w) }
                                }
                                judge(fb, ok, if (ok) "Dobrze!" else "Spróbuj słowa na „${firstSound(p.name)}”") { next(it) }
                            }
                        },
                        btn("Pomiń") { next(false) })
                }
                else -> {
                    col.text("Teraz powiedz nazwę.", 24, bold = true)
                    col.hint("Zaczyna się na „${firstSound(p.name)}”, ma ${p.syllables} syl., kończy się na „${lastSound(p.name)}”.")
                    val fb = box(col)
                    col.buttons(
                        btn("●  Powiedz nazwę", true) {
                            fb.removeAll()
                            hear(grammar = StrokeContent.ALL_NAMES) { free, lim ->
                                val ok = containsAny(free, p.names) || lim?.let { containsAny(it, p.names) } == true
                                heardLine(free, fb)
                                judge(fb, ok, if (ok) "Tak – to ${p.name}!" else "To ${p.name}.") { good ->
                                    if (good) pcaNamed++
                                    speak(p.name); nextPca()
                                }
                            }
                        },
                        btn("Pokaż nazwę") { fb.text(p.name, 30, Palette.accentDark, bold = true); fb.refresh(); speak(p.name) })
                }
            }
            col.add(status)
        }
    }

    // ================================================================== sieć czasownika (VNeST)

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

    private fun readSentence(s: String, fb: JPanel, next: () -> Unit) {
        fb.removeAll()
        hear(long = true) { free, _ ->
            val sc = sentenceScore(s, free)
            heardLine(free, fb)
            judge(fb, sc >= SentenceMatcher.PASS_SCORE * 100, "Zgodność: ${sc.roundToInt()}%") { good ->
                vSentTotal++; if (good) vSentOk++; next()
            }
        }
    }

    private fun showVnest() {
        val v = vVerb ?: return
        if (vStep > 10) {
            save(StrokeContent.K_VNEST, mapOf("answers" to vAnswers.toDouble(), "sentences" to pct(vSentOk, vSentTotal)), v.verb)
            summary("Sieć czasownika", listOf("Czasownik: ${v.verb}", "Twoje pomysły: $vAnswers z 7",
                "Zdania przeczytane dobrze: $vSentOk z $vSentTotal"), ::startVnest, ::showHub)
            return
        }
        show("Sieć czasownika", ::showHub) { col ->
            col.head("Sieć czasownika: ${v.verb.uppercase()}")
            col.pic(v.emoji, 90)
            col.text(v.verb, 32, Palette.accentDark, bold = true)
            val fb = box(col)
            when {
                vStep < 6 -> {
                    val round = vStep / 2 + 1
                    val ex = v.pairs[(round - 1) % v.pairs.size]
                    val q = if (vStep % 2 == 0) "Kto ${v.form}?" else "Co ${v.form} ${vWho.ifBlank { "ta osoba" }}?"
                    col.text("$q  (pomysł $round z 3)", 24, bold = true)
                    col.hint("Mów jedno–dwa słowa. Każdy sensowny pomysł jest dobry.")
                    col.buttons(
                        btn("●  Odpowiedz", true) {
                            fb.removeAll()
                            hear { free, _ ->
                                heardLine(free, fb)
                                val w = words(free)
                                if (w.isNotEmpty()) vAnswers++
                                if (vStep % 2 == 0) vWho = if (w.isNotEmpty()) w.joinToString(" ") else ex.first
                                fb.text("Przykład: ${if (vStep % 2 == 0) ex.first else ex.second}", 16, Palette.accentDark)
                                fb.buttons(btn("Dalej  ›", true) { vStep++; showVnest() })
                                fb.refresh()
                            }
                            speak(q)
                        },
                        btn("Podpowiedz") {
                            val t = if (vStep % 2 == 0) ex.first.also { vWho = it } else ex.second
                            fb.text("Na przykład: $t", 18, Palette.accentDark); fb.refresh(); speak(t)
                        })
                }
                vStep < 9 -> {
                    val pair = v.pairs[vStep - 6]
                    val s = "${pair.first.cap()} ${v.form} ${pair.second}."
                    col.text("Przeczytaj zdanie:", 18)
                    col.text(s, 28, bold = true)
                    col.buttons(btn("●  Przeczytaj na głos", true) { readSentence(s, fb) { vStep++; showVnest() } }, btn("Posłuchaj") { speak(s) })
                }
                vStep == 9 -> {
                    val pair = v.pairs[0]
                    col.text("Gdzie ${pair.first} ${v.form} ${pair.second}?  Dlaczego?", 24, bold = true)
                    col.buttons(btn("●  Odpowiedz", true) {
                        fb.removeAll()
                        hear(long = true) { free, _ ->
                            heardLine(free, fb)
                            if (words(free).isNotEmpty()) vAnswers++
                            fb.text("Przykład: ${v.where.cap()}, ${v.why}.", 16, Palette.accentDark)
                            fb.buttons(btn("Dalej  ›", true) { vStep++; showVnest() })
                            fb.refresh()
                        }
                    })
                }
                else -> {
                    val pair = v.pairs[0]
                    val s = "${pair.first.cap()} ${v.form} ${pair.second} ${v.where}, ${v.why}."
                    col.text("Powiedz całe zdanie:", 18)
                    col.text(s, 26, bold = true)
                    col.buttons(btn("●  Powiedz", true) { readSentence(s, fb) { vStep++; showVnest() } }, btn("Posłuchaj") { speak(s) })
                }
            }
            col.add(status)
        }
    }

    // ================================================================== rozbuduj zdanie (RET)

    private var rScene: StrokeContent.Scene? = null
    private var rStep = 0
    private var rStartWords = 0
    private var rCount = 0
    private var rSumStart = 0
    private var rSumEnd = 0
    private var rFullCount = 0

    private fun startRet(): Unit = needModel { rCount = 0; rSumStart = 0; rSumEnd = 0; rFullCount = 0; nextRet() }

    private fun nextRet() {
        if (rCount >= minOf(sessionLen, 4)) {
            save(StrokeContent.K_RET, mapOf("wordsStart" to rSumStart.toDouble() / rCount, "wordsEnd" to rSumEnd.toDouble() / rCount,
                "full" to pct(rFullCount, rCount)), "")
            summary("Rozbuduj zdanie", listOf("Obrazki: $rCount",
                "Średnia długość na początku: ${"%.1f".format(rSumStart.toDouble() / rCount)} słów",
                "Średnia długość na końcu: ${"%.1f".format(rSumEnd.toDouble() / rCount)} słów",
                "Pełne zdanie samodzielnie: $rFullCount z $rCount"), ::startRet, ::showHub)
            return
        }
        rScene = StrokeContent.SCENES.random(); rStep = 0; rStartWords = 0; rCount++
        showRet()
    }

    private fun retModel(model: String, fb: JPanel) {
        fb.text("Powiedz za mną:", 16)
        fb.text(model, 24, Palette.accentDark, bold = true)
        speak(model)
        fb.buttons(btn("●  Powtórz zdanie", true) {
            hear(long = true) { free, _ ->
                val s = sentenceScore(model, free)
                heardLine(free, fb)
                judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { rStep++; showRet() }
            }
        })
        fb.refresh()
    }

    private fun retChoice(pair: Pair<String, String>, model: String, fb: JPanel) {
        val opts = listOf(pair.first, pair.second).shuffled()
        speak(opts.joinToString(" czy ") + "?")
        fb.text("Wybierz:", 18, bold = true)
        fb.buttons(*opts.map { o ->
            btn(o) {
                if (o == pair.first) { fb.removeAll(); retModel(model, fb) }
                else { fb.text("Nie – spróbuj drugiej możliwości.", 16, Palette.warn); fb.refresh() }
            }
        }.toTypedArray())
        fb.refresh()
    }

    private fun showRet() {
        val sc = rScene ?: return
        show("Rozbuduj zdanie", ::showHub) { col ->
            col.head("Rozbuduj zdanie · obrazek $rCount")
            col.pic(sc.emoji)
            val fb = box(col)
            fun ask(q: String, pair: Pair<String, String>, model: String) {
                col.text(q, 26, bold = true)
                col.buttons(
                    btn("●  Odpowiedz", true) {
                        fb.removeAll()
                        hear { free, _ ->
                            heardLine(free, fb)
                            if (containsAny(free, pair.first.split(" ").filter { it.length > 2 })) retModel(model, fb) else retChoice(pair, model, fb)
                        }
                        speak(q)
                    },
                    btn("Pokaż możliwości") { fb.removeAll(); retChoice(pair, model, fb) })
            }
            when (rStep) {
                0 -> {
                    col.text("Co się dzieje na obrazku?", 26, bold = true)
                    col.buttons(btn("●  Powiedz", true) {
                        fb.removeAll()
                        hear(long = true) { free, _ ->
                            heardLine(free, fb)
                            rStartWords = words(free).size
                            fb.text("Dobrze! Teraz zrobimy to zdanie dłuższe.", 17, Palette.good)
                            fb.buttons(btn("Dalej  ›", true) { rStep = 1; showRet() })
                            fb.refresh()
                        }
                        speak("Co się dzieje na obrazku?")
                    })
                }
                1 -> ask("Kto?", sc.who, sc.step1)
                2 -> { col.hint("Masz: ${sc.step1}"); ask("Gdzie?", sc.where, sc.step2) }
                3 -> { col.hint("Masz: ${sc.step2}"); ask("Dlaczego?", sc.why, sc.step3) }
                else -> {
                    col.text("Teraz powiedz całe zdanie sam – bez patrzenia.", 24, bold = true)
                    col.buttons(
                        btn("●  Powiedz całe zdanie", true) {
                            fb.removeAll()
                            hear(long = true) { free, _ ->
                                heardLine(free, fb)
                                val end = words(free).size
                                val s = sentenceScore(sc.step3, free)
                                judge(fb, s >= 70, "Słów: $end (na początku: $rStartWords) · zgodność ${s.roundToInt()}%") { good ->
                                    rSumStart += rStartWords; rSumEnd += end; if (good) rFullCount++
                                    nextRet()
                                }
                            }
                        },
                        btn("Podejrzyj zdanie") { fb.text(sc.step3, 20, Palette.accentDark); fb.refresh() })
                }
            }
            col.add(status)
        }
    }

    // ================================================================== odmiana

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
            summary("Odmiana", listOf("Poprawnie: $iGood z ${iItems.size}", "Inna forma tego słowa: $iWrongForm"), ::startInflect, ::showHub)
            return
        }
        val it0 = iItems[iIdx]
        fun done(ok: Boolean) { if (ok) iGood++; iIdx++; showInflect() }
        show("Odmiana", ::showHub) { col ->
            col.head("Odmiana – ${it0.group.lowercase()} · ${iIdx + 1} z ${iItems.size}")
            col.space(16)
            col.text(it0.prompt, 32, bold = true)
            col.hint("Dokończ jednym słowem (albo dwoma).")
            val fb = box(col)
            col.buttons(
                btn("●  Dokończ", true) {
                    fb.removeAll()
                    hear { free, _ ->
                        heardLine(free, fb)
                        val ok = containsAny(free, it0.answers)
                        val wrong = !ok && containsAny(free, it0.wrong)
                        if (wrong) iWrongForm++
                        judge(fb, ok, if (ok) "Dobrze!" else if (wrong) "To inna forma – poprawnie: ${it0.answers.first()}"
                            else "Poprawnie: ${it0.answers.joinToString(" / ")}") { good -> speak(it0.answers.first()); done(good) }
                    }
                },
                btn("Pokaż możliwości") {
                    fb.removeAll()
                    fb.buttons(*(listOf(it0.answers.first()) + it0.wrong.take(2)).shuffled().map { o ->
                        btn(o) {
                            val ok = o == it0.answers.first()
                            fb.removeAll()
                            fb.text(if (ok) "✓ Dobrze! Teraz powiedz to na głos." else "• Poprawnie: ${it0.answers.first()}", 18,
                                if (ok) Palette.good else Palette.warn, bold = true)
                            speak(it0.prompt.substringAfterLast(".").trim().trimEnd('…') + " " + it0.answers.first())
                            fb.buttons(btn("Dalej  ›", true) { done(false) })
                            fb.refresh()
                        }
                    }.toTypedArray())
                    fb.refresh()
                })
            speak(it0.prompt)
            col.add(status)
        }
    }

    // ================================================================== drille

    private var dSound = "p"
    private var dSets: List<List<String>> = emptyList()
    private var dIdx = 0

    private fun chooseDrillSound(): Unit = show("Drille", ::showHub) { col ->
        col.head("Drille – wybierz pierwszą głoskę słów")
        col.hint("Zestawy po 10 słów na tę samą głoskę – od jednosylabowych do dłuższych. Czytasz wszystkie bez zatrzymywania, aż wyjdzie 100%.")
        col.space()
        col.add(grid(6, StrokeContent.DRILL_SOUNDS.map { s ->
            RoundButton("„$s…”", size = fs(22)).apply {
                addActionListener {
                    dSound = s
                    dSets = StrokeContent.drillSets(s)
                    dIdx = prefs.getInt("drill_$s", 0).coerceIn(0, (dSets.size - 1).coerceAtLeast(0))
                    if (dSets.isNotEmpty()) needModel { showDrill() }
                }
            }
        }))
    }

    private fun showDrill() {
        val set = dSets[dIdx]
        show("Drille", ::chooseDrillSound) { col ->
            col.head("Drille „$dSound” · zestaw ${dIdx + 1} z ${dSets.size} (${StrokeContent.drillTitle(set)})")
            col.hint("Przeczytaj wszystkie 10 słów szybko, bez zatrzymywania. Jeśli słowo nie wychodzi – weź oddech i idź dalej.")
            val wordLabels = set.map { JLabel(it).apply { font = Fonts.bold(fs(30)); foreground = Palette.text } }
            col.add(row(*wordLabels.toTypedArray(), gap = 22))
            val fb = box(col)
            col.buttons(
                btn("●  Czytaj wszystkie", true) {
                    fb.removeAll()
                    val t0 = System.currentTimeMillis()
                    hear(long = true, grammar = set) { free, lim ->
                        val h = lim ?: free
                        val ev = SentenceMatcher.evaluate(set.joinToString(" "), h.words, h.wordConfidences)
                        ev.words.forEachIndexed { i, wc ->
                            wordLabels.getOrNull(i)?.foreground = when (wc.status) {
                                SentenceMatcher.WordStatus.OK -> Palette.good
                                SentenceMatcher.WordStatus.UNCLEAR -> Palette.warn
                                else -> Palette.bad
                            }
                        }
                        val score = (ev.score * 100).roundToInt()
                        val secs = (System.currentTimeMillis() - t0) / 1000.0
                        save(StrokeContent.K_DRILL, mapOf("passed" to score.toDouble(), "time" to secs), "$dSound/${dIdx + 1}")
                        judge(fb, score >= 100, "Wyraźne słowa: $score%") { good ->
                            if (good && dIdx < dSets.size - 1) { dIdx++; prefs.edit().putInt("drill_$dSound", dIdx).apply() }
                            showDrill()
                        }
                    }
                },
                btn("Wzór") { speak(set.joinToString(", ")) },
                btn("Lusterko") { Mirror.open(this) },
                btn("Poprzedni zestaw") { if (dIdx > 0) { dIdx--; showDrill() } },
                btn("Następny zestaw") { if (dIdx < dSets.size - 1) { dIdx++; prefs.edit().putInt("drill_$dSound", dIdx).apply(); showDrill() } })
            col.add(status)
        }
    }

    // ================================================================== patrz, słuchaj, mów razem

    private var imItems: List<String> = emptyList()
    private var imIdx = 0
    private var imStep = 0
    private var imEcho = 0
    private var imAlone = 0
    private val imSteps = listOf(
        "Patrz i słuchaj" to "Otwórz lusterko (Kamera), patrz na swoje usta i słuchaj lektora. Nic nie mów.",
        "Mów razem z lektorem" to "Mów jednocześnie z lektorem – tak, jakbyście śpiewali razem.",
        "Powtórz po lektorze" to "Lektor powie, potem mikrofon włączy się sam – powtórz.",
        "Powiedz sam" to "Bez wzoru – powiedz sam.")

    private fun startImitate(): Unit = needModel {
        imItems = StrokeContent.IMITATE.shuffled().take(sessionLen); imIdx = 0; imStep = 0; imEcho = 0; imAlone = 0
        showImitate()
    }

    private fun showImitate() {
        if (imIdx >= imItems.size) {
            save(StrokeContent.K_IMITATE, mapOf("echo" to pct(imEcho, imItems.size), "alone" to pct(imAlone, imItems.size)), "")
            summary("Patrz, słuchaj, mów razem", listOf("Powtórzone po lektorze: $imEcho z ${imItems.size}",
                "Powiedziane samodzielnie: $imAlone z ${imItems.size}"), ::startImitate, ::showHub)
            return
        }
        val item = imItems[imIdx]
        fun nextStep() { imStep++; if (imStep >= imSteps.size) { imStep = 0; imIdx++ }; showImitate() }
        show("Patrz, słuchaj, mów razem", ::showHub) { col ->
            col.head("${imIdx + 1} z ${imItems.size} · krok ${imStep + 1} z 4: ${imSteps[imStep].first}")
            col.space(10)
            col.text(item, 40, bold = true)
            col.hint(imSteps[imStep].second)
            val fb = box(col)
            when (imStep) {
                0 -> col.buttons(btn("Pokaż wzór (2 razy)", true) { speak(item) { speak(item) } }, btn("Lusterko") { Mirror.open(this) },
                    btn("Dalej  ›") { nextStep() })
                1 -> col.buttons(btn("Mówimy razem", true) { speak(item) }, btn("Dalej  ›") { nextStep() })
                else -> col.buttons(btn(if (imStep == 2) "Lektor mówi, potem Ty" else "●  Powiedz", true) {
                    fb.removeAll()
                    val go = {
                        hear { free, _ ->
                            val s = sentenceScore(item, free)
                            heardLine(free, fb)
                            judge(fb, s >= 80, "Zgodność ${s.roundToInt()}%") { good ->
                                if (good) { if (imStep == 2) imEcho++ else imAlone++ }
                                nextStep()
                            }
                        }
                    }
                    if (imStep == 2) speak(item) { go() } else go()
                })
            }
            col.add(status)
        }
    }

    // ================================================================== terapia melodyczna

    private var mItems: List<StrokeContent.MitPhrase> = emptyList()
    private var mIdx = 0
    private var mStep = 0
    private var mAlone = 0
    private var mAnswer = 0
    private var mTaps = 0
    private val mSteps = listOf(
        "Posłuchaj i stukaj" to "Słuchaj melodii. Lewą ręką stukaj w duży przycisk (albo spację) przy każdej sylabie.",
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

    private fun playMelody(pattern: List<Boolean>) {
        val base = runCatching { SpontaneousHistory.load(App).lastOrNull { it.task == "TREMOR" }?.value("pitch") }.getOrNull()
            ?.coerceIn(85.0, 300.0) ?: 150.0
        val high = base * Math.pow(2.0, 4 / 12.0)
        Synth.playTones(pattern.map { (if (it) high else base) to 480 }, 120)
    }

    private fun showMit() {
        if (mIdx >= mItems.size) {
            save(StrokeContent.K_MIT, mapOf("alone" to pct(mAlone, mItems.size), "answer" to pct(mAnswer, mItems.size)), "")
            summary("Terapia melodyczna", listOf("Zwroty: ${mItems.size}", "Zaśpiewane / powiedziane samodzielnie: $mAlone",
                "Odpowiedzi na pytanie: $mAnswer"), ::startMit, ::showHub)
            return
        }
        val m = mItems[mIdx]
        val pattern = VoiceContent.melodicPattern(m.phrase)
        fun nextStep() { mStep++; if (mStep >= mSteps.size) { mStep = 0; mIdx++ }; showMit() }
        show("Terapia melodyczna", ::showHub) { col ->
            col.head("${mIdx + 1} z ${mItems.size} · krok ${mStep + 1} z ${mSteps.size}: ${mSteps[mStep].first}")
            // sylaby: wysokie w górnym rzędzie, niskie w dolnym
            val sylls = pattern.map { (syl, hi) -> syl to hi }
            fun melodyHtml(active: Int) = "<table cellspacing=0 cellpadding=4><tr>" + sylls.mapIndexed { i, (s, hi) ->
                "<td style='color:${Palette.hex(if (i == active) Palette.accent else Palette.text)}'>${if (hi) "<b>${escape(s)}</b>" else "&nbsp;"}</td>"
            }.joinToString("") + "</tr><tr>" + sylls.mapIndexed { i, (s, hi) ->
                "<td style='color:${Palette.hex(if (i == active) Palette.accent else Palette.text)}'>${if (!hi) "<b>${escape(s)}</b>" else "&nbsp;"}</td>"
            }.joinToString("") + "</tr></table>"
            val melody = htmlLabel(melodyHtml(-1), fs(32))
            if (mStep < 6) col.add(melody)
            col.hint(mSteps[mStep].second)
            fun animate(count: Int = pattern.size) {
                timer?.stop()
                var i = 0
                timer = Timer(600) { if (i < count) { melody.text = "<html>" + melodyHtml(i) + "</html>"; i++ } else { melody.text = "<html>" + melodyHtml(-1) + "</html>"; timer?.stop() } }
                    .apply { initialDelay = 0; start() }
            }
            val fb = box(col)
            mTaps = 0
            val tap = RoundButton("Stukaj", size = fs(26)).apply {
                preferredSize = Dimension(360, 110)
                addActionListener { mTaps++; text = "Stukaj  ($mTaps / ${pattern.size})" }
            }
            when (mStep) {
                0, 1, 2 -> {
                    col.buttons(btn("Zagraj melodię", true) { mTaps = 0; tap.text = "Stukaj"; playMelody(pattern.map { it.second }); animate() },
                        *(if (mStep == 2) arrayOf<JComponent>(btn("Posłuchaj słów") { speak(m.phrase) }) else emptyArray()),
                        btn("Dalej  ›") { nextStep() })
                }
                3, 4 -> col.buttons(btn(if (mStep == 3) "Melodia zaczyna, potem Ty" else "●  Zaśpiewaj", true) {
                    fb.removeAll()
                    val go = {
                        hear(long = true) { free, _ ->
                            val s = sentenceScore(m.phrase, free)
                            heardLine(free, fb)
                            judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { good -> if (good && mStep == 4) mAlone++; nextStep() }
                        }
                    }
                    if (mStep == 3) {
                        val half = (pattern.size / 2).coerceAtLeast(1)
                        playMelody(pattern.take(half).map { it.second }); animate(half)
                        val g = gen
                        Timer(half * 600 + 200) { if (g == gen) go() }.apply { isRepeats = false; start() }
                    } else go()
                })
                5 -> {
                    col.text(m.phrase, 32, bold = true)
                    col.buttons(btn("●  Powiedz", true) {
                        fb.removeAll()
                        hear { free, _ ->
                            val s = sentenceScore(m.phrase, free)
                            heardLine(free, fb)
                            judge(fb, s >= 70, "Zgodność ${s.roundToInt()}%") { nextStep() }
                        }
                    })
                }
                else -> {
                    col.text(m.question, 26, bold = true)
                    speak(m.question)
                    col.buttons(
                        btn("●  Odpowiedz", true) {
                            fb.removeAll()
                            hear { free, _ ->
                                val s = sentenceScore(m.phrase, free)
                                heardLine(free, fb)
                                judge(fb, s >= 70, if (s >= 70) "Dobrze!" else "Odpowiedź: „${m.phrase}”") { good -> if (good) mAnswer++; nextStep() }
                            }
                        },
                        btn("Pytanie jeszcze raz") { speak(m.question) },
                        btn("Podpowiedź (melodia)") { playMelody(pattern.map { it.second }) })
                }
            }
            if (mStep <= 4) { col.space(); col.add(row(tap)) }
            col.add(status)
        }
    }

    // ================================================================== mowa automatyczna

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
            summary("Mowa automatyczna", listOf("Średnia zgodność: ${avg.roundToInt()}%"), ::startAuto, ::showHub)
            return
        }
        val s = aItems[aIdx]
        show("Mowa automatyczna", ::showHub) { col ->
            col.head("${aIdx + 1} z ${aItems.size}")
            col.space(10)
            col.text(s.prompt, 28, bold = true)
            val starter = if (s.proverb) "" else s.expected.split(" ").take(2).joinToString(" ")
            col.hint(if (s.proverb) "Lektor zacznie przysłowie – dokończ je." else "Lektor powie początek: „$starter…” – mów dalej, równo, jak piosenkę.")
            val fb = box(col)
            col.buttons(
                btn("Zaczynamy", true) {
                    fb.removeAll()
                    speak(if (s.proverb) s.prompt.trimEnd('…') else starter) {
                        hear(long = true) { free, _ ->
                            val sc = sentenceScore(s.expected, free)
                            heardLine(free, fb)
                            judge(fb, sc >= 70, "Zgodność ${sc.roundToInt()}%") { good -> aScores.add(if (good) maxOf(sc, 70.0) else sc); aIdx++; showAuto() }
                        }
                    }
                },
                btn("Pokaż całość") { fb.text(s.expected, 18, Palette.accentDark); fb.refresh() })
            col.add(status)
        }
    }

    // ================================================================== skrypty

    private fun loadScripts(): MutableList<StrokeContent.Script> {
        val raw = prefs.getString("scripts", null) ?: return StrokeContent.DEFAULT_SCRIPTS.toMutableList()
        return runCatching {
            val a = org.json.JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it).let { o -> StrokeContent.Script(o.getString("t"), o.getString("x")) } }.toMutableList()
        }.getOrElse { StrokeContent.DEFAULT_SCRIPTS.toMutableList() }
    }

    private fun storeScripts(list: List<StrokeContent.Script>) {
        val a = org.json.JSONArray()
        list.forEach { a.put(org.json.JSONObject().put("t", it.title).put("x", it.text)) }
        prefs.edit().putString("scripts", a.toString()).apply()
    }

    private fun showScripts(): Unit = show("Moje skrypty", ::showHub) { col ->
        col.head("Moje skrypty")
        col.hint("Skrypt to krótka wypowiedź na typową sytuację. Ćwiczysz ją w 5 etapach – od czytania z lektorem do mówienia z pamięci. " +
            "Zmień skrypty na swoje (imię, adres, ulubione zakupy).")
        col.space()
        loadScripts().forEachIndexed { i, s ->
            val stage = prefs.getInt("script_stage_$i", 0)
            col.buttons(btn("${s.title}  ·  etap ${stage + 1}/5", true) { needModel { practiceScript(i, stage) } }, btn("Edytuj") { editScript(i) })
        }
        col.space()
        col.buttons(btn("+  Nowy skrypt") { editScript(-1) })
    }

    private fun editScript(index: Int) {
        val list = loadScripts()
        val cur = list.getOrNull(index)
        show("Edycja skryptu", ::showScripts) { col ->
            col.head(if (cur == null) "Nowy skrypt" else "Edycja skryptu")
            val t = JTextField(cur?.title ?: "", 30).apply { font = Fonts.plain(fs(20)); maximumSize = Dimension(700, preferredSize.height); alignmentX = Component.LEFT_ALIGNMENT }
            val x = JTextArea(cur?.text ?: "", 4, 40).apply { font = Fonts.plain(fs(20)); lineWrap = true; wrapStyleWord = true; alignmentX = Component.LEFT_ALIGNMENT }
            col.hint("Tytuł, np. „U lekarza”"); col.add(t); col.space()
            col.hint("Treść: 2–4 krótkie zdania. Słowa w nawiasach kwadratowych, np. [imię], nie są sprawdzane."); col.add(x)
            col.space()
            col.buttons(btn("Zapisz", true) {
                val title = t.text.trim(); val body = x.text.trim()
                if (title.isNotEmpty() && body.isNotEmpty()) {
                    if (cur == null) list.add(StrokeContent.Script(title, body))
                    else { list[index] = StrokeContent.Script(title, body); prefs.edit().putInt("script_stage_$index", 0).apply() }
                    storeScripts(list); showScripts()
                }
            }, *(if (cur != null) arrayOf<JComponent>(btn("Usuń") {
                list.removeAt(index)
                val e = prefs.edit()
                for (j in index until list.size + 1) e.putInt("script_stage_$j", prefs.getInt("script_stage_${j + 1}", 0))
                e.apply()
                storeScripts(list); showScripts()
            }) else emptyArray()))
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
        show("Skrypt", ::showScripts) { col ->
            col.head("${s.title} · etap ${stage + 1}/5: ${scriptStages[stage]}")
            col.space(6)
            col.text(gapped(s.text, stage), 26, bold = true)
            val fb = box(col)
            val go = {
                hear(long = true) { free, _ ->
                    val sc = sentenceScore(s.text.replace(Regex("\\[[^\\]]*\\]"), " "), free)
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
            val main: JComponent = if (stage == 0) btn("Lektor czyta, potem Ty", true) { fb.removeAll(); speak(s.text) { go() } }
                else btn("●  Powiedz skrypt", true) { fb.removeAll(); go() }
            col.buttons(main,
                btn("Podejrzyj całość") { fb.text(s.text, 17, Palette.accentDark); fb.refresh() },
                btn("Etap niżej") { practiceScript(index, (stage - 1).coerceAtLeast(0)) },
                btn("Etap wyżej") { practiceScript(index, (stage + 1).coerceAtMost(4)) })
            col.add(status)
        }
    }

    // ================================================================== tablica komunikacyjna

    private fun ownPhrases(): MutableList<String> =
        (prefs.getString("board", "") ?: "").split("\n").filter { it.isNotBlank() }.toMutableList()

    private fun showBoard(): Unit = show("Tablica komunikacyjna", ::showHub) { col ->
        col.head("Tablica – kliknij, a lektor powie")
        col.buttons(btn("Karta „Mam afazję”", true) { showCard() })
        col.space()
        val all = StrokeContent.BOARD + ownPhrases().map { "⭐" to it }
        col.add(grid(4, all.map { (e, t) -> picButton(e, t, 34) { speak(t) } }))
        col.space(12)
        col.hint("Własne zwroty (⭐):")
        val f = JTextField(30).apply { font = Fonts.plain(fs(18)); maximumSize = Dimension(600, preferredSize.height) }
        col.add(row(f, btn("Dodaj") {
            val t = f.text.trim()
            if (t.isNotEmpty()) { prefs.edit().putString("board", (ownPhrases() + t).joinToString("\n")).apply(); showBoard() }
        }, btn("Usuń własny") {
            val own = ownPhrases()
            if (own.isNotEmpty()) {
                val pick = JOptionPane.showInputDialog(this, "Który zwrot usunąć?", "Usuń zwrot", JOptionPane.QUESTION_MESSAGE, null,
                    own.toTypedArray(), own.first()) as? String
                if (pick != null) { own.remove(pick); prefs.edit().putString("board", own.joinToString("\n")).apply(); showBoard() }
            }
        }))
    }

    private fun showCard(): Unit = show("Karta", ::showBoard) { col ->
        col.pic("🪪", 70)
        col.text(StrokeContent.CARD_TEXT, 30, bold = true)
        col.space()
        col.buttons(btn("Przeczytaj na głos", true) { speak(StrokeContent.CARD_TEXT.replace("\n", " ")) })
        col.hint("Pokaż ekran rozmówcy. Na telefonie ta sama karta jest w aplikacji.")
    }

    // ================================================================== dla opiekuna

    private fun showCaregiver(): Unit = show("Dla opiekuna", ::showHub) { col ->
        col.head("Jak rozmawiać z osobą z afazją")
        StrokeContent.CAREGIVER_TIPS.forEach { col.text(plain(it)); col.space(4) }
        col.space(10)
        col.head("Ocena przez opiekuna")
        col.hint("Gdy mowa jest bardzo niewyraźna, rozpoznawanie może się mylić. Po włączeniu po każdej próbie pojawią się przyciski " +
            "„Dobrze / Jeszcze nie” – ostateczną ocenę daje opiekun.")
        col.add(JCheckBox("Ocena przez opiekuna", caregiver).apply {
            font = Fonts.plain(fs(18)); isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
            addActionListener { prefs.edit().putBoolean("caregiver", isSelected).apply() }
        })
    }

    // ================================================================== rozumienie

    private var cMode = 0
    private var cIdx = 0
    private var cGood = 0
    private var cTotal = 0
    private var cTarget: List<Pic> = emptyList()
    private val cTapped = ArrayList<Pic>()
    private val compModes = listOf("Słowo – wskaż obrazek", "Dwa słowa po kolei", "Do czego służy? – wskaż", "Pytania tak / nie")

    private fun chooseComprehension(): Unit = show("Rozumienie ze słuchu", ::showHub) { col ->
        col.head("Rozumienie ze słuchu")
        col.hint("Lektor mówi, a Ty wskazujesz. Nic nie trzeba mówić. Trudność rośnie z poziomem.")
        col.space()
        compModes.forEachIndexed { i, t -> col.buttons(btn("${i + 1}. $t", i == 0) { cMode = i; cIdx = 0; cGood = 0; cTotal = 0; showComp() }) }
    }

    private fun options(target: List<Pic>, n: Int = 4): List<Pic> {
        val sameCat = StrokeContent.PICS.filter { p -> target.none { it === p } && p.cat == target.first().cat }.shuffled().take(1)
        val rest = StrokeContent.PICS.filter { p -> target.none { it === p } && sameCat.none { it === p } }.shuffled()
        return (target + sameCat + rest).take(maxOf(n, target.size + 2)).shuffled()
    }

    private fun showComp() {
        if (cIdx >= sessionLen) {
            save(StrokeContent.K_COMPREHEND, mapOf("correct" to pct(cGood, cTotal), "level" to (cMode + 1).toDouble()), compModes[cMode])
            summary("Rozumienie", listOf("${compModes[cMode]}: $cGood z $cTotal"),
                { cIdx = 0; cGood = 0; cTotal = 0; showComp() }, ::chooseComprehension)
            return
        }
        show("Rozumienie", ::chooseComprehension) { col ->
            col.head("${compModes[cMode]} · ${cIdx + 1} z $sessionLen")
            val fb = column().apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
            fun result(ok: Boolean, correct: String) {
                cTotal++; if (ok) cGood++
                fb.removeAll()
                fb.text(if (ok) "✓ Dobrze!" else "• Poprawnie: $correct", 22, if (ok) Palette.good else Palette.warn, bold = true)
                fb.buttons(btn("Dalej  ›", true) { cIdx++; showComp() })
                fb.refresh()
            }
            if (cMode == 3) {
                val (q, ans) = StrokeContent.YES_NO.random()
                speak(q)
                col.buttons(btn("Powtórz pytanie") { speak(q) })
                col.space()
                col.add(grid(2, listOf(
                    RoundButton("Tak", size = fs(30)).apply { preferredSize = Dimension(200, 100); addActionListener { result(ans, if (ans) "Tak" else "Nie") } },
                    RoundButton("Nie", size = fs(30)).apply { preferredSize = Dimension(200, 100); addActionListener { result(!ans, if (ans) "Tak" else "Nie") } })))
            } else {
                cTarget = StrokeContent.PICS.shuffled().take(if (cMode == 1) 2 else 1)
                cTapped.clear()
                val phrase = when (cMode) {
                    0 -> cTarget[0].name
                    1 -> "${cTarget[0].name}, a potem ${cTarget[1].name}"
                    else -> "Pokaż to, co… ${cTarget[0].use}"
                }
                speak(phrase)
                col.buttons(btn("Powtórz") { speak(phrase) })
                if (cMode == 1) col.hint("Kliknij oba obrazki w tej kolejności.")
                col.space()
                col.add(grid(if (cMode == 1) 3 else 4, options(cTarget, if (cMode == 1) 6 else 4).map { p ->
                    picButton(p.emoji, null, 64) {
                        if (cMode == 1) {
                            cTapped.add(p)
                            if (cTapped.size == 2) result(cTapped[0] === cTarget[0] && cTapped[1] === cTarget[1],
                                "${cTarget[0].name}, ${cTarget[1].name}")
                            else setStatus("Wybrano pierwszy – teraz drugi.")
                        } else result(p === cTarget[0], cTarget[0].name)
                    }
                }))
            }
            col.space()
            col.add(fb)
            col.add(status)
        }
    }

    // ================================================================== czytanie

    private var rdMode = 0
    private var rdIdx = 0
    private var rdGood = 0
    private val readModes = listOf("Słowo – wskaż obrazek", "Opis – wskaż obrazek", "Która pisownia?")

    private fun chooseReading(): Unit = show("Czytanie", ::showHub) { col ->
        col.head("Czytanie (po cichu)")
        col.hint("Przeczytaj w myślach i wskaż odpowiedź. Lektor potem przeczyta poprawnie.")
        col.space()
        readModes.forEachIndexed { i, t -> col.buttons(btn("${i + 1}. $t", i == 0) { rdMode = i; rdIdx = 0; rdGood = 0; showRead() }) }
    }

    private fun showRead() {
        if (rdIdx >= sessionLen) {
            save(StrokeContent.K_READ, mapOf("correct" to pct(rdGood, rdIdx), "level" to (rdMode + 1).toDouble()), readModes[rdMode])
            summary("Czytanie", listOf("${readModes[rdMode]}: $rdGood z $rdIdx"), { rdIdx = 0; rdGood = 0; showRead() }, ::chooseReading)
            return
        }
        show("Czytanie", ::chooseReading) { col ->
            col.head("${readModes[rdMode]} · ${rdIdx + 1} z $sessionLen")
            val fb = column().apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
            fun result(ok: Boolean, read: String, correct: String) {
                if (ok) rdGood++
                fb.removeAll()
                fb.text(if (ok) "✓ Dobrze!" else "• Poprawnie: $correct", 22, if (ok) Palette.good else Palette.warn, bold = true)
                speak(read)
                fb.buttons(btn("Dalej  ›", true) { rdIdx++; showRead() })
                fb.refresh()
            }
            if (rdMode == 2) {
                val (sent, good, bad) = StrokeContent.HOMOPHONES.random()
                col.space(10)
                col.text(sent, 30, bold = true)
                col.space()
                col.add(grid(2, listOf(good, bad).shuffled().map { o ->
                    RoundButton(o, size = fs(28)).apply { preferredSize = Dimension(220, 90); addActionListener { result(o == good, sent.replace("___", good), good) } }
                }))
            } else {
                val target = StrokeContent.PICS.random()
                val shown = if (rdMode == 0) target.name else "${target.use.cap()}. ${target.look.cap()}."
                col.space(10)
                col.text(shown, if (rdMode == 0) 40 else 26, bold = true)
                col.space()
                col.add(grid(4, options(listOf(target)).map { p -> picButton(p.emoji, null, 64) { result(p === target, shown, target.name) } }))
            }
            col.space()
            col.add(fb)
        }
    }

    // ================================================================== pisanie

    private var wMode = 0
    private var wIdx = 0
    private var wGood = 0
    private var wPic: Pic? = null
    private var wCopies = 0
    private var wBuilt = StringBuilder()
    private val writeModes = listOf("Przepisz i zapamiętaj", "Ułóż słowo z liter", "Dyktando")

    private fun chooseWriting(): Unit = show("Pisanie", ::showHub) { col ->
        col.head("Pisanie")
        col.hint("Przepisz i zapamiętaj: słowo przepisujesz 3 razy, potem piszesz je z pamięci. " +
            "Ułóż z liter: klikaj litery po kolei. Dyktando: lektor mówi słowo, Ty je piszesz.")
        col.space()
        writeModes.forEachIndexed { i, t -> col.buttons(btn("${i + 1}. $t", i == 0) { wMode = i; wIdx = 0; wGood = 0; nextWrite() }) }
    }

    private fun nextWrite() {
        if (wIdx >= minOf(sessionLen, 6)) {
            save(StrokeContent.K_WRITE, mapOf("correct" to pct(wGood, wIdx), "level" to (wMode + 1).toDouble()), writeModes[wMode])
            summary("Pisanie", listOf("${writeModes[wMode]}: $wGood z $wIdx"), { wIdx = 0; wGood = 0; nextWrite() }, ::chooseWriting)
            return
        }
        wPic = StrokeContent.PICS.filter { it.name.length <= 9 }.random(); wCopies = 0; wBuilt = StringBuilder()
        showWrite()
    }

    private fun sameWord(a: String, b: String) = a.trim().lowercase() == b.trim().lowercase()

    private fun showWrite() {
        val p = wPic ?: return
        show("Pisanie", ::chooseWriting) { col ->
            col.head("${writeModes[wMode]} · ${wIdx + 1}")
            val fb = column().apply { isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT }
            fun done(ok: Boolean) {
                if (ok) wGood++
                fb.removeAll()
                fb.text(if (ok) "✓ Dobrze: ${p.name}" else "• Poprawnie: ${p.name}", 24, if (ok) Palette.good else Palette.warn, bold = true)
                speak(p.name)
                fb.buttons(btn("Dalej  ›", true) { wIdx++; nextWrite() })
                fb.refresh()
            }
            fun field(onEnter: (String) -> Unit): JTextField = JTextField(20).apply {
                font = Fonts.plain(fs(26)); maximumSize = Dimension(500, preferredSize.height); alignmentX = Component.LEFT_ALIGNMENT
                addActionListener { onEnter(text) }
                javax.swing.SwingUtilities.invokeLater { requestFocusInWindow() }
            }
            when (wMode) {
                0 -> {
                    col.pic(p.emoji)
                    if (wCopies < 3) {
                        col.text(p.name, 40, bold = true)
                        col.hint("Przepisz słowo (${wCopies + 1} z 3) i naciśnij Enter.")
                        val f = field { v ->
                            if (sameWord(v, p.name)) { wCopies++; showWrite() }
                            else { fb.removeAll(); fb.text("Sprawdź litery i popraw.", 17, Palette.warn); fb.refresh() }
                        }
                        col.add(f)
                    } else {
                        col.hint("Teraz napisz to słowo z pamięci i naciśnij Enter.")
                        col.add(field { done(sameWord(it, p.name)) })
                    }
                }
                1 -> {
                    col.pic(p.emoji)
                    col.text(if (wBuilt.isEmpty()) "…" else wBuilt.toString(), 40, Palette.accentDark, bold = true)
                    col.add(grid(6, p.name.toList().map { it.toString() }.shuffled().map { l ->
                        RoundButton(l, size = fs(28)).apply {
                            preferredSize = Dimension(90, 80)
                            addActionListener { wBuilt.append(l); if (wBuilt.length == p.name.length) done(sameWord(wBuilt.toString(), p.name)) else showWrite() }
                        }
                    }))
                    col.space()
                    col.buttons(btn("Cofnij") { if (wBuilt.isNotEmpty()) wBuilt.setLength(wBuilt.length - 1); showWrite() })
                }
                else -> {
                    speak(p.name)
                    col.buttons(btn("Powtórz słowo") { speak(p.name) }, btn("Pokaż obrazek") { fb.pic(p.emoji, 80); fb.refresh() })
                    col.hint("Napisz, co słyszysz, i naciśnij Enter.")
                    col.add(field { done(sameWord(it, p.name)) })
                }
            }
            col.space()
            col.add(fb)
        }
    }

    // ================================================================== ustawienia

    private fun showSettings(): Unit = show("Ustawienia", ::showHub) { col ->
        col.head("Tryb „po udarze”")
        fun check(label: String, key: String, def: Boolean, desc: String) {
            col.add(JCheckBox(label, prefs.getBoolean(key, def)).apply {
                font = Fonts.plain(fs(18)); isOpaque = false; alignmentX = Component.LEFT_ALIGNMENT
                addActionListener { prefs.edit().putBoolean(key, isSelected).apply(); if (key == "big") showSettings() }
            })
            col.hint(desc)
            col.space(4)
        }
        check("Duże litery i przyciski", "big", true, "Łatwiej przeczytać i trafić myszką.")
        check("Dłuższy czas na odpowiedź", "longWait", true, "Mikrofon czeka do 15 s na początek mowy i dłużej na koniec.")
        check("Wolniejszy lektor", "slow", true, "Lektor mówi wolniej i wyraźniej.")
        check("Ocena przez opiekuna", "caregiver", false, "Po każdej próbie opiekun zatwierdza: dobrze / jeszcze nie.")
        col.space(8)
        col.text("Długość serii", 18, bold = true)
        col.buttons(*listOf(5, 8, 12, 20).map { n ->
            RoundButton("$n", primary = n == sessionLen, size = fs(17)).apply { addActionListener { prefs.edit().putInt("session", n).apply(); showSettings() } }
        }.toTypedArray())
        col.hint("Tyle obrazków / pytań w jednej serii. Przy zmęczeniu wybierz mniej.")
    }

    // ================================================================== wyraźna mowa krok po kroku

    private fun showClearStairs(): Unit = show("Wyraźna mowa", ::showHub) { col ->
        col.head("Wyraźna mowa krok po kroku")
        col.hint("Mów wolniej, głośniej i wyraźniej niż zwykle – „przesadnie wyraźnie”. Idź po kolei: poziom jest zaliczony " +
            "przy ${StrokeContent.CLEAR_PASS_PCT.roundToInt()}%. Opis obrazka i rozmowę oceniasz sam po odsłuchaniu nagrania.")
        col.space()
        val all = runCatching { SpontaneousHistory.load(App) }.getOrDefault(emptyList())
        fun last(lv: ClearLevel) = all.lastOrNull { it.task == StrokeContent.clearKey(lv) }?.value("passed")
        val current = ClearLevel.values().firstOrNull { (last(it) ?: 0.0) < StrokeContent.CLEAR_PASS_PCT } ?: ClearLevel.TALK
        col.add(TileGrid(minTile = 300, maxCols = 3, tileHeight = 104).apply {
            ClearLevel.values().forEachIndexed { i, lv ->
                val p = last(lv)
                val mark = when { p != null && p >= StrokeContent.CLEAR_PASS_PCT -> "✓ zaliczone"; lv == current -> "› teraz ten"; else -> "" }
                val sub = listOfNotNull(mark.ifEmpty { null }, p?.let { "ostatnio ${it.roundToInt()}%" }).joinToString(" · ")
                    .ifEmpty { if (lv.selfCheck) "ocena własna" else "ocena rozpoznawaniem mowy" }
                add(Tile(lv.icon, "${i + 1}. ${lv.title}", sub, if (lv == current) Hues.TEAL else Hues.BLUE, big = false) { openClear(lv) })
            }
        })
    }

    private fun openClear(lv: ClearLevel) {
        val items = StrokeContent.CLEAR_ITEMS[lv].orEmpty()
        if (lv.selfCheck) { selfItems = items.shuffled().take(3); selfIdx = 0; selfGood = 0; selfLevel = lv; showSelf(); return }
        needModel {
            win.open(WordsScreen(win, preset = "Wyraźna mowa – ${lv.title.lowercase()}" to items.shuffled(),
                historyKey = StrokeContent.clearKey(lv), presetSentences = lv.sentences, presetShuffle = false,
                onExit = { win.open(StrokeScreen(win, "clear")) }))
        }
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
                { openClear(lv) }, ::showClearStairs)
            return
        }
        val item = selfItems[selfIdx]
        show("Wyraźna mowa – ${lv.title.lowercase()}", ::showClearStairs) { col ->
            col.head("${lv.title} · ${selfIdx + 1} z ${selfItems.size}")
            if (lv == ClearLevel.PICTURE) { col.pic(item); col.text("Opowiedz, co widzisz – 2–3 zdania.", 22, bold = true) }
            else col.text(item, 24, bold = true)
            col.hint("Wolno, głośno, wyraźnie. Na końcu odsłuchaj nagranie i oceń, czy obcy człowiek by Cię zrozumiał.")
            col.buttons(
                btn("●  Nagraj", true) { listen(true) { r -> if (r != null) { setStatus("Nagrane – odsłuchaj i oceń.", Palette.text); Sound.play(r.raw) } } },
                btn("Odsłuchaj") { lastRaw?.let { Sound.play(it) } })
            col.space(10)
            col.text("Czy było wyraźnie?", 18, bold = true)
            col.buttons(btn("✓ Tak", true) { selfGood++; selfIdx++; showSelf() }, btn("✗ Jeszcze nie") { selfIdx++; showSelf() })
            col.add(status)
        }
    }

    // ================================================================== raport dla logopedy

    private fun showReport(): Unit = show("Raport", ::showHub) { col ->
        col.head("Raport dla logopedy (ostatnie 14 dni)")
        val report = buildReport()
        col.add(JTextArea(report).apply {
            font = Fonts.plain(fs(15)); isEditable = false; lineWrap = true; wrapStyleWord = true
            background = Palette.surface; border = BorderFactory.createEmptyBorder(12, 14, 12, 14); alignmentX = Component.LEFT_ALIGNMENT
        })
        col.space()
        col.buttons(
            btn("Kopiuj do schowka", true) {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(report), null)
                JOptionPane.showMessageDialog(this, "Raport jest w schowku – wklej go do maila albo komunikatora.")
            },
            btn("Zapisz do pliku") {
                val f = File(App.documents, "raport-po-udarze-${java.text.SimpleDateFormat("yyyy-MM-dd").format(java.util.Date())}.txt")
                runCatching { f.writeText(report) }
                    .onSuccess { JOptionPane.showMessageDialog(this, "Zapisano: ${f.absolutePath}"); runCatching { java.awt.Desktop.getDesktop().open(f) } }
            })
    }

    private fun buildReport(): String {
        val since = System.currentTimeMillis() - 14L * 24 * 3600 * 1000
        val all = runCatching { SpontaneousHistory.load(App) }.getOrDefault(emptyList()).filter { it.task.startsWith("STROKE_") && it.time >= since }
        if (all.isEmpty()) return "Brak ćwiczeń z modułu „Po udarze” w ostatnich 14 dniach."
        val sb = StringBuilder()
        sb.append("Dni z ćwiczeniami: ${all.map { SpontaneousHistory.dayStart(it.time) }.toSet().size}, serii ćwiczeń: ${all.size}\n")
        val tryb = listOfNotNull("ocena przez opiekuna".takeIf { caregiver }, "dłuższy czas na odpowiedź".takeIf { longWait })
        if (tryb.isNotEmpty()) sb.append("Ustawienia: ${tryb.joinToString(", ")}\n")
        fun fmt(v: Double) = if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else "%.1f".format(v)
        for ((key, list) in all.groupBy { it.task }) {
            sb.append("\n${titleOf(key)} – serii: ${list.size}\n")
            metricsOf(key).forEach { (m, label, unit) ->
                val v = list.mapNotNull { it.value(m) }
                if (v.isNotEmpty()) sb.append("   $label: pierwsza ${fmt(v.first())}, ostatnia ${fmt(v.last())}, średnio ${fmt(v.average())} $unit\n")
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

    private fun titleOf(key: String) = when (key) {
        StrokeContent.K_NAMING -> "Nazywanie"; StrokeContent.K_SFA -> "Cechy znaczenia"; StrokeContent.K_PCA -> "Cechy brzmienia"
        StrokeContent.K_VNEST -> "Sieć czasownika"; StrokeContent.K_RET -> "Rozbuduj zdanie"; StrokeContent.K_INFLECT -> "Odmiana"
        StrokeContent.K_DRILL -> "Drille"; StrokeContent.K_IMITATE -> "Patrz, słuchaj, mów"; StrokeContent.K_MIT -> "Terapia melodyczna"
        StrokeContent.K_AUTO -> "Mowa automatyczna"; StrokeContent.K_SCRIPT -> "Skrypty"; StrokeContent.K_COMPREHEND -> "Rozumienie"
        StrokeContent.K_READ -> "Czytanie"; StrokeContent.K_WRITE -> "Pisanie"
        else -> ClearLevel.values().firstOrNull { StrokeContent.clearKey(it) == key }?.let { "Wyraźna mowa – ${it.title.lowercase()}" } ?: key
    }

    private fun metricsOf(key: String): List<Triple<String, String, String>> = when (key) {
        StrokeContent.K_NAMING -> listOf(Triple("noCue", "Bez podpowiedzi", "%"), Triple("passed", "Nazwane (z podpowiedzią)", "%"),
            Triple("cue", "Średni poziom podpowiedzi", ""), Triple("sem", "Błędy znaczeniowe", ""), Triple("phon", "Błędy brzmieniowe", ""))
        StrokeContent.K_SFA -> listOf(Triple("named", "Nazwane", "%"), Triple("features", "Opisane cechy", "z 5"))
        StrokeContent.K_PCA -> listOf(Triple("features", "Trafione cechy", "%"), Triple("named", "Nazwane", "%"))
        StrokeContent.K_VNEST -> listOf(Triple("answers", "Pomysły", ""), Triple("sentences", "Zdania dobrze", "%"))
        StrokeContent.K_RET -> listOf(Triple("wordsStart", "Słowa na początku", ""), Triple("wordsEnd", "Słowa na końcu", ""), Triple("full", "Pełne zdanie", "%"))
        StrokeContent.K_INFLECT -> listOf(Triple("correct", "Poprawnie", "%"), Triple("wrongForm", "Inna forma słowa", ""))
        StrokeContent.K_DRILL -> listOf(Triple("passed", "Wyraźne słowa", "%"), Triple("time", "Czas zestawu", "s"))
        StrokeContent.K_IMITATE -> listOf(Triple("echo", "Po lektorze", "%"), Triple("alone", "Samodzielnie", "%"))
        StrokeContent.K_MIT -> listOf(Triple("alone", "Samodzielnie", "%"), Triple("answer", "Odpowiedź na pytanie", "%"))
        StrokeContent.K_AUTO -> listOf(Triple("passed", "Zgodność", "%"))
        StrokeContent.K_SCRIPT -> listOf(Triple("score", "Zgodność", "%"), Triple("stage", "Etap", "z 5"))
        StrokeContent.K_COMPREHEND, StrokeContent.K_READ, StrokeContent.K_WRITE -> listOf(Triple("correct", "Poprawnie", "%"), Triple("level", "Poziom", ""))
        else -> listOf(Triple("passed", "Zaliczone", "%"))
    }

    // na końcu klasy: wszystkie pola są już zainicjalizowane
    init {
        val first = startScreen
        if (first != null) runCatching { openScreen(first) }.onFailure { System.err.println("Po udarze: $it"); showHub() } else showHub()
    }
}

/** Obrazek-emoji rysowany czcionką emoji Windows (jak znaczki kafelków) – pewniejsze niż emoji w tekście HTML. */
class EmojiIcon(emoji: String, private val px: Int, private val color: Color = Palette.accentDark) : javax.swing.Icon {
    private val subst = mapOf("👍" to "✔", "👎" to "✘", "🤷" to "?")
    private val glyph = Glyphs.pick(subst[emoji] ?: emoji.replace("\u200D", ""), "?", px)
    override fun getIconWidth() = (px * 1.35).toInt()
    override fun getIconHeight() = (px * 1.25).toInt()
    override fun paintIcon(c: Component?, g: java.awt.Graphics, x: Int, y: Int) {
        val g2 = g.create() as java.awt.Graphics2D
        g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g2.font = glyph.first
        g2.color = color
        val fm = g2.fontMetrics
        val t = glyph.second
        g2.drawString(t, x + (iconWidth - fm.stringWidth(t)) / 2, y + (iconHeight - fm.height) / 2 + fm.ascent)
        g2.dispose()
    }
}
