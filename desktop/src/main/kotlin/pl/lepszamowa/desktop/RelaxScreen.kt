package pl.lepszamowa.desktop

import pl.treningwymowy.app.RelaxContent
import pl.treningwymowy.app.SpontaneousHistory
import java.awt.BasicStroke
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import javax.imageio.ImageIO
import javax.swing.ButtonGroup
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JRadioButton
import javax.swing.SwingConstants
import javax.swing.Timer
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.PI

/** Oddech i rozluźnienie – te same sesje z lektorem co w telefonie, ze wskaźnikiem oddechu. */
class RelaxScreen(private val win: MainWindow) : JPanel(BorderLayout()), Screen {
    override val component: Component get() = this

    private val body = JPanel(BorderLayout()).apply { background = Palette.bg }
    private var session: RelaxContent.Session = RelaxContent.WARMUP
    private var stepIdx = 0
    private var token = 0
    private var inAction = false
    private var actionStart = 0L
    private var paused = false
    private var pausedAt = 0L
    private var sessionStart = 0L
    private var lastPhaseKey = ""
    private var ticker: Timer? = null
    private val cues = JCheckBox("Lektor mówi „wdech / wydech”").apply { font = Fonts.plain(15); isOpaque = false; isSelected = true }

    private val counter = JLabel(" ").apply { font = Fonts.plain(15); foreground = Palette.textSecondary; alignmentX = Component.LEFT_ALIGNMENT }
    private val stepText = wrapLabel(" ", 22, Palette.text, width = 760)
    private val pacer = Pacer()
    private val rep = JLabel(" ").apply { font = Fonts.plain(16); foreground = Palette.textSecondary; alignmentX = Component.LEFT_ALIGNMENT }
    private val pauseBtn = RoundButton("❚❚  Pauza")

