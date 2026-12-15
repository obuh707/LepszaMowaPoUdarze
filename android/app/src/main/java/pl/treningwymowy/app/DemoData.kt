package pl.treningwymowy.app

import org.json.JSONObject
import java.io.File
import kotlin.random.Random

/**
 * Przykładowa historia ćwiczeń (3 tygodnie) – tylko do zrzutów ekranu w dokumentacji
 * (test na emulatorze i tryb `--screenshots` wersji na Windows). Nie używane w zwykłej pracy aplikacji.
 */
object DemoData {
    fun seed(filesDir: File, days: Int = 21) {
        val rnd = Random(7)
        val f = File(filesDir, "spontaneous_history.jsonl")
        val now = System.currentTimeMillis()
        val sb = StringBuilder()
        fun line(t: Long, task: String, vararg kv: Pair<String, Any>) {
            val o = JSONObject().put("time", t).put("task", task)
            for ((k, v) in kv) o.put(k, v)
            sb.append(o).append('\n')
        }
        fun r(a: Double, b: Double) = a + rnd.nextDouble() * (b - a)
        for (d in days downTo 0) {
            if (d % 6 == 5) continue                       // czasem dzień przerwy
            val p = 1.0 - d.toDouble() / days               // postęp 0 → 1
            val t = now - d * 86_400_000L - 3_600_000L
            line(t, "RELAX", "minutes" to 5.0, "detail" to "Rozluźnienie")
            line(t + 300_000, "VOWEL", "duration" to 8.5 + 5.5 * p + r(-1.0, 1.0), "detail" to "")
            line(t + 400_000, "DDK", "rate" to 4.4 + 1.1 * p + r(-0.3, 0.3), "detail" to "")
            line(t + 600_000, "SENTENCES", "firstTry" to 55 + 30 * p + r(-8.0, 8.0), "passed" to 90 + 10 * p,
                "items" to 5.0, "detail" to "Plan dnia")
            line(t + 900_000, "QUESTION", "duration" to r(35.0, 60.0), "words" to r(60.0, 95.0).toInt(),
                "rate" to 3.3 + 0.6 * p + r(-0.2, 0.2), "pausesPerMin" to 9 - 4 * p + r(-1.0, 1.0),
                "loudness" to 61 + 6 * p + r(-1.5, 1.5), "pitchRange" to 4.5 + 3 * p + r(-0.6, 0.6),
                "clarity" to 76 + 14 * p + r(-3.0, 3.0), "score" to 58 + 32 * p + r(-5.0, 5.0),
                "syntax" to (3 + p * 1.5).toInt().toDouble(), "sense" to (3 + p * 1.8).toInt().coerceAtMost(5).toDouble(),
                "fillers" to (6 - 4 * p).toInt(), "detail" to "Pytanie otwarte")
        }
        f.writeText(sb.toString())
    }
}
