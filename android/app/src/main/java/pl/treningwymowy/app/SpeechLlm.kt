package pl.treningwymowy.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import pl.treningwymowy.app.SpontaneousContent.Task

/**
 * Analiza składni i sensu wypowiedzi spontanicznej przez model językowy (LLM) – wspólne dla telefonu i komputera.
 *
 * Do modelu trafia tylko rozpoznany TEKST wypowiedzi i treść zadania (bez nagrania).
 * Obsługiwani dostawcy: Claude (Anthropic), Gemini (Google) oraz dowolny serwer zgodny z API OpenAI
 * (OpenAI, OpenRouter, Groq, a na komputerze także lokalne Ollama / LM Studio).
 * Klucz API zostaje tylko na urządzeniu użytkownika.
 */
object SpeechLlm {

    private const val PREFS = "llm"

    enum class Provider(val label: String, val defaultModel: String, val keyHint: String) {
        ANTHROPIC("Claude (Anthropic)", "claude-haiku-5-5", "klucz z console.anthropic.com"),
        GEMINI("Gemini (Google)", "gemini-3.5-flash-lite", "klucz z aistudio.google.com (jest darmowy limit)"),
        OPENAI("Zgodny z OpenAI (OpenAI, OpenRouter, Ollama, LM Studio…)", "gpt-4.1-mini",
            "klucz dostawcy; dla Ollama / LM Studio może być pusty")
    }

    const val DEFAULT_OPENAI_URL = "https://api.openai.com/v1"

    /** Zadania, w których mówi się swobodnie (pełnymi zdaniami) – tylko tu analiza składni i sensu ma sens. */
    val TASKS = setOf(
        Task.FREE, Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN, Task.QUESTION, Task.STORY3, Task.PICTURE, Task.RETELL,
        Task.STRUCTURE, Task.SELL, Task.BREVITY, Task.SUMMARY,
        Task.SPINE, Task.OPENING, Task.SENSES,
        Task.YES_AND, Task.SMALL_TALK, Task.OPEN_QUESTION, Task.CALM_REPLY,
        Task.HUMOR, Task.INTRODUCE, Task.RALLY, Task.PARAPHRASE, Task.I_MESSAGE, Task.BREATH,
        Task.NAME, Task.JOIN, Task.GOODBYE,
        Task.WORD_INJECT, Task.STORY_START, Task.MORAL, Task.SIMILAR, Task.FLOW, Task.EXPLAIN, Task.COMPLIMENT, Task.PRAISE
    )

    /** Najmniej słów, przy których analiza ma sens. */
    const val MIN_WORDS = 4

    // ------------------------------------------------------------ ustawienia

    class Config(val provider: Provider, val key: String, val model: String, val url: String, val on: Boolean) {
        val ready: Boolean get() = on && (key.isNotEmpty() || provider == Provider.OPENAI)
    }

    fun config(ctx: Context): Config {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val provider = runCatching { Provider.valueOf(p.getString("provider", Provider.GEMINI.name)!!) }.getOrDefault(Provider.GEMINI)
        return Config(
            provider,
            p.getString("key_${provider.name}", "")?.trim() ?: "",
            modelFor(ctx, provider),
            p.getString("url", "")?.trim().orEmpty().ifEmpty { DEFAULT_OPENAI_URL },
            p.getBoolean("on", false)
        )
    }

    /** Klucz i model zapamiętane dla danego dostawcy (żeby przełączanie dostawców ich nie kasowało). */
    fun keyFor(ctx: Context, provider: Provider): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("key_${provider.name}", "")?.trim() ?: ""

    fun modelFor(ctx: Context, provider: Provider): String =
        upgrade(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("model_${provider.name}", "")?.trim().orEmpty()
            .ifEmpty { provider.defaultModel }, provider)

    /** Dawne domyślne modele, które dostawca wycofał – zamieniane na obecny domyślny. */
    private val RETIRED = setOf("gemini-2.5-flash")

    private fun upgrade(model: String, provider: Provider) = if (model in RETIRED) provider.defaultModel else model

