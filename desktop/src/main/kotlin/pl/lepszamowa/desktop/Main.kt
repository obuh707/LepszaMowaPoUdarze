package pl.lepszamowa.desktop

import com.formdev.flatlaf.FlatLightLaf
import pl.treningwymowy.app.Materials
import pl.treningwymowy.app.SpontaneousHistory
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.GridLayout
import java.util.Calendar
import javax.imageio.ImageIO
import javax.swing.BorderFactory
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.UIManager
import javax.swing.WindowConstants

fun main(args: Array<String>) {
    // tryb zrzutów: osobny, tymczasowy folder danych – nie rusza historii użytkownika
    if (args.firstOrNull() == "--screenshots")
        System.setProperty("lepszamowa.data", java.nio.file.Files.createTempDirectory("lepszamowa-zrzuty").toString())
    // Vosk zwraca tekst w UTF-8; JNA domyślnie czyta go w kodowaniu Windows (cp1250) i psuje polskie litery
    // („zarzÄ…d” zamiast „zarząd”). Musi być ustawione, zanim JNA się załaduje.
    System.setProperty("jna.encoding", "UTF-8")
    System.setProperty("awt.useSystemAAFontSettings", "on")
    runCatching { FlatLightLaf.setup() }
    UIManager.put("Button.arc", 18)
    UIManager.put("Component.arc", 12)
    UIManager.put("defaultFont", Fonts.plain(16))
    // zaimportowane pakiety materiałów (np. z książek użytkownika) – w danych programu, nie w instalacji
    runCatching { Materials.init(java.io.File(App.filesDir, "materials")) }
    runCatching { pl.treningwymowy.app.RateDefinition.load(App) }
    if (args.firstOrNull() != "--screenshots") {
        // wysyłanie wyników na serwer (jeśli włączone przyciskiem „Wysyłanie na serwer”)
        pl.treningwymowy.app.ServerSync.platform = System.getProperty("os.name") + runCatching { " – " + java.net.InetAddress.getLocalHost().hostName }.getOrDefault("")
        pl.treningwymowy.app.ServerSync.appVersion = App.VERSION
        pl.treningwymowy.app.ServerSync.catalog = { ProgressScreen.catalogJson() }
        SpontaneousHistory.onSaved = { pl.treningwymowy.app.ServerSync.syncAsync(App) }
        pl.treningwymowy.app.ServerSync.syncAsync(App)
    }
    if (args.firstOrNull() == "--screenshots") {
        Screenshots.run(java.io.File(args.getOrElse(1) { "zrzuty" }), args.getOrNull(2)?.let { java.io.File(it) })
        return
    }
    App.ui { MainWindow().isVisible = true }
}

/** Okno główne: ekran startowy z kafelkami i ekrany ćwiczeń (przełączane). */
class MainWindow : JFrame("Mowa po udarze – trening mowy") {
    private val cards = CardLayout()
    private val content = JPanel(cards)
    private var current: Screen? = null
    private val home = HomeScreen(this)

    init {
        defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
        minimumSize = Dimension(900, 680)
        size = Dimension(1080, 800)
        setLocationRelativeTo(null)
        runCatching { iconImage = ImageIO.read(javaClass.getResource("/icon.png")) }
        content.background = Palette.bg
        content.add(home, "home")
        contentPane = content
        Tts.detect { App.ui { home.refresh() } }
        ModelState.onChange { home.refresh() }
        ModelState.ensure()
    }

    /** Pokazuje ekran ćwiczenia; poprzedni jest zamykany (zatrzymuje nagrywanie i lektora). */
    fun open(s: Screen) {
        current?.close()
        current?.let { content.remove(it.component) }
        current = s
        content.add(s.component, "screen")
        cards.show(content, "screen")
        content.revalidate()
    }

    fun showHome() {
        current?.close()
        current?.let { content.remove(it.component) }
        current = null
        home.refresh()
        cards.show(content, "home")
    }
}

/** Ekran ćwiczeń: komponent do pokazania i sprzątanie przy wyjściu. */
interface Screen {
    val component: Component
    fun close() {}
}

class HomeScreen(private val win: MainWindow) : JPanel(BorderLayout()) {
    private val voiceBtn = RoundButton("Głos lektora").apply {
        addActionListener { VoiceDialog.show(this) { refresh() } }
    }

    private val syncBtn = RoundButton("Wysyłanie na serwer").apply {
        addActionListener { SyncDialogDesktop.show(this) }
    }

    private val greeting = JLabel().apply { font = Fonts.bold(30); foreground = Palette.text }
    private val week = wrapLabel("", 16, Palette.textSecondary)
    private val status = wrapLabel("", 15, Palette.warn, width = 760)

