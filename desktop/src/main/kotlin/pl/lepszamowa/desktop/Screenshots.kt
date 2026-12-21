package pl.lepszamowa.desktop

import pl.treningwymowy.app.DemoData
import pl.treningwymowy.app.Materials
import java.awt.Dimension
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Zrzuty ekranu do dokumentacji: `LepszaMowa --screenshots <folder> [pakiet.json]`.
 * Ładuje przykładową historię, otwiera po kolei ekrany i zapisuje je jako PNG. Uruchamiane w CI.
 */
object Screenshots {
    @Volatile var active = false

    fun run(out: File, pack: File?) {
        active = true
        out.mkdirs()
        DemoData.seed(App.filesDir)
        DemoData.seedStroke(App.filesDir)
        pack?.takeIf { it.exists() }?.let { runCatching { Materials.import(it.readText()) } }
        lateinit var win: MainWindow
        App.ui {
            win = MainWindow()
            win.size = Dimension(1200, 860)
            win.isVisible = true
        }
        Thread.sleep(4000)
        shot(win, out, "pc-01-start")
        val screens: List<Pair<String, (MainWindow) -> Screen>> = listOf(
            "pc-02-slowa-i-zdania" to { w -> WordsScreen(w) },
            "pc-03-mowa-spontaniczna" to { w -> SpontaneousScreen(w) },
            "pc-04-cwiczenia-glosu" to { w -> VoiceScreen(w) },
            "pc-05-oddech-i-luz" to { w -> RelaxScreen(w) },
            "pc-06-test-tygodniowy" to { w -> CheckupScreen(w) },
            "pc-07-postepy" to { w -> ProgressScreen(w) },
            "pc-08-drabinka" to { w -> LadderScreen(w) },
            "pc-09-rozmowa-i-porady" to { w -> CommunicationScreen(w) },
            "pc-10-materialy" to { w -> MaterialsScreen(w) },
            "pc-11-po-udarze" to { w -> StrokeScreen(w, demo = true) },
            "pc-12-nazywanie" to { w -> StrokeScreen(w, "naming", demo = true) },
            "pc-13-terapia-melodyczna" to { w -> StrokeScreen(w, "mit", demo = true) },
            "pc-14-drille" to { w -> StrokeScreen(w, "drill", demo = true) },
            "pc-15-skrypt" to { w -> StrokeScreen(w, "script", demo = true) },
            "pc-16-tablica" to { w -> StrokeScreen(w, "board", demo = true) },
            "pc-17-rozumienie" to { w -> StrokeScreen(w, "comp", demo = true) },
            "pc-18-raport" to { w -> StrokeScreen(w, "report", demo = true) },
        )
        for ((name, make) in screens) {
            App.ui { runCatching { win.open(make(win)) }.onFailure { System.err.println("$name: $it") } }
            Thread.sleep(2500)
            shot(win, out, name)
        }
        App.ui { win.showHome() }
        Thread.sleep(500)
        System.exit(0)
    }

    private fun shot(win: MainWindow, out: File, name: String) {
        var img: BufferedImage? = null
        javax.swing.SwingUtilities.invokeAndWait {
            val c = win.contentPane
            img = BufferedImage(c.width, c.height, BufferedImage.TYPE_INT_RGB).also {
                val g = it.createGraphics()
                c.printAll(g)
                g.dispose()
            }
        }
        ImageIO.write(img, "png", File(out, "$name.png"))
        println("zapisano $name.png")
    }
}