    fun save(ctx: Context, provider: Provider, key: String, model: String, url: String, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("provider", provider.name)
            .putString("key_${provider.name}", key.trim())
            .putString("model_${provider.name}", model.trim().ifEmpty { provider.defaultModel })
            .putString("url", url.trim().ifEmpty { DEFAULT_OPENAI_URL })
            .putBoolean("on", on)
            .apply()
    }

    fun enabled(ctx: Context) = config(ctx).ready

    fun applies(a: SpontaneousAnalyzer.Analysis) = a.task in TASKS && a.metrics.wordCount >= MIN_WORDS

    // ------------------------------------------------------------ wynik

    class Score(val score: Int?, val comment: String)
    class Fix(val original: String, val better: String, val why: String)

    class Feedback(
        val syntax: Score,
        val sense: Score,
        val task: Score,
        val fixes: List<Fix>,
        val strengths: List<String>,
        val tip: String,
        val example: String,
        val model: String
    )

    // ------------------------------------------------------------ polecenie dla modelu

    private val SYSTEM = """
        Jesteś życzliwym logopedą i nauczycielem języka polskiego. Oceniasz krótką wypowiedź ustną osoby,
        która ćwiczy mowę spontaniczną (np. w ramach terapii logopedycznej, po udarze, przy chorobach neurologicznych
        albo po prostu chce mówić jaśniej).

        Dostajesz automatyczną transkrypcję z rozpoznawania mowy. Pamiętaj:
        - transkrypcja NIE ma interpunkcji ani wielkich liter – nie oceniaj ich i sam wyznacz granice zdań;
        - rozpoznawanie mogło przekręcić pojedyncze słowa; „(…)” oznacza słowo nierozpoznane. Jeśli słowo wygląda
          na błąd rozpoznawania (podobnie brzmi do pasującego słowa), NIE traktuj go jako błędu mówiącego;
        - „yyy”, „eee”, „no”, „jakby” itp. to wtrącenia – ocenia je inna część aplikacji, tu je pomijaj;
        - to mowa, nie tekst pisany: luźniejszy szyk, powtórzenia i krótkie zdania są naturalne.

        Oceń w skali 1–5 (5 = bardzo dobrze):
        1. SKŁADNIA – czy zdania są poprawnie zbudowane: odmiana (przypadki, rodzaj, liczba), związki zgody i rządu,
           szyk, kompletność zdań (czy nie urywają się), nadużywanie „i… i… i…”.
        2. SENS – czy wypowiedź jest logiczna, spójna i zrozumiała dla słuchacza: czy myśli łączą się w całość,
           czy kolejność ma sens, czy nie ma sprzeczności ani „przeskoków”.
        3. ZADANIE – czy wypowiedź odpowiada na polecenie (temat, wymagane elementy).

        Pisz po polsku, prosto, ciepło i konkretnie – do osoby ćwiczącej (forma „Ty”). Komentarze krótkie (1–2 zdania).
        Najpierw zauważ, co wyszło dobrze. Nie wymyślaj błędów, jeśli ich nie ma.
        W „sentences” podaj najwyżej 3 fragmenty, które warto powiedzieć inaczej (dosłowny fragment transkrypcji →
        poprawiona wersja → krótko dlaczego). Jeśli nie ma czego poprawiać, zwróć pustą listę.
        W „example” podaj krótką (do 50 słów) przykładową wersję tej samej wypowiedzi – bliską temu, co powiedziała osoba,
        tylko poprawną i uporządkowaną.

        Odpowiedz WYŁĄCZNIE obiektem JSON (bez komentarzy i bez ```), dokładnie w tym formacie:
        {"syntax":{"score":1,"comment":""},"sense":{"score":1,"comment":""},"task":{"score":1,"comment":""},
         "sentences":[{"original":"","better":"","why":""}],"strengths":[""],"tip":"","example":""}
    """.trimIndent()

