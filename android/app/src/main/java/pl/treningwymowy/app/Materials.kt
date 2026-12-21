package pl.treningwymowy.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Materiały dodatkowe importowane przez użytkownika (np. słowa i zdania z posiadanych książek).
 *
 * Aplikacja nie zawiera żadnych treści z książek – zna tylko format pliku („pakietu”, JSON, opis w docs/materialy.md).
 * Pakiet importuje się z pliku; kopia trafia do prywatnego katalogu aplikacji. Dla każdego pakietu można
 * włączyć lub wyłączyć poszczególne ćwiczenia, do których dokłada treści ([Target]).
 * Kod wspólny dla telefonu i komputera (tylko Kotlin + org.json + java.io).
 */
object Materials {

    const val FORMAT = "lepszamowa-materialy"
    const val VERSION = 1

    /** Ćwiczenia, do których pakiet może dołożyć treści (key = nazwa pola w pliku). */
    enum class Target(val key: String, val label: String) {
        WORD_SETS("wordSets", "Słowa i zdania – nowe zestawy"),
        LADDER("ladder", "Drabinka głoski"),
        TWISTERS("twisters", "Łamańce językowe"),
        READING("readingTexts", "Teksty do czytania (dłuższy tekst, zielona strefa, hałas)"),
        EMOTION("emotionSentences", "Emocje w głosie – zdania"),
        MELODIC("melodicPhrases", "Mowa śpiewana – krótkie zwroty"),
        SERIES("series", "Szeregi na oddechu"),
        HALF_BREATH("halfBreath", "Pół wdechu i zdanie"),
        SOFT_ONSET("softOnset", "Miękki początek głosu"),
        QUESTIONS("questions", "Mowa spontaniczna – pytania otwarte"),
        VOWEL_ROWS("vowelRows", "Samogłoski: staccato i legato – zestawy rzędów")
    }

    /** Dodatki do drabinki: do istniejącej głoski (sound = r, l, s, sz, si, kg, pb) albo nowa głoska (z title). */
    class LadderExtra(
        val sound: String,
        val title: String?, val letters: String?, val howTo: String?,
        val isolation: List<String>, val syllables: List<String>, val words: List<String>, val longWords: List<String>,
        val pairs: List<Pair<String, String>>, val phrases: List<String>, val sentences: List<String>,
        val texts: List<String>, val talk: List<String>
    )

    class Pack(
        val id: String, val title: String, val author: String, val note: String,
        val wordSets: List<WordSets.WordSet>,
        val ladder: List<LadderExtra>,
        val twisters: List<String>,
        val reading: List<Pair<String, String>>,
        val emotion: List<String>,
        val melodic: List<String>,
        val series: List<VoiceContent.Series>,
        val halfBreath: List<String>,
        val softOnset: List<List<String>>,
        val questions: List<String> = emptyList(),
        val vowelRows: List<VoiceContent.VowelRowSet> = emptyList()
    ) {
        /** Ile pozycji pakiet ma dla danego ćwiczenia. */
        fun count(t: Target): Int = when (t) {
            Target.WORD_SETS -> wordSets.sumOf { it.words.size + it.sentences.size }
            Target.LADDER -> ladder.sumOf {
                it.isolation.size + it.syllables.size + it.words.size + it.longWords.size + it.pairs.size +
                    it.phrases.size + it.sentences.size + it.texts.size + it.talk.size
            }
            Target.TWISTERS -> twisters.size
            Target.READING -> reading.size
            Target.EMOTION -> emotion.size
            Target.MELODIC -> melodic.size
            Target.SERIES -> series.size
            Target.HALF_BREATH -> halfBreath.size
            Target.SOFT_ONSET -> softOnset.size
            Target.QUESTIONS -> questions.size
            Target.VOWEL_ROWS -> vowelRows.sumOf { it.rows.size }
        }

        val targets: List<Target> get() = Target.values().filter { count(it) > 0 }

        /** Krótki opis zawartości, np. „3 zestawy, 25 łamańców”. */
        fun summary(): String = targets.joinToString(" · ") { t ->
            when (t) {
                Target.WORD_SETS -> "${wordSets.size} zest. słów"
                Target.LADDER -> "drabinka: ${ladder.joinToString(", ") { it.letters ?: it.sound }}"
                Target.TWISTERS -> "${twisters.size} łamańców"
                Target.READING -> "${reading.size} tekst."
                Target.EMOTION -> "${emotion.size} zdań (emocje)"
                Target.MELODIC -> "${melodic.size} zwrotów"
                Target.SERIES -> "${series.size} szereg."
                Target.HALF_BREATH -> "${halfBreath.size} zdań (pół wdechu)"
                Target.SOFT_ONSET -> "${softOnset.size} grup (miękki start)"
                Target.QUESTIONS -> "${questions.size} pytań"
                Target.VOWEL_ROWS -> "${vowelRows.size} zest. samogłosek"
            }
        }
    }

