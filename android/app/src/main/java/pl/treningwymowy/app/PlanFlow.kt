package pl.treningwymowy.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Plan dnia „po kolei”: gdy ćwiczenie uruchomione z planu zapisze wynik, na ekranie ćwiczenia
 * (albo podsumowania) pojawia się pasek z następnym ćwiczeniem planu i przyciskiem „Dalej”.
 */
object PlanFlow : Application.ActivityLifecycleCallbacks {

    /** Pozycja planu: klucz w historii, ile razy dziennie, jak uruchomić. */
    class Item(val key: String, val title: String, val icon: String, val times: Int, val launch: (Activity) -> Unit)

    val ITEMS: List<Item> = listOf(
        Item("RELAX", "Rozgrzewka: rozluźnienie", "🧘", 1) { a ->
            a.startActivity(Intent(a, RelaxActivity::class.java).putExtra(RelaxActivity.EXTRA_SESSION, 0))
        },
        Item("VOWEL", "Długie „aaaa”", "🅰", 3) { voice(it, VoiceContent.Exercise.VOWEL) },
        Item("DDK", "Pa-ta-ka", "🥁", 1) { voice(it, VoiceContent.Exercise.DDK) },
        Item("ZONE", "Zielona strefa głośności", "🟩", 1) { voice(it, VoiceContent.Exercise.ZONE) },
        Item("SENTENCES", "5 zdań do przeczytania", "📝", 1) { a ->
            val five = ExerciseLists.load(a, ExerciseLists.MODE_SENTENCES).shuffled().take(5)
            a.startActivity(Intent(a, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_MODE, ExerciseLists.MODE_SENTENCES)
                .putStringArrayListExtra(MainActivity.EXTRA_WORDS, ArrayList(five))
                .putExtra(MainActivity.EXTRA_LIST_NAME, "Plan dnia")
                .putExtra(MainActivity.EXTRA_HISTORY_KEY, "SENTENCES"))
        },
        Item("QUESTION", "Pytanie otwarte", "💬", 1) { a ->
            a.startActivity(Intent(a, SpontaneousActivity::class.java)
                .putExtra(SpontaneousActivity.EXTRA_TASK, SpontaneousContent.Task.QUESTION.name))
        }
    )

    private fun voice(a: Activity, e: VoiceContent.Exercise) =
        a.startActivity(Intent(a, VoiceExercisesActivity::class.java).putExtra(VoiceExercisesActivity.EXTRA_EXERCISE, e.name))

    const val EXTRA_CONTINUE = "plan_continue"
    private const val BANNER_TAG = "planBanner"

    /** Ćwiczenie uruchomiono z planu (do zamknięcia ekranu planu). */
    var active = false
    /** Ćwiczenie z planu właśnie zapisało wynik – czeka pasek „Dalej”. */
    var ready = false
        private set

    private val main = Handler(Looper.getMainLooper())
    private var resumed: Activity? = null

    fun counts(ctx: Context): Map<String, Int> {
        val today = SpontaneousHistory.dayStart(System.currentTimeMillis())
        return SpontaneousHistory.load(ctx).filter { SpontaneousHistory.dayStart(it.time) == today }
            .groupingBy { it.task }.eachCount()
    }

    /** Pierwsza niewykonana dziś pozycja planu (null – plan wykonany). */
    fun next(ctx: Context): Item? {
        val c = counts(ctx)
        return ITEMS.firstOrNull { (c[it.key] ?: 0) < it.times }
    }

    fun label(ctx: Context, item: Item): String {
        val n = counts(ctx)[item.key] ?: 0
        return "${item.icon}  ${item.title}" + if (item.times > 1) "  (${n + 1}/${item.times})" else ""
    }

    fun launch(a: Activity, item: Item) {
        active = true
        ready = false
        item.launch(a)
    }

    fun consumeReady() { ready = false }

    /** Wywoływane przy każdym zapisie w historii ([SpontaneousHistory.onSaved]). */
    fun onSaved(key: String) {
        if (!active || ITEMS.none { it.key == key }) return
        main.post {
            ready = true
            resumed?.let { if (it !is DailyPlanActivity) showBanner(it) }
        }
    }

    private fun showBanner(a: Activity) {
        val content = a.findViewById<FrameLayout>(android.R.id.content) ?: return
        removeBanner(content)
        val d = a.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val nxt = next(a)
        val box = LinearLayout(a).apply {
            tag = BANNER_TAG
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_pill)
            elevation = dp(8).toFloat()
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        box.addView(TextView(a).apply {
            text = if (nxt != null) "✅ Ćwiczenie z planu zapisane.\nNastępne: ${label(a, nxt)}" else "🎉 Plan na dziś wykonany – brawo!"
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(a, R.color.text))
        })
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        fun btn(t: String, onClick: () -> Unit) = Button(a).apply {
            text = t; isAllCaps = false; textSize = 16f; setOnClickListener { onClick() }
        }
        row.addView(btn("✕ Zostań tutaj") { ready = false; removeBanner(content) })
        row.addView(btn(if (nxt != null) "Dalej ▶" else "Wróć do planu") {
            ready = false
            removeBanner(content)
            a.startActivity(Intent(a, DailyPlanActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_CONTINUE, nxt != null))
        })
        box.addView(row)
        content.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply { setMargins(dp(8), dp(8), dp(8), 0) })
        // Pasek nie zasłania ekranu: reszta ekranu przesuwa się w dół o jego wysokość.
        box.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.parent === content) pushContent(content, v, v.height + dp(16))
        }
    }

    /** Zapamiętane górne marginesy widoków ekranu sprzed pokazania paska. */
    private val origTop = java.util.WeakHashMap<android.view.View, Int>()

    private fun pushContent(content: FrameLayout, banner: android.view.View, offset: Int) {
        for (i in 0 until content.childCount) {
            val child = content.getChildAt(i)
            if (child === banner) continue
            val lp = child.layoutParams as? ViewGroup.MarginLayoutParams ?: continue
            val base = origTop.getOrPut(child) { lp.topMargin }
            if (lp.topMargin != base + offset) {
                lp.topMargin = base + offset
                child.post { child.layoutParams = lp }
            }
        }
    }

    private fun removeBanner(content: FrameLayout) {
        content.findViewWithTag<android.view.View>(BANNER_TAG)?.let { content.removeView(it) }
        for (i in 0 until content.childCount) {
            val child = content.getChildAt(i)
            val base = origTop.remove(child) ?: continue
            (child.layoutParams as? ViewGroup.MarginLayoutParams)?.let { it.topMargin = base; child.layoutParams = it }
        }
    }

    override fun onActivityResumed(activity: Activity) {
        resumed = activity
        if (ready && activity !is DailyPlanActivity) showBanner(activity)
    }

    override fun onActivityPaused(activity: Activity) { if (resumed === activity) resumed = null }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) { if (resumed === activity) resumed = null }
}