    /** Opis zadania dla modelu: polecenie i to, co osoba miała przed oczami / usłyszała. */
    fun taskContext(a: SpontaneousAnalyzer.Analysis): String = buildString {
        append("Zadanie: ${a.task.title}. Polecenie: ${a.task.instruction}\n")
        when (a.task) {
            Task.QUESTION -> append("Pytanie: ${a.question}\n")
            Task.STORY3 -> append("Słowa do użycia w historyjce: ${a.words3.joinToString(", ")}\n")
            Task.PICTURE -> append("Osoba opisuje zdjęcie, którego Ty nie widzisz – oceń tylko spójność i poprawność opisu, nie zgodność ze zdjęciem.\n")
            Task.RETELL, Task.SUMMARY -> a.story?.let {
                append("Tekst, który osoba usłyszała („${it.title}”):\n${it.text}\n")
                if (a.task == Task.SUMMARY) append("Osoba miała go streścić jednym zdaniem, zaczynając od „Krótko mówiąc…”.\n")
                else append("Osoba miała go opowiedzieć własnymi słowami – sprawdź też, czy sens się zgadza.\n")
            }
            Task.BREVITY -> append("Temat: ${a.header}. To ostatnia, najkrótsza runda – cel ok. " +
                "${SpontaneousContent.BREVITY_TARGETS.last()} słów, czyli samo sedno.\n")
            Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR -> {
                append("Sytuacja / temat: ${a.header}\n")
                if (a.planName.isNotEmpty()) append("Plan wypowiedzi: ${a.planName}\n")
                append("Kroki planu: ${a.steps.joinToString(" → ")}\n")
            }
            Task.YES_AND -> append("Pomysł rozmówcy: „${a.header}”\n")
            Task.INTRODUCE -> append("Rodzaj sytuacji: ${a.introKind}. Sytuacja: ${a.header}\n" +
                "Oceń, czy początek rozmowy pasuje do sytuacji (np. w sprawie do załatwienia – od razu konkret; przy przypomnieniu – skąd się znamy), " +
                "czy osoba się przedstawiła i czy zachęca rozmówcę do odpowiedzi.\n")
            Task.RALLY -> append("Rozmówca powiedział: „${a.header}”. Osoba miała: zareagować, dorzucić coś od siebie i odbić pytaniem.\n")
            Task.PARAPHRASE -> append("Rozmówca powiedział: „${a.header}”\nOsoba miała oddać SENS tej wypowiedzi własnymi słowami " +
                "(np. „Jeśli dobrze rozumiem…”) i zadać jedno pytanie pogłębiające. Sprawdź, czy parafraza wiernie oddaje sens i emocje rozmówcy.\n")
            Task.I_MESSAGE -> append("Sytuacja: ${a.header}\nOsoba miała spokojnie powiedzieć, co jej przeszkadza: fakty bez ocen, " +
                "jak się z tym czuje, o co konkretnie prosi – bez oskarżeń („zawsze”, „nigdy”).\n")
            Task.NAME -> append("Rozmówca przedstawił się: „${a.header}”. Osoba miała odpowiedzieć, używając imienia (${a.name}), nawiązać do tego, co usłyszała, i zadać pytanie.\n")
            Task.JOIN -> append("Sytuacja: ${a.header}\nOsoba dołącza do rozmowy grupy: komentarz lub pytanie do tematu, przedstawienie się, pytanie o zgodę na dołączenie. Oceń naturalność i uprzejmość.\n")
            Task.GOODBYE -> append("Sytuacja: ${a.header}\nOsoba kończy rozmowę: sygnał końca, wspólny temat na później, coś miłego, ustalenie kontaktu. Oceń, czy pożegnanie jest ciepłe i nie urywa rozmowy nagle.\n")
            Task.WORD_INJECT -> append("Temat: ${a.header}. W trakcie pojawiały się słowa do wplecenia: ${a.words3.joinToString(", ")}. Sprawdź, czy wplecione sensownie.\n")
            Task.STORY_START -> append("Pierwsze zdanie historii (podane przez aplikację): „${a.header}” – osoba opowiada dalej.\n")
            Task.MORAL -> append("Temat: ${a.header}. Plan: co się wydarzyło → co się zmieniło → wniosek dla słuchacza.\n")
            Task.SIMILAR -> append("Para: ${a.header}. Osoba szuka podobieństw między tymi rzeczami – oceń pomysłowość i sens podobieństw.\n")
            Task.OPEN_STYLE -> (a.pub ?: SpontaneousContent.Pub()).let { p -> val s = SpontaneousContent.OPEN_STYLES[p.kind]
                append("Ćwiczenie wystąpień publicznych: OTWARCIE wystąpienia na temat „${p.topic}” w stylu „${s.name}” (${s.how}).\n" +
                    "Oceń, czy styl otwarcia jest wyraźny, czy przyciąga uwagę od pierwszego zdania i czy nie ma pustego wstępu. W polu task oceń zgodność ze stylem.\n") }
            Task.CLOSE_STYLE -> (a.pub ?: SpontaneousContent.Pub()).let { p -> val s = SpontaneousContent.CLOSE_STYLES[p.kind]
                append("Ćwiczenie wystąpień publicznych: ZAKOŃCZENIE wystąpienia na temat „${p.topic}” w stylu „${s.name}” (${s.how}).\n" +
                    "Oceń, czy zakończenie jest mocne, zwięzłe i zgodne ze stylem. W polu task oceń zgodność ze stylem.\n") }
            Task.MAIN_MESSAGE -> append("Temat: „${a.pub?.topic ?: a.header}”. Osoba mówi o temacie, a na końcu podaje główny przekaz zdaniem „Krótko mówiąc…”.\n" +
                "Oceń w polu task, czy to końcowe zdanie trafnie i zwięźle oddaje sedno całej wypowiedzi.\n")
            Task.AUDIENCE_Q -> (a.pub ?: SpontaneousContent.Pub()).let { p -> val t = SpontaneousContent.AUDIENCE_TYPES[p.kind]
                append("Ćwiczenie odpowiadania na pytania z sali po wystąpieniu o „${p.topic}”. Pytanie: „${p.q}”. Rodzaj: ${t.name}.\n" +
                    "Dobra odpowiedź według zasad: ${t.tip}\nW polu task oceń, czy odpowiedź jest zgodna z tymi zasadami.\n") }
            Task.PLAIN -> (a.pub ?: SpontaneousContent.Pub()).let { p -> val j = SpontaneousContent.JARGON[p.kind]
                append("Zadanie: powiedzieć prostym językiem to samo co zdanie w żargonie: „${j.text}”. Przykład prostej wersji: „${j.plain}”.\n" +
                    "W polu task oceń, czy sens został zachowany i czy język jest prosty (krótkie słowa, bez urzędowych zwrotów).\n") }
            Task.FREE -> append((if (a.header.isBlank()) "Temat dowolny – osoba sama wybrała, o czym mówi.\n"
                else "Temat wybrany przez osobę: „${a.header}”.\n") +
                "To swobodna, dłuższa wypowiedź (free style). Oceń: czy trzyma się tematu, czy ma początek, rozwinięcie i zakończenie, " +
                "logikę i spójność, poprawność zdań, powtórzenia i dobór słów. Podaj konkretne przykłady z transkrypcji i jak je poprawić.\n")
            Task.FLOW -> append("Osoba mówi swobodnie o tym, co widzi i myśli tu i teraz – ćwiczy płynność, nie treść. Oceń głównie spójność zdań.\n")
            Task.EXPLAIN -> append("Polecenie: ${a.header} Osoba ma wyjaśnić to prosto, krok po kroku, komuś, kto robi to pierwszy raz. Oceń jasność i kolejność kroków.\n")
            Task.COMPLIMENT -> append("Ktoś powiedział komplement: „${a.header}”. Osoba ma podziękować, nie zbywać i pociągnąć rozmowę.\n")
            Task.PRAISE -> append("Sytuacja: ${a.header} Osoba ma pochwalić konkretnie: co ktoś zrobił i jaki to dało efekt.\n")
            Task.BREATH -> append("Pytanie: ${a.question}\nOcena tempa i pauz robi aplikacja – tu oceń tylko treść odpowiedzi.\n")
            Task.SMALL_TALK -> append("Rozmówca zagaduje: „${a.header}”\n")
            Task.OPEN_QUESTION -> append("Pytanie zamknięte do zamiany na otwarte: „${a.header}”\n")
            Task.OPENING, Task.SENSES -> append("Temat: ${a.header}\n")
            else -> if (a.header.isNotEmpty()) append("Treść zadania: ${a.header}\n")
        }
    }