    init {
        background = Palette.bg
        add(header("Oddech i luz") { win.showHome() }, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
        pauseBtn.addActionListener { togglePause() }
        showMenu()
    }

    private fun showMenu() {
        stop()
        body.removeAll()
        val col = column()
        fun grid(title: String, hue: Pair<java.awt.Color, java.awt.Color>, tiles: List<Tile>) {
            if (col.componentCount > 0) col.add(gap(18))
            col.add(sectionHeader(title, "", hue))
            col.add(TileGrid(minTile = 290, maxCols = 4, tileHeight = 118).apply { tiles.forEach { add(it) } })
        }
        grid("Rozluźnienie i oddech (z lektorem)", Hues.GREEN,
            RelaxContent.SESSIONS.map { s -> Tile(s.icon, plain(s.title), s.intro, Hues.GREEN, big = false) { start(s) } })
        grid("Gimnastyka buzi i rezonans (z lektorem)", Hues.VIOLET,
            RelaxContent.ARTIC_SESSIONS.map { s -> Tile(s.icon, plain(s.title), s.intro, Hues.VIOLET, big = false) { start(s) } })
        grid("Codzienne wsparcie", Hues.BLUE, listOf(
            Tile("⏰", "Przypomnienie o przełykaniu", if (SwallowTimer.running) "Włączone – kliknij, aby zmienić" else
                "Sygnał i dymek przy zegarze co kilka minut", Hues.BLUE, big = false) { SwallowTimer.showDialog(this); showMenu() }))
        col.add(gap(6))
        col.add(row(cues))
        if (!Tts.available) col.add(wrapLabel("Bez polskiego głosu lektora polecenia są tylko na ekranie.", 14, Palette.warn))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    private fun start(s: RelaxContent.Session) {
        session = s
        sessionStart = System.currentTimeMillis()
        paused = false
        pauseBtn.text = "❚❚  Pauza"
        body.removeAll()
        val col = column()
        col.add(wrapLabel(plain(s.title), 24, Palette.accent, bold = true))
        col.add(counter)
        col.add(gap(10))
        col.add(stepText)
        col.add(gap(10))
        pacer.preferredSize = Dimension(700, 300); pacer.maximumSize = Dimension(Int.MAX_VALUE, 300)
        col.add(pacer)
        col.add(rep)
        col.add(gap(10))
        col.add(row(pauseBtn, RoundButton("Dalej  ›").apply { addActionListener { nextStep() } },
            RoundButton("‹  Lista").apply { addActionListener { showMenu() } }))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
        startStep(0)
    }

    private fun startStep(i: Int) {
        stepIdx = i
        val my = ++token
        ticker?.stop()
        inAction = false
        lastPhaseKey = ""
        val step = session.steps[i]
        counter.text = "Krok ${i + 1} z ${session.steps.size}"
        stepText.setHtml(plain(step.text), 760)
        rep.text = " "
        pacer.clear()
        if (paused) return
        if (Tts.available) {
            Tts.speak(step.text) { App.ui { if (my == token) beginAction() } }
            // zabezpieczenie, gdyby lektor nie zgłosił końca
            Timer((4000 + step.text.length * 90)) { if (my == token) beginAction() }.apply { isRepeats = false; start() }
        } else Timer(2500) { if (my == token) beginAction() }.apply { isRepeats = false; start() }
    }

    private fun beginAction() {
        if (inAction || paused) return
        inAction = true
        actionStart = System.currentTimeMillis()
        ticker?.stop()
        ticker = Timer(50) { tick() }.apply { start() }
    }

    private fun tick() {
        if (!inAction || paused) return
        val step = session.steps[stepIdx]
        val elapsed = System.currentTimeMillis() - actionStart
        val p = step.pacer
        if (p == null) {
            val total = step.seconds * 1000L
            if (elapsed >= total) { nextStep(); return }
            pacer.countdown(ceil((total - elapsed) / 1000.0).toInt(), elapsed.toFloat() / total)
            return
        }
        val phases = buildList {
            add(Triple(Pacer.Phase.INHALE, p.inhale, p.inhaleLabel))
            if (p.hold > 0) add(Triple(Pacer.Phase.HOLD, p.hold, p.holdLabel))
            add(Triple(Pacer.Phase.EXHALE, p.exhale, p.exhaleLabel))
            if (p.rest > 0) add(Triple(Pacer.Phase.REST, p.rest, "Odpocznij"))
        }
        val cycle = phases.sumOf { it.second } * 1000L
        if (elapsed >= cycle * p.reps) { nextStep(); return }
        val r = (elapsed / cycle).toInt()
        var t = elapsed % cycle
        var k = 0
        while (t >= phases[k].second * 1000L) { t -= phases[k].second * 1000L; k++ }
        val (phase, sec, label) = phases[k]
        pacer.show(phase, t.toFloat() / (sec * 1000f), label, ceil((sec * 1000L - t) / 1000.0).toInt())
        rep.text = "Powtórzenie ${r + 1} z ${p.reps}"
        val key = "$r-$k"
        if (key != lastPhaseKey) {
            lastPhaseKey = key
            val cue = when (phase) { Pacer.Phase.INHALE -> "wdech"; Pacer.Phase.HOLD -> "zatrzymaj"; Pacer.Phase.EXHALE -> "wydech"; else -> "" }
            if (cues.isSelected && cue.isNotEmpty()) Tts.speak(cue, 0)
        }
    }

    private fun nextStep() {
        if (stepIdx + 1 < session.steps.size) startStep(stepIdx + 1) else finish()
    }

    private fun togglePause() {
        if (!paused) {
            paused = true; pausedAt = System.currentTimeMillis()
            Tts.stop(); ticker?.stop()
            pauseBtn.text = "▶  Wznów"
        } else {
            paused = false; pauseBtn.text = "❚❚  Pauza"
            if (inAction) { actionStart += System.currentTimeMillis() - pausedAt; ticker?.start() } else startStep(stepIdx)
        }
    }

    private fun finish() {
        stop()
        val minutes = (System.currentTimeMillis() - sessionStart) / 60000.0
        runCatching { SpontaneousHistory.appendGeneric(App, "RELAX", mapOf("minutes" to minutes), session.title) }
        body.removeAll()
        val col = column()
        col.add(wrapLabel("Gotowe", 26, Palette.good, bold = true))
        col.add(wrapLabel("${plain(session.title)} – %.0f min. Dobra robota!".format(minutes.coerceAtLeast(1.0)), 18))
        col.add(gap(14))
        val all = RelaxContent.ALL
        val next = all.getOrNull(all.indexOf(session) + 1)
        val btns = arrayListOf<Component>(RoundButton("Jeszcze raz", primary = true).apply { addActionListener { start(session) } })
        if (next != null) btns += RoundButton("Następne: ${plain(next.title)}").apply { addActionListener { start(next) } }
        btns += RoundButton("Ćwiczenia głosu").apply { addActionListener { win.open(VoiceScreen(win)) } }
        btns += RoundButton("‹  Lista").apply { addActionListener { showMenu() } }
        col.add(row(*btns.toTypedArray()))
        body.add(scroll(col), BorderLayout.CENTER)
        body.revalidate(); body.repaint()
    }

    private fun stop() { token++; inAction = false; ticker?.stop(); Tts.stop() }

    override fun close() { stop() }
}

/** Koło oddechu: rośnie przy wdechu, maleje przy wydechu; odliczanie sekund. */
class Pacer : JComponent() {
    enum class Phase { IDLE, INHALE, HOLD, EXHALE, REST }
    private var phase = Phase.IDLE
    private var progress = 0f
    private var label = ""
    private var left = 0
    private var countdownOnly = false

    init { alignmentX = Component.LEFT_ALIGNMENT }

    fun show(p: Phase, progress: Float, label: String, secondsLeft: Int) {
        phase = p; this.progress = progress; this.label = label; left = secondsLeft; countdownOnly = false; repaint()
    }
    fun countdown(secondsLeft: Int, progress: Float) { phase = Phase.IDLE; this.progress = progress; label = ""; left = secondsLeft; countdownOnly = true; repaint() }
    fun clear() { phase = Phase.IDLE; label = ""; left = 0; countdownOnly = false; repaint() }

    override fun paintComponent(g: Graphics) {
        val g2 = g as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val cx = width / 2; val cy = height / 2
        val maxR = (minOf(width, height) / 2 - 10).coerceAtLeast(20)
        val minR = maxR * 0.42
        if (countdownOnly) {
            g2.color = Palette.cardBorder; g2.stroke = BasicStroke(10f)
            g2.drawOval(cx - maxR + 20, cy - maxR + 20, 2 * maxR - 40, 2 * maxR - 40)
            g2.color = Palette.accent
            g2.drawArc(cx - maxR + 20, cy - maxR + 20, 2 * maxR - 40, 2 * maxR - 40, 90, -(360 * progress).toInt())
            g2.font = Fonts.bold(40); val s = "$left"
            g2.drawString(s, cx - g2.fontMetrics.stringWidth(s) / 2, cy + 14)
            return
        }
        if (phase == Phase.IDLE) return
        val ease = (0.5 - 0.5 * cos(PI * progress)).toFloat()
        val r = when (phase) {
            Phase.INHALE -> minR + (maxR - minR) * ease
            Phase.HOLD -> maxR.toDouble()
            Phase.EXHALE -> maxR - (maxR - minR) * ease
            else -> minR
        }.toInt()
        g2.color = Palette.accentLight; g2.fillOval(cx - maxR, cy - maxR, 2 * maxR, 2 * maxR)
        g2.color = if (phase == Phase.EXHALE) Palette.accentDark else Palette.accent
        g2.fillOval(cx - r, cy - r, 2 * r, 2 * r)
        g2.color = java.awt.Color.WHITE
        g2.font = Fonts.bold(22)
        g2.drawString(plain(label), cx - g2.fontMetrics.stringWidth(plain(label)) / 2, cy)
        g2.font = Fonts.bold(30); val s = "$left"
        g2.drawString(s, cx - g2.fontMetrics.stringWidth(s) / 2, cy + 38)
    }
}

/**
 * Przypomnienie o przełykaniu na komputerze: co kilka minut krótki dźwięk i dymek przy zegarze
 * (działa, dopóki program jest otwarty – może być zminimalizowany).
 */
object SwallowTimer {
    private var timer: Timer? = null
    private var endAt = 0L
    private var count = 0
    private var sound = true
    private var tray: TrayIcon? = null
    val running get() = timer != null

    fun start(intervalMin: Int, durationMin: Int, withSound: Boolean) {
        stop()
        endAt = System.currentTimeMillis() + durationMin * 60_000L
        count = 0
        sound = withSound
        if (SystemTray.isSupported()) runCatching {
            val img = ImageIO.read(SwallowTimer::class.java.getResource("/icon.png"))
            tray = TrayIcon(img.getScaledInstance(16, 16, java.awt.Image.SCALE_SMOOTH), "Mowa po udarze – przypomnienia o przełykaniu").also {
                it.isImageAutoSize = true
                SystemTray.getSystemTray().add(it)
            }
        }
        timer = Timer(intervalMin * 60_000) { remind() }.apply { start() }
    }

    private fun remind() {
        if (System.currentTimeMillis() >= endAt) { stop(); return }
        count++
        if (sound) { Synth.click(true); Timer(250) { Synth.click(true) }.apply { isRepeats = false; start() } }
        val left = ((endAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0)
        tray?.displayMessage("Przełknij ślinę", "Przypomnienie nr $count • zostało ok. $left min", TrayIcon.MessageType.INFO)
    }

    fun stop() {
        timer?.stop(); timer = null
        tray?.let { t -> runCatching { SystemTray.getSystemTray().remove(t) } }
        tray = null
    }

    fun showDialog(parent: Component) {
        val prefs = App.getSharedPreferences("swallow", 0)
        val box = JPanel().apply { layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS) }
        box.add(wrapLabel("Co kilka minut usłyszysz krótki sygnał i zobaczysz dymek przy zegarze – to znak, żeby przełknąć ślinę. " +
            "Działa, dopóki program jest otwarty (może być zminimalizowany).", 15, width = 420))
        fun group(title: String, values: List<Int>, sel: Int): ButtonGroup {
            box.add(gap(8)); box.add(wrapLabel(title, 16, bold = true))
            val g = ButtonGroup()
            val r = row()
            values.forEach { v -> JRadioButton("$v min").apply { font = Fonts.plain(15); isSelected = v == sel; actionCommand = "$v"; g.add(this); r.add(this) } }
            box.add(r)
            return g
        }
        val gi = group("Co ile minut:", listOf(1, 2, 3, 5), prefs.getInt("interval", 2))
        val gd = group("Jak długo:", listOf(15, 30, 60, 120), prefs.getInt("duration", 30))
        val snd = JCheckBox("Z dźwiękiem").apply { font = Fonts.plain(15); isSelected = prefs.getBoolean("sound", true) }
        box.add(row(snd))
        val options = if (running) arrayOf("Uruchom od nowa", "Zatrzymaj", "Anuluj") else arrayOf("Start", "Anuluj")
        val r = JOptionPane.showOptionDialog(parent, box, "Przypomnienie o przełykaniu", JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, options, options[0])
        when {
            r == 0 -> {
                val iv = gi.selection?.actionCommand?.toIntOrNull() ?: 2
                val du = gd.selection?.actionCommand?.toIntOrNull() ?: 30
                prefs.edit().putInt("interval", iv).putInt("duration", du).putBoolean("sound", snd.isSelected).apply()
                start(iv, du, snd.isSelected)
            }
            r == 1 && running -> stop()
        }
    }
}
