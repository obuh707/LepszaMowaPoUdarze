package pl.treningwymowy.app

import pl.treningwymowy.app.SpontaneousHistory.Metric

/** Wszystkie rodzaje ćwiczeń zapisywane w historii – z miarami do wykresów postępów. */
object ExerciseRegistry {

    class Info(val key: String, val title: String, val icon: String, val metrics: List<Metric>)

    private val SPEECH = SpontaneousHistory.METRICS.filter { it.key != "score" }

    /** Wszystkie ćwiczenia + wpisy drabinki głoski (także głosek z zaimportowanych pakietów). */
    val ALL: List<Info> get() = BASE + STROKE + LadderContent.SOUNDS.flatMap { snd ->
        // drabinka głoski: osobny wpis dla każdej głoski i poziomu (na liście tylko te z wynikami)
        LadderContent.Level.values().map { lv ->
            Info(LadderContent.historyKey(snd, lv), "Drabinka ${snd.sounds} – ${lv.title.lowercase()}", "🪜",
                listOf(Metric("passed", "Zaliczone", "%", true)))
        }
    }

    private val BASE: List<Info> = listOf(
        Info("WORDS", "Słowa", "🔤", listOf(
            Metric("firstTry", "Za 1. razem", "%", true), Metric("passed", "Zaliczone", "%", true))),
        Info("SENTENCES", "Zdania", "📝", listOf(
            Metric("firstTry", "Za 1. razem", "%", true), Metric("passed", "Zaliczone", "%", true))),
        Info("TWISTERS", "Łamańce językowe", "👅", listOf(
            Metric("firstTry", "Za 1. razem", "%", true), Metric("passed", "Zaliczone", "%", true))),
        Info("STRESS", "Akcent w zdaniu", "❗", listOf(
            Metric("firstTry", "Za 1. razem", "%", true), Metric("passed", "Zaliczone", "%", true))),
    ) + SpontaneousContent.Task.values().map { t ->
        Info(t.name, t.title, t.icon, listOf(Metric("score", scoreLabel(t), "", true)) + SPEECH)
    } + listOf(
        Info("VOWEL", "Długie „aaaa”", "🅰", listOf(
            Metric("duration", "Czas", "s", true), Metric("loudness", "Głośność", "dB", true),
            Metric("loudnessSd", "Wahania głośności", "dB", false), Metric("drop", "Słabnięcie", "dB", false),
            Metric("pitchSd", "Wahania tonu", "półt.", false), Metric("tremorF0", "Drżenie tonu", "%", false),
            Metric("tremorAmp", "Drżenie głośności", "%", false))),
        Info(CheckupActivity.KEY, "Test tygodniowy", "📋", CheckupActivity.METRICS.map { Metric(it.key, it.label, it.unit, it.higher) }),
        Info("TREMOR", "Drżenie głosu", "〰", listOf(
            Metric("tremorF0", "Drżenie tonu", "%", false), Metric("tremorAmp", "Drżenie głośności", "%", false),
            Metric("tremorHz", "Rytm drżenia", "Hz", null), Metric("jitter", "Jitter", "%", false),
            Metric("shimmer", "Shimmer", "%", false), Metric("pitch", "Wysokość głosu", "Hz", null))),
        Info("FATIGUE", "Test zmęczenia głosu", "🔋", listOf(
            Metric("drop", "Spadek głośności", "dB", false), Metric("pitchChange", "Zmiana wysokości", "półt.", null),
            Metric("count", "Doliczono do", "", true))),
        Info("NOISE", "Mówienie w hałasie", "🔊", listOf(
            Metric("inZone", "W strefie", "%", true), Metric("snr", "Przewaga nad szumem", "dB", true),
            Metric("loudness", "Głośność", "dB", true))),
        Info("WALK", "Mówienie w ruchu", "🚶", listOf(
            Metric("loudDiff", "Zmiana głośności w ruchu", "dB", true), Metric("rateDiff", "Zmiana tempa w ruchu", "%", null),
            Metric("clarityWalk", "Wyraźność w ruchu", "%", true))),
        Info("MELODIC", "Mowa śpiewana", "🎶", listOf(
            Metric("match", "Zgodność melodii", "%", true), Metric("step", "Różnica dźwięków", "półt.", true))),
        Info("PACING", "Tablica tempa", "🟦", listOf(
            Metric("accuracy", "Wyraźne słowa", "%", true), Metric("tapCv", "Nierówność tempa", "%", false),
            Metric("rate", "Tempo", "syl/s", null))),
        Info("COUNT", "Liczenie na oddechu", "🔢", listOf(
            Metric("count", "Doliczono do", "", true), Metric("fade", "Słabnięcie głosu", "dB", false),
            Metric("loudness", "Głośność", "dB", true))),
        Info("ZONE", "Zielona strefa", "🟩", listOf(
            Metric("inZone", "W strefie", "%", true), Metric("below", "Za cicho", "%", false),
            Metric("loudness", "Głośność", "dB", true))),
        Info("GLIDE", "Zjeżdżalnia tonu", "🎢", listOf(Metric("range", "Rozpiętość", "półtony", true))),
        Info("INTONATION", "Pytanie/stwierdzenie", "❓", listOf(
            Metric("correct", "Trafność", "%", true), Metric("change", "Zmiana tonu na końcu", "półt.", null))),
        Info("DDK", "Pa-ta-ka", "🥁", listOf(
            Metric("rate", "Sylaby na sekundę", "syl/s", true), Metric("regularity", "Nierówność", "%", false),
            Metric("drop", "Słabnięcie", "dB", false))),
        Info("RHYTHM", "Mówienie w rytm", "🎼", listOf(
            Metric("deviation", "Odchylenie od rytmu", "%", false), Metric("accuracy", "Wyraźne słowa", "%", true),
            Metric("fadeChange", "Zmiana tempa bez rytmu", "%", null), Metric("freeRate", "Tempo bez rytmu", "syl/s", null))),
        Info("SCENE", "Scenki", "🎭", SPEECH),
        Info("BREATH_WORDS", "Słowa na jednym oddechu", "🌬", listOf(
            Metric("count", "Liczba słów", "", true), Metric("duration", "Czas wydechu", "s", true))),
        Info("EXHALE", "Długi wydech", "🕯", listOf(
            Metric("duration", "Czas", "s", true), Metric("loudnessSd", "Nierówność", "dB", false),
            Metric("drop", "Słabnięcie", "dB", false))),
        Info("PUFFS", "Migający płomień", "🔥", listOf(
            Metric("puffs", "Liczba wydechów", "", true), Metric("rate", "Na sekundę", "", true))),
        Info("RELAX", "Rozluźnienie", "🧘", listOf(Metric("minutes", "Czas", "min", true))),
        Info("LOGOTOMY", "Sylaby (logotomy)", "🔡", listOf(
            Metric("match", "Zgodność liczby sylab", "%", true), Metric("regularity", "Nierówność rytmu", "%", false),
            Metric("drop", "Słabnięcie", "dB", false))),
        Info("SINGSONG", "Liczenie śpiewnie", "🎵", listOf(
            Metric("after", "Melodia po śpiewaniu", "półt.", true), Metric("gain", "Zysk melodii", "półt.", true),
            Metric("sing", "Melodia śpiewnie", "półt.", true))),
        Info("MEANING", "Słowo brzmi jak znaczenie", "🔉", listOf(Metric("match", "Trafione", "%", true))),
        Info("GROWING", "Rosnące zdanie", "🪜", listOf(Metric("parts", "Kawałki na oddechu", "", true), Metric("words", "Słowa", "", true))),
        Info("LOUD_STEPS", "Schody głośności", "📶", listOf(Metric("range", "Rozpiętość", "dB", true), Metric("steps", "Wyraźne stopnie", "", true))),
        Info("STACCATO", "Samogłoski: staccato i legato", "🔘", listOf(Metric("ok", "Udane", "%", true), Metric("legato", "Legato", "s", true), Metric("rate", "Tempo osobno", "na s", null))),
        Info("PITCH_STEPS", "Schody tonu", "🪜", listOf(Metric("dir", "Trafione stopnie", "%", true), Metric("spread", "Nierówność stopni", "półt.", false))),
        Info("TEMPO_CHANGE", "Przyspiesz i zwolnij", "⏩", listOf(Metric("ratio", "Zmiana tempa", "×", true))),
        Info("EMOTION", "Jedno zdanie – różne emocje", "🎭", listOf(
            Metric("pitchSpread", "Różnica tonu", "półt.", true), Metric("loudSpread", "Różnica głośności", "dB", true),
            Metric("range", "Melodia", "półt.", true))),
        Info("LONG_READ", "Dłuższy tekst", "📄", listOf(
            Metric("accuracy", "Poprawne słowa", "%", true), Metric("atMarks", "Pauzy przy „/”", "%", true),
            Metric("groupLen", "Słów na oddech", "", null), Metric("inZone", "W zielonej strefie", "%", true)) + SPEECH),
        Info("SERIES", "Szeregi na oddechu", "📅", listOf(
            Metric("count", "Słów szeregu", "", true), Metric("breaths", "Dobrane oddechy", "", false),
            Metric("fade", "Słabnięcie głosu", "dB", false), Metric("loudness", "Głośność", "dB", true))),
        Info("HALF_BREATH", "Pół wdechu i zdanie", "🫁", listOf(
            Metric("ok", "Udane", "%", true), Metric("length", "Długość zdania (poziom)", "", true),
            Metric("fade", "Słabnięcie głosu", "dB", false), Metric("accuracy", "Wyraźność", "%", true))),
        Info("PUSH", "Głos z oparciem (pchanie)", "🤲", listOf(
            Metric("carry", "Zysk bez pchania", "dB", true), Metric("gain", "Zysk z pchaniem", "dB", true),
            Metric("loudness", "Głośność", "dB", true))),
        Info("VOWEL_SQUARE", "Kwadrat samogłoskowy", "🔲", listOf(Metric("ok", "Udane", "%", true), Metric("duration", "Legato", "s", true))),
        Info("NAME_VOWELS", "Przedstaw się samogłoskami", "🪪", listOf(Metric("ok", "Udane", "%", true))),
        Info("CONCENTRATION", "Samogłoski na koncentrację", "🎯", listOf(Metric("answered", "Odpowiedzi", "%", true))),
        Info("EMO_VOWEL", "Zgadnij emocję – samogłoska", "😮", listOf(Metric("hit", "Trafione", "%", true))),
        Info("SOFT_ONSET", "Miękki początek głosu", "🪶", listOf(
            Metric("soft", "Miękkie starty", "%", true), Metric("hard", "Twarde starty", "", false)))
    )