    // ------------------------------------------------------------------ odczyt pliku

    private fun JSONObject.strings(key: String): List<String> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optString(i, "").trim().takeIf { it.isNotEmpty() } }
    }

    private fun JSONObject.objects(key: String): List<JSONObject> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    /** Zestawy rzędów samogłosek: {"title", "how", "rows": ["a e y i o u", …]} – w rzędzie tylko samogłoski ustne. */
    private fun vowelRowSets(o: JSONObject, id: String): List<VoiceContent.VowelRowSet> =
        o.objects("vowelRows").mapIndexedNotNull { i, s ->
            val rows = s.strings("rows").map { r -> r.lowercase().filter { it in "aeiouy" }.map { it.toString() } }.filter { it.isNotEmpty() }
            if (rows.isEmpty()) null else VoiceContent.VowelRowSet("ext:$id:$i", "📚 " + s.optString("title").ifBlank { "Zestaw ${i + 1}" },
                s.optString("how").trim(), rows)
        }

    private fun slug(s: String) = s.lowercase()
        .map { c -> when (c) { 'ą' -> 'a'; 'ć' -> 'c'; 'ę' -> 'e'; 'ł' -> 'l'; 'ń' -> 'n'; 'ó' -> 'o'; 'ś' -> 's'; 'ź', 'ż' -> 'z'; else -> c } }
        .joinToString("").replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).ifEmpty { "pakiet" }

    /** Czyta pakiet z tekstu JSON. Błąd → IllegalArgumentException z opisem po polsku. */
    fun parse(text: String): Pack {
        val o = try { JSONObject(text.trim().removePrefix("﻿")) } catch (e: Exception) {
            throw IllegalArgumentException("To nie jest poprawny plik JSON (${e.message?.take(80)}).")
        }
        if (o.optString("format") != FORMAT)
            throw IllegalArgumentException("To nie jest pakiet materiałów Lepszej Mowy (brak „format”: „$FORMAT”).")
        if (o.optInt("version", 1) > VERSION)
            throw IllegalArgumentException("Pakiet jest w nowszej wersji formatu – zaktualizuj aplikację.")
        val title = o.optString("title").trim().ifEmpty { throw IllegalArgumentException("Pakiet nie ma tytułu („title”).") }
        val id = slug(o.optString("id").ifBlank { title })

        val sets = o.objects("wordSets").mapIndexedNotNull { i, s ->
            val words = s.strings("words")
            val sentences = s.strings("sentences")
            if (words.isEmpty() && sentences.isEmpty()) return@mapIndexedNotNull null
            WordSets.WordSet("ext:$id:${slug(s.optString("id").ifBlank { "z$i" })}",
                "📚 " + s.optString("title").ifBlank { "Zestaw ${i + 1}" },
                s.optString("hint").ifBlank { title }, words, sentences)
        }
        val ladder = o.objects("ladder").mapNotNull { l ->
            val sound = l.optString("sound").trim().lowercase()
            if (sound.isEmpty()) return@mapNotNull null
            val pairs = (l.optJSONArray("pairs") ?: JSONArray()).let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val p = a.optJSONArray(i) ?: return@mapNotNull null
                    val x = p.optString(0, "").trim(); val y = p.optString(1, "").trim()
                    if (x.isEmpty() || y.isEmpty()) null else x to y
                }
            }
            LadderExtra(sound, l.optString("title").ifBlank { null }, l.optString("letters").ifBlank { null },
                l.optString("howTo").ifBlank { null },
                l.strings("isolation"), l.strings("syllables"), l.strings("words"), l.strings("longWords"), pairs,
                l.strings("phrases"), l.strings("sentences"), l.strings("texts"), l.strings("talk"))
        }
        val reading = o.objects("readingTexts").mapNotNull { r ->
            val t = r.optString("text").trim()
            if (t.isEmpty()) null else "📚 " + r.optString("title").ifBlank { title } to t
        }
        val series = o.objects("series").mapIndexedNotNull { i, s ->
            val items = s.strings("items")
            if (items.size < 2) null else VoiceContent.Series("ext:$id:$i", "📚 " + s.optString("title").ifBlank { "Szereg ${i + 1}" }, items)
        }
        val soft = (o.optJSONArray("softOnset") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { i ->
                val g = a.optJSONArray(i) ?: return@mapNotNull null
                (0 until g.length()).mapNotNull { j -> g.optString(j, "").trim().takeIf { it.isNotEmpty() } }.takeIf { it.isNotEmpty() }
            }
        }
        val pack = Pack(id, title, o.optString("author").trim(), o.optString("note").trim(), sets, ladder,
            o.strings("twisters"), reading, o.strings("emotionSentences"), o.strings("melodicPhrases"), series,
            o.strings("halfBreath"), soft, o.strings("questions"), vowelRowSets(o, id))
        if (pack.targets.isEmpty()) throw IllegalArgumentException("Pakiet „$title” nie zawiera żadnych materiałów do ćwiczeń.")
        return pack
    }

    // ------------------------------------------------------------------ przechowywanie

    private var dir: File? = null
    @Volatile var packs: List<Pack> = emptyList()
        private set
    /** Błędy odczytu zapisanych pakietów (nazwa pliku → opis). */
    @Volatile var loadErrors: Map<String, String> = emptyMap()
        private set
    private val disabled = HashMap<String, MutableSet<String>>()     // id pakietu → wyłączone ćwiczenia (Target.key)

    /** Wczytuje zapisane pakiety z katalogu (raz przy starcie aplikacji). */
    @Synchronized
    fun init(directory: File) {
        dir = directory
        directory.mkdirs()
        reload()
    }

    @Synchronized
    private fun reload() {
        val d = dir ?: return
        val loaded = ArrayList<Pack>()
        val errors = LinkedHashMap<String, String>()
        d.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.name != SETTINGS }?.sortedBy { it.name }?.forEach { f ->
            try { loaded += parse(f.readText(Charsets.UTF_8)) } catch (e: Exception) { errors[f.name] = e.message ?: e.toString() }
        }
        packs = loaded
        loadErrors = errors
        disabled.clear()
        runCatching {
            val s = JSONObject(File(d, SETTINGS).readText(Charsets.UTF_8))
            for (k in s.keys()) {
                val a = s.optJSONArray(k) ?: continue
                disabled[k] = (0 until a.length()).map { a.optString(it) }.toMutableSet()
            }
        }
    }

    private const val SETTINGS = "ustawienia.json"

    @Synchronized
    private fun saveSettings() {
        val d = dir ?: return
        val o = JSONObject()
        for ((k, v) in disabled) if (v.isNotEmpty()) o.put(k, JSONArray(v.toList()))
        runCatching { File(d, SETTINGS).writeText(o.toString(2), Charsets.UTF_8) }
    }

    /** Importuje pakiet z tekstu pliku; pakiet o tym samym id jest zastępowany. Zwraca wczytany pakiet. */
    @Synchronized
    fun import(text: String): Pack {
        val p = parse(text)
        val d = dir ?: throw IllegalStateException("Magazyn materiałów nie jest gotowy.")
        File(d, "${p.id}.json").writeText(text.trim().removePrefix("﻿"), Charsets.UTF_8)
        reload()
        return packs.firstOrNull { it.id == p.id } ?: p
    }

    @Synchronized
    fun remove(id: String) {
        val d = dir ?: return
        File(d, "$id.json").delete()
        disabled.remove(id)
        saveSettings()
        reload()
    }

    fun isEnabled(id: String, t: Target) = disabled[id]?.contains(t.key) != true

    @Synchronized
    fun setEnabled(id: String, t: Target, on: Boolean) {
        val s = disabled.getOrPut(id) { HashSet() }
        if (on) s.remove(t.key) else s.add(t.key)
        saveSettings()
    }

    private fun active(t: Target) = packs.filter { isEnabled(it.id, t) }

    // ------------------------------------------------------------------ treści dla ćwiczeń

    fun wordSets(): List<WordSets.WordSet> = active(Target.WORD_SETS).flatMap { it.wordSets }
    fun twisters(): List<String> = active(Target.TWISTERS).flatMap { it.twisters }
    fun reading(): List<Pair<String, String>> = active(Target.READING).flatMap { it.reading }
    fun emotion(): List<String> = active(Target.EMOTION).flatMap { it.emotion }
    fun melodic(): List<String> = active(Target.MELODIC).flatMap { it.melodic }
    fun series(): List<VoiceContent.Series> = active(Target.SERIES).flatMap { it.series }
    fun halfBreath(): List<String> = active(Target.HALF_BREATH).flatMap { it.halfBreath }
    fun softOnset(): List<List<String>> = active(Target.SOFT_ONSET).flatMap { it.softOnset }
    fun ladder(): List<LadderExtra> = active(Target.LADDER).flatMap { it.ladder }
    fun questions(): List<String> = active(Target.QUESTIONS).flatMap { it.questions }
    fun vowelRows(): List<VoiceContent.VowelRowSet> = active(Target.VOWEL_ROWS).flatMap { it.vowelRows }
}
