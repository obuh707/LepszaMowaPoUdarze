package pl.treningwymowy.app

/** Treści ćwiczeń głosu i artykulacji. */
object VoiceContent {

    /** Sekcje menu ćwiczeń głosu (w kolejności). */
    val SECTIONS = linkedMapOf(
        "breath" to "Oddech",
        "voice" to "Głos i głośność",
        "melody" to "Melodia, rytm i tempo",
        "art" to "Artykulacja",
        "life" to "Mowa w prawdziwych warunkach",
        "measure" to "Pomiary"
    )

    enum class Exercise(val title: String, val icon: String, val instruction: String, val section: String) {
        EXHALE("Długi wydech – świeca", "🕯",
            "Trzymaj telefon ok. 20 cm od ust. Weź szybki wdech nosem i wydychaj na wybranej głosce (np. „ffff”, „ssss”) jak najdłużej i jak najrówniej – pasek ma się nie chwiać. Głoski z głosem (w, z, ż, m) ćwiczą też rezonans – poczuj drgania.", "breath"),
        PUFFS("Migający płomień", "🔥",
            "Dmuchaj krótkimi wydechami na wybranej głosce („f! f! fff! f!”) – raz krótko, raz dłużej, jakbyś poruszał płomieniem świecy. Przez 10 sekund. Brzuch pracuje przy każdym wydechu.", "breath"),
        BREATH_WORDS("Ile słów na jednym oddechu", "🌬",
            "Weź głęboki wdech i czytaj słowa po kolei na jednym wydechu, bez dobierania powietrza. Gdy zabraknie tchu – po prostu przestań.", "breath"),
        GROWING("Rosnące zdanie", "🪜",
            "Zdanie rośnie o kolejne kawałki. Weź wdech i czytaj na jednym oddechu jak najdalej – nie dobieraj powietrza w środku. Gdy zabraknie tchu, po prostu przestań. Liczy się, ile kawałków zmieścisz i czy ostatnie słowa są nadal wyraźne.", "breath"),
        COUNT("Liczenie na jednym oddechu", "🔢",
            "Weź oddech i licz na głos „jeden, dwa, trzy…” na jednym wydechu – głośno do samego końca.", "breath"),
        SERIES("Szeregi na oddechu", "📅",
            "Wyrecytuj cały szereg (np. dni tygodnia) spokojnie i głośno do samego końca. Wdech bierz przed startem; jeśli zabraknie powietrza – dobierz go w miejscu „/”. Ostatnie słowo ma być tak samo mocne jak pierwsze.", "breath"),
        HALF_BREATH("Pół wdechu i zdanie", "🫁",
            "Najpierw pełny wdech, chwila zatrzymania i spokojny wydech – aplikacja poprowadzi. Potem weź tylko PÓŁ wdechu (jak do zwykłej rozmowy) i powiedz zdanie. Do mówienia nie trzeba nabierać dużo powietrza – ważne, by zdanie wybrzmiało do końca.", "breath"),
        VOWEL("Długie „aaaa”", "🅰",
            "Weź głęboki oddech i wydłużaj „aaaa” tak długo, jak możesz – równo i mocno, do końca oddechu.", "voice"),
        ZONE("Zielona strefa głośności", "🟩",
            "Czytaj tekst na głos tak, by wskaźnik głośności był w zielonej strefie.", "voice"),
        LOUD_STEPS("Schody głośności", "📶",
            "Powiedz to samo słowo cztery razy, z krótką przerwą: bardzo cicho (prawie szeptem) – półgłosem – zwyczajnie – mocno, jak do kogoś w drugim pokoju. Nie krzycz – głos niesie oddech, a gardło zostaje luźne.", "voice"),
        STACCATO("Samogłoski: staccato i legato", "🔘",
            "Jeden rząd samogłosek na jednym wydechu: najpierw każda osobno, krótko i wyraźnie – jak kropka (staccato). Krótka pauza. Potem ten sam rząd płynnie, bez przerw, każda samogłoska lekko wydłużona (legato). Do końca ta sama wysokość i głośność, usta otwieraj szeroko.", "voice"),
        PUSH("Głos z oparciem – pchanie dłoni", "🤲",
            "Dla głosu słabego, cichego, z przydechem. Trzy nagrania „aaa” po ok. 3 s: 1) zwyczajnie, 2) mocno pchając złączone dłonie (albo naciskając dłońmi na siedzisko krzesła), 3) znów bez pchania – zatrzymaj tę samą moc. Nie przy nadciśnieniu ani przy głosie napiętym, „ściśniętym” – w razie wątpliwości zapytaj logopedę.", "voice"),
        SOFT_ONSET("Miękki początek głosu", "🪶",
            "Dla głosu napiętego, twardego. Mów kolejne słowa z krótką przerwą, zaczynając głos miękko – jakby z lekkim westchnieniem „h”. Wargi i język tylko lekko się dotykają, bez zaciskania. Aplikacja sprawdzi, czy głos startuje łagodnie, czy „uderza”.", "voice"),
        NAME_VOWELS("Przedstaw się samogłoskami", "🪪",
            "Powiedz swoje imię i nazwisko tylko samogłoskami – każdą lekko wydłużoną, z krótką przerwą między nimi. „Agnieszka” to „a – e – a”, ą czytaj jak o, ę jak e. Usta otwieraj szeroko.", "voice"),
        CONCENTRATION("Samogłoski na koncentrację", "🎯",
            "Czytaj samogłoski rząd po rzędzie – głośno, wyraźnie, z otwartymi ustami. Co jakiś czas na ekranie pojawi się pytanie: odpowiedz krótko na głos i wróć do samogłosek tam, gdzie skończyłeś.", "voice"),
        EMOTION("Jedno zdanie – różne emocje", "🎭",
            "Przeczytaj to samo zdanie trzy razy, za każdym razem z inną emocją. Przesadzaj śmiało – to ćwiczenie melodii i głośności.", "melody"),
        GLIDE("Zjeżdżalnia tonu", "🎢",
            "Na „aaaa” przejedź głosem od najniższego do najwyższego tonu i z powrotem w dół.", "melody"),
        PITCH_STEPS("Schody tonu", "🪜",
            "Na jednej samogłosce wejdź po schodach: cztery stopnie w górę i trzy w dół (razem 7 dźwięków). Każdy dźwięk trzymaj równo przez chwilę, między dźwiękami krótka przerwa. Stopnie mają być wyraźne, ale niewielkie – bez wysiłku.", "melody"),
        EMO_VOWEL("Zgadnij emocję – samogłoska", "😮",
            "Powiedz jedną samogłoskę tak, żeby było słychać podaną emocję – przesadzaj melodią i długością. Aplikacja spróbuje zgadnąć, jaką emocję usłyszała.", "melody"),
        INTONATION("Pytanie czy stwierdzenie", "❓",
            "Przeczytaj zdanie z właściwą intonacją: pytanie – ton w górę na końcu, stwierdzenie – w dół.", "melody"),
        SINGSONG("Liczenie śpiewnie", "🎵",
            "Trzy rundy z krótką przerwą (2 s) między nimi: policz od 1 do 5 zwyczajnie, potem od 1 do 5 śpiewnie – wysoko i nisko, „po całej skali” – i znów od 1 do 5 zwyczajnie. Zobaczysz, czy zwykłe liczenie stało się żywsze.", "melody"),
        MEANING("Słowo brzmi jak znaczenie", "🔉",
            "Powiedz dwa słowa z krótką przerwą między nimi tak, żeby głos oddawał ich znaczenie – np. „wysoko” wysoko, a „nisko” nisko; „długi” długo, „krótki” krótko.", "melody"),
        MELODIC("Mowa śpiewana (dwa dźwięki)", "🎶",
            "Wypowiedz zwrot śpiewnie, na dwóch dźwiękach: sylaby ze strzałką ↑ wyżej, pozostałe niżej. Telefon wibracją podaje rytm – po jednej sylabie na wibrację. Najpierw posłuchaj wzoru (🔊).", "melody"),
        RHYTHM("Mówienie w rytm", "🎼",
            "Mów po jednej sylabie na każde uderzenie – podświetlona sylaba pokazuje, gdzie jesteś.", "melody"),
        PACING("Tablica tempa", "🟦",
            "Czytaj zdanie i przy każdym słowie dotknij kolejnego pola. Jedno słowo – jedno dotknięcie. To Ty nadajesz tempo – spokojnie i równo.", "melody"),
        TEMPO_CHANGE("Przyspiesz i zwolnij", "⏩",
            "Policz na głos od 1 do 10, płynnie zmieniając tempo: raz od bardzo wolnego do bardzo szybkiego, raz odwrotnie. W szybkim tempie każda liczba nadal ma być wyraźna.", "melody"),
        LOGOTOMY("Sylaby (logotomy)", "🔡",
            "Czytaj sylaby wyraźnie i równo, w spokojnym tempie. Każda sylaba osobno, z pracą warg i języka.", "art"),
        DDK("Pa-ta-ka", "🥁",
            "Powtarzaj sylaby jak najszybciej, ale równo i wyraźnie, przez około 8 sekund.", "art"),
        TWISTERS("Łamańce językowe", "👅",
            "Czytaj łamańce językowe – każde słowo jest oceniane osobno.", "art"),
        LONG_READ("Czytanie dłuższego tekstu", "📄",
            "Przeczytaj cały tekst na głos. Sprawdzimy, czy głośność i wyraźność utrzymują się do końca.", "life"),
        SCENE("Scenki z życia", "🎭",
            "Lektor jest drugą osobą w rozmowie. Odpowiadaj pełnymi zdaniami.", "life"),
        NOISE("Mówienie w hałasie", "🔊",
            "Telefon włączy szum tła. Przez pierwsze 2 sekundy nic nie mów (pomiar szumu), potem czytaj tekst tak, żeby przebić się przez gwar – wskaźnik w zielonej strefie. Zacznij od cichego szumu i podnoś poziom, gdy będzie łatwo.", "life"),
        WALK("Mówienie w ruchu", "🚶",
            "Dwie próby po 30 sekund: najpierw mów na siedząco, potem to samo w czasie chodzenia. Trzymaj telefon w ręce, tak samo w obu próbach (nie w kieszeni).", "life"),
        TREMOR("Drżenie głosu", "〰",
            "Mów „aaaa” spokojnie, w wygodnej wysokości i zwykłej głośności, przez ok. 7 sekund. Nie rób crescendo – liczy się równy dźwięk. Telefon ok. 20 cm od ust.", "measure"),
        FATIGUE("Test zmęczenia głosu", "🔋",
            "Policz na głos od 1 do 50, w zwykłym tempie i głośności (oddech bierz, kiedy chcesz). Sprawdzimy, czy pod koniec głos słabnie lub zmienia wysokość.", "measure")
    }

