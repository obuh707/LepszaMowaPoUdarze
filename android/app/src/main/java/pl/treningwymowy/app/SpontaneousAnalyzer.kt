package pl.treningwymowy.app

import pl.treningwymowy.app.SpontaneousContent.Task
import kotlin.math.roundToInt

/**
 * Ocena mowy spontanicznej i treść ekranu wyników – wspólne dla aplikacji na telefon i na komputer.
 */
object SpontaneousAnalyzer {

    /** Krótka nazwa kroku planu („Problem – co nie działa” → „Problem”). */
    fun shortStep(st: String) = st.substringBefore(" – ").trimEnd('…', ' ').ifEmpty { st }

    class Analysis(
        val task: Task, val question: String, var words3: List<String>,
        val category: String, var story: SpontaneousContent.Story?
    ) {
        var words: List<SpeechMetrics.Word> = emptyList()
        lateinit var metrics: SpeechMetrics.Result
        var score: Double? = null
        var detail = ""
        var keywordHits: List<Pair<String, Boolean>> = emptyList()
        var highlighted: Set<Int> = emptySet()      // indeksy słów do wyróżnienia (słowa kluczowe / z kategorii)
        var categoryWords: List<String> = emptyList()
        var pictureCredit: String? = null
        // nowe zadania
        var header = ""
        var planName = ""
        var steps: List<String> = emptyList()
        var stepSec: List<Double> = emptyList()
        var brevityPrev: List<Int> = emptyList()
        var brevityAll: List<Int> = emptyList()
        var yesStart = false
        var butCount = 0
        var krotkoStart = false
        var things: List<SpontaneousContent.Thing> = emptyList()
        var reactions: List<Long> = emptyList()
        var skipped = 0
        var realNames: List<String> = emptyList()
        var example = ""
        var joke: SpontaneousContent.Joke? = null
        var hot: List<String> = emptyList()
        var good: List<String> = emptyList()
        var loudOverZone: Double? = null
        var boring: List<String> = emptyList()
        var sceneStart = false
        var senseHits: List<Pair<SpontaneousContent.Sense, List<String>>> = emptyList()
        var newWords: List<String> = emptyList()
        var asked = false
        var askedOpen = false
        var firstWord = ""
        // nowe zadania rozmowy
        var introKind = ""
        var introduced = ""          // zwrot przedstawienia się, który padł („nazywam się”…)
        var greeted = ""             // powitanie / zagajenie na początku
        var fillerStart = false      // pierwsze słowo to „yyy”, „eee”…
        var breathDelay: Double? = null
        var paraStart = ""           // „jeśli dobrze rozumiem”…
        var copied = 0.0             // jaka część wypowiedzi rozmówcy została powtórzona dosłownie (0–1)
        var similarHits = 0          // „Co je łączy?” – zwroty podobieństwa
        var orderWords: List<String> = emptyList()
        var thanked = false
        var dismiss: List<String> = emptyList()
        var counter = false
        var effect = false
        var specific: List<String> = emptyList()
        var name = ""
        var usedName = false
        var joinAsk = false
        var endSignal: List<String> = emptyList()
        var contact: List<String> = emptyList()
        var punchGap: Double? = null
        var punchDb: Double? = null
        var punchFound = false
        var letterWords: List<String> = emptyList()
        var otherWords: List<String> = emptyList()
        var spanScore = 0.0
        var heard = ""
        var spanLog: List<Triple<String, Boolean, String>> = emptyList()
        var series: SpontaneousContent.Series? = null
        var checks: List<SentenceMatcher.WordCheck> = emptyList()
        /** Miejsce na ocenę składni i sensu przez AI (wypełniane, gdy przyjdzie odpowiedź). */
        var llmSlot = false
        /** Wolny temat: często powtarzane słowa (słowo, ile razy). */
        var repeats: List<Pair<String, Int>> = emptyList()
        /** Sekcja „Wystąpienia”: wylosowany materiał, znalezione zwroty, zdanie podsumowania, użyty żargon. */
        var pub: SpontaneousContent.Pub? = null
        var pubHits: List<String> = emptyList()
        var pubBad: List<String> = emptyList()
        var summaryWords: List<String> = emptyList()
        /** Czas zapisu w historii – żeby dopisać do tego wpisu wyniki AI. */
        var historyTime: Long? = null
    }

    /** Głośność (dB) fragmentu nagrania 16 kHz / 16 bit, czasy w sekundach. */
    fun rmsDb(pcm: ByteArray, startSec: Double, endSec: Double): Double? {
        val from = (startSec * 16000).toInt().coerceAtLeast(0) * 2
        val to = minOf((endSec * 16000).toInt() * 2, pcm.size - 1)
        if (to - from < 320) return null
        var sum = 0.0
        var n = 0
        var i = from
        while (i + 1 < to) {
            val v = ((pcm[i].toInt() and 0xff) or (pcm[i + 1].toInt() shl 8)).toShort().toDouble()
            sum += v * v; n++; i += 2
        }
        return 20 * kotlin.math.log10(kotlin.math.sqrt(sum / n) / 32768.0 + 1e-9)
    }