    /** Ćwiczenia modułu „Po udarze” ([StrokeActivity]). */
    private val STROKE: List<Info> = listOf(
        Info(StrokeContent.K_NAMING, "Po udarze: nazywanie", "🖼", listOf(
            Metric("noCue", "Bez podpowiedzi", "%", true), Metric("passed", "Nazwane (z podpowiedzią)", "%", true),
            Metric("cue", "Średni poziom podpowiedzi", "", false), Metric("sem", "Błędy znaczeniowe", "", false),
            Metric("phon", "Błędy brzmieniowe", "", false))),
        Info(StrokeContent.K_SFA, "Po udarze: cechy znaczenia", "🧩", listOf(
            Metric("named", "Nazwane", "%", true), Metric("features", "Opisane cechy", "z 5", true))),
        Info(StrokeContent.K_PCA, "Po udarze: cechy brzmienia", "🔤", listOf(
            Metric("features", "Trafione cechy", "%", true), Metric("named", "Nazwane", "%", true))),
        Info(StrokeContent.K_VNEST, "Po udarze: sieć czasownika", "🔗", listOf(
            Metric("answers", "Pomysły", "", true), Metric("sentences", "Zdania dobrze", "%", true))),
        Info(StrokeContent.K_RET, "Po udarze: rozbudowuj zdanie", "➕", listOf(
            Metric("wordsStart", "Słowa na początku", "", true), Metric("wordsEnd", "Słowa na końcu", "", true),
            Metric("full", "Pełne zdanie samodzielnie", "%", true))),
        Info(StrokeContent.K_INFLECT, "Po udarze: odmiana", "🔄", listOf(
            Metric("correct", "Poprawnie", "%", true), Metric("wrongForm", "Inna forma słowa", "", false))),
        Info(StrokeContent.K_DRILL, "Po udarze: drille", "🥁", listOf(
            Metric("passed", "Wyraźne słowa", "%", true), Metric("time", "Czas zestawu", "s", false))),
        Info(StrokeContent.K_IMITATE, "Po udarze: patrz, słuchaj, mów", "👀", listOf(
            Metric("echo", "Po lektorze", "%", true), Metric("alone", "Samodzielnie", "%", true))),
        Info(StrokeContent.K_MIT, "Po udarze: terapia melodyczna", "🎶", listOf(
            Metric("alone", "Samodzielnie", "%", true), Metric("answer", "Odpowiedź na pytanie", "%", true))),
        Info(StrokeContent.K_AUTO, "Po udarze: mowa automatyczna", "🔁", listOf(Metric("passed", "Zgodność", "%", true))),
        Info(StrokeContent.K_SCRIPT, "Po udarze: skrypty", "📜", listOf(
            Metric("score", "Zgodność", "%", true), Metric("stage", "Etap", "z 5", true))),
        Info(StrokeContent.K_COMPREHEND, "Po udarze: rozumienie", "👂", listOf(
            Metric("correct", "Poprawnie", "%", true), Metric("level", "Poziom", "", true))),
        Info(StrokeContent.K_READ, "Po udarze: czytanie", "📖", listOf(
            Metric("correct", "Poprawnie", "%", true), Metric("level", "Poziom", "", true))),
        Info(StrokeContent.K_WRITE, "Po udarze: pisanie", "✏️", listOf(
            Metric("correct", "Poprawnie", "%", true), Metric("level", "Poziom", "", true)))
    ) + StrokeContent.ClearLevel.values().map { lv ->
        Info(StrokeContent.clearKey(lv), "Wyraźna mowa – ${lv.title.lowercase()}", lv.icon, listOf(
            Metric("passed", "Zaliczone", "%", true), Metric("firstTry", "Za 1. razem", "%", true)))
    }

