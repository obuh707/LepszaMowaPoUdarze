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
    private fun shot(name: String, intent: Intent, waitMs: Long = 3500) {
        android.util.Log.i("Zrzuty", "start $name")
        runCatching {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            Thread.sleep(waitMs)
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
}