    /** Ocena wypowiedzi. [pcm] – nagranie do rozpoznawania mowy, [raw] – surowy dźwięk, [zoneDb] – zielona strefa głośności. */
    fun analyze(a: Analysis, pcm: ByteArray, raw: ShortArray, zoneDb: Double): Analysis {
        val hyp = VoskEngine.recognizeFree(pcm)
        val words = hyp.words.indices.mapNotNull { i ->
            val s = hyp.starts.getOrNull(i) ?: return@mapNotNull null
            val e = hyp.ends.getOrNull(i) ?: return@mapNotNull null
            SpeechMetrics.Word(hyp.words[i], s, e, hyp.wordConfidences.getOrNull(i))
        }
        a.words = words
        a.metrics = SpeechMetrics.compute(raw, words)
        val spoken = words.map { it.text }
        val content = spoken.map { WordMatcher.normalize(it) }.filter { it.isNotEmpty() && !SpeechMetrics.isFiller(it) && !it.contains("unk") }

        fun keywords(list: List<String>) {
            val hits = list.map { k -> k to SpeechMetrics.keywordFound(k, spoken) }
            a.keywordHits = hits.map { it.first to (it.second != null) }
            a.highlighted = hits.mapNotNull { it.second }.toSet()
            a.score = if (list.isEmpty()) null else 100.0 * hits.count { it.second != null } / list.size
            a.detail = hits.joinToString(", ") { (k, i) -> (if (i != null) "✓" else "✗") + k }
        }
        when (a.task) {
            Task.QUESTION -> { a.score = a.metrics.wordCount.toDouble(); a.detail = a.question }
            Task.PICTURE -> {
                a.score = a.metrics.uniqueWords.toDouble()
                a.detail = a.pictureCredit ?: "różne słowa"
            }
            Task.STORY3, Task.WORD_INJECT -> keywords(a.words3)
            Task.STORY_START -> { a.score = a.metrics.wordCount.toDouble(); a.detail = a.header }
            Task.SIMILAR -> {
                val joined = " " + content.joinToString(" ") + " "
                a.similarHits = SpontaneousContent.SIMILAR_MARKERS.sumOf { mk ->
                    Regex("(?<= )" + Regex.escape(WordMatcher.normalize(mk)) + "(?= )").findAll(joined).count() }
                a.score = minOf(100.0, a.similarHits * 20.0)
                a.detail = a.header + " | podobieństwa: ${a.similarHits}"
            }
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> {
                val p = a.pub ?: SpontaneousContent.Pub()
                val joined = " " + content.joinToString(" ") + " "
                fun has(list: List<String>) = list.filter { joined.contains(" " + WordMatcher.normalize(it)) }
                val m = a.metrics
                val fluent = (if (m.longPauseCount <= 1) 1.0 else 0.0) * 15 + (if (m.fillerCount <= 3) 1.0 else 0.0) * 10
                when (a.task) {
                    Task.OPEN_STYLE -> {
                        val first6 = content.take(6).joinToString(" ")
                        a.boring = SpontaneousContent.BORING_OPENERS.filter { (" $first6 ").contains(" $it") }
                        a.pubHits = has(SpontaneousContent.OPEN_STYLES[p.kind].markers)
                        a.firstWord = content.take(8).joinToString(" ")
                        a.score = (if (a.boring.isEmpty()) 45.0 else 10.0) + (if (m.wordCount >= 40) 20.0 else m.wordCount / 2.0) +
                            (if (a.pubHits.isNotEmpty() || SpontaneousContent.OPEN_STYLES[p.kind].markers.isEmpty()) 15.0 else 0.0) + fluent * 0.8
                    }
                    Task.CLOSE_STYLE -> {
                        a.pubHits = has(SpontaneousContent.CLOSE_STYLES[p.kind].markers)
                        a.score = (if (a.pubHits.isNotEmpty()) 50.0 else 10.0) + (if (m.durationSec in 15.0..75.0) 25.0 else 10.0) + fluent
                    }
                    Task.MAIN_MESSAGE -> {
                        val i = (0 until content.size - 1).lastOrNull { content[it] == "krótko" && content[it + 1].startsWith("mówi") }
                        a.krotkoStart = i != null
                        a.summaryWords = if (i != null) spoken.filter { !SpeechMetrics.isFiller(it) }.let { sp ->
                            val k = sp.indexOfLast { WordMatcher.normalize(it) == "krótko" }
                            if (k >= 0) sp.drop(k) else emptyList() } else emptyList()
                        val n = a.summaryWords.size
                        a.score = (if (a.krotkoStart) 40.0 else 0.0) + (if (n in 5..25) 35.0 else if (n > 25) 15.0 else 0.0) + fluent
                    }
                    Task.AUDIENCE_Q -> {
                        val type = SpontaneousContent.AUDIENCE_TYPES[p.kind]
                        a.pubHits = if (p.kind == 0) content.take(3).filter { it in type.good } else has(type.good)
                        a.pubBad = has(SpontaneousContent.AUDIENCE_BAD)
                        val lenOk = when (p.kind) { 0 -> m.wordCount in 3..45; 1 -> m.wordCount in 25..180; else -> m.wordCount in 8..120 }
                        a.score = (if (a.pubHits.isNotEmpty()) 50.0 else 0.0) + (if (lenOk) 25.0 else 5.0) +
                            (if (a.pubBad.isEmpty()) 25.0 else 0.0)
                    }
                    Task.PLAIN -> {
                        val j = SpontaneousContent.JARGON[p.kind]
                        a.pubBad = j.stems.filter { st -> content.any { it.startsWith(st) } }
                        val origLen = j.text.split(" ").size
                        a.score = (100.0 * (1 - a.pubBad.size.toDouble() / j.stems.size) * 0.7 +
                            (if (m.wordCount in 2..origLen + 2) 30.0 else 10.0)).coerceIn(0.0, 100.0)
                        a.example = j.plain
                    }
                    else -> {}
                }
                a.detail = SpontaneousContent.pubHeader(a.task, p)
            }
            Task.FREE -> {
                val m = a.metrics
                val topic = WordMatcher.normalize(a.header).split(" ")
                    .filter { it.length >= 4 && it !in SpeechMetrics.FUNCTION_WORDS }.distinct()
                a.specific = topic.filter { SpeechMetrics.keywordFound(it, spoken) != null }
                a.repeats = content.filter { it.length >= 4 && it !in SpeechMetrics.FUNCTION_WORDS }
                    .groupingBy { it }.eachCount().filter { it.value >= 3 }
                    .toList().sortedByDescending { it.second }.take(6)
                val perMin = if (m.durationSec > 0) 60.0 / m.durationSec else 1.0
                a.score = (100.0 - 12 * m.longPauseCount * perMin.coerceAtMost(1.0) - 3 * m.fillerCount * perMin.coerceAtMost(1.0))
                    .coerceIn(0.0, 100.0)
                a.detail = (a.header.ifBlank { "temat dowolny" }) +
                    " | %.0f s, %d słów".format(m.durationSec, m.wordCount)
            }
            Task.FLOW -> {
                val m = a.metrics
                a.score = (100.0 - 15 * m.longPauseCount - 3 * m.fillerCount).coerceIn(0.0, 100.0)
                a.detail = "%.0f s, przerwy ≥2 s: %d, wtrącenia: %d".format(m.durationSec, m.longPauseCount, m.fillerCount)
            }
            Task.EXPLAIN -> {
                val joined = " " + content.joinToString(" ") + " "
                a.orderWords = SpontaneousContent.ORDER_WORDS.filter { joined.contains(" " + WordMatcher.normalize(it) + " ") }
                val n = a.metrics.wordCount
                a.score = minOf(60.0, a.orderWords.size * 20.0) + (if (n in 25..160) 40.0 else 20.0)
                a.detail = a.header + " | " + a.orderWords.joinToString(", ")
            }
            Task.COMPLIMENT, Task.PRAISE -> {
                val joined = " " + content.joinToString(" ") + " "
                fun has(list: List<String>) = list.filter { joined.contains(" " + WordMatcher.normalize(it.trim()) + " ") }
                a.thanked = has(SpontaneousContent.THANKS).isNotEmpty()
                if (a.task == Task.COMPLIMENT) {
                    a.dismiss = has(SpontaneousContent.DISMISS)
                    a.counter = has(SpontaneousContent.COUNTER).isNotEmpty()
                    val tail = content.takeLast(12)
                    a.asked = tail.any { it in SpontaneousContent.QUESTION_WORDS } || "czy" in tail
                    val more = content.size >= 6 || a.asked
                    a.score = (if (a.thanked) 40.0 else 0.0) + (if (a.dismiss.isEmpty()) 30.0 else 0.0) +
                        (if (more) 20.0 else 0.0) + (if (!a.counter) 10.0 else 0.0)
                } else {
                    a.effect = has(SpontaneousContent.EFFECT_WORDS).isNotEmpty()
                    val src = WordMatcher.normalize(a.header).split(" ").filter { it.length >= 4 && it !in SpeechMetrics.FUNCTION_WORDS }
                    a.specific = src.filter { SpeechMetrics.keywordFound(it, spoken) != null }.distinct()
                    a.score = (if (a.specific.isNotEmpty() || a.metrics.wordCount >= 10) 40.0 else 0.0) +
                        (if (a.effect) 40.0 else 0.0) + (if (a.thanked) 20.0 else 0.0)
                }
                a.detail = a.header
            }
            Task.RETELL -> keywords(a.story?.keywords ?: emptyList())
            Task.CATEGORY -> {
                val seen = LinkedHashMap<String, Int>()
                words.forEachIndexed { i, w ->
                    val n = WordMatcher.normalize(w.text)
                    if (n.length >= 2 && !SpeechMetrics.isFiller(n) && n !in SpeechMetrics.FUNCTION_WORDS &&
                        !w.text.contains("[unk]") && seen.keys.none { SpeechMetrics.keywordFound(it, listOf(n)) != null }) {
                        seen[n] = i
                    }
                }
                a.categoryWords = seen.keys.toList()
                a.highlighted = seen.values.toSet()
                a.score = seen.size.toDouble()
                a.detail = "${a.category}: ${seen.keys.joinToString(", ")}"
            }
            Task.LETTER -> {
                val l = a.header.lowercase()
                val good = LinkedHashMap<String, Int>()
                val other = LinkedHashSet<String>()
                words.forEachIndexed { i, w ->
                    val n = WordMatcher.normalize(w.text)
                    if (n.length < 2 || SpeechMetrics.isFiller(n) || w.text.contains("[unk]")) return@forEachIndexed
                    if (n.startsWith(l)) {
                        if (n !in SpeechMetrics.FUNCTION_WORDS && good.keys.none { SpeechMetrics.keywordFound(it, listOf(n)) != null }) good[n] = i
                    } else if (n !in SpeechMetrics.FUNCTION_WORDS) other += n
                }
                a.letterWords = good.keys.toList()
                a.otherWords = other.toList()
                a.highlighted = good.values.toSet()
                a.score = good.size.toDouble()
                a.detail = "${a.header}: ${good.keys.joinToString(", ")}"
            }
            Task.SPAN -> {
                val ev = SentenceMatcher.evaluate(a.header, hyp.words, hyp.wordConfidences)
                a.spanScore = ev.score.toDouble()
                a.checks = ev.words
                a.heard = content.joinToString(" ")
                a.detail = a.header
            }
            Task.AUTOMATIC -> {
                val sr = a.series!!
                val ev = SentenceMatcher.evaluate(sr.expected, hyp.words, hyp.wordConfidences)
                a.checks = ev.words
                a.score = ev.score * 100.0
                a.detail = sr.prompt
            }
            Task.NAME -> {
                val stem = WordMatcher.normalize(a.name).let { it.take(maxOf(2, it.length - 2)) }
                a.usedName = content.any { it.startsWith(stem) }
                val src = WordMatcher.normalize(a.header).split(" ").filter { it.length >= 4 && it !in SpeechMetrics.FUNCTION_WORDS && !it.startsWith(stem) }
                a.specific = src.filter { SpeechMetrics.keywordFound(it, spoken) != null }.distinct()
                val tail = content.takeLast(12)
                a.askedOpen = tail.any { it in SpontaneousContent.QUESTION_WORDS }
                a.asked = a.askedOpen || "czy" in tail
                a.score = (if (a.usedName) 40.0 else 0.0) + (if (a.specific.isNotEmpty()) 30.0 else 0.0) + (if (a.asked) 30.0 else 0.0)
                a.detail = a.header
            }
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE, Task.MORAL,
            Task.JOIN, Task.GOODBYE -> {
                a.score = 100.0 * a.stepSec.size / a.steps.size.coerceAtLeast(1)
                if (a.task == Task.JOIN || a.task == Task.GOODBYE) {
                    val joined = " " + content.joinToString(" ") + " "
                    fun has(l: List<String>) = l.filter { joined.contains(" " + WordMatcher.normalize(it)) }
                    if (a.task == Task.JOIN) {
                        a.introduced = SpontaneousContent.INTRO_PHRASES.firstOrNull { joined.contains(" " + WordMatcher.normalize(it) + " ") } ?: ""
                        a.joinAsk = has(SpontaneousContent.JOIN_ASK).isNotEmpty()
                        a.score = 0.5 * a.score!! + (if (a.introduced.isNotEmpty()) 25.0 else 0.0) + (if (a.joinAsk) 25.0 else 0.0)
                    } else {
                        a.endSignal = has(SpontaneousContent.END_SIGNALS)
                        a.contact = has(SpontaneousContent.CONTACT_WORDS)
                        a.score = 0.5 * a.score!! + (if (a.endSignal.isNotEmpty()) 25.0 else 0.0) + (if (a.contact.isNotEmpty()) 25.0 else 0.0)
                    }
                }
                if (a.task == Task.RALLY) {
                    val prompt = WordMatcher.normalize(a.header).split(" ")
                    a.newWords = content.filter { w ->
                        w.length >= 3 && w !in SpeechMetrics.FUNCTION_WORDS && w !in SpontaneousContent.QUESTION_WORDS &&
                            SpeechMetrics.keywordFound(w, prompt) == null
                    }.distinct()
                    val tail = content.takeLast(12)
                    a.askedOpen = tail.any { it in SpontaneousContent.QUESTION_WORDS }
                    a.asked = a.askedOpen || "czy" in tail
                    a.score = 0.4 * a.score!! + minOf(30.0, a.newWords.size * 6.0) + (if (a.asked) 15.0 else 0.0) + (if (a.askedOpen) 15.0 else 0.0)
                }
                if (a.task == Task.I_MESSAGE) {
                    val joined = " " + content.joinToString(" ") + " "
                    a.hot = SpontaneousContent.BLAME_PHRASES.filter { joined.contains(" " + WordMatcher.normalize(it) + " ") }
                    a.good = SpontaneousContent.I_GOOD.filter { joined.contains(" " + WordMatcher.normalize(it)) }
                    a.loudOverZone = a.metrics.loudnessDb?.let { it - zoneDb }
                    a.score = 0.5 * a.score!! + (if (a.hot.isEmpty()) 25.0 else 0.0) + (if (a.good.isNotEmpty()) 25.0 else 0.0)
                }
                a.detail = a.header + " | " + a.steps.zip(a.stepSec).joinToString(", ") { (st, sec) ->
                    "${shortStep(st)} ${sec.roundToInt()} s" }
                if (a.task == Task.CALM_REPLY) {
                    val joined = " " + content.joinToString(" ") + " "
                    a.hot = SpontaneousContent.HOT_PHRASES.filter { joined.contains(" " + WordMatcher.normalize(it)) }
                    a.good = SpontaneousContent.CALM_GOOD.filter { joined.contains(" " + WordMatcher.normalize(it)) }
                    a.loudOverZone = a.metrics.loudnessDb?.let { it - zoneDb }
                    a.score = 0.6 * a.score!! + (if (a.hot.isEmpty()) 40.0 else 0.0)
                    if (a.hot.isNotEmpty()) a.detail += " | gorące zwroty: " + a.hot.joinToString(", ")
                }
            }
            Task.INTRODUCE -> {
                val joined = " " + content.joinToString(" ") + " "
                a.introduced = SpontaneousContent.INTRO_PHRASES.firstOrNull { joined.contains(" " + WordMatcher.normalize(it) + " ") } ?: ""
                val first = " " + content.take(4).joinToString(" ") + " "
                a.greeted = SpontaneousContent.GREETINGS.firstOrNull { first.contains(" " + WordMatcher.normalize(it) + " ") } ?: ""
                a.fillerStart = words.firstOrNull()?.let { SpeechMetrics.isFiller(it.text) } == true
                a.loudOverZone = a.metrics.loudnessDb?.let { it - zoneDb }
                val loudOk = a.loudOverZone?.let { it >= -4 } != false
                a.score = (if (a.introduced.isNotEmpty()) 40.0 else 0.0) + (if (a.greeted.isNotEmpty()) 20.0 else 0.0) +
                    (if (loudOk) 20.0 else 0.0) + (if (!a.fillerStart) 20.0 else 0.0)
                a.detail = "${a.introKind} | ${a.header}"
            }
            Task.PARAPHRASE -> {
                val joined = " " + content.take(8).joinToString(" ") + " "
                a.paraStart = SpontaneousContent.PARAPHRASE_STARTS.firstOrNull { joined.contains(" " + WordMatcher.normalize(it) + " ") } ?: ""
                val tail = content.takeLast(12)
                a.askedOpen = tail.any { it in SpontaneousContent.QUESTION_WORDS }
                a.asked = a.askedOpen || "czy" in tail
                // dosłowne powtórzenia: ile dłuższych słów rozmówcy padło w odpowiedzi
                val src = WordMatcher.normalize(a.header).split(" ").filter { it.length >= 5 && it !in SpeechMetrics.FUNCTION_WORDS }.distinct()
                a.copied = if (src.isEmpty()) 0.0 else src.count { SpeechMetrics.keywordFound(it, spoken) != null }.toDouble() / src.size
                a.score = (if (a.paraStart.isNotEmpty()) 35.0 else 0.0) + (if (a.asked) 25.0 else 0.0) +
                    (if (a.askedOpen) 15.0 else 0.0) + (if (m8(a)) 25.0 else 0.0)
                a.detail = a.header
            }
            Task.BREATH -> {
                a.fillerStart = words.firstOrNull()?.let { SpeechMetrics.isFiller(it.text) } == true
                // czas ciszy od naciśnięcia przycisku do pierwszego dźwięku (nagranie jest przycinane, więc mierzy go rejestrator)
                if (a.breathDelay == null) a.breathDelay = words.firstOrNull()?.start
                val ok = a.breathDelay?.let { it in SpontaneousContent.BREATH_MIN_S..SpontaneousContent.BREATH_MAX_S } == true
                a.score = (if (ok) 50.0 else 0.0) + (if (!a.fillerStart) 30.0 else 0.0) +
                    (if (a.metrics.fillerCount == 0) 20.0 else 0.0)
                a.detail = a.question + (a.breathDelay?.let { " | wdech %.1f s".format(it) } ?: "")
            }
            Task.OPENING -> {
                val first6 = content.take(6).joinToString(" ")
                a.boring = SpontaneousContent.BORING_OPENERS.filter { (" $first6 ").contains(" $it") }
                a.sceneStart = content.take(4).any { it in SpontaneousContent.SCENE_STARTERS }
                a.firstWord = content.take(6).joinToString(" ")
                a.score = when { a.boring.isEmpty() && a.sceneStart -> 100.0; a.boring.isEmpty() -> 70.0; else -> 20.0 }
                a.detail = "${a.header} | początek: ${a.firstWord}"
            }
            Task.SENSES -> {
                val hl = mutableSetOf<Int>()
                a.senseHits = SpontaneousContent.SENSES.map { sense ->
                    val found = mutableListOf<String>()
                    words.forEachIndexed { i, w ->
                        val n = WordMatcher.normalize(w.text)
                        if (sense.stems.any { n.startsWith(it) }) { hl += i; if (n !in found) found += n }
                    }
                    sense to found
                }
                a.highlighted = hl
                val covered = a.senseHits.count { it.second.isNotEmpty() }
                a.score = covered * 20.0
                a.detail = a.header + " | " + a.senseHits.filter { it.second.isNotEmpty() }.joinToString(", ") { it.first.name }
            }
            Task.SMALL_TALK -> {
                val prompt = WordMatcher.normalize(a.header).split(" ")
                a.newWords = content.filter { w ->
                    w.length >= 3 && w !in SpeechMetrics.FUNCTION_WORDS && w !in SpontaneousContent.QUESTION_WORDS &&
                        SpeechMetrics.keywordFound(w, prompt) == null
                }.distinct()
                val tail = content.takeLast(12)
                a.askedOpen = tail.any { it in SpontaneousContent.QUESTION_WORDS }
                a.asked = a.askedOpen || "czy" in tail
                a.score = minOf(40.0, a.newWords.size * 8.0) + (if (a.asked) 30.0 else 0.0) + (if (a.askedOpen) 30.0 else 0.0)
                a.detail = a.header
            }
            Task.OPEN_QUESTION -> {
                val c = content.dropWhile { it == "a" || it == "i" || it == "no" || it == "to" }
                a.firstWord = c.firstOrNull() ?: ""
                a.askedOpen = a.firstWord in SpontaneousContent.OPEN_STARTERS
                a.score = when {
                    a.askedOpen && c.size >= 4 -> 100.0
                    a.askedOpen -> 70.0
                    else -> 20.0
                }
                a.detail = a.header + " → " + c.joinToString(" ")
            }
            Task.PUNCHLINE -> {
                val j = a.joke!!
                val first = WordMatcher.normalize(j.punch).split(" ").first()
                val idx = words.indices.lastOrNull { SpeechMetrics.keywordFound(first, listOf(words[it].text)) != null } ?: -1
                if (idx > 0) {
                    a.punchFound = true
                    a.highlighted = (idx until words.size).toSet()
                    a.punchGap = (words[idx].start - words[idx - 1].end).coerceAtLeast(0.0)
                    val pd = rmsDb(pcm, words[idx].start, words.last().end)
                    val sd = rmsDb(pcm, words.first().start, words[idx - 1].end)
                    if (pd != null && sd != null) a.punchDb = pd - sd
                }
                val pauseOk = a.punchGap?.let { it in 0.3..1.6 } == true
                val loudOk = a.punchDb?.let { it >= -3 } == true
                a.score = (if (pauseOk) 50.0 else 0.0) + (if (loudOk) 50.0 else 0.0)
                a.detail = j.punch + (a.punchGap?.let { " | pauza %.2f s".format(it) } ?: " | puenty nie rozpoznano")
            }
            Task.BREVITY -> {
                a.brevityAll = a.brevityPrev + a.metrics.wordCount
                val targets = SpontaneousContent.BREVITY_TARGETS
                // trafność: średnie odchylenie od celu w procentach
                val dev = a.brevityAll.zip(targets).map { (n, t) -> kotlin.math.abs(n - t) * 100.0 / t }.average()
                a.score = (100 - dev).coerceAtLeast(0.0)
                a.detail = a.header + " | " + a.brevityAll.zip(targets).joinToString(", ") { (n, t) -> "$t→$n" }
            }
            Task.YES_AND -> {
                val content = spoken.map { WordMatcher.normalize(it) }.filter { !SpeechMetrics.isFiller(it) && it.isNotEmpty() }
                a.yesStart = content.getOrNull(0) == "tak" && content.getOrNull(1) in setOf("i", "a", "oraz", "jeszcze", "do")
                a.butCount = content.count { it == "ale" }
                a.score = (if (a.yesStart) 50.0 else 0.0) + (if (a.butCount == 0) 50.0 else 0.0)
                a.detail = a.header
            }
            Task.SUMMARY -> {
                keywords(a.story?.keywords ?: emptyList())
                val content = spoken.map { WordMatcher.normalize(it) }.filter { !SpeechMetrics.isFiller(it) && it.isNotEmpty() }
                a.krotkoStart = content.getOrNull(0)?.startsWith("krót") == true || content.getOrNull(0) == "w" &&
                    content.getOrNull(1)?.startsWith("skrócie") == true
                a.detail = "${a.header} | ${a.metrics.wordCount} słów | " + a.detail
            }
            Task.WRONG_NAME -> {
                a.realNames = a.things.map { it.name }.distinct().filter { SpeechMetrics.keywordFound(it, spoken) != null }
                a.score = a.reactions.size.toDouble()
                val mean = if (a.reactions.isEmpty()) null else a.reactions.average() / 1000.0
                a.detail = "nazwane ${a.reactions.size}, zawahania ${a.skipped}" + (mean?.let { ", reakcja %.1f s".format(it) } ?: "")
            }
        }
        return a
    }

