package pl.lepszamowa.desktop

import android.content.Context
import pl.treningwymowy.app.VoskEngine
import java.io.File
import javax.swing.SwingUtilities

/** Dane aplikacji: na Windows w %APPDATA%\MowaPoUdarze, gdzie indziej w ~/.mowapoudarze. */
object App : Context(
    (System.getProperty("mowapoudarze.data")?.let { File(it) }
        ?: System.getenv("APPDATA")?.let { File(it, "MowaPoUdarze") } ?: File(System.getProperty("user.home"), ".mowapoudarze")).also { it.mkdirs() }
) {
    const val VERSION = "2.3.6"

    /** Folder na raporty i nagrania (Dokumenty\MowaPoUdarze). */
    val documents: File
        get() = File(System.getProperty("user.home"), "Documents").let { if (it.exists()) it else File(System.getProperty("user.home")) }
            .let { File(it, "MowaPoUdarze") }.also { it.mkdirs() }

    fun ui(block: () -> Unit) = SwingUtilities.invokeLater(block)

    /** Wspólny wątek do analiz (żeby okno nie „zamarzało”). */
    val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "analiza").apply { isDaemon = true } }
}

/**
 * Model rozpoznawania mowy (Vosk, polski, ok. 50 MB): pobierany raz, potem wczytywany przy starcie.
 * [status] dostaje komunikaty do wyświetlenia (w wątku okna).
 */
object ModelState {
    @Volatile var ready = false
        private set
    @Volatile var busy = false
        private set
    @Volatile var message = ""
        private set
    private val listeners = ArrayList<() -> Unit>()

    fun onChange(l: () -> Unit) { synchronized(listeners) { listeners += l } }
    private fun notifyAll(msg: String) {
        message = msg
        val ls = synchronized(listeners) { listeners.toList() }
        App.ui { ls.forEach { it() } }
    }

    /** Wczytuje model, a jeśli go nie ma – pobiera. Bezpieczne do wielokrotnego wywołania. */
    fun ensure() {
        if (ready || busy) return
        busy = true
        Thread {
            try {
                if (!VoskEngine.isInstalled(App)) {
                    notifyAll("Pobieram model rozpoznawania mowy (ok. 50 MB, jednorazowo)…")
                    VoskEngine.download(App) { pct -> if (pct >= 0) notifyAll("Pobieram model rozpoznawania mowy: $pct%") }
                }
                notifyAll("Wczytuję model rozpoznawania mowy…")
                VoskEngine.load(App)
                ready = true
                notifyAll("")
            } catch (t: Throwable) {
                notifyAll("Nie udało się przygotować rozpoznawania mowy: ${t.message ?: t.javaClass.simpleName}. Sprawdź internet i uruchom program ponownie.")
            } finally {
                busy = false
            }
        }.apply { isDaemon = true }.start()
    }
}