    fun get(key: String) = ALL.firstOrNull { it.key == key }

    fun scoreLabel(t: SpontaneousContent.Task) = when (t) {
        SpontaneousContent.Task.STORY3, SpontaneousContent.Task.RETELL -> "Słowa kluczowe %"
        SpontaneousContent.Task.CATEGORY -> "Liczba słów"
        SpontaneousContent.Task.PICTURE -> "Różne słowa"
        SpontaneousContent.Task.QUESTION -> "Długość (słowa)"
        SpontaneousContent.Task.FREE -> "Płynność %"
        SpontaneousContent.Task.OPEN_STYLE -> "Otwarcie %"
        SpontaneousContent.Task.CLOSE_STYLE -> "Zakończenie %"
        SpontaneousContent.Task.MAIN_MESSAGE -> "Główny przekaz %"
        SpontaneousContent.Task.AUDIENCE_Q -> "Odpowiedź %"
        SpontaneousContent.Task.PLAIN -> "Prosty język %"
        SpontaneousContent.Task.STRUCTURE, SpontaneousContent.Task.SELL, SpontaneousContent.Task.SPINE -> "Kroki planu %"
        SpontaneousContent.Task.BREVITY -> "Trafność długości %"
        SpontaneousContent.Task.YES_AND -> "„Tak, i…” %"
        SpontaneousContent.Task.SUMMARY -> "Najważniejsze informacje %"
        SpontaneousContent.Task.WRONG_NAME -> "Nazwane przedmioty"
        SpontaneousContent.Task.CALM_REPLY -> "Spokojna odpowiedź %"
        SpontaneousContent.Task.HUMOR -> "Kroki planu %"
        SpontaneousContent.Task.OPENING -> "Mocny początek %"
        SpontaneousContent.Task.SENSES -> "Zmysły %"
        SpontaneousContent.Task.SMALL_TALK -> "Pogawędka %"
        SpontaneousContent.Task.OPEN_QUESTION -> "Pytanie otwarte %"
        SpontaneousContent.Task.PUNCHLINE -> "Pauza i puenta %"
        SpontaneousContent.Task.LETTER -> "Słowa na literę"
        SpontaneousContent.Task.SPAN -> "Najdłuższe zdanie (słowa)"
        SpontaneousContent.Task.AUTOMATIC -> "Poprawnie %"
        SpontaneousContent.Task.INTRODUCE -> "Przedstawienie się %"
        SpontaneousContent.Task.RALLY -> "Odbita piłeczka %"
        SpontaneousContent.Task.PARAPHRASE -> "Parafraza i pytanie %"
        SpontaneousContent.Task.I_MESSAGE -> "Spokojna prośba %"
        SpontaneousContent.Task.BREATH -> "Oddech przed odpowiedzią %"
        SpontaneousContent.Task.WORD_INJECT -> "Wplecione słowa %"
        SpontaneousContent.Task.NAME -> "Imię i pytanie %"
        SpontaneousContent.Task.JOIN -> "Dołączenie %"
        SpontaneousContent.Task.GOODBYE -> "Pożegnanie %"
        SpontaneousContent.Task.STORY_START -> "Długość (słowa)"
        SpontaneousContent.Task.MORAL -> "Kroki planu %"
        SpontaneousContent.Task.SIMILAR -> "Podobieństwa %"
        SpontaneousContent.Task.FLOW -> "Płynność %"
        SpontaneousContent.Task.EXPLAIN -> "Jasne wyjaśnienie %"
        SpontaneousContent.Task.COMPLIMENT -> "Przyjęty komplement %"
        SpontaneousContent.Task.PRAISE -> "Konkretna pochwała %"
    }

    /** Miary mowy spontanicznej jako mapa – do zapisu ćwiczeń, które je liczą (scenki, czytanie). */
    fun speechValues(m: SpeechMetrics.Result): Map<String, Double?> = VoiceExerciseAnalyzer.speechValues(m)
}