    /** Elementy ekranu wyników – wspólne dla telefonu i komputera. */
    sealed class Item {
        class Line(val text: String, val size: Float, val tone: Tone, val bold: Boolean, val top: Int) : Item()
        class Segs(val segs: List<Seg>, val size: Float, val top: Int) : Item()
        class Card(val label: String, val value: String, val comment: String, val tone: Tone) : Item()
        /** Miejsce na wyniki analizy AI (składnia i sens) – przychodzą później, z internetu. */
        object Slot : Item()
    }

    /** Wyniki wypowiedzi: wynik zadania, „tak Cię zrozumiałem” i karty miar. */
    fun report(a: Analysis): List<Item> {
        val out = ArrayList<Item>()
        val m = a.metrics
        fun text(t: String, size: Float, tone: Tone = Tone.TEXT, bold: Boolean = false, top: Int = 0) { out += Item.Line(t, size, tone, bold, top) }
        fun segs(g: List<Seg>, size: Float, top: Int = 0) { out += Item.Segs(g, size, top) }
        fun card(label: String, value: String, comment: String, tone: Tone) { out += Item.Card(label, value, comment, tone) }

        text("${a.task.icon}  ${a.task.title}", 22f, Tone.ACCENT, bold = true)
        when (a.task) {
            Task.QUESTION -> text(a.question, 17f, Tone.SECONDARY)
            Task.CATEGORY -> text("Kategoria: ${a.category}", 17f, Tone.SECONDARY)
            Task.RETELL -> text("Historyjka: „${a.story?.title}”", 17f, Tone.SECONDARY)
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.BREVITY, Task.CALM_REPLY, Task.HUMOR, Task.OPENING, Task.SENSES, Task.I_MESSAGE,
            Task.JOIN, Task.GOODBYE ->
                text(a.header + if (a.planName.isNotEmpty()) "\nPlan: ${a.planName}" else "", 17f, Tone.SECONDARY)
            Task.RALLY -> text("Rozmówca: „${a.header}”", 17f, Tone.SECONDARY)
            Task.WORD_INJECT -> text("Temat: ${a.header}\nSłowa: ${a.words3.joinToString(", ")}", 17f, Tone.SECONDARY)
            Task.STORY_START, Task.SIMILAR, Task.EXPLAIN, Task.PRAISE -> text(a.header, 17f, Tone.SECONDARY)
            Task.MORAL -> text("Temat: ${a.header}", 17f, Tone.SECONDARY)
            Task.COMPLIMENT -> text("Komplement: „${a.header}”", 17f, Tone.SECONDARY)
            Task.NAME -> text("Rozmówca: „${a.header}”", 17f, Tone.SECONDARY)
            Task.PARAPHRASE -> text("Rozmówca: „${a.header}”", 17f, Tone.SECONDARY)
            Task.INTRODUCE -> text("${a.introKind}: ${a.header}", 17f, Tone.SECONDARY)
            Task.BREATH -> text(a.question, 17f, Tone.SECONDARY)
            Task.YES_AND -> text("Pomysł: „${a.header}”", 17f, Tone.SECONDARY)
            Task.SUMMARY -> text("Wypowiedź: „${a.header}”", 17f, Tone.SECONDARY)
            Task.SMALL_TALK -> text("Zagajenie: „${a.header}”", 17f, Tone.SECONDARY)
            Task.OPEN_QUESTION -> text("Zamiast: „${a.header}”", 17f, Tone.SECONDARY)
            Task.PUNCHLINE -> text(a.header, 17f, Tone.SECONDARY)
            Task.AUTOMATIC -> text(a.header, 17f, Tone.SECONDARY)
            else -> {}
        }

        if (m.wordCount == 0) {
            text("Nie rozpoznałem żadnych słów. Spróbuj mówić wyraźniej i bliżej mikrofonu.", 20f, Tone.BAD, top = 12)
            return out
        }

        // --- wynik zadania ---
        when (a.task) {
            Task.STORY3, Task.RETELL, Task.WORD_INJECT -> {
                val found = a.keywordHits.count { it.second }
                val label = if (a.task == Task.RETELL) "Kluczowe informacje" else "Użyte słowa"
                text("$label: $found z ${a.keywordHits.size}", 24f,
                    if (found == a.keywordHits.size) Tone.GOOD else if (found * 2 >= a.keywordHits.size) Tone.WARN else Tone.BAD,
                    bold = true, top = 12)
                text(a.keywordHits.joinToString("   ") { (k, ok) -> (if (ok) "✅ " else "❌ ") + k }, 18f)
            }
            Task.LETTER -> {
                text("Słowa na „${a.header}”: ${a.letterWords.size}", 24f, Tone.GOOD, bold = true, top = 12)
                text(a.letterWords.joinToString(", ").ifEmpty { "—" }, 18f)
                if (a.otherWords.isNotEmpty()) text("Inne słowa (nie na „${a.header}”): ${a.otherWords.take(10).joinToString(", ")}", 15f, Tone.SECONDARY, top = 4)
                text("Dla porównania: wiele osób wymienia w minutę kilkanaście słów. Ważniejsze od wyniku jest to, żeby z tygodnia na tydzień szło łatwiej – zobaczysz to w „Postępach”.",
                    14f, Tone.SECONDARY, top = 4)
            }
            Task.SPAN -> {
                text("Najdłuższe powtórzone zdanie: ${a.score?.roundToInt() ?: 0} słów", 24f, Tone.GOOD, bold = true, top = 12)
                a.spanLog.forEach { (sent, ok, heard) ->
                    text((if (ok) "✅ " else "➖ ") + "(${sent.split(" ").size}) $sent", 17f, if (ok) Tone.TEXT else Tone.WARN, top = 4)
                    if (!ok) text("   usłyszałem: „$heard”", 14f, Tone.SECONDARY)
                }
                text("To ćwiczenie pamięci słuchowej i dokładności. Pomaga powtarzać zdanie w myślach, zanim zaczniesz mówić.",
                    14f, Tone.SECONDARY, top = 6)
            }
            Task.AUTOMATIC -> {
                val pct = a.score?.roundToInt() ?: 0
                text("Poprawnie: $pct%", 24f, if (pct >= 80) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                segs(a.checks.map { c ->
                    Seg(c.word + "  ", when (c.status) {
                        SentenceMatcher.WordStatus.OK -> Tone.GOOD
                        SentenceMatcher.WordStatus.UNCLEAR -> Tone.WARN
                        else -> Tone.BAD
                    })
                }, 19f, top = 4)
                text("Zielone – wyraźnie, pomarańczowe – niewyraźnie, czerwone – pominięte lub inne słowo.", 14f, Tone.SECONDARY)
            }
            Task.CATEGORY -> {
                text("Wymieniono: ${a.categoryWords.size} różnych słów", 24f, Tone.GOOD, bold = true, top = 12)
                text(a.categoryWords.joinToString(", "), 18f)
                text("Aplikacja nie sprawdza, czy słowa pasują do kategorii – liczy różne słowa.", 14f, Tone.SECONDARY)
            }
            Task.PICTURE -> text("Opis: ${m.wordCount} słów, w tym ${m.uniqueWords} różnych", 22f, Tone.GOOD, bold = true, top = 12)
            Task.QUESTION -> text("Odpowiedź: ${m.wordCount} słów w ${m.durationSec.roundToInt()} s", 22f, Tone.GOOD, bold = true, top = 12)
            Task.STRUCTURE, Task.SELL, Task.SPINE -> stepResults(a, out)
            Task.HUMOR -> {
                stepResults(a, out)
                text("Śmieszy najczęściej to, co prawdziwe i znajome, powiedziane krótko – z najważniejszym słowem na samym końcu zdania.",
                    15f, Tone.SECONDARY, top = 4)
            }
            Task.CALM_REPLY -> {
                stepResults(a, out)
                text(if (a.hot.isEmpty()) "✅ Żadnego zwrotu, który dolewa oliwy do ognia."
                    else "➖ Padło: ${a.hot.joinToString(", ") { "„$it”" }}. Takie zwroty zwykle jeszcze bardziej denerwują.",
                    19f, if (a.hot.isEmpty()) Tone.GOOD else Tone.WARN, top = 8)
                if (a.good.isNotEmpty()) text("✅ Dobre zwroty: ${a.good.joinToString(", ") { "„$it”" }}", 17f, Tone.GOOD)
                else text("Spróbuj: „Rozumiem, że…”, „Upewnię się, czy dobrze rozumiem…”, „Proponuję…”.", 16f, Tone.SECONDARY)
                a.loudOverZone?.let { d ->
                    text(if (d > 6) "➖ Głos był podniesiony (o ${d.roundToInt()} dB ponad Twoją zieloną strefę). Spokojny, równy ton uspokaja rozmówcę."
                        else "✅ Głos spokojny – w Twojej zwykłej głośności.", 17f, if (d > 6) Tone.WARN else Tone.GOOD)
                }
            }
            Task.STORY_START -> {
                text("Historia: ${m.wordCount} słów w ${m.durationSec.roundToInt()} s", 22f, Tone.GOOD, bold = true, top = 12)
                text("Dobra historia ma zwrot akcji i zakończenie. Czy słuchacz wie, jak to się skończyło?", 15f, Tone.SECONDARY, top = 4)
            }
            Task.MORAL -> {
                stepResults(a, out)
                text("Historia z morałem trafia do słuchacza, gdy wniosek wynika z konkretnej sytuacji – nie z ogólników.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.SIMILAR -> {
                text("Podobieństwa: ${a.similarHits}", 24f, if (a.similarHits >= 3) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.similarHits >= 3) "Świetnie – skojarzenia płyną. Takie „mosty” między tematami przydają się, gdy w rozmowie trzeba szybko coś dopowiedzieć."
                    else "Spróbuj zaczynać zdania od „Oba…”, „Tak samo jak…”, „Też…” – łatwiej wtedy znaleźć kolejne podobieństwa.", 17f)
                text("Aplikacja liczy zwroty podobieństwa (oba, też, tak samo, podobnie…), a nie sprawdza ich sensu.", 14f, Tone.SECONDARY, top = 4)
            }
            Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN -> {
                val p = a.pub ?: SpontaneousContent.Pub()
                text(SpontaneousContent.pubPrompt(a.task, p).replace("\n\n", "\n"), 17f, Tone.SECONDARY)
                when (a.task) {
                    Task.OPEN_STYLE -> {
                        val st = SpontaneousContent.OPEN_STYLES[p.kind]
                        text(if (a.boring.isEmpty()) "✅ Bez nudnego wstępu – od razu do rzeczy" else "➖ Pierwsze słowa poszły na wstęp: ${a.boring.joinToString(", ") { "„$it”" }}",
                            21f, if (a.boring.isEmpty()) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                        if (st.markers.isNotEmpty()) text(if (a.pubHits.isNotEmpty()) "✅ Słychać styl „${st.name}”: ${a.pubHits.joinToString(", ")}"
                            else "➖ Nie słychać typowych zwrotów stylu „${st.name}”. ${st.how}", 18f, if (a.pubHits.isNotEmpty()) Tone.GOOD else Tone.WARN)
                        text("Twój początek: „${a.firstWord}…”", 16f, Tone.SECONDARY)
                    }
                    Task.CLOSE_STYLE -> {
                        val st = SpontaneousContent.CLOSE_STYLES[p.kind]
                        text(if (a.pubHits.isNotEmpty()) "✅ Zakończenie w stylu „${st.name}”" else "➖ Nie słychać stylu „${st.name}”",
                            21f, if (a.pubHits.isNotEmpty()) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                        text(if (a.pubHits.isNotEmpty()) "Padło: ${a.pubHits.joinToString(", ") { "„$it”" }}." else st.how, 18f)
                        text(if (m.durationSec <= 75) "✅ Zwięźle – zakończenie nie ciągnie się w nieskończoność."
                            else "➖ Zakończenie trwało ponad minutę. Po „Na koniec…” masz ok. 45 sekund.", 18f,
                            if (m.durationSec <= 75) Tone.GOOD else Tone.WARN)
                    }
                    Task.MAIN_MESSAGE -> {
                        val n = a.summaryWords.size
                        text(if (a.krotkoStart) "✅ Jest podsumowanie „Krótko mówiąc…”" else "➖ Zabrakło zdania „Krótko mówiąc…” na końcu",
                            21f, if (a.krotkoStart) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                        if (a.krotkoStart) {
                            text("„${a.summaryWords.joinToString(" ")}”", 18f)
                            text(when { n in 5..25 -> "✅ Sedno w $n słowach – da się je zapamiętać."
                                n > 25 -> "➖ Podsumowanie ma $n słów. Główny przekaz powinien zmieścić się w jednym krótkim zdaniu."
                                else -> "➖ Podsumowanie urwało się po $n słowach – dokończ myśl." }, 18f, if (n in 5..25) Tone.GOOD else Tone.WARN)
                        } else text("Główny przekaz to jedno zdanie, które słuchacz ma wynieść z wystąpienia. Powiedz je na końcu wprost.", 18f)
                    }
                    Task.AUDIENCE_Q -> {
                        val type = SpontaneousContent.AUDIENCE_TYPES[p.kind]
                        val ok = a.pubHits.isNotEmpty()
                        text(when (p.kind) {
                            0 -> if (ok) "✅ Od razu konkretna odpowiedź („${a.pubHits.first()}”)" else "➖ Odpowiedź nie zaczęła się od „tak” albo „nie”"
                            1 -> if (ok) "✅ Odpowiedź uporządkowana: ${a.pubHits.joinToString(", ") { "„$it”" }}" else "➖ Brak wyraźnych punktów („po pierwsze…, po drugie…”)"
                            2 -> if (ok) "✅ Uczciwie: ${a.pubHits.joinToString(", ") { "„$it”" }}" else "➖ Nie padło „nie wiem, sprawdzę” – czy to nie było zgadywanie?"
                            else -> if (ok) "✅ Spokojnie i z klasą: ${a.pubHits.joinToString(", ") { "„$it”" }}" else "➖ Zabrakło podziękowania albo „rozumiem” na początek"
                        }, 21f, if (ok) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                        if (a.pubBad.isNotEmpty()) text("➖ Zabrzmiało obronnie: ${a.pubBad.joinToString(", ") { "„$it”" }}. Spokój przekonuje bardziej niż kontra.", 18f, Tone.WARN)
                        text("Rada: ${type.tip}", 16f, Tone.SECONDARY, top = 4)
                    }
                    Task.PLAIN -> {
                        val j = SpontaneousContent.JARGON[p.kind]
                        val ok = a.pubBad.isEmpty()
                        text(if (ok) "✅ Bez urzędowych słów" else "➖ Zostały słowa z żargonu: ${a.pubBad.joinToString(", ")}…",
                            21f, if (ok) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                        text("Twoja wersja: ${m.wordCount} słów (oryginał: ${j.text.split(" ").size}).", 18f,
                            if (m.wordCount <= j.text.split(" ").size + 2) Tone.GOOD else Tone.WARN)
                        text("Na przykład: „${j.plain}”", 18f, top = 4)
                    }
                    else -> {}
                }
            }
            Task.FREE -> {
                text(if (a.header.isBlank()) "Temat dowolny" else "Temat: ${a.header}", 17f, Tone.SECONDARY)
                val secs = m.durationSec.roundToInt()
                text("Mówiłeś %d:%02d min · %d słów".format(secs / 60, secs % 60, m.wordCount), 24f, Tone.ACCENT, bold = true, top = 12)
                if (a.header.isNotBlank()) {
                    val topicOk = a.specific.isNotEmpty()
                    text(if (topicOk) "✅ Trzymałeś się tematu – padły słowa z tematu: ${a.specific.joinToString(", ")}."
                        else "➖ Nie usłyszałem słów z tematu. Nazwij temat wprost na początku – słuchacz od razu wie, o czym mówisz.",
                        18f, if (topicOk) Tone.GOOD else Tone.WARN)
                }
                if (m.wordCount >= 20) {
                    val rich = 100.0 * m.uniqueWords / m.wordCount
                    text("Różnorodność słów: %.0f%% (%d różnych). ".format(rich, m.uniqueWords) +
                        if (rich >= 55) "Bogate słownictwo." else "Sporo powtórzeń – szukaj innych określeń.",
                        18f, if (rich >= 55) Tone.GOOD else Tone.WARN)
                }
                if (a.repeats.isNotEmpty())
                    text("Często powtarzane: " + a.repeats.joinToString(", ") { "„${it.first}” ×${it.second}" } +
                        ". Spróbuj zamienników albo skróć zdania.", 17f, Tone.WARN)
                text(if (m.longPauseCount == 0) "✅ Bez długich przerw – wypowiedź płynęła."
                    else "➖ Długie przerwy (≥ 2 s): ${m.longPauseCount}. Gdy szukasz myśli, zrób krótką pauzę i podsumuj to, co już powiedziałeś.",
                    18f, if (m.longPauseCount == 0) Tone.GOOD else Tone.WARN)
                text(if (m.fillerCount <= 2) "✅ Mało „yyy” i wtrąceń." else "➖ Wtrąceń: ${m.fillerCount}. Zamiast „yyy” zrób krótką cichą pauzę.",
                    18f, if (m.fillerCount <= 2) Tone.GOOD else Tone.WARN)
                if (!a.llmSlot) text("Ocenę sensu, składni i trzymania się tematu może dodać AI – włącz ją przyciskiem „Analiza AI” w menu mowy spontanicznej.",
                    14f, Tone.SECONDARY, top = 4)
            }
            Task.FLOW -> {
                text("Mówiłeś %d s".format(m.durationSec.roundToInt()), 24f,
                    if (m.durationSec >= SpontaneousContent.FLOW_TARGET_S * 0.8) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (m.longPauseCount == 0) "✅ Bez długich przerw – myśli płynęły." else "➖ Długie przerwy (≥ 2 s): ${m.longPauseCount}. Gdy brakuje słów, powiedz po prostu, co widzisz najbliżej.",
                    18f, if (m.longPauseCount == 0) Tone.GOOD else Tone.WARN)
                text(if (m.fillerCount <= 2) "✅ Mało „yyy” i wtrąceń." else "➖ Wtrąceń: ${m.fillerCount}. Zamiast „yyy” zrób krótką cichą pauzę.",
                    18f, if (m.fillerCount <= 2) Tone.GOOD else Tone.WARN)
                text("To ćwiczenie rozgrzewa „połączenie” między myśleniem a mówieniem – nie liczy się treść, tylko płynność.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.EXPLAIN -> {
                text(if (a.orderWords.size >= 2) "✅ Kroki po kolei: ${a.orderWords.joinToString(", ") { "„$it”" }}"
                    else "➖ Mało słów porządkujących. Dodaj „najpierw”, „potem”, „na koniec” – słuchacz łatwiej nadąży.",
                    21f, if (a.orderWords.size >= 2) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(when {
                    m.wordCount < 25 -> "Bardzo krótko – czy ktoś, kto robi to pierwszy raz, wiedziałby, co zrobić?"
                    m.wordCount > 160 -> "Dość długo – spróbuj samych najważniejszych kroków."
                    else -> "Dobra długość: ${m.wordCount} słów."
                }, 17f)
                text("Sprawdź też: czy pierwsze zdanie mówi, o co chodzi? Czy nie było trudnych słów, które trzeba by tłumaczyć?", 15f, Tone.SECONDARY, top = 4)
            }
            Task.COMPLIMENT -> {
                text(if (a.thanked) "✅ Podziękowałeś" else "➖ Zacznij od „Dziękuję” – to najprostsza i najlepsza odpowiedź.",
                    21f, if (a.thanked) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.dismiss.isEmpty()) "✅ Bez zbywania – przyjąłeś miłe słowa."
                    else "➖ Padło: ${a.dismiss.joinToString(", ") { "„$it”" }}. Zbywanie komplementu mówi rozmówcy, że jego zdanie się nie liczy.",
                    18f, if (a.dismiss.isEmpty()) Tone.GOOD else Tone.WARN)
                if (a.counter) text("➖ Odwzajemniony komplement („Ty też…”) często brzmi jak grzecznościowy odruch. Lepiej dopowiedz coś od siebie.", 17f, Tone.WARN)
                text(if (m.wordCount >= 6 || a.asked) "✅ Pociągnąłeś rozmowę dalej." else "Dodaj jedno zdanie: skąd to masz, jak to zrobiłeś – rozmowa pójdzie dalej.",
                    17f, if (m.wordCount >= 6 || a.asked) Tone.GOOD else Tone.TEXT)
            }
            Task.PRAISE -> {
                text(if (a.effect) "✅ Powiedziałeś, co to dla Ciebie znaczyło" else "➖ Dodaj efekt: „Dzięki temu…”, „Bardzo mi to pomogło, bo…”.",
                    21f, if (a.effect) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.specific.isNotEmpty()) "✅ Konkretnie – nazwałeś, co ktoś zrobił (${a.specific.take(3).joinToString(", ")})."
                    else "➖ Nazwij dokładnie, co ktoś zrobił – konkretna pochwała cieszy bardziej niż „super”.",
                    18f, if (a.specific.isNotEmpty()) Tone.GOOD else Tone.WARN)
                if (a.thanked) text("✅ Było podziękowanie.", 17f, Tone.GOOD)
            }
            Task.RALLY -> {
                stepResults(a, out)
                text(if (a.newWords.size >= 5) "✅ Dorzuciłeś coś od siebie" else "➖ Mało od siebie – opowiedz choć jedno zdanie o swoim doświadczeniu",
                    20f, if (a.newWords.size >= 5) Tone.GOOD else Tone.WARN, bold = true, top = 8)
                text(when {
                    a.askedOpen -> "✅ Piłeczka odbita – pytanie zaprasza do dalszej rozmowy."
                    a.asked -> "➖ Było pytanie na „tak/nie”. Spróbuj „Jak…”, „Co…”, „Dlaczego…” – wtedy rozmówca opowie więcej."
                    else -> "➖ Na końcu zabrakło pytania – piłeczka została po Twojej stronie."
                }, 18f, if (a.askedOpen) Tone.GOOD else Tone.WARN)
                text("Dobra rozmowa idzie w obie strony: reakcja, coś od siebie, pytanie. Wtedy nikt nie musi „ciągnąć” jej sam.",
                    15f, Tone.SECONDARY, top = 4)
            }
            Task.NAME -> {
                text(if (a.usedName) "✅ Użyłeś imienia – ${a.name}" else "➖ Nie usłyszałem imienia. Powiedz je na głos: „Miło mi, ${a.name}…” – tak łatwiej je zapamiętać.",
                    21f, if (a.usedName) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.specific.isNotEmpty()) "✅ Nawiązałeś do tego, co powiedział(a) (${a.specific.take(3).joinToString(", ")})."
                    else "➖ Nawiąż do tego, co usłyszałeś – to pokazuje, że słuchasz.", 18f, if (a.specific.isNotEmpty()) Tone.GOOD else Tone.WARN)
                text(if (a.asked) "✅ Zadałeś pytanie – rozmowa może iść dalej." else "➖ Dodaj pytanie na końcu, np. „Od dawna…?”, „Jak to jest…?”.",
                    18f, if (a.asked) Tone.GOOD else Tone.WARN)
                text("Sztuczka na imiona: powtórz imię od razu, użyj go raz w rozmowie i na pożegnanie.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.JOIN -> {
                stepResults(a, out)
                text(if (a.introduced.isNotEmpty()) "✅ Przedstawiłeś się." else "➖ Nie usłyszałem, jak się nazywasz – dodaj „Jestem…”.",
                    19f, if (a.introduced.isNotEmpty()) Tone.GOOD else Tone.WARN, top = 8)
                text(if (a.joinAsk) "✅ Zapytałeś, czy możesz dołączyć – grzecznie i naturalnie."
                    else "➖ Na koniec zapytaj: „Mogę się do was przyłączyć?” albo „Nie macie nic przeciwko?”.", 18f, if (a.joinAsk) Tone.GOOD else Tone.WARN)
            }
            Task.GOODBYE -> {
                stepResults(a, out)
                text(if (a.endSignal.isNotEmpty()) "✅ Był wyraźny sygnał końca (${a.endSignal.take(2).joinToString(", ") { "„$it”" }})."
                    else "➖ Zacznij od sygnału końca, np. „Bardzo miło mi się rozmawiało, ale muszę już…”.", 19f,
                    if (a.endSignal.isNotEmpty()) Tone.GOOD else Tone.WARN, top = 8)
                text(if (a.contact.isNotEmpty()) "✅ Umówiliście się na dalszy kontakt (${a.contact.take(2).joinToString(", ") { "„$it”" }})."
                    else "➖ Dodaj, jak się zobaczycie lub usłyszycie: „Zadzwonię w piątek”, „Do zobaczenia na zajęciach”.", 18f,
                    if (a.contact.isNotEmpty()) Tone.GOOD else Tone.WARN)
                text("Dobre pożegnanie sprawia, że rozmówca chętnie porozmawia z Tobą znowu.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.I_MESSAGE -> {
                stepResults(a, out)
                text(if (a.hot.isEmpty()) "✅ Bez oskarżeń – mówiłeś o faktach i o sobie."
                    else "➖ Padło: ${a.hot.joinToString(", ") { "„$it”" }}. Takie słowa brzmią jak zarzut – rozmówca zaczyna się bronić zamiast słuchać.",
                    19f, if (a.hot.isEmpty()) Tone.GOOD else Tone.WARN, top = 8)
                if (a.good.isNotEmpty()) text("✅ Dobre zwroty: ${a.good.joinToString(", ") { "„$it”" }}", 17f, Tone.GOOD)
                else text("Spróbuj: „Przeszkadza mi, kiedy…”, „Martwi mnie…”, „Czy mógłbyś…?”.", 16f, Tone.SECONDARY)
                a.loudOverZone?.let { d ->
                    text(if (d > 6) "➖ Głos był podniesiony (o ${d.roundToInt()} dB ponad Twoją zieloną strefę). Spokojny ton pomaga drugiej stronie usłyszeć prośbę."
                        else "✅ Głos spokojny – w Twojej zwykłej głośności.", 17f, if (d > 6) Tone.WARN else Tone.GOOD)
                }
            }
            Task.INTRODUCE -> {
                text(if (a.introduced.isNotEmpty()) "✅ Przedstawiłeś się („${a.introduced}…”)" else "➖ Nie usłyszałem, jak się nazywasz – dodaj „Nazywam się…” albo „Jestem…”.",
                    21f, if (a.introduced.isNotEmpty()) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.greeted.isNotEmpty()) "✅ Dobre otwarcie: „${a.greeted}…”" else "➖ Zacznij od powitania albo „Przepraszam, …” – to sygnał, że chcesz porozmawiać.",
                    18f, if (a.greeted.isNotEmpty()) Tone.GOOD else Tone.WARN)
                if (a.fillerStart) text("➖ Pierwsze było „yyy”. Weź wdech i zacznij od razu od słów – brzmi to pewniej.", 18f, Tone.WARN)
                a.loudOverZone?.let { d ->
                    text(if (d < -4) "➖ Trochę za cicho (o ${(-d).roundToInt()} dB poniżej Twojej zwykłej głośności). Pierwsze słowa mów pewnie – tak, by rozmówca się odwrócił."
                        else "✅ Głośno i pewnie.", 17f, if (d < -4) Tone.WARN else Tone.GOOD)
                }
                text("Wskazówka: ${a.example}", 15f, Tone.SECONDARY, top = 4)
            }
            Task.PARAPHRASE -> {
                text(if (a.paraStart.isNotEmpty()) "✅ Zacząłeś od sprawdzenia: „${a.paraStart}…”"
                    else "➖ Zacznij od „Jeśli dobrze rozumiem…” albo „Czyli…” – rozmówca słyszy, że słuchasz.",
                    21f, if (a.paraStart.isNotEmpty()) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(when {
                    a.askedOpen -> "✅ Pytanie, które pogłębia temat."
                    a.asked -> "➖ Pytanie na „tak/nie”. Spróbuj „Co…”, „Jak…”, „Czego…” – dowiesz się więcej."
                    else -> "➖ Zabrakło pytania na końcu."
                }, 18f, if (a.askedOpen) Tone.GOOD else Tone.WARN)
                text(if (a.copied > 0.6) "➖ Dużo słów powtórzonych dosłownie. Spróbuj powiedzieć to samo swoimi słowami – tak sprawdzasz, czy naprawdę zrozumiałeś."
                    else "✅ Własnymi słowami.", 17f, if (a.copied > 0.6) Tone.WARN else Tone.GOOD)
                text("Parafraza to najprostszy sposób, by pokazać, że słuchasz – i by wyłapać nieporozumienie, zanim urośnie.",
                    15f, Tone.SECONDARY, top = 4)
            }
            Task.BREATH -> {
                val d = a.breathDelay
                val ok = d != null && d in SpontaneousContent.BREATH_MIN_S..SpontaneousContent.BREATH_MAX_S
                text(if (d == null) "Nie rozpoznałem początku odpowiedzi." else "Przerwa na wdech: %.1f s".format(d), 24f,
                    if (ok) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(when {
                    d == null -> ""
                    d < SpontaneousContent.BREATH_MIN_S -> "Za szybko – odpowiedź ruszyła, zanim zdążyłeś spokojnie nabrać powietrza. Daj sobie sekundę lub dwie."
                    d > SpontaneousContent.BREATH_MAX_S -> "Długa przerwa – wystarczy jeden spokojny wdech, potem mów."
                    else -> "W sam raz – spokojny wdech i dopiero potem słowa."
                }, 17f)
                text(if (a.fillerStart) "➖ Odpowiedź zaczęła się od „yyy”. Wdech zamiast „yyy” – cisza brzmi pewniej niż wypełniacz."
                    else "✅ Bez „yyy” na początku.", 18f, if (a.fillerStart) Tone.WARN else Tone.GOOD)
                text("Krótka cisza przed odpowiedzią nie jest błędem – słuchacz odbiera ją jako namysł i spokój.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.OPENING -> {
                text(if (a.boring.isEmpty()) "✅ Bez nudnego wstępu" else "➖ Wstęp zabrał pierwsze sekundy: ${a.boring.joinToString(", ") { "„$it”" }}",
                    21f, if (a.boring.isEmpty()) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.sceneStart) "✅ Zacząłeś od sceny – czasu, miejsca albo akcji."
                    else "Spróbuj zacząć od „Kiedy…”, „Było…”, „Pewnego dnia…” – słuchacz od razu jest w środku historii.", 18f,
                    if (a.sceneStart) Tone.GOOD else Tone.TEXT)
                text("Twój początek: „${a.firstWord}…”", 16f, Tone.SECONDARY)
            }
            Task.SENSES -> {
                val covered = a.senseHits.count { it.second.isNotEmpty() }
                text("Zmysły w opisie: $covered z 5", 24f, if (covered >= 3) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                a.senseHits.forEach { (sense, found) ->
                    text(if (found.isEmpty()) "➖ ${sense.icon} ${sense.name}" else "✅ ${sense.icon} ${sense.name}: ${found.take(5).joinToString(", ")}",
                        18f, if (found.isEmpty()) Tone.SECONDARY else Tone.TEXT)
                }
                text("Im więcej zmysłów, tym wyraźniejszy „film” w głowie słuchacza. Najczęściej brakuje zapachu i dotyku.", 15f, Tone.SECONDARY, top = 4)
            }
            Task.SMALL_TALK -> {
                text(if (a.newWords.size >= 5) "✅ Dorzuciłeś coś od siebie" else "➖ Mało od siebie – to było trochę jak lustro",
                    21f, if (a.newWords.size >= 5) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(when {
                    a.askedOpen -> "✅ Zakończyłeś pytaniem, które zaprasza do opowieści."
                    a.asked -> "➖ Było pytanie na „tak/nie”. Spróbuj „Co…”, „Jak…”, „Dlaczego…”."
                    else -> "➖ Na końcu zabrakło pytania – oddaj rozmówcy głos."
                }, 18f, if (a.askedOpen) Tone.GOOD else Tone.WARN)
            }
            Task.OPEN_QUESTION -> {
                text(if (a.askedOpen) "✅ Pytanie otwarte (zaczyna się od „${a.firstWord}”)"
                    else "➖ To wciąż pytanie zamknięte${if (a.firstWord.isNotEmpty()) " (zaczyna się od „${a.firstWord}”)" else ""}",
                    21f, if (a.askedOpen) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text("Przykład: „${a.example}”", 18f, top = 4)
            }
            Task.PUNCHLINE -> {
                if (!a.punchFound) text("Nie rozpoznałem puenty. Przeczytaj cały żart wyraźnie, do końca.", 20f, Tone.WARN, top = 12)
                a.punchGap?.let { g ->
                    val ok = g in 0.3..1.6
                    text("Pauza przed puentą: %.1f s".format(g), 22f, if (ok) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                    text(when {
                        g < 0.3 -> "Za krótko – puenta „zlewa się” ze wstępem. Zatrzymaj się na pół sekundy."
                        g > 1.6 -> "Trochę za długo – słuchacz może pomyśleć, że to koniec."
                        else -> "W sam raz – słuchacz zdążył zgadywać, co będzie dalej."
                    }, 17f)
                }
                a.punchDb?.let { d ->
                    text(if (d >= -3) "✅ Puenta wyraźna, nie ciszej niż reszta." else "➖ Puenta o ${(-d).roundToInt()} dB ciszej – najważniejsze słowo powiedz pewnie.",
                        18f, if (d >= -3) Tone.GOOD else Tone.WARN)
                }
            }
            Task.BREVITY -> {
                text("Krócej i krócej", 24f, Tone.GOOD, bold = true, top = 12)
                val targets = SpontaneousContent.BREVITY_TARGETS
                a.brevityAll.zip(targets).forEachIndexed { i, (n, t) ->
                    val ok = kotlin.math.abs(n - t) <= maxOf(3, t / 4)
                    text("${if (ok) "✅" else "➖"} Runda ${i + 1}: cel ok. $t słów → $n", 19f, if (ok) Tone.TEXT else Tone.WARN)
                }
                val last = a.brevityAll.lastOrNull() ?: 0
                text(when {
                    last <= 16 -> "Udało się zmieścić sedno w kilkunastu słowach – tak brzmi dobra, krótka odpowiedź."
                    else -> "Ostatnia wersja wyszła dłuższa. Zostaw tylko to, bez czego słuchacz by nie zrozumiał."
                }, 16f, top = 6)
                text("Poniżej – ostatnia, najkrótsza wersja.", 14f, Tone.SECONDARY)
            }
            Task.YES_AND -> {
                text(if (a.yesStart) "✅ Zacząłeś od „Tak, i…”" else "➖ Spróbuj zacząć dokładnie od „Tak, i…”", 21f,
                    if (a.yesStart) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(if (a.butCount == 0) "✅ Ani jednego „ale” – pomysł przyjęty i rozwinięty."
                    else "➖ „Ale” padło ${a.butCount} ${if (a.butCount == 1) "raz" else "razy"} – zamiast hamować, spróbuj dodać.", 19f,
                    if (a.butCount == 0) Tone.GOOD else Tone.WARN)
                text("„Tak, i…” uczy przyjmować to, co mówi rozmówca, i budować na tym – rozmowa płynie dalej, a nam łatwiej coś dopowiedzieć.",
                    15f, Tone.SECONDARY, top = 4)
            }
            Task.SUMMARY -> {
                val found = a.keywordHits.count { it.second }
                val n = a.metrics.wordCount
                text("Najważniejsze informacje: $found z ${a.keywordHits.size}", 22f,
                    if (found * 3 >= a.keywordHits.size * 2) Tone.GOOD else Tone.WARN, bold = true, top = 12)
                text(a.keywordHits.joinToString("   ") { (k, ok) -> (if (ok) "✅ " else "❌ ") + k }, 18f)
                text(if (n <= 25) "✅ Długość: $n słów – zwięźle." else "➖ Długość: $n słów – spróbuj zmieścić się w jednym zdaniu (do ok. 25 słów).",
                    19f, if (n <= 25) Tone.GOOD else Tone.WARN, top = 6)
                if (!a.krotkoStart) text("Wskazówka: zacznij od „Krótko mówiąc…” – to pomaga od razu przejść do sedna.", 15f, Tone.SECONDARY)
            }
            Task.WRONG_NAME -> {
                text("Nazwane przedmioty: ${a.reactions.size}", 24f, Tone.GOOD, bold = true, top = 12)
                if (a.reactions.isNotEmpty()) {
                    val mean = a.reactions.average() / 1000.0
                    text("Średni czas do pierwszego słowa: %.1f s".format(mean), 19f,
                        if (mean <= 1.5) Tone.GOOD else Tone.WARN)
                }
                if (a.skipped > 0) text("Zawahania (ponad 5 s ciszy): ${a.skipped}", 19f, Tone.WARN)
                if (a.realNames.isNotEmpty()) text("Wyrwały się prawdziwe nazwy: ${a.realNames.joinToString(", ")} – to normalne, mózg lubi utarte ścieżki 🙂",
                    17f, Tone.SECONDARY, top = 4)
                text("Ta zabawa uczy wyłączać wewnętrznego cenzora. Im mniej oceniasz, tym szybciej mówisz – w zwykłej rozmowie też.",
                    15f, Tone.SECONDARY, top = 4)
            }
        }

        // --- tak Cię zrozumiałem ---
        text("Tak Cię zrozumiałem:", 18f, bold = true, top = 16)
        segs(a.words.mapIndexed { i, w ->
            val unsure = i in m.lowConfidenceWords || w.text.contains("[unk]")
            val hl = i in a.highlighted
            Seg(w.text.replace("[unk]", "…") + " ",
                when {
                    SpeechMetrics.isFiller(w.text) -> Tone.SECONDARY
                    unsure -> Tone.WARN
                    hl -> Tone.ACCENT
                    else -> Tone.TEXT
                }, bold = hl, underline = unsure && !SpeechMetrics.isFiller(w.text))
        }, 19f)
        text("Pomarańczowe, podkreślone – słowa rozpoznane niepewnie (prawdopodobnie niewyraźne).", 14f, Tone.SECONDARY)

        if (a.llmSlot) out += Item.Slot

        if (a.task == Task.WRONG_NAME) {
            text("Wyniki zapisano – porównasz je na ekranie „Postępy”.", 14f, Tone.SECONDARY, top = 12)
            return out
        }

        // --- miary ---
        text("Jak mówiłeś:", 18f, bold = true, top = 16)

        m.clarityPct?.let { c ->
            card("Zrozumiałość", "$c%",
                when {
                    c >= 85 -> "Większość słów była wyraźna."
                    c >= 65 -> "Część słów była niewyraźna – zwróć uwagę na podkreślone słowa."
                    else -> "Dużo słów było niewyraźnych. Mów wolniej i mocniej otwieraj usta."
                },
                if (c >= 85) Tone.GOOD else if (c >= 65) Tone.WARN else Tone.BAD)
        }

        m.loudnessDb?.let { db ->
            val drop = listOfNotNull(m.fadeDb?.takeIf { it >= 4 }?.let { "pod koniec wypowiedzi głos cichnie o ${it.roundToInt()} dB" },
                m.phraseEndDropDb?.takeIf { it >= 4 }?.let { "końcówki zdań są ciszej o ${it.roundToInt()} dB" })
            val levelText = when {
                db < -38 -> "Cicho – mów głośniej, jakbyś mówił do kogoś w drugim końcu pokoju."
                db > -18 -> "Głośno."
                else -> "Dobra głośność."
            }
            card("Głośność", "${db.roundToInt()} dB",
                levelText + if (drop.isNotEmpty()) " Uwaga: " + drop.joinToString("; ") + "." else " Głos równy do końca.",
                if (db < -38 || drop.isNotEmpty()) Tone.WARN else Tone.GOOD)
        }

        val rd = RateDefinition.current
        val rate = RateDefinition.value(m, rd) ?: m.speechRate
        val other = if (rd.measure == RateDefinition.Measure.WITH_PAUSES) " Bez przerw: %.1f syl/s.".format(m.articulationRate)
            else " Z przerwami: %.1f syl/s.".format(m.speechRate)
        card("Tempo", "${rd.fmt(rate)} ${rd.unit.short}",
            when {
                rate < rd.min -> "Wolniej niż Twój zakres (${rd.label()})." + other
                rate > rd.max -> "Szybciej niż Twój zakres (${rd.label()}) – spróbuj zwolnić, mowa będzie wyraźniejsza."
                else -> "Dobre tempo – w Twoim zakresie (${rd.label()})." + other
            },
            if (rate >= rd.min && rate <= rd.max) Tone.GOOD else Tone.WARN)

        card("Przerwy", "${m.pauseCount} (%.0f na minutę)".format(m.pausesPerMinute),
            buildString {
                append("Średnio %.1f s.".format(m.meanPauseSec))
                if (m.longPauseCount > 0) append(" Długich przerw (≥ 2 s): ${m.longPauseCount}.")
                if (m.fillerCount > 0) append(" Wtrąceń „yyy/eee”: ${m.fillerCount}.")
            },
            if (m.longPauseCount >= 3 || m.fillerCount >= 5) Tone.WARN else Tone.GOOD)

        if (m.verbalFillers.isNotEmpty()) {
            val total = m.verbalFillers.values.sum()
            card("Protezy językowe", "$total",
                m.verbalFillers.entries.joinToString(", ") { "„${it.key}” ×${it.value}" } +
                    ". Zamiast nich zrób krótką pauzę – brzmi pewniej i daje czas na oddech.",
                if (total >= 3) Tone.WARN else Tone.GOOD)
        }

        m.pitchRangeSt?.let { st ->
            card("Melodia", "%.1f półtonu".format(st),
                when {
                    st < 3 -> "Mowa dość monotonna. Spróbuj mówić bardziej „śpiewnie”, podnosząc głos na ważnych słowach."
                    st < 5 -> "Umiarkowana melodia."
                    else -> "Żywa, zróżnicowana melodia."
                },
                if (st < 3) Tone.WARN else Tone.GOOD)
        }

        text("Wyniki zapisano – porównasz je na ekranie „Postępy”.", 14f, Tone.SECONDARY, top = 12)

        return out
    }

    /** Czas mówienia o każdym kroku planu i krótkie wskazówki. */
    private fun stepResults(a: Analysis, out: ArrayList<Item>) {
        fun text(t: String, size: Float, tone: Tone, bold: Boolean, top: Int) { out += Item.Line(t, size, tone, bold, top) }
        val reached = a.stepSec.size
        val all = a.steps.size
        text(if (reached == all) "Wszystkie kroki planu: $all z $all" else "Kroki planu: $reached z $all", 24f,
            if (reached == all) Tone.GOOD else Tone.WARN, true, 12)
        val total = a.stepSec.sum().coerceAtLeast(0.1)
        a.steps.forEachIndexed { i, st ->
            val sec = a.stepSec.getOrNull(i)
            val line = if (sec == null) "❌ ${shortStep(st)} – pominięty"
                else "✅ ${shortStep(st)} – ${sec.roundToInt()} s"
            text(line, 19f, if (sec == null) Tone.BAD else Tone.TEXT, false, 0)
        }
        val tips = mutableListOf<String>()
        if (reached < all) tips += "Nie wszystkie kroki zostały zaznaczone. Plan pomaga nie zgubić wątku – przejdź go do końca, nawet jednym zdaniem na krok."
        a.steps.zip(a.stepSec).filter { it.second < 3 }.forEach { tips += "„${shortStep(it.first)}” trwało bardzo krótko – dodaj jedno konkretne zdanie albo przykład." }
        if (reached >= 3) a.steps.zip(a.stepSec).maxByOrNull { it.second }?.takeIf { it.second / total > 0.55 }?.let {
            tips += "Najwięcej czasu zajęło „${shortStep(it.first)}”. Pilnuj proporcji – słuchacz czeka też na resztę."
        }
        if (tips.isEmpty()) tips += "Dobre proporcje – wypowiedź miała wyraźny początek, środek i koniec."
        text(tips.joinToString("\n\n"), 16f, Tone.TEXT, false, 6)
    }

    /** Odpowiedź ma co najmniej 8 słów (parafraza + pytanie to zwykle więcej niż jedno krótkie zdanie). */
    private fun m8(a: Analysis) = a.metrics.wordCount >= 8
}
