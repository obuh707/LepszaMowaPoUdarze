package pl.lepszamowa.serwer

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.BindException
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import javax.swing.BorderFactory
import javax.swing.BoxLayout
import javax.swing.DefaultListModel
import javax.swing.JButton
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.WindowConstants

const val VERSION = "1.0.0"

/**
 * Lepsza Mowa – serwer. Uruchomienie: LepszaMowaSerwer.exe [--dane <folder>] [--port <n>] [--bez-okna]
 * Domyślny folder danych: %LOCALAPPDATA%\LepszaMowaSerwer.
 */
fun main(args: Array<String>) {
    fun arg(name: String) = args.indexOf(name).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }
    val dataDir = arg("--dane")?.let { File(it) } ?: defaultDataDir()
    val cfg = Config(dataDir)
    arg("--port")?.toIntOrNull()?.let { cfg.port = it }
    val headless = "--bez-okna" in args || GraphicsEnvironment.isHeadless()

    val store = Store(dataDir)
    val server = Server(cfg, store)
    try {
        server.start()
    } catch (e: BindException) {
        val msg = "Port ${cfg.port} jest zajęty – serwer jest już uruchomiony albo używa go inny program.\n" +
            "Możesz zmienić port w pliku:\n${cfg.file.absolutePath}"
        if (headless) System.err.println(msg)
        else JOptionPane.showMessageDialog(null, msg, "Lepsza Mowa – serwer", JOptionPane.ERROR_MESSAGE)
        kotlin.system.exitProcess(1)
    }

    val panel = "http://localhost:${cfg.port}/"
    println("Lepsza Mowa – serwer $VERSION")
    println("Panel: $panel")
    println("Adres dla aplikacji: ${Server.lanAddresses().joinToString(" lub ") { "$it:${cfg.port}" }.ifBlank { "(brak sieci)" }}")
    println("Klucz dostępu: ${cfg.key}")
    println("Dane: ${dataDir.absolutePath}")

    if (headless) {
        server.onEvent = { println("${SimpleDateFormat("HH:mm:ss").format(Date())}  $it") }
        return   // wątki serwera trzymają program przy życiu
    }
    SwingUtilities.invokeLater { Window(cfg, store, server, panel).isVisible = true }
}

fun defaultDataDir(): File {
    val local = System.getenv("LOCALAPPDATA")
    return if (!local.isNullOrBlank()) File(local, "LepszaMowaSerwer")
    else File(System.getProperty("user.home"), ".lepszamowa-serwer")
}

/** Małe okno: adres i klucz do wpisania w aplikacji, ostatnie wysyłki, przycisk panelu. Zamknięcie = koniec serwera. */
private class Window(cfg: Config, store: Store, server: Server, panel: String) : JFrame("Lepsza Mowa – serwer") {
    private val log = DefaultListModel<String>()

    init {
        runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
        defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
        addWindowListener(object : java.awt.event.WindowAdapter() {
            override fun windowClosing(e: java.awt.event.WindowEvent) {
                val r = JOptionPane.showConfirmDialog(this@Window,
                    "Zamknąć serwer? Aplikacje nie będą mogły wysyłać wyników, dopóki go znów nie uruchomisz.",
                    "Lepsza Mowa – serwer", JOptionPane.YES_NO_OPTION)
                if (r == JOptionPane.YES_OPTION) { server.stop(); kotlin.system.exitProcess(0) }
            }
        })
        runCatching { iconImage = javax.imageio.ImageIO.read(javaClass.getResource("/panel/ikona.png")) }

        val big = Font("Segoe UI", Font.BOLD, 20)
        val normal = Font("Segoe UI", Font.PLAIN, 15)
        val col = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createEmptyBorder(16, 20, 10, 20)
        }
        fun label(t: String, f: Font = normal, c: Color = Color(0x33, 0x33, 0x33)) =
            JLabel(t).apply { font = f; foreground = c; alignmentX = 0f }

        col.add(label("Serwer działa", big, Color(0x1b, 0x7f, 0x4b)))
        col.add(label(" "))
        col.add(label("W aplikacji (Postępy → Wysyłanie na serwer) wpisz:"))
        val addrs = Server.lanAddresses().map { "$it:${cfg.port}" }
        col.add(label("Adres:  " + addrs.ifEmpty { listOf("brak połączenia z siecią") }.joinToString("   lub   "), big))
        col.add(label("Klucz:  " + cfg.key.ifBlank { "(bez klucza)" }, big))
        col.add(label(" "))
        col.add(label("<html>Telefon musi być w tej samej sieci Wi-Fi co ten komputer. Jeśli Windows zapyta o zaporę, " +
            "zezwól na dostęp w sieciach prywatnych.</html>", Font("Segoe UI", Font.PLAIN, 13), Color.DARK_GRAY))
        col.add(label(" "))
        col.add(label("Ostatnie wysyłki:", Font("Segoe UI", Font.BOLD, 14)))

        val list = JList(log).apply { font = Font("Segoe UI", Font.PLAIN, 13); visibleRowCount = 7 }
        log.addElement("${time()}  Uruchomiono. Urządzeń: ${store.deviceCount()}, wyników: ${store.entryCount()}.")

        val buttons = JPanel().apply {
            add(JButton("Otwórz panel wyników").apply { font = normal; addActionListener { browse(panel) } })
            add(JButton("Kopiuj klucz").apply { font = normal; addActionListener {
                java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(cfg.key), null) } })
            add(JButton("Folder danych").apply { font = normal; addActionListener {
                runCatching { Desktop.getDesktop().open(cfg.dataDir) } } })
        }

        contentPane = JPanel(BorderLayout()).apply {
            add(col, BorderLayout.NORTH)
            add(JScrollPane(list).apply { border = BorderFactory.createEmptyBorder(0, 20, 0, 20) }, BorderLayout.CENTER)
            add(buttons, BorderLayout.SOUTH)
        }
        size = Dimension(620, 520)
        minimumSize = Dimension(520, 420)
        setLocationRelativeTo(null)

        server.onEvent = { msg -> SwingUtilities.invokeLater {
            log.add(0, "${time()}  $msg")
            while (log.size() > 200) log.removeElementAt(log.size() - 1)
        } }
        browse(panel)
    }

    private fun time() = SimpleDateFormat("HH:mm:ss").format(Date())

    private fun browse(url: String) {
        runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url)) }
    }
}
