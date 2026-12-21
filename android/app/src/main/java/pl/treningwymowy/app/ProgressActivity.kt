package pl.treningwymowy.app

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Postępy we wszystkich ćwiczeniach: wybór ćwiczenia i miary, wykres i porównanie z wcześniejszymi sesjami. */
class ProgressActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EXERCISE = "exercise"
    }

    private var exercise: ExerciseRegistry.Info? = null
    private var metric: SpontaneousHistory.Metric? = null
    private var all: List<SpontaneousHistory.Entry> = emptyList()

    private lateinit var exerciseRow: LinearLayout
    private lateinit var metricRow: LinearLayout
    private lateinit var chart: ChartView
    private lateinit var summary: TextView
    private lateinit var streakText: TextView
    private lateinit var list: LinearLayout

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun color(r: Int) = ContextCompat.getColor(this, r)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.progress_title)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(14))
        }
        streakText = TextView(this).apply {
            textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(color(R.color.accent))
        }
        root.addView(streakText)

        root.addView(label("Ćwiczenie"))
        exerciseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }
        root.addView(HorizontalScrollView(this).apply { addView(exerciseRow) })
        root.addView(label("Miara"))
        metricRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }
        root.addView(HorizontalScrollView(this).apply { addView(metricRow) })

        chart = ChartView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)).apply { topMargin = dp(10) }
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp(4), dp(8), dp(4), dp(4))
        }
        root.addView(chart)
        summary = TextView(this).apply { textSize = 17f; setTextColor(color(R.color.text)); setPadding(0, dp(8), 0, dp(8)) }
        root.addView(summary)
        root.addView(label("Ostatnie wyniki"))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        root.addView(Button(this).apply {
            text = "Wysyłanie wyników na serwer…"; isAllCaps = false
            setOnClickListener { SyncDialog.show(this@ProgressActivity) }
        })
        root.addView(Button(this).apply {
            text = "Udostępnij historię (CSV)"; isAllCaps = false
            setOnClickListener { shareCsv() }
        })
        root.addView(Button(this).apply {
            text = "Wyczyść historię"; isAllCaps = false
            setOnClickListener {
                AlertDialog.Builder(this@ProgressActivity)
                    .setTitle("Wyczyścić historię?")
                    .setMessage("Wszystkie zapisane wyniki zostaną trwale usunięte.")
                    .setPositiveButton("Usuń") { _, _ -> SpontaneousHistory.clear(this@ProgressActivity); reload() }
                    .setNegativeButton("Anuluj", null)
                    .show()
            }
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(color(R.color.bg))
            addView(root)
        })
        SystemBars.apply(this)

        all = SpontaneousHistory.load(this)
        val wanted = intent.getStringExtra(EXTRA_EXERCISE)
        exercise = ExerciseRegistry.get(wanted ?: "")
            ?: all.lastOrNull()?.let { ExerciseRegistry.get(it.task) }
            ?: ExerciseRegistry.ALL.first()
        reload()
    }

    private fun label(t: String) = TextView(this).apply {
        text = t; textSize = 14f
        setTypeface(typeface, Typeface.BOLD); setTextColor(color(R.color.accent))
        setPadding(0, dp(8), 0, dp(2))
    }

    private fun chip(text: String, selected: Boolean, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 15f
        isAllCaps = false
        setTextColor(color(if (selected) R.color.accent else R.color.text))
        if (selected) setTypeface(typeface, Typeface.BOLD)
        setOnClickListener { onClick() }
    }

    private fun reload() {
        all = SpontaneousHistory.load(this)
        val streak = SpontaneousHistory.streak(this)
        streakText.text = if (streak > 0) "🔥 Ćwiczysz $streak ${dni(streak)} z rzędu" else "Dziś jeszcze nie było ćwiczeń"
        // ćwiczenia, które mają wyniki – na początku listy
        val withData = all.map { it.task }.toSet()
        val ordered = ExerciseRegistry.ALL.filter { !it.key.startsWith("LADDER_") || it.key in withData }
            .sortedBy { if (it.key in withData) 0 else 1 }
        exerciseRow.removeAllViews()
        for (e in ordered) {
            val count = all.count { it.task == e.key }
            exerciseRow.addView(chip("${e.icon} ${e.title}" + if (count > 0) " ($count)" else "", e == exercise) {
                exercise = e; metric = null; reload()
            })
        }
        val ex = exercise ?: return
        if (metric == null || ex.metrics.none { it.key == metric!!.key }) metric = ex.metrics.first()
        metricRow.removeAllViews()
        for (m in ex.metrics) metricRow.addView(chip(m.label, m == metric) { metric = m; reload() })
        showData()
    }

    private fun dni(n: Int) = if (n == 1) "dzień" else "dni"

    private fun showData() {
        val ex = exercise ?: return
        val m = metric ?: return
        val entries = all.filter { it.task == ex.key && it.value(m.key) != null }
        val values = entries.map { it.value(m.key)!! }
        val df = SimpleDateFormat("d.MM", Locale("pl", "PL"))
        chart.setData(values, entries.map { df.format(Date(it.time)) }, m.unit)

        summary.text = when {
            entries.isEmpty() -> "Brak wyników – wykonaj to ćwiczenie, a pojawią się tutaj."
            entries.size < 4 -> "Średnio: ${fmt(values.average())} ${m.unit}. Wykonaj więcej sesji, by zobaczyć trend."
            else -> trendText(values, m)
        }

        list.removeAllViews()
        val full = SimpleDateFormat("d.MM.yyyy HH:mm", Locale("pl", "PL"))
        for (e in entries.takeLast(15).reversed()) {
            val detail = e.json.optString("detail")
            list.addView(TextView(this).apply {
                text = "${full.format(Date(e.time))}   ${m.label}: ${fmt(e.value(m.key)!!)} ${m.unit}" +
                    if (detail.isNotEmpty()) "\n   $detail" else ""
                textSize = 15f
                setTextColor(color(R.color.text))
                setPadding(0, dp(4), 0, dp(4))
            })
        }
    }

    private fun trendText(v: List<Double>, m: SpontaneousHistory.Metric): String {
        val n = minOf(5, v.size / 2)
        val recent = v.takeLast(n).average()
        val before = v.dropLast(n).takeLast(maxOf(n, 5)).average()
        val diff = recent - before
        val direction = when {
            kotlin.math.abs(diff) < 0.05 * maxOf(kotlin.math.abs(before), 1.0) -> "bez wyraźnej zmiany"
            m.higherBetter == null -> if (diff > 0) "wzrost" else "spadek"
            (diff > 0) == m.higherBetter -> "poprawa ✅"
            else -> "pogorszenie ⚠️"
        }
        return "Ostatnie $n: ${fmt(recent)} ${m.unit}, wcześniej: ${fmt(before)} ${m.unit} – $direction."
    }

    private fun fmt(v: Double) = if (kotlin.math.abs(v) >= 100) "%.0f".format(v) else "%.1f".format(v)

    private fun shareCsv() {
        val entries = SpontaneousHistory.load(this)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val keys = entries.flatMap { e -> e.json.keys().asSequence().toList() }
            .filter { it !in setOf("time", "task", "detail") }.distinct()
        val csv = buildString {
            appendLine((listOf("data", "ćwiczenie") + keys + "szczegóły").joinToString(";"))
            for (e in entries) {
                val vals = keys.map { k -> e.value(k)?.let { "%.2f".format(Locale("pl", "PL"), it) } ?: "" }
                appendLine((listOf(df.format(Date(e.time)), ExerciseRegistry.get(e.task)?.title ?: e.task) + vals +
                    e.json.optString("detail").replace(";", ",")).joinToString(";"))
            }
        }
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Trening wymowy – historia ćwiczeń")
            putExtra(Intent.EXTRA_TEXT, csv)
        }, "Udostępnij historię"))
    }
}
