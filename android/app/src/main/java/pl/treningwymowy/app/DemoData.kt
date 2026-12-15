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

    /** Przykładowe wyniki modułu „Po udarze” (2 tygodnie) – dopisywane do historii (zrzuty ekranu). */
    fun seedStroke(filesDir: File, days: Int = 14) {
        val rnd = Random(11)
        val f = File(filesDir, "spontaneous_history.jsonl")
        val now = System.currentTimeMillis()
        val sb = StringBuilder()
        fun line(t: Long, task: String, vararg kv: Pair<String, Any>) {
            val o = JSONObject().put("time", t).put("task", task)
            for ((k, v) in kv) o.put(k, v)
            sb.append(o).append('\n')
        }
        fun r(a: Double, b: Double) = a + rnd.nextDouble() * (b - a)
        val words = listOf("parasol", "czajnik", "rower", "pszczoła", "nożyczki", "cebula", "budzik", "szalik")
        for (d in days downTo 0) {
            if (d % 5 == 4) continue
            val p = 1.0 - d.toDouble() / days
            val t = now - d * 86_400_000L - 7_200_000L
            val detail = words.joinToString("; ") { w ->
                val cue = if (rnd.nextDouble() < 0.35 + 0.4 * p) 0 else if (rnd.nextDouble() < 0.8) (1 + rnd.nextInt(3)) else -1
                "$w:$cue:" + if (cue == 0) "" else if (rnd.nextBoolean()) "błąd znaczeniowy" else "błąd brzmieniowy"
            }
            line(t, "STROKE_NAMING", "noCue" to 35 + 40 * p + r(-6.0, 6.0), "passed" to 75 + 20 * p + r(-4.0, 4.0),
                "cue" to 2.2 - 1.2 * p + r(-0.2, 0.2), "sem" to (3 - 2 * p).toInt().toDouble(), "phon" to (2 - p).toInt().toDouble(),
                "items" to 8.0, "detail" to detail)
            line(t + 600_000, "STROKE_DRILL", "passed" to 60 + 35 * p + r(-5.0, 5.0), "time" to 24 - 8 * p + r(-2.0, 2.0), "detail" to "p/1")
            line(t + 900_000, "STROKE_MIT", "alone" to 40 + 45 * p + r(-8.0, 8.0), "answer" to 30 + 50 * p + r(-8.0, 8.0), "detail" to "")
            if (d % 2 == 0) line(t + 1_200_000, "STROKE_SCRIPT", "score" to 55 + 35 * p + r(-5.0, 5.0),
                "stage" to (1 + 3 * p).toInt().toDouble(), "detail" to "Telefon do przychodni")
            if (d % 3 == 0) line(t + 1_500_000, "STROKE_COMPREHEND", "correct" to 70 + 25 * p + r(-5.0, 5.0), "level" to 1.0,
                "detail" to "Słowo – wskaż obrazek")
        }
        f.appendText(sb.toString())
    }
}