    // ---------------------------------------------------------------- mowa śpiewana

    /** Zwroty do intonowania na dwóch dźwiękach (sylaba akcentowana – wyżej). */
    val MELODIC_PHRASES: List<String> get() = BASE_MELODIC_PHRASES + Materials.melodic()
    private val BASE_MELODIC_PHRASES = listOf("dzień dobry", "dziękuję bardzo", "poproszę wodę", "dobranoc", "do widzenia",
        "smacznego", "mam na imię", "chcę herbaty", "gdzie jest łazienka", "pomóż mi proszę", "miłego dnia",
        "otwórz okno", "zamknij drzwi", "wszystkiego dobrego", "jestem głodny", "idę spać", "czekam na ciebie",
        "dobrze się czuję", "zadzwoń do mnie", "kocham was bardzo", "jutro sobota", "piękna pogoda")

    /** Sylaby zwrotu i to, czy są „wysokie” (przedostatnia sylaba słowa wielosylabowego). */
    fun melodicPattern(phrase: String): List<Pair<String, Boolean>> {
        val words = phrase.split(" ").filter { it.isNotBlank() }
        val out = ArrayList<Pair<String, Boolean>>()
        for (w in words) {
            val syl = VoiceAnalysis.syllabify(w)
            syl.forEachIndexed { i, s -> out.add(s to (syl.size >= 2 && i == syl.size - 2)) }
        }
        return out
    }

    // ---------------------------------------------------------------- hałas