    fun transcript(a: SpontaneousAnalyzer.Analysis): String =
        a.words.joinToString(" ") { it.text.replace("[unk]", "(…)") }.replace(Regex("\\s+"), " ").trim()

    private fun userPrompt(a: SpontaneousAnalyzer.Analysis): String =
        taskContext(a) + "\nTranskrypcja wypowiedzi (${a.metrics.wordCount} słów, " +
            "${a.metrics.durationSec.toInt()} s):\n\"${transcript(a)}\"\n\nOceń tę wypowiedź."

    // ------------------------------------------------------------ zapytanie

    /** Analiza wypowiedzi. Wywoływać w tle (sieć). */
    @Throws(IOException::class)
    fun analyze(cfg: Config, a: SpontaneousAnalyzer.Analysis): Feedback {
        val text = complete(cfg, SYSTEM, userPrompt(a), json = true, maxTokens = 1500)
        return parse(text, cfg.model)
    }

    /** Krótka próba połączenia (przycisk „Sprawdź” w ustawieniach). Zwraca odpowiedź modelu. */
    @Throws(IOException::class)
    fun test(cfg: Config): String =
        complete(cfg, "Odpowiadasz bardzo krótko po polsku.", "Napisz jedno słowo: działa", json = false, maxTokens = 200).trim()

