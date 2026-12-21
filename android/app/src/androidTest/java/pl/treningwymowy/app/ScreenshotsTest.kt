package pl.treningwymowy.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Zrzuty ekranu do dokumentacji (README). Uruchamiane w CI na emulatorze (.github/workflows/zrzuty.yml);
 * pliki trafiają do /sdcard/Download/zrzuty. Używa przykładowej historii ([DemoData]) i przykładowego pakietu materiałów.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotsTest {
    @get:Rule
    val perms: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS)

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx: Context = inst.targetContext

    private fun sh(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).use { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
        }
    }

    /** Bez ActivityScenario (czekał na bezczynność aplikacji i się wieszał): start, odczekanie, zrzut. */
    private fun shot(name: String, intent: Intent, waitMs: Long = 3500, scroll: Boolean = false) {
        android.util.Log.i("Zrzuty", "start $name")
        runCatching {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            Thread.sleep(waitMs)
            if (scroll) { sh("input swipe 540 1900 540 500 600"); Thread.sleep(1500) }
            sh("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")   // np. „Launcher nie odpowiada”
            Thread.sleep(500)
            sh("screencap -p /sdcard/Download/zrzuty/$name.png")
        }.onFailure { android.util.Log.e("Zrzuty", "$name: $it") }
        android.util.Log.i("Zrzuty", "koniec $name")
    }

    private inline fun <reified A : Activity> of() = Intent(ctx, A::class.java)

    @Test
    fun screenshots() {
        sh("mkdir -p /sdcard/Download/zrzuty")
        DemoData.seed(ctx.filesDir)
        runCatching {
            val pack = inst.context.assets.open("przyklad-pakietu.json").bufferedReader().readText()
            Materials.import(pack)
        }
        // pierwsze uruchomienie aplikacji bywa puste (ładowanie) – zrzut próbny i jego usunięcie
        Thread.sleep(5000)
        shot("_rozgrzewka", of<MainActivity>(), waitMs = 8000)
        sh("rm -f /sdcard/Download/zrzuty/_rozgrzewka.png")
        shot("tel-01-start", of<MainActivity>())
        shot("tel-02-plan-dnia", of<DailyPlanActivity>())
        shot("tel-03-zdania", of<MainActivity>()
            .putExtra(MainActivity.EXTRA_MODE, ExerciseLists.MODE_SENTENCES)
            .putStringArrayListExtra(MainActivity.EXTRA_WORDS, arrayListOf(
                "Wieczorem gramy w karty przy kominku.", "Na śniadanie zjadłem jajecznicę.", "Jutro pojedziemy nad jezioro."))
            .putExtra(MainActivity.EXTRA_LIST_NAME, "Przykład"), waitMs = 2000)
        shot("tel-04-mowa-spontaniczna", of<SpontaneousActivity>())
        shot("tel-06-cwiczenia-glosu", of<VoiceExercisesActivity>())
        shot("tel-07-zielona-strefa", of<VoiceExercisesActivity>()
            .putExtra(VoiceExercisesActivity.EXTRA_EXERCISE, VoiceContent.Exercise.ZONE.name))
        shot("tel-08-oddech-i-luz", of<RelaxActivity>())
        shot("tel-09-drabinka", of<LadderActivity>())
        shot("tel-10-rozmowa", of<CommunicationActivity>())
        shot("tel-11-test-tygodniowy", of<CheckupActivity>())
        shot("tel-12-postepy", of<ProgressActivity>())
        shot("tel-13-materialy", of<MaterialsActivity>())
    }

    /**
     * Tylko ekrany, które różnią się od aplikacji Lepsza Mowa: ekran startowy (kafelek „Po udarze”)
     * i moduł „Po udarze”. Pozostałe zrzuty są skopiowane z repozytorium LepszaMowa.
     */
    @Test
    fun strokeScreenshots() {
        sh("mkdir -p /sdcard/Download/zrzuty")
        DemoData.seed(ctx.filesDir)
        DemoData.seedStroke(ctx.filesDir)
        Thread.sleep(5000)                                   // emulator jeszcze się „rozgrzewa”
        // pierwsze uruchomienie aplikacji bywa puste (ładowanie) – zrzut próbny i jego usunięcie
        shot("_rozgrzewka", of<MainActivity>(), waitMs = 8000)
        sh("rm -f /sdcard/Download/zrzuty/_rozgrzewka.png")
        shot("tel-01-start", of<MainActivity>())
        shot("tel-01b-start-kafelki", of<MainActivity>(), scroll = true)
        fun stroke(name: String, screen: String, waitMs: Long = 3000) =
            shot(name, of<StrokeActivity>().putExtra(StrokeActivity.EXTRA_DEMO, true).putExtra(StrokeActivity.EXTRA_SCREEN, screen), waitMs)
        stroke("tel-14-po-udarze", "hub")
        stroke("tel-15-po-udarze-dalej", "hub2")
        stroke("tel-16-nazywanie", "naming")
        stroke("tel-17-cechy-znaczenia", "sfa")
        stroke("tel-18-siec-czasownika", "vnest")
        stroke("tel-19-rozbuduj-zdanie", "ret")
        stroke("tel-20-drille", "drill")
        stroke("tel-21-terapia-melodyczna", "mit")
        stroke("tel-22-skrypt", "script")
        stroke("tel-23-tablica", "board")
        stroke("tel-24-karta-afazja", "card")
        stroke("tel-25-rozumienie", "comp")
        stroke("tel-26-pisanie", "write")
        stroke("tel-27-wyrazna-mowa", "clear")
        stroke("tel-28-ustawienia", "settings")
        stroke("tel-29-raport", "report")
    }
}