    class NoiseType(val key: String, val label: String)
    val NOISES = listOf(NoiseType("cafe", "☕ gwar kawiarni"), NoiseType("street", "🚗 ulica"), NoiseType("tv", "📺 szum"))
    /** Poziomy szumu (ok. 6 dB różnicy między kolejnymi). Zaczynamy od cichego i podnosimy, gdy idzie dobrze. */
    val NOISE_LEVELS = listOf("1 bardzo cichy" to 0.025, "2 cichy" to 0.05, "3 średni" to 0.10, "4 głośny" to 0.18)
    const val NOISE_DEFAULT = 0.05

    // ---------------------------------------------------------------- mowa w ruchu

    val WALK_TOPICS = listOf("Opowiadaj, co dziś jadłeś i co lubisz jeść.", "Opowiadaj, jak wygląda Twoje mieszkanie.",
        "Opowiadaj o swoim ulubionym miejscu na spacer.", "Opisz, co robiłeś wczoraj od rana do wieczora.",
        "Opowiadaj o swojej rodzinie.", "Opowiadaj o ostatnich wakacjach.", "Opowiadaj, jak przygotować Twoje ulubione danie.")
    const val WALK_MS = 30_000

    val TONGUE_TWISTERS: List<String> get() = BASE_TONGUE_TWISTERS + Materials.twisters()
    private val BASE_TONGUE_TWISTERS = listOf(
        "Stół z powyłamywanymi nogami.",
        "Król Karol kupił królowej Karolinie korale koloru koralowego.",
        "Czarna krowa w kropki bordo gryzła trawę, kręcąc mordą.",
        "Szedł Sasza suchą szosą.",
        "Trzy pstrągi w trzcinach trzepotały trzema płetwami.",
        "Szczupły szczupak szczerzył szczęki w szuwarach.",
        "Cieśla ciesał cienkie deski w cieniu cisów.",
        "Rozrzucone rzodkiewki rzucały rzęsisty cień.",
        "Pchła pchnęła pchłę, a pchła pchłę pchnęła.",
        "Wróbel wrócił w wiosenny wieczór do wierzby.",
        "Dzięcioł dziobał dziuplę w dziewięciu drzewach.",
        "Grzegorz grzebał grzebieniem w grządce z grzybami.",
        "Kasia kosiła kosą krzaki koło kościoła.",
        "Żaba żuła żółte żołędzie na żwirze.",
        // głoski szumiące
        "Sześć szarych szczurów szuka szczypiorku w szopie.",
        "Szymon szyje szare szorty z szorstkiego szalu.",
        "Czujna czapla czeka, czy czarny czajnik czknie.",
        "Pszczółka brzęczy w szczelinie zaszronionej szyby.",
        // syczące i ciszące
        "Zośka z Zuzią zbierały zioła za zagrodą.",
        "Cicha ciocia ciągnie ciężkie ciasto z cieplarni.",
        "Siedem sikorek siedziało na sośnie przy sianie.",
        "Ćma ćwiczyła ćwierkanie z ćwierkającym wróblem.",
        "Dźwig dźwiga dziesięć dzwonów do dzwonnicy.",
        // r i l
        "Rudy rak rano rwał różowe róże przy rowie.",
        "Trzech tragarzy targało trzy trzeszczące skrzynie.",
        "Lena lubi lody z lodówki w lilowej lodziarni.",
        "Lata leciały, lecz lipa ledwo urosła.",
        "Karol i Klara kroili kalarepę na kolację.",
        // tylnojęzykowe i wargowe
        "Kuba kupił kubek kakao w kiosku koło kina.",
        "Gruby gołąb gruchał głośno na gałęzi grabu.",
        "Chudy chomik chrupał chrupki w chłodnej chatce.",
        "Mama myje miskę, a Michał myje miotłę.",
        "Bardzo bogaty baran bawił się bębenkiem.",
        "Wesoła wiewiórka wiozła wiśnie wiklinowym wózkiem.",
        "Fryderyk fruwał fantazyjnie na fioletowym fotelu.",
        // nosowe i zbitki
        "Pięć pięknych pąków przy płocie pękło w południe.",
        "Gęś gęga, gąsior gęga, gąsięta też gęgają.",
        "Krzysiek krzyczał, że krzesło skrzypi w przedpokoju.",
        "Strzyżyk strzepnął strzępek z pstrokatego płaszcza.",
        "Pstrokaty pstrąg prześlizgnął się pod przęsłem.",
        // tradycyjne, krążące od pokoleń łamańce ludowe
        "Czy tata czyta cytaty Tacyta?",
        "W czasie suszy szosa sucha.",
        "Idzie wąż wąską dróżką, nie porusza żadną nóżką.",
        "Trzmiel na trzosie w trzcinie siedzi, z trzmiela śmieją się sąsiedzi.",
        "Warszawa w żwawej wrzawie, w Wawrze wrze o Warszawie.",
        "Tracz tarł tarcicę takt w takt, jak takt w takt tarcicę tartak tarł.",
        "Przeleciały trzy pstre przepiórki przez trzy pstre kamienice.",
        "Wlej olej w lej.",
        "Płynie buk przez Bug.",
        "Nie pieprz, Pietrze, wieprza pieprzem.",
        "Rzęsa w rzece to rzadka rzecz.",
        "Kupcie babci kapcie w ciapki.",
        "Cesarz czesze cesarzową, a cesarzowa czesze cesarza.",
        "Kup psu dropsa, bo psy lubią dropsy."
    )

    // ---------------------------------------------------------------- szeregi na oddechu

    /** Szeregi automatyczne (dni, miesiące, liczby…) – recytowane na oddechu. */
    class Series(val key: String, val label: String, val items: List<String>)