    private fun complete(cfg: Config, system: String, user: String, json: Boolean, maxTokens: Int): String =
        when (cfg.provider) {
            Provider.ANTHROPIC -> {
                // Nowsze modele (np. Haiku 5.5) domyślnie „myślą” – myślenie wlicza się do max_tokens.
                // Dlatego: duży limit, niski wysiłek i wymuszony schemat JSON; starsze modele bez tych opcji – zwykłe zapytanie.
                fun body(modern: Boolean) = JSONObject()
                    .put("model", cfg.model)
                    .put("max_tokens", if (modern) maxOf(maxTokens * 4, 8000) else maxOf(maxTokens, if (json) 3000 else 200))
                    .put("system", system)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", user)))
                    .apply {
                        if (modern) put("output_config", JSONObject().put("effort", "low").apply {
                            if (json) put("format", JSONObject().put("type", "json_schema").put("schema", SCHEMA))
                        })
                    }
                val headers = mapOf("x-api-key" to cfg.key, "anthropic-version" to "2023-06-01")
                val r = JSONObject(try {
                    post("https://api.anthropic.com/v1/messages", body(true).toString(), headers)
                } catch (e: BadRequest) {
                    post("https://api.anthropic.com/v1/messages", body(false).toString(), headers)
                })
                val parts = r.optJSONArray("content") ?: throw IOException("Pusta odpowiedź modelu.")
                val text = (0 until parts.length()).map { parts.getJSONObject(it) }
                    .filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
                when (r.optString("stop_reason")) {
                    "refusal" -> throw IOException("Model odmówił oceny tej wypowiedzi.")
                    "max_tokens" -> if (json && text.lastIndexOf('}') < 0)
                        throw IOException("Odpowiedź modelu została ucięta (za mały limit) – spróbuj jeszcze raz.")
                }
                text
            }
            Provider.GEMINI -> {
                val gen = JSONObject().put("temperature", 0.3).put("maxOutputTokens", maxOf(maxTokens * 4, 4096))
                if (json) gen.put("responseMimeType", "application/json")
                val body = JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                    .put("contents", JSONArray().put(JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", user)))))
                    .put("generationConfig", gen)
                val url = "https://generativelanguage.googleapis.com/v1beta/models/" +
                    URLEncoder.encode(cfg.model, "UTF-8") + ":generateContent"
                val r = JSONObject(post(url, body.toString(), mapOf("x-goog-api-key" to cfg.key)))
                val parts = r.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    ?: throw IOException("Model nie zwrócił odpowiedzi (może zablokował treść).")
                (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
            }
            Provider.OPENAI -> {
                val body = JSONObject()
                    .put("model", cfg.model)
                    .put("temperature", 0.3)
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", system))
                        .put(JSONObject().put("role", "user").put("content", user)))
                val headers = if (cfg.key.isNotEmpty()) mapOf("Authorization" to "Bearer ${cfg.key}") else emptyMap()
                val r = JSONObject(post(cfg.url.trimEnd('/') + "/chat/completions", body.toString(), headers))
                r.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                    ?: throw IOException("Pusta odpowiedź modelu.")
            }
        }

    /** Kod 400 – np. model nie obsługuje output_config; wtedy ponawiamy zwykłym zapytaniem. */
    private class BadRequest(msg: String) : IOException(msg)

    /** Schemat odpowiedzi (wymuszany przez API Anthropic – zawsze poprawny JSON). */
    private val SCHEMA: JSONObject by lazy {
        fun str() = JSONObject().put("type", "string")
        fun obj(props: Map<String, JSONObject>) = JSONObject().put("type", "object")
            .put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } })
            .put("required", JSONArray(props.keys.toList()))
            .put("additionalProperties", false)
        val score = obj(mapOf("score" to JSONObject().put("type", "integer"), "comment" to str()))
        obj(linkedMapOf(
            "syntax" to score, "sense" to score, "task" to score,
            "sentences" to JSONObject().put("type", "array")
                .put("items", obj(linkedMapOf("original" to str(), "better" to str(), "why" to str()))),
            "strengths" to JSONObject().put("type", "array").put("items", str()),
            "tip" to str(), "example" to str()))
    }

    private fun post(url: String, body: String, headers: Map<String, String>): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 90_000
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        for ((k, v) in headers) c.setRequestProperty(k, v)
        try {
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            if (code !in 200..299) {
                val err = runCatching { c.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                val apiMsg = runCatching {
                    val o = JSONObject(err)
                    o.optJSONObject("error")?.optString("message") ?: o.optString("message")
                }.getOrNull().orEmpty().take(200)
                val msg = (when (code) {
                    400 -> "Błędne zapytanie (sprawdź nazwę modelu)."
                    401, 403 -> "Nieprawidłowy klucz API albo brak dostępu do modelu."
                    404 -> "Nie znaleziono modelu lub adresu – sprawdź nazwę modelu i adres serwera."
                    429 -> "Przekroczony limit zapytań – spróbuj za chwilę."
                    in 500..599 -> "Serwer modelu ma chwilowe problemy (kod $code)."
                    else -> "Serwer odpowiedział kodem $code."
                } + if (apiMsg.isNotEmpty()) " ($apiMsg)" else "")
                throw if (code == 400) BadRequest(msg) else IOException(msg)
            }
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: java.net.UnknownHostException) {
            throw IOException("Brak internetu albo błędny adres serwera.")
        } catch (e: java.net.ConnectException) {
            throw IOException("Nie można połączyć się z serwerem modelu – sprawdź adres i czy serwer działa.")
        } catch (e: java.net.SocketTimeoutException) {
            throw IOException("Model nie odpowiedział na czas – spróbuj ponownie.")
        } catch (e: IOException) {
            if (e.message?.contains("Cleartext", ignoreCase = true) == true)
                throw IOException("Telefon łączy się tylko przez https:// – podaj adres zaczynający się od https.")
            throw e
        } finally {
            c.disconnect()
        }
    }

    // ------------------------------------------------------------ odczyt JSON

    /** Odczyt odpowiedzi – odporny na ```json, tekst przed/po obiekcie i brakujące pola. */
    fun parse(text: String, model: String): Feedback {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        fun bad() = IOException("Model nie zwrócił oceny w oczekiwanym formacie" +
            (text.trim().take(120).let { if (it.isEmpty()) " (pusta odpowiedź)." else ": „$it…”" }))
        if (start < 0 || end <= start) throw bad()
        val o = try { JSONObject(text.substring(start, end + 1)) } catch (e: Exception) { throw bad() }
        fun score(key: String): Score {
            val s = o.optJSONObject(key) ?: return Score(null, "")
            val v = s.optDouble("score", Double.NaN)
            return Score(if (v.isNaN()) null else v.toInt().coerceIn(1, 5), s.optString("comment").trim())
        }
        fun strings(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
        }
        val fixes = o.optJSONArray("sentences")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
                Fix(it.optString("original").trim(), it.optString("better").trim(), it.optString("why").trim())
            }.filter { it.better.isNotEmpty() && it.better != it.original }.take(3)
        } ?: emptyList()
        return Feedback(score("syntax"), score("sense"), score("task"), fixes,
            strings("strengths").take(3), o.optString("tip").trim(), o.optString("example").trim(), model)
    }

    // ------------------------------------------------------------ ekran wyników

    private fun tone(s: Int?) = when {
        s == null -> Tone.SECONDARY
        s >= 4 -> Tone.GOOD
        s == 3 -> Tone.WARN
        else -> Tone.BAD
    }

    private fun value(s: Int?) = s?.let { "$it/5" } ?: "—"

    /** Nagłówek sekcji (wspólny dla „trwa analiza”, wyniku i błędu). */
    const val TITLE = "🤖 Składnia i sens (ocena AI)"

    fun waitingItems(): List<SpontaneousAnalyzer.Item> = listOf(
        SpontaneousAnalyzer.Item.Line(TITLE, 18f, Tone.TEXT, true, 16),
        SpontaneousAnalyzer.Item.Line("⏳ Model językowy analizuje budowę zdań i sens wypowiedzi…", 16f, Tone.SECONDARY, false, 0)
    )

    fun errorItems(msg: String): List<SpontaneousAnalyzer.Item> = listOf(
        SpontaneousAnalyzer.Item.Line(TITLE, 18f, Tone.TEXT, true, 16),
        SpontaneousAnalyzer.Item.Line("➖ Nie udało się uzyskać oceny: $msg", 16f, Tone.WARN, false, 0),
        SpontaneousAnalyzer.Item.Line("Pozostałe wyniki są zapisane. Ustawienia AI znajdziesz w menu mowy spontanicznej.",
            14f, Tone.SECONDARY, false, 0)
    )

    fun items(f: Feedback): List<SpontaneousAnalyzer.Item> {
        val out = ArrayList<SpontaneousAnalyzer.Item>()
        fun text(t: String, size: Float, tone: Tone = Tone.TEXT, bold: Boolean = false, top: Int = 0) {
            out += SpontaneousAnalyzer.Item.Line(t, size, tone, bold, top)
        }
        fun card(label: String, s: Score, fallback: String) {
            out += SpontaneousAnalyzer.Item.Card(label, value(s.score), s.comment.ifEmpty { fallback }, tone(s.score))
        }
        text(TITLE, 18f, bold = true, top = 16)
        if (f.strengths.isNotEmpty()) text(f.strengths.joinToString("\n") { "✅ $it" }, 17f, Tone.GOOD, top = 2)
        card("Składnia", f.syntax, "Budowa zdań, odmiana, szyk.")
        card("Sens i spójność", f.sense, "Czy wypowiedź jest logiczna i zrozumiała.")
        card("Zgodność z zadaniem", f.task, "Czy wypowiedź odpowiada na polecenie.")
        if (f.fixes.isNotEmpty()) {
            text("Można powiedzieć lepiej:", 17f, bold = true, top = 12)
            for (fx in f.fixes) {
                if (fx.original.isNotEmpty()) text("„${fx.original}”", 16f, Tone.SECONDARY, top = 6)
                text("➜ „${fx.better}”", 17f, Tone.GOOD)
                if (fx.why.isNotEmpty()) text(fx.why, 15f, Tone.TEXT)
            }
        }
        if (f.tip.isNotEmpty()) text("💡 ${f.tip}", 17f, Tone.ACCENT, top = 10)
        if (f.example.isNotEmpty()) {
            text("Przykładowa wersja:", 16f, bold = true, top = 10)
            text("„${f.example}”", 16f, Tone.TEXT)
        }
        text("Ocenę przygotował model językowy (${f.model}) na podstawie rozpoznanego tekstu. " +
            "Rozpoznawanie mowy mogło przekręcić niektóre słowa, a AI też może się mylić – traktuj to jako podpowiedź.",
            13f, Tone.SECONDARY, top = 8)
        return out
    }

    /** Miary do historii („Postępy”). */
    fun historyValues(f: Feedback): Map<String, Double?> = mapOf(
        "syntax" to f.syntax.score?.toDouble(),
        "sense" to f.sense.score?.toDouble(),
        "onTopic" to f.task.score?.toDouble()
    )
}
