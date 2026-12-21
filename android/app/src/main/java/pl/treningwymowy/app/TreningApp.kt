package pl.treningwymowy.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * „Czarna skrzynka”: gdy aplikacja się wywróci, zapisuje opis błędu do pliku.
 * Przy następnym uruchomieniu ekran startowy pokazuje go z możliwością udostępnienia.
 */
class TreningApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { CrashLog.save(this, "wątek: ${thread.name}", error) }
            previous?.uncaughtException(thread, error)
        }
        registerActivityLifecycleCallbacks(KeepScreenOn)
        registerActivityLifecycleCallbacks(PlanFlow)
        SpontaneousHistory.onSaved = { PlanFlow.onSaved(it); ServerSync.syncAsync(this) }
        // wysyłanie wyników na serwer (jeśli włączone w Postępach)
        ServerSync.platform = "Android ${Build.VERSION.RELEASE} – ${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        ServerSync.appVersion = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: ""
        ServerSync.catalog = { SyncCatalog.build() }
        ServerSync.syncAsync(this)
        // zaimportowane pakiety materiałów (np. z książek użytkownika) – tylko w prywatnym katalogu aplikacji
        runCatching { Materials.init(File(filesDir, "materials")) }
        runCatching { RateDefinition.load(this) }
    }
}

/**
 * Ekran nie gaśnie podczas ćwiczeń. Trzy niezależne zabezpieczenia (niektóre nakładki producentów
 * pomijają pojedynczą flagę albo gubią ją po powrocie do aplikacji):
 *  1. flaga okna FLAG_KEEP_SCREEN_ON (ustawiana ponownie przy każdym powrocie),
 *  2. keepScreenOn na głównym widoku,
 *  3. blokada wybudzenia, trzymana tylko gdy ekran ćwiczenia jest na wierzchu.
 */
object KeepScreenOn : Application.ActivityLifecycleCallbacks {

    private val exerciseScreens: List<Class<*>> = listOf(
        CheckupActivity::class.java,
        MainActivity::class.java, SpontaneousActivity::class.java, VoiceExercisesActivity::class.java,
        RelaxActivity::class.java, SummaryActivity::class.java
    )
    private val locks = HashMap<Activity, PowerManager.WakeLock>()

    private fun applies(a: Activity) = exerciseScreens.any { it.isInstance(a) }

    private fun keepOn(a: Activity) {
        a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        a.window.decorView.keepScreenOn = true
    }

    override fun onActivityCreated(a: Activity, b: Bundle?) { if (applies(a)) keepOn(a) }

    @Suppress("DEPRECATION")   // SCREEN_DIM_WAKE_LOCK – przestarzała, ale wciąż działa jako zapas
    override fun onActivityResumed(a: Activity) {
        if (!applies(a)) return
        keepOn(a)
        if (locks[a] == null) runCatching {
            val pm = a.getSystemService(Context.POWER_SERVICE) as PowerManager
            val lock = pm.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "TreningWymowy:cwiczenie")
            lock.setReferenceCounted(false)
            lock.acquire(60 * 60 * 1000L)    // maks. godzina – zabezpieczenie przed zapomnianą blokadą
            locks[a] = lock
        }
    }

    override fun onActivityPaused(a: Activity) {
        locks.remove(a)?.let { runCatching { if (it.isHeld) it.release() } }
    }

    override fun onActivityStarted(a: Activity) {}
    override fun onActivityStopped(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
    override fun onActivityDestroyed(a: Activity) { onActivityPaused(a) }
}

object CrashLog {
    private const val FILE = "ostatni_blad.txt"

    fun save(ctx: Context, where: String, error: Throwable) {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val text = "Mowa po udarze ${BuildConfigInfo.version(ctx)}\n" +
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}, $where\n\n$sw"
        File(ctx.filesDir, FILE).writeText(text)
    }

    /** Zwraca zapisany opis błędu (i usuwa go), albo null. */
    fun takeLast(ctx: Context): String? {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return null
        val t = runCatching { f.readText() }.getOrNull()
        f.delete()
        return t
    }
}

object BuildConfigInfo {
    fun version(ctx: Context): String = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        "wersja ${pi.versionName}"
    }.getOrDefault("")
}