    init {
        background = Palette.bg
        val col = column()
        col.border = BorderFactory.createEmptyBorder(30, 40, 24, 40)
        col.add(greeting)
        col.add(gap(4))
        col.add(week)
        col.add(gap(20))
        val grid = TileGrid(minTile = 270, maxCols = 3, tileHeight = 200, gapPx = 18).apply {
            add(Tile("Aa", "Słowa i zdania", "Czytanie na głos z oceną wymowy, akcent w zdaniu, własne listy", Hues.TEAL) { win.open(WordsScreen(win)) })
            add(Tile("“ ”", "Mowa spontaniczna", "Opowiadanie, rozmowa, humor, pamięć – z oceną AI składni i sensu", Hues.BLUE) { win.open(SpontaneousScreen(win)) })
            add(Tile("♪", "Ćwiczenia głosu", "„aaa”, zjeżdżalnia tonu, głośność, rytm, tempo, drżenie", Hues.VIOLET) { win.open(VoiceScreen(win)) })
            add(Tile("≈", "Oddech i luz", "Rozluźnienie, oddech, gimnastyka buzi, przełykanie", Hues.GREEN) { win.open(RelaxScreen(win)) })
            add(Tile("✓", "Test tygodniowy", "Cztery krótkie próby i raport dla logopedy", Hues.AMBER) { win.open(CheckupScreen(win)) })
            add(Tile("↗", "Postępy", "Wykresy wyników wszystkich ćwiczeń", Hues.ROSE) { win.open(ProgressScreen(win)) })
            add(Tile("🪜", "Drabinka głoski", "Jedna głoska od sylab po rozmowę – z lusterkiem i odsłuchem", Hues.TEAL) { win.open(LadderScreen(win)) })
            add(Tile("🗨", "Rozmowa i porady", "Tablica liter, powiedz za mnie, sygnały, porady dla rodziny", Hues.BLUE) { win.open(CommunicationScreen(win)) })
            add(Tile("📚", "Materiały dodatkowe", "Import własnych słów, zdań i tekstów (np. z książek)", Hues.ROSE) { win.open(MaterialsScreen(win)) })
            add(Tile("🧠", "Po udarze", "Afazja, apraksja, wyraźna mowa – nazywanie, drille, terapia melodyczna, tablica", Hues.VIOLET) { win.open(StrokeScreen(win)) })
        }
        col.add(grid)
        col.add(gap(14))
        col.add(row(voiceBtn, syncBtn))
        col.add(gap(8))
        col.add(status)
        col.add(gap(10))
        col.add(wrapLabel("Wersja ${App.VERSION}  •  dane: ${App.filesDir.absolutePath}", 13, Palette.textSecondary))
        add(scroll(col), BorderLayout.CENTER)
        refresh()
    }

    fun refresh() {
        voiceBtn.text = "Głos lektora: ${Tts.voiceName()}"
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greeting.text = when (h) { in 5..10 -> "Dzień dobry"; in 11..17 -> "Witaj"; else -> "Dobry wieczór" }
        val streak = runCatching { SpontaneousHistory.streak(App) }.getOrDefault(0)
        val lastCheck = runCatching { SpontaneousHistory.load(App).lastOrNull { it.task == CheckupScreen.KEY } }.getOrNull()
        val days = lastCheck?.let { ((System.currentTimeMillis() - it.time) / 86_400_000L).toInt() }
        week.setHtml(buildString {
            append(if (streak > 0) "Ćwiczysz $streak ${if (streak == 1) "dzień" else "dni"} z rzędu. " else "Zacznij dziś serię ćwiczeń. ")
            append(when {
                days == null -> "Test tygodniowy: jeszcze nie zrobiony."
                days >= 7 -> "Czas na test tygodniowy!"
                else -> "Kolejny test tygodniowy za ${7 - days} ${if (7 - days == 1) "dzień" else "dni"}."
            })
        })
        val notes = ArrayList<String>()
        if (ModelState.message.isNotEmpty()) notes += ModelState.message
        if (SwallowTimer.running) notes += "Przypomnienia o przełykaniu są włączone (Oddech i luz → Przypomnienie o przełykaniu)."
        if (Tts.checked && !Tts.available) notes += "Lektor: brak polskiego głosu. Kliknij „Głos lektora” i pobierz naturalny głos " +
            "(ok. 20 MB, potem działa bez internetu). Bez lektora wszystko inne działa."
        status.setHtml(notes.joinToString("\n\n"), 760)
        status.isVisible = notes.isNotEmpty() && !Screenshots.active
    }
}
