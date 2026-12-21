package pl.treningwymowy.app

import android.content.Intent
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SummaryActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RESULTS = "results"
        const val EXTRA_FOLDER = "folder"
    }

    private var player: MediaPlayer? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.summary_title)

        val results = WordResult.decode(intent.getStringArrayListExtra(EXTRA_RESULTS))
            .sortedBy { it.index }
        val folder = intent.getStringExtra(EXTRA_FOLDER)
        val mode = intent.getStringExtra(MainActivity.EXTRA_MODE) ?: ExerciseLists.MODE_WORDS
        val sentences = mode == ExerciseLists.MODE_SENTENCES
        val allRecordings = results.flatMap { r -> r.recordings.filter { it.isNotEmpty() } }

        val firstTry = results.count { it.passed && it.attempts == 1 }
        val afterRepeat = results.count { it.passed && it.attempts > 1 }
        val failed = results.filter { !it.passed }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        fun text(t: String, size: Float, colorRes: Int = R.color.text, bold: Boolean = false) =
            TextView(this).apply {
                text = t
                textSize = size
                setTextColor(ContextCompat.getColor(this@SummaryActivity, colorRes))
                if (bold) setTypeface(typeface, Typeface.BOLD)
            }

        root.addView(text((if (sentences) "Przeczytane zdania: " else "Przeczytane słowa: ") + results.size, 24f, bold = true))
        root.addView(text("✅ Za pierwszym razem: $firstTry", 20f, R.color.good))
        root.addView(text("🔁 Po powtórzeniu: $afterRepeat", 20f, R.color.warn))
        root.addView(text("↻ Do powtórki: ${failed.size}", 20f, R.color.warn))
        if (folder != null && allRecordings.isNotEmpty()) {
            root.addView(text("\n🎙 Zapisano nagrań: ${allRecordings.size}\nFolder: $folder",
                16f, R.color.text_secondary))
        }

        root.addView(text("Szczegóły", 18f, R.color.accent, bold = true).apply { setPadding(0, dp(16), 0, dp(4)) })
        for (r in results) {
            val (icon, color) = when {
                r.passed && r.attempts <= 1 -> "✅" to R.color.good
                r.passed -> "🔁" to R.color.warn
                r.skipped -> "⏭" to R.color.text_secondary
                else -> "↻" to R.color.warn
            }
            // każda pozycja na własnej karcie
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            card.addView(text("$icon  ${r.word}", 18f, color, bold = true))
            val status = when {
                r.skipped -> "pominięte"
                r.passed && r.attempts <= 1 -> "za pierwszym razem"
                r.passed -> "zaliczone za ${r.attempts}. razem"
                else -> "do powtórki – wróć do niego następnym razem"
            }
            card.addView(text(status, 14f, R.color.text_secondary))
            if (!(r.passed && r.attempts <= 1)) {
                val heard = r.heard.filter { it.isNotBlank() && it != "—" }
                if (heard.isNotEmpty()) card.addView(text(
                    "usłyszano: " + heard.joinToString("  ·  ") { "„$it”" }, 14f, R.color.text_secondary).apply {
                    setPadding(0, dp(2), 0, 0)
                })
            }
            // krótkie przyciski nagrań: ▶ 1, ▶ 2, ▶ 3
            val recs = r.recordings.withIndex().filter { it.value.isNotEmpty() }
            if (recs.isNotEmpty()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    isBaselineAligned = false
                    setPadding(0, dp(6), 0, 0)
                }
                row.addView(text("Nagrania:", 14f, R.color.text_secondary).apply {
                    setPadding(0, 0, dp(8), 0)
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40))
                })
                for ((i, uri) in recs) {
                    row.addView(Button(this).apply {
                        text = "▶ ${i + 1}"
                        textSize = 15f
                        isAllCaps = false
                        minWidth = 0
                        minimumWidth = 0
                        minHeight = 0
                        minimumHeight = 0
                        setPadding(dp(12), 0, dp(12), 0)
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40))
                            .apply { marginEnd = dp(8) }
                        setOnClickListener { play(Uri.parse(uri)) }
                    })
                }
                card.addView(row)
            }
            root.addView(card)
        }

        fun button(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            textSize = 20f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply { topMargin = dp(10) }
            setOnClickListener { onClick() }
        }

        root.addView(TextView(this).apply { setHeight(dp(12)) })

        if (failed.isNotEmpty()) {
            root.addView(button(getString(R.string.retry_failed)) {
                startActivity(Intent(this, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_MODE, mode)
                    .putStringArrayListExtra(MainActivity.EXTRA_WORDS, ArrayList(failed.map { it.word })))
                finish()
            })
        }
        root.addView(button(getString(R.string.restart)) {
            startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_MODE, mode))
            finish()
        })

        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("pl", "PL")).format(Date())
        val body = buildString {
            appendLine("Mowa po udarze – $date")
            appendLine((if (sentences) "Zdania: " else "Słowa: ") + "${results.size}, za 1. razem: $firstTry, po powtórzeniu: $afterRepeat, niezaliczone: ${failed.size}")
            if (folder != null) appendLine("Nagrania: $folder")
            appendLine()
            appendLine((if (sentences) "zdanie" else "słowo") + ";próby;wynik;usłyszano")
            for (r in results) {
                val res = when {
                    r.passed -> "zaliczone"
                    r.skipped -> "pominięte"
                    else -> "niezaliczone"
                }
                appendLine("${r.word.replace(";", ",")};${r.attempts};$res;${r.heard.joinToString(" | ")}")
            }
        }

        root.addView(button(getString(R.string.share)) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Mowa po udarze – $date")
                putExtra(Intent.EXTRA_TEXT, body)
            }, getString(R.string.share)))
        })

        if (allRecordings.isNotEmpty()) {
            root.addView(button(getString(R.string.share_recordings)) {
                val uris = ArrayList(allRecordings.map { Uri.parse(it) })
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "audio/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, "Mowa po udarze – nagrania $date")
                    putExtra(Intent.EXTRA_TEXT, body)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, getString(R.string.share_recordings)))
            })
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ContextCompat.getColor(this@SummaryActivity, R.color.bg))
            addView(root)
        })
        SystemBars.apply(this)
    }

    private fun play(uri: Uri) {
        stopPlayer()
        try {
            player = MediaPlayer().apply {
                setDataSource(this@SummaryActivity, uri)
                setOnCompletionListener { stopPlayer() }
                prepare()
                start()
            }
        } catch (e: Exception) {
            stopPlayer()
            Toast.makeText(this, "Nie udało się odtworzyć nagrania", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayer() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    override fun onDestroy() {
        stopPlayer()
        super.onDestroy()
    }
}