    val SERIES_LIST: List<Series> get() = BASE_SERIES_LIST + Materials.series()
    private val BASE_SERIES_LIST = listOf(
        Series("days", "Dni tygodnia", listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")),
        Series("months", "Miesiące", listOf("styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec", "lipiec", "sierpień",
            "wrzesień", "październik", "listopad", "grudzień")),
        Series("numbers", "Liczby 1–20", listOf("jeden", "dwa", "trzy", "cztery", "pięć", "sześć", "siedem", "osiem", "dziewięć",
            "dziesięć", "jedenaście", "dwanaście", "trzynaście", "czternaście", "piętnaście", "szesnaście", "siedemnaście",
            "osiemnaście", "dziewiętnaście", "dwadzieścia")),
        Series("planets", "Planety", listOf("Merkury", "Wenus", "Ziemia", "Mars", "Jowisz", "Saturn", "Uran", "Neptun")),
        Series("rainbow", "Kolory tęczy", listOf("czerwony", "pomarańczowy", "żółty", "zielony", "niebieski", "granatowy", "fioletowy")),
        Series("seasons", "Pory roku i dni", listOf("wiosna", "lato", "jesień", "zima", "poniedziałek", "wtorek", "środa",
            "czwartek", "piątek", "sobota", "niedziela"))
    )

    fun series(key: String) = SERIES_LIST.firstOrNull { it.key == key } ?: SERIES_LIST.first()

    /** Szereg w grupach do jednego oddechu (po 4 pozycje). */
    fun seriesGroups(s: Series): List<String> = s.items.chunked(4).map { it.joinToString(", ") }

    // ---------------------------------------------------------------- pół wdechu

    /** Zdania od najkrótszego – po udanej próbie proponujemy dłuższe. */
    val HALF_BREATH_PHRASES: List<String> get() = BASE_HALF_BREATH_PHRASES + Materials.halfBreath()
    private val BASE_HALF_BREATH_PHRASES = listOf(
        "Dzień dobry.", "Poproszę wodę.", "Nazywam się Nowak.", "Mieszkam niedaleko stąd.", "Jutro rano idę do lekarza.",
        "Poproszę bilet do centrum i z powrotem.", "Wczoraj wieczorem oglądaliśmy ciekawy film.",
        "W sobotę jedziemy z wnukami nad jezioro, jeśli będzie ładna pogoda.",
        "Po obiedzie lubię wyjść na krótki spacer do parku, a potem wypić herbatę z cytryną."
    )

    /** Kroki pełnego oddechu przed zdaniem: (komunikat, sekundy). */
    val FULL_BREATH_STEPS = listOf("Pełny wdech nosem…" to 3, "Zatrzymaj powietrze…" to 2, "Spokojny wydech ustami…" to 4,
        "Teraz tylko PÓŁ wdechu – i mów!" to 1)

    // ---------------------------------------------------------------- pchanie i miękki początek

    val PUSH_TAKES = listOf("zwyczajnie" to "bez pchania, zwykłym głosem",
        "z pchaniem" to "pchając mocno złączone dłonie",
        "bez pchania – ta sama moc" to "dłonie luźno, ale zatrzymaj moc i czucie z poprzedniej próby")

    /** Słowa do miękkiego początku: najpierw z „h” (łatwiej), potem od samogłoski. */
    val SOFT_ONSET_SETS: List<List<String>> get() = BASE_SOFT_ONSET_SETS + Materials.softOnset()
    private val BASE_SOFT_ONSET_SETS = listOf(
        listOf("ha", "ho", "hu", "he", "hej", "halo"),
        listOf("Hania", "herbata", "humor", "hotel", "Hela", "harfa"),
        listOf("Ala", "Ewa", "okno", "ucho", "igła", "osa"),
        listOf("ile", "obiad", "aleja", "Ula", "echo", "Olek")
    )

    /** Zasada „mów DUŻO · GŁOŚNO · KRÓTKO” – wspólne teksty. */
    val CLEAR_SPEECH_RULES = listOf(
        "DUŻO" to "duże ruchy ust – przesadnie wyraźnie, każda sylaba do końca",
        "GŁOŚNO" to "więcej głosu – jak do kogoś w drugim końcu pokoju, z oddechu, bez krzyku",
        "KRÓTKO" to "krótkie kawałki, 3–6 słów na jeden oddech, pauza na „/”")

    /**
     * Dzieli tekst na grupy oddechowe (do zaznaczenia „/”): po znakach interpunkcyjnych,
     * a w długich fragmentach przed spójnikiem albo co ok. 6 słów.
     */
    fun breathGroups(text: String, maxWords: Int = 6): List<String> {
        val conj = setOf("i", "a", "ale", "że", "bo", "który", "która", "które", "którzy", "gdy", "kiedy", "żeby", "oraz", "lub",
            "czy", "więc", "aby", "jeśli", "gdzie", "dlatego")
        // słowa, na których nie kończymy grupy (przyimki, „się”, „nie”…)
        val glue = setOf("w", "we", "z", "ze", "na", "do", "po", "od", "o", "u", "przy", "za", "przed", "nad", "pod", "dla", "bez",
            "niż", "jak", "przez", "ku", "to", "się", "nie", "jest")
        fun bare(w: String) = w.lowercase().trim { !it.isLetterOrDigit() }
        fun ends(w: String) = w.isNotEmpty() && w.last() in ",.;:?!…"
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val groups = ArrayList<String>()
        var cur = ArrayList<String>()
        for ((i, w) in words.withIndex()) {
            val b = bare(w)
            if (cur.size >= 4 && b in conj) { groups += cur.joinToString(" "); cur = ArrayList() }
            cur += w
            val next = words.getOrNull(i + 1)?.let { bare(it) } ?: ""
            val punctSoon = words.drop(i + 1).take(2).any { ends(it) }
            val split = (ends(w) && cur.size >= 3) ||
                (cur.size >= maxWords && next !in conj && b !in glue && !punctSoon) ||
                cur.size >= maxWords + 3
            if (split) { groups += cur.joinToString(" "); cur = ArrayList() }
        }
        if (cur.isNotEmpty()) {
            if (cur.size <= 2 && groups.isNotEmpty()) groups[groups.size - 1] = groups.last() + " " + cur.joinToString(" ")
            else groups += cur.joinToString(" ")
        }
        return groups
    }

    class IntonationItem(val text: String, val question: Boolean)

    /** Te same słowa – raz jako pytanie, raz jako stwierdzenie. */
    val INTONATION_BASES = listOf(
        "Idziesz do domu", "Mama już wróciła", "Jutro będzie padać", "To jest twoja książka",
        "Kupiłeś chleb", "Zamknąłeś drzwi", "Pociąg już odjechał", "Masz wolny wieczór",
        "Obiad jest gotowy", "Dzwonił do ciebie lekarz", "Lubisz kawę z mlekiem", "Spotkamy się w niedzielę",
        "Dzieci już śpią", "Sklep jest otwarty", "Babcia przyjedzie w sobotę", "Pada śnieg",
        "Wyłączyłeś światło", "Zjesz z nami kolację", "Pies był na spacerze", "Autobus się spóźnia",
        "Lubisz pierogi", "Czytałeś tę książkę", "Kot wszedł na dach", "Masz bilet",
        "Woda już się gotuje", "Jedziemy jutro nad jezioro", "Dostałeś moją wiadomość", "Listonosz już był",
        "Znasz drogę", "To był twój pomysł"
    )

    fun intonationItems(): List<IntonationItem> =
        INTONATION_BASES.flatMap { listOf(IntonationItem("$it?", true), IntonationItem("$it.", false)) }

    /** „Słowo brzmi jak znaczenie”: para słów i cecha głosu, która ma je odróżnić (pierwsze ma jej więcej). */
    enum class Dim(val label: String) { PITCH("wyżej"), LOUD("głośniej"), LONG("dłużej") }
    class MeaningPair(val first: String, val second: String, val dim: Dim, val tip: String)
    val MEANING_PAIRS = listOf(
        MeaningPair("wysoko", "nisko", Dim.PITCH, "„wysoko” – wysokim głosem, „nisko” – niskim"),
        MeaningPair("w górę", "w dół", Dim.PITCH, "„w górę” – ton idzie w górę, „w dół” – schodzi nisko"),
        MeaningPair("ptaszek", "niedźwiedź", Dim.PITCH, "ptaszek cienko i wysoko, niedźwiedź nisko i ciężko"),
        MeaningPair("głośno", "cicho", Dim.LOUD, "„głośno” – mocnym głosem, „cicho” – prawie szeptem"),
        MeaningPair("hałas", "cisza", Dim.LOUD, "„hałas” – głośno i twardo, „cisza” – miękko i cicho"),
        MeaningPair("ogromny", "malutki", Dim.LOUD, "„ogromny” – szeroko i mocno, „malutki” – drobno i cicho"),
        MeaningPair("długi", "krótki", Dim.LONG, "„długi” – rozciągnij słowo, „krótki” – krótko i szybko"),
        MeaningPair("powoli", "szybko", Dim.LONG, "„powoli” – rozciągnij każdą sylabę, „szybko” – jednym tchem"),
        MeaningPair("daleko", "blisko", Dim.LONG, "„daleko” – jakbyś wołał w dal, przeciągle; „blisko” – krótko")
    )

    val DDK_VARIANTS = listOf("pa-pa-pa", "ta-ta-ta", "ka-ka-ka", "pa-ta-ka",
        // rytmiczne pary sylab na jednym wydechu – koordynacja warg i języka
        "tu-kne", "stu-ku pu-ku", "ti-ki ta-ki", "ti-ki tu-ku")

    /**
     * „Zjeżdżalnia tonu”: samogłoska albo grupa samogłosek. W grupie samogłoski zmienia się płynnie w trakcie
     * jazdy w górę (i w odwrotnej kolejności w dół) – bez przerywania głosu. Ocena (rozpiętość tonu) jest ta sama.
     */
    class GlideSound(val key: String, val vowels: List<String>) {
        val isGroup get() = vowels.size > 1
        val label get() = vowels.joinToString("–")
        val prompt get() = if (isGroup) vowels.joinToString(" → ") { it.repeat(3) } + "  ↗\n" +
            vowels.reversed().joinToString(" → ") { it.repeat(3) } + "  ↘"
            else "${vowels[0].repeat(3)}  ↗  ↘"
        val instruction get() = if (isGroup)
            "Jedź głosem od najniższego do najwyższego tonu, płynnie zmieniając samogłoski: " +
                vowels.joinToString(" → ") { "„$it”" } + ". W dół – w odwrotnej kolejności. Nie przerywaj głosu."
            else "Na „${vowels[0].repeat(4)}” przejedź głosem od najniższego do najwyższego tonu i z powrotem w dół."
    }

    val GLIDE_SOUNDS = listOf(
        GlideSound("a", listOf("a")), GlideSound("o", listOf("o")), GlideSound("u", listOf("u")),
        GlideSound("e", listOf("e")), GlideSound("i", listOf("i")), GlideSound("y", listOf("y")),
        GlideSound("uoa", listOf("u", "o", "a")), GlideSound("aou", listOf("a", "o", "u")),
        GlideSound("iea", listOf("i", "e", "a")), GlideSound("ui", listOf("u", "i")),
        GlideSound("oi", listOf("o", "i")), GlideSound("aeiou", listOf("a", "e", "i", "o", "u"))
    )

    /** Klucz ustawienia „losowo” – nowa samogłoska / grupa przy każdym „Inne”. */
    const val GLIDE_RANDOM = "random"

    fun glideSound(key: String): GlideSound = GLIDE_SOUNDS.firstOrNull { it.key == key } ?: GLIDE_SOUNDS.first()

    /** Zdania neutralne do czytania z różnymi emocjami (ćwiczenie interpretacyjne). */
    val EMOTION_SENTENCES: List<String> get() = BASE_EMOTION_SENTENCES + Materials.emotion()
    private val BASE_EMOTION_SENTENCES = listOf(
        "Wróciłeś wcześniej.", "Jutro jedziemy nad morze.", "To jest twój prezent.", "Pociąg już przyjechał.",
        "Zostało nam tylko pięć minut.", "Dzwonił do ciebie sąsiad.", "Kupiłam nowy płaszcz.",
        "Dziś będzie padał śnieg.", "Spotkamy się w sobotę.", "Ktoś zostawił otwarte okno.",
        "Obiad stoi na stole.", "Wygraliśmy ten mecz.",
        "Ktoś puka do drzwi.", "Zgasło światło.", "Babcia przyjedzie jutro.", "Skończyło się mleko.",
        "Dostałem list z urzędu.", "Pada deszcz.", "Autobus właśnie odjechał.", "Wygrałam sto złotych.",
        "Kot przyniósł mysz.", "Zaprosili nas na wesele.", "Sklep jest już zamknięty.", "Ten film trwa trzy godziny.",
        "Sąsiedzi znowu robią remont.", "Mamy nowego wnuka.", "Klucze zostały w domu.", "Lekarz chce się ze mną zobaczyć.",
        "Spadł pierwszy śnieg.", "To już ostatni kawałek ciasta.",
        // „nudne” teksty – przepisy, instrukcje, ogłoszenia: emocja musi przyjść z głosu, nie z treści
        "Dodaj dwie łyżki cukru i dokładnie wymieszaj.", "Pociąg do Krakowa odjedzie z peronu drugiego.",
        "Zupę gotujemy na małym ogniu dwadzieścia minut.", "Na drugim skrzyżowaniu skręć w lewo.",
        "Biuro jest czynne od ósmej do szesnastej.", "Proszę zachować paragon do końca miesiąca.",
        "Baterię w pilocie wymienia się co pół roku.", "Ciasto pieczemy w stu osiemdziesięciu stopniach."
    )

    // ---------------------------------------------------------------- schody głośności i tonu

    val LOUD_STEP_WORDS = listOf("halo", "mama", "dzień dobry", "uwaga", "Ania", "dobranoc", "witaj", "obiad", "jestem tutaj", "proszę")
    val LOUD_STEP_LABELS = listOf("bardzo cicho", "półgłosem", "zwyczajnie", "mocno")
    val PITCH_STEP_VOWELS = listOf("a", "o", "e", "u", "i")
    const val PITCH_STEP_NOTES = 7          // 4 w górę + 3 w dół

    // ---------------------------------------------------------------- rosnące zdanie

    /** Zdanie rosnące kawałek po kawałku – czytane na jednym oddechu jak najdalej. */
    val GROWING_SENTENCES = listOf(
        listOf("Rano idę do sklepu", "na końcu naszej ulicy", "po świeży chleb,", "masło i ser", "dla całej rodziny,",
            "która czeka przy stole", "w ciepłej kuchni", "pachnącej kawą."),
        listOf("Nasz rudy kot śpi", "na starej kanapie", "w dużym pokoju", "tuż obok okna", "z widokiem na ogród",
            "pełen kolorowych kwiatów", "posadzonych przez babcię", "zeszłej wiosny."),
        listOf("Wczoraj pojechaliśmy", "starym autobusem", "nad duże jezioro", "daleko za miastem,", "gdzie pływały łabędzie",
            "białe jak śnieg,", "a dzieci karmiły je", "okruszkami chleba."),
        listOf("Sąsiad z parteru", "naprawia rower", "przed naszym blokiem", "w każdą sobotę,", "gwiżdżąc wesołą melodię",
            "i pozdrawiając", "wszystkich przechodzących", "znajomych z osiedla."),
        listOf("Na rynku w miasteczku", "stoi stara studnia", "z kamienną cembrowiną,", "przy której latem", "siadają turyści",
            "z lodami w rękach", "i słuchają muzyki", "z pobliskiej kawiarni.")
    )

    /** (polecenie, krótka nazwa) – po trzy losowe na jedną rundę. */
    val EMOTIONS = listOf(
        "z radością" to "radość", "ze smutkiem" to "smutek", "ze zdziwieniem" to "zdziwienie",
        "ze złością" to "złość", "spokojnie, jak lektor wiadomości" to "spokój",
        "z dumą" to "duma", "z obawą" to "obawa"
    )

    /**
     * Logotomy – sylaby bez znaczenia do ćwiczeń dykcyjnych, generowane:
     * spółgłoska + szereg samogłosek (a, o, e, u, i, y) w kilku układach.
     * Zwraca (tekst do przeczytania, oczekiwana liczba sylab).
     */
    enum class LogoPattern(val label: String) { CV("pa po pe…"), VCV("apa opo…"), CVC("pap pop…"), CLUSTER("tra tro…") }

    private val VOWELS6 = listOf("a", "o", "e", "u", "i", "y")
    // spółgłoski twarde: po nich zamiast „i” piszemy „y” tam, gdzie „i” nie występuje (sz, cz, ż, rz, c, s, z, dz)
    private val HARD = listOf("sz", "cz", "ż", "rz", "c", "s", "z", "dz")
    private val CONSONANTS = listOf("p", "b", "m", "t", "d", "n", "k", "g", "l", "r", "f", "w", "ch",
        "s", "z", "c", "sz", "ż", "cz")
    private val SOFT = listOf("ś" to "si", "ź" to "zi", "ć" to "ci", "dź" to "dzi", "ń" to "ni")
    private val CLUSTERS = listOf("tr", "kr", "pr", "br", "dr", "gr", "pl", "bl", "kl", "st", "sk", "szcz",
        "strz", "pt", "tk", "wzd", "chrz", "spr")

    private fun vowelsFor(c: String) = if (c in HARD) listOf("a", "o", "e", "u", "y") else VOWELS6

    fun logotomy(pattern: LogoPattern): Pair<String, Int> = when (pattern) {
        LogoPattern.CV -> {
            if (Math.random() < 0.25) {
                val (_, sp) = SOFT.random()                    // np. sia sio sie siu si
                listOf("${sp}a", "${sp}o", "${sp}e", "${sp}u", sp).joinToString("  ") to 5
            } else {
                val c = CONSONANTS.random()
                val v = vowelsFor(c)
                v.joinToString("  ") { c + it } to v.size
            }
        }
        LogoPattern.VCV -> {
            // tylko spółgłoski, które wyraźnie przerywają dźwięk – inaczej „ala” zlewa się w jedną sylabę
            val c = listOf("p", "b", "t", "d", "k", "g", "f", "s", "sz").random()
            val v = vowelsFor(c)
            v.joinToString("  ") { it + c + it } to v.size * 2
        }
        LogoPattern.CVC -> {
            val c = listOf("p", "b", "t", "d", "k", "g", "m", "n", "l", "r", "f", "s", "sz", "cz").random()
            val v = vowelsFor(c)
            v.joinToString("  ") { c + it + c } to v.size
        }
        LogoPattern.CLUSTER -> {
            val c = CLUSTERS.random()
            val v = if (c.endsWith("cz") || c.endsWith("rz") || c.endsWith("z")) listOf("a", "o", "e", "u", "y")
                else VOWELS6
            v.joinToString("  ") { c + it } to v.size
        }
    }

    class Scene(val title: String, val lines: List<Pair<String, String>>)   // (kwestia lektora, podpowiedź)

    val SCENES = listOf(
        Scene("W kawiarni", listOf(
            "Dzień dobry! Co podać?" to "np. kawę, herbatę, ciastko",
            "Dużą czy małą?" to "wybierz i powiedz, z czym",
            "Coś jeszcze do tego?" to "może coś słodkiego?",
            "Płaci pan kartą czy gotówką?" to "odpowiedz i podziękuj",
            "Dziękuję, smacznego! Zapraszam ponownie." to "pożegnaj się")),
        Scene("Telefon do przychodni", listOf(
            "Przychodnia, słucham?" to "przedstaw się i powiedz, w jakiej sprawie dzwonisz",
            "Do którego lekarza chce się pan zapisać?" to "podaj lekarza lub specjalność",
            "Jaki jest pana numer telefonu?" to "podaj numer, cyfra po cyfrze",
            "Pasuje wtorek o dziesiątej?" to "zgódź się albo zaproponuj inny termin",
            "Dobrze, zapisałam. Proszę przyjść dziesięć minut wcześniej." to "podziękuj i pożegnaj się")),
        Scene("Pytanie o drogę", listOf(
            "Przepraszam, czy wie pan, jak dojść na dworzec?" to "wytłumacz drogę",
            "Czy to daleko? Zdążę dojść w dziesięć minut?" to "oceń odległość",
            "A jest tam po drodze jakiś sklep?" to "opisz, co jest po drodze",
            "Bardzo dziękuję za pomoc!" to "odpowiedz uprzejmie")),
        Scene("W sklepie", listOf(
            "Dzień dobry, w czym mogę pomóc?" to "powiedz, czego szukasz",
            "Jaki rozmiar pan nosi?" to "podaj rozmiar lub opisz",
            "Mamy w kolorze czarnym i granatowym. Który woli pan?" to "wybierz i uzasadnij",
            "Przymierzalnia jest po lewej. Pasuje?" to "powiedz, czy pasuje",
            "Czy zapakować na prezent?" to "odpowiedz")),
        Scene("Rozmowa z sąsiadem", listOf(
            "Dzień dobry! Dawno pana nie widziałem. Co słychać?" to "opowiedz, co u ciebie",
            "A jak zdrowie rodziny?" to "opowiedz o bliskich",
            "Wybiera się pan gdzieś w weekend?" to "powiedz o planach",
            "Słyszał pan, że będą remontować naszą ulicę?" to "wyraź swoje zdanie",
            "No to do zobaczenia!" to "pożegnaj się")),
        Scene("U lekarza", listOf(
            "Dzień dobry, proszę usiąść. Co pana do mnie sprowadza?" to "opisz, co dolega",
            "Od kiedy to trwa?" to "podaj, od kiedy",
            "Czy bierze pan jakieś leki?" to "wymień leki lub powiedz, że nie",
            "Dobrze, wypiszę receptę. Ma pan jeszcze jakieś pytania?" to "zadaj pytanie lub podziękuj"))
    )

    /** Teksty do dłuższego czytania i do „zielonej strefy”. */
    val READING_TEXTS: List<Pair<String, String>> get() = BASE_READING_TEXTS + Materials.reading()
    private val BASE_READING_TEXTS: List<Pair<String, String>> =
        SpontaneousContent.STORIES.map { it.title to it.text } + listOf(
            "Jesień w parku" to "Jesienią park wygląda zupełnie inaczej niż latem. Liście na drzewach zmieniają kolor " +
                "na żółty, pomarańczowy i czerwony. Wiatr strąca je na alejki, a dzieci z radością biegają po " +
                "szeleszczących stertach. Wiewiórki zbierają orzechy i chowają je na zimę. Starsi ludzie siadają " +
                "na ławkach i wystawiają twarze do ostatnich ciepłych promieni słońca. Wieczorem robi się chłodno, " +
                "więc spacerowicze zapinają płaszcze i wracają do domów na gorącą herbatę.",
            "Targ w sobotę" to "W każdą sobotę na rynku odbywa się targ. Rolnicy przywożą świeże warzywa, owoce, jajka " +
                "i domowe sery. Pani Krystyna sprzedaje miód z własnej pasieki, a jej mąż – kiszone ogórki. " +
                "Klienci przychodzą wcześnie rano, żeby wybrać najlepsze produkty. Można tu porozmawiać, " +
                "zapytać o przepis i spróbować czegoś nowego. Koło południa stragany pustoszeją, " +
                "a sprzedawcy pakują skrzynki i odjeżdżają do domów."
        )

    // ------------------------------------------------- samogłoski (na wzór ćwiczeń A. Płusajskiej-Otto)

    // ------------------------------------------------- samogłoski: staccato i legato

    /**
     * Zestaw rzędów do „Samogłoski: staccato i legato”. Wbudowane poziomy (bez [rows]) losują rzędy;
     * zestawy z pakietów materiałów (📚) mają gotowe rzędy.
     */
    class VowelRowSet(val key: String, val title: String, val how: String, val rows: List<List<String>> = emptyList(), val size: Int = 0)

    private val VOWELS = listOf("a", "e", "i", "o", "u", "y")

    val ROW_LEVELS = listOf(
        VowelRowSet("one", "Jedna samogłoska", "Jedna samogłoska cztery razy osobno, potem ciągiem.", size = 1),
        VowelRowSet("pair", "Para", "Dwie samogłoski osobno, potem razem – przejście ma być płynne.", size = 2),
        VowelRowSet("three", "Trójka", "Trzy samogłoski osobno, potem razem.", size = 3),
        VowelRowSet("six", "Cały szereg", "Wszystkie sześć samogłosek osobno, potem jednym ciągiem.", size = 6),
        VowelRowSet("grow", "Rosnący szereg", "Z każdym nagraniem o jedną samogłoskę więcej – od jednej do sześciu.", size = -1)
    )

    /** Wszystkie zestawy: wbudowane poziomy + zestawy z pakietów. */
    fun vowelRowSets(): List<VowelRowSet> = ROW_LEVELS + Materials.vowelRows()

    fun vowelRowSet(key: String): VowelRowSet = vowelRowSets().firstOrNull { it.key == key } ?: ROW_LEVELS[3]

    /** Rząd dla kroku [step] (kolejne nagrania). Poziomy wbudowane losują samogłoski. */
    fun staccatoRow(set: VowelRowSet, step: Int): List<String> = when {
        set.rows.isNotEmpty() -> set.rows[Math.floorMod(step, set.rows.size)]
        set.size == 1 -> VOWELS.random().let { v -> List(4) { v } }
        set.size == -1 -> VOWELS.shuffled().take(Math.floorMod(step, 6) + 1)
        else -> VOWELS.shuffled().take(set.size)
    }

    /** Tempo części osobnej (staccato): samogłoski na sekundę. */
    enum class StaccatoTempo(val label: String, val min: Double, val max: Double, val how: String) {
        CALM("spokojnie", 0.0, 1.7, "spokojnie – około jednej samogłoski na sekundę"),
        FASTER("szybciej", 1.4, 3.0, "szybciej – dwie, trzy na sekundę"),
        FAST("szybko", 2.6, 99.0, "szybko i energicznie – z dokładną artykulacją")
    }

    /** Samogłoski zgłoskotwórcze w imieniu i nazwisku: ą → o, ę → e, ó → u, „i” przed samogłoską tylko zmiękcza. */
    fun nameVowels(name: String): List<String> {
        val vow = "aeyiouóąę"
        val out = ArrayList<String>()
        for (word in name.lowercase().split(Regex("[^a-ząćęłńóśźż]+")).filter { it.isNotEmpty() }) {
            word.forEachIndexed { i, ch ->
                if (ch !in vow) return@forEachIndexed
                if (ch == 'i' && i + 1 < word.length && word[i + 1] in vow) return@forEachIndexed
                out += when (ch) { 'ą' -> "o"; 'ę' -> "e"; 'ó' -> "u"; else -> ch.toString() }
            }
        }
        return out
    }

    /** Siatka do „Samogłosek na koncentrację”: 6 rzędów po 6 losowych samogłosek. */
    fun concentrationGrid(): List<List<String>> = (0 until 6).map { listOf("a", "e", "y", "i", "o", "u").shuffled() }

    /** Pytanie w trakcie ćwiczenia i rdzenie słów poprawnej odpowiedzi. */
    class ConcQuestion(val text: String, val answers: List<String>)

    fun concentrationQuestions(): List<ConcQuestion> {
        val cal = java.util.Calendar.getInstance()
        val days = listOf("niedziel", "poniedział", "wtor", "środ", "czwart", "piąt", "sobot")
        val day = days[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
        val season = when (cal.get(java.util.Calendar.MONTH)) { 11, 0, 1 -> "zim"; 2, 3, 4 -> "wiosn"; 5, 6, 7 -> "lat"; else -> "jesie" }
        return listOf(
            ConcQuestion("Ile to dwa plus trzy?", listOf("pięć")), ConcQuestion("Ile nóg ma pies?", listOf("czter")),
            ConcQuestion("Ile dni ma tydzień?", listOf("siedem")), ConcQuestion("Jakiego koloru jest trawa?", listOf("zielon")),
            ConcQuestion("Jaki dziś dzień tygodnia?", listOf(day)), ConcQuestion("Jaka jest teraz pora roku?", listOf(season)),
            ConcQuestion("Ile to dziesięć minus cztery?", listOf("sześć")), ConcQuestion("Jak nazywa się stolica Polski?", listOf("warszaw")),
            ConcQuestion("Ile palców ma jedna ręka?", listOf("pięć")), ConcQuestion("Jakie zwierzę szczeka?", listOf("pies", "psa", "piesek")),
            ConcQuestion("Ile miesięcy ma rok?", listOf("dwanaście")), ConcQuestion("Jakiego koloru jest śnieg?", listOf("biał"))
        ).shuffled()
    }
    /** Kiedy (s od startu) pojawiają się kolejne pytania. */
    val CONC_TIMES = listOf(7, 16, 25, 34)
    const val CONC_SHOW_S = 6

    /** Samogłoska z emocją: samogłoska, emocja, emoji. */
    class EmoVowel(val vowel: String, val emotion: String, val icon: String)
    val EMO_VOWELS = listOf(
        EmoVowel("a", "zrozumienie", "💡"), EmoVowel("e", "zachwyt", "🤩"), EmoVowel("y", "powątpiewanie", "🤨"),
        EmoVowel("i", "ostrzeżenie", "⚠️"), EmoVowel("o", "zdziwienie", "😮"), EmoVowel("u", "podziw", "👏")
    )
    /** Jak zagrać emocję melodią. */
    val EMO_HOW = mapOf(
        "zrozumienie" to "spokojnie, ton opada: „aaa… (już wiem)”",
        "zachwyt" to "wysoko, w górę i w dół, przeciągnięte",
        "powątpiewanie" to "najpierw w dół, potem w górę – jakbyś pytał „naprawdę?”",
        "ostrzeżenie" to "krótko, mocno, jak „uwaga!”",
        "zdziwienie" to "wyraźnie w górę na końcu",
        "podziw" to "długo, zaczynasz wysoko i powoli opadasz"
    )

    // ------------------------------------------------- głoski do ćwiczeń oddechowych

    val EXHALE_SOUNDS = listOf("f", "s", "sz", "ś", "h", "w", "z", "ż", "m")
    val PUFF_SOUNDS = listOf("f", "s", "sz", "p", "t", "k", "m")
    val VOICED_SOUNDS = setOf("w", "z", "ż", "m")
    private val PLOSIVES = setOf("p", "t", "k")

    fun exhalePrompt(s: String) = s.repeat(if (s.length > 1) 5 else 9) + "…"
    fun puffPrompt(s: String) = if (s in PLOSIVES) "$s!  $s!  $s!  $s!  $s!" else "$s!  $s!  ${s.repeat(3)}!  $s!  ${s.repeat(4)}!"
}
