package pl.treningwymowy.app

/**
 * Treści modułu „Po udarze” (afazja, apraksja mowy, dyzartria po udarze).
 * Wszystkie treści są własne – rodzaje ćwiczeń wzorowane na opisach metod terapii
 * (nazywanie z podpowiedziami, analiza cech, VNeST, RET, drille, terapia melodyczna, skrypty…),
 * bez przepisywania list słów ani zdań z książek.
 */
object StrokeContent {

    // ------------------------------------------------------------------ obrazki

    enum class Cat(val title: String) {
        ANIMAL("zwierzę"), PLANT_FOOD("owoc albo warzywo"), FOOD("jedzenie albo picie"), KITCHEN("rzecz w kuchni"),
        HOME("rzecz w domu"), CLOTHES("ubranie"), VEHICLE("pojazd"), NATURE("przyroda"), BODY("część ciała")
    }

    /**
     * Obrazek (emoji) z nazwą i cechami do podpowiedzi i analizy cech znaczenia.
     * [sentence] – zdanie do dokończenia, nazwa w mianowniku w miejscu „___”.
     */
    class Pic(
        val emoji: String, val name: String, val cat: Cat,
        val use: String, val place: String, val look: String,
        val sentence: String, val alt: List<String> = emptyList()
    ) {
        val names get() = listOf(name) + alt
        val firstSyllable: String get() = VoiceAnalysis.syllabify(name).firstOrNull() ?: name.take(2)
        val syllables: Int get() = VoiceAnalysis.syllabify(name).size.coerceAtLeast(1)
    }

    private fun p(e: String, n: String, c: Cat, use: String, place: String, look: String, s: String, vararg alt: String) =
        Pic(e, n, c, use, place, look, s, alt.toList())

    val PICS: List<Pic> = listOf(
        // zwierzęta
        p("🐕", "pies", Cat.ANIMAL, "szczeka i pilnuje domu", "w budzie albo w domu", "ma cztery łapy, ogon i futro", "Hau, hau – szczeka ___.", "piesek"),
        p("🐈", "kot", Cat.ANIMAL, "miauczy, mruczy i łapie myszy", "w domu, na kanapie", "ma wąsy, ogon i miękkie futro", "Miau, miau – miauczy ___.", "kotek"),
        p("🐄", "krowa", Cat.ANIMAL, "daje mleko", "na łące i w oborze", "duża, w łaty, ma rogi", "Muu – na łące pasie się ___."),
        p("🐎", "koń", Cat.ANIMAL, "wozi ludzi i ciągnie wóz", "w stajni", "ma grzywę i kopyta", "W stajni rży ___.", "konik"),
        p("🐟", "ryba", Cat.ANIMAL, "pływa", "w wodzie, w rzece", "ma łuski i płetwy", "W akwarium pływa złota ___.", "rybka"),
        p("🐦", "ptak", Cat.ANIMAL, "lata i śpiewa", "na drzewie, w gnieździe", "ma skrzydła, pióra i dziób", "Na gałęzi śpiewa mały ___.", "ptaszek"),
        p("🐓", "kogut", Cat.ANIMAL, "pieje rano", "na podwórku", "ma czerwony grzebień", "Kukuryku – rano pieje ___."),
        p("🐝", "pszczoła", Cat.ANIMAL, "robi miód i bzyczy", "w ulu, na kwiatach", "mała, w żółte i czarne paski", "Miód zbiera pracowita ___."),
        p("🐑", "owca", Cat.ANIMAL, "daje wełnę", "na pastwisku", "ma kręconą białą wełnę", "Bee – beczy ___.", "owieczka"),
        p("🐘", "słoń", Cat.ANIMAL, "nosi ciężary trąbą", "w Afryce, w zoo", "ogromny, szary, ma trąbę", "Największy na lądzie jest szary ___."),
        // owoce i warzywa
        p("🍎", "jabłko", Cat.PLANT_FOOD, "je się na surowo, robi się z niego sok", "w sadzie, na jabłoni", "okrągłe, czerwone albo zielone", "Na jabłoni rośnie ___."),
        p("🍌", "banan", Cat.PLANT_FOOD, "je się po obraniu ze skórki", "w sklepie, rośnie w ciepłych krajach", "żółty i podłużny", "Żółty, długi owoc to ___."),
        p("🍋", "cytryna", Cat.PLANT_FOOD, "dodaje się ją do herbaty", "w sklepie, w ciepłych krajach", "żółta i kwaśna", "Kwaśna i żółta jest ___."),
        p("🍓", "truskawka", Cat.PLANT_FOOD, "je się ze śmietaną, robi się z niej dżem", "na grządce w ogrodzie", "czerwona, z pestkami na skórce", "W czerwcu dojrzewa słodka ___."),
        p("🥕", "marchewka", Cat.PLANT_FOOD, "je się ją na surówkę i do zupy", "rośnie w ziemi", "pomarańczowa i długa", "Pomarańczowa, rośnie w ziemi, lubi ją zając – to ___.", "marchew"),
        p("🍅", "pomidor", Cat.PLANT_FOOD, "dodaje się go do sałatki, robi się z niego keczup", "w ogrodzie, w szklarni", "czerwony i okrągły", "Czerwone warzywo do sałatki to ___."),
        p("🥔", "ziemniak", Cat.PLANT_FOOD, "gotuje się go do obiadu", "rośnie w ziemi, na polu", "brązowy, owalny", "Na obiad z kotletem jest gotowany ___.", "kartofel"),
        p("🧅", "cebula", Cat.PLANT_FOOD, "dodaje się ją do potraw", "w kuchni, na grządce", "okrągła, w łupinie", "Szczypie w oczy przy krojeniu ___."),
        p("🍇", "winogrona", Cat.PLANT_FOOD, "je się, robi się z nich wino", "w winnicy", "małe kulki w kiści", "Kiść słodkich owoców to ___.", "winogrono"),
        // jedzenie i picie
        p("🍞", "chleb", Cat.FOOD, "kroi się go na kanapki", "w piekarni, na stole", "ma skórkę i miękki środek", "Piekarz piecze świeży ___.", "bochenek"),
        p("🧀", "ser", Cat.FOOD, "kładzie się go na kanapkę", "w lodówce", "żółty, z dziurami", "Mysz najbardziej lubi żółty ___."),
        p("🥚", "jajko", Cat.FOOD, "gotuje się je na śniadanie", "w lodówce, w kurniku", "owalne, w skorupce", "Kura zniosła ___.", "jajo"),
        p("🍰", "ciasto", Cat.FOOD, "je się na deser", "w cukierni", "słodkie, z kremem", "Na urodziny babcia upiekła ___.", "tort"),
        p("🍲", "zupa", Cat.FOOD, "je się ją łyżką na obiad", "w garnku", "ciepła, w talerzu", "Na pierwsze danie jest gorąca ___."),
        p("☕", "kawa", Cat.FOOD, "pije się ją rano, pobudza", "w filiżance", "czarna i gorąca", "Rano w filiżance paruje ___."),
        p("🥛", "mleko", Cat.FOOD, "pije się je i dodaje do kawy", "w lodówce, w kartonie", "białe", "Krowa daje białe ___."),
        p("🍕", "pizza", Cat.FOOD, "je się ją na ciepło", "w pizzerii", "okrągła, z serem", "Okrągła, z serem i pomidorami – to ___."),
        // kuchnia
        p("🔪", "nóż", Cat.KITCHEN, "kroi się nim", "w szufladzie", "ostry, ma rączkę", "Chleb na kromki kroi ostry ___.", "nożyk"),
        p("🥄", "łyżka", Cat.KITCHEN, "je się nią zupę", "w szufladzie", "ma rączkę i wgłębienie", "Do jedzenia zupy potrzebna jest ___.", "łyżeczka"),
        p("🫖", "czajnik", Cat.KITCHEN, "gotuje się w nim wodę", "na kuchence", "ma dzióbek i rączkę", "Gwiżdże, gdy woda się zagotuje – to ___."),
        p("🍳", "patelnia", Cat.KITCHEN, "smaży się na niej", "na kuchence", "płaska, z długą rączką", "Jajecznicę smaży się – potrzebna jest ___."),
        p("🧂", "sól", Cat.KITCHEN, "soli się nią potrawy", "w solniczce", "biała, drobna", "Biała przyprawa w solniczce to ___."),
        // dom
        p("🛏", "łóżko", Cat.HOME, "śpi się na nim", "w sypialni", "ma materac i pościel", "W nocy śpię – mam wygodne ___."),
        p("🪑", "krzesło", Cat.HOME, "siada się na nim", "przy stole", "ma cztery nogi i oparcie", "Przy stole stoi drewniane ___."),
        p("🚪", "drzwi", Cat.HOME, "wchodzi się przez nie do domu", "w ścianie, przy wejściu", "mają klamkę i zamek", "Ktoś puka – otwieram ___."),
        p("🪟", "okno", Cat.HOME, "patrzy się przez nie, wietrzy pokój", "w ścianie", "ma szybę i ramę", "Przez szybę widać ogród – to ___."),
        p("🔑", "klucz", Cat.HOME, "otwiera się nim zamek", "w kieszeni, na breloku", "mały, metalowy", "Do zamka w drzwiach pasuje ___.", "kluczyk"),
        p("📺", "telewizor", Cat.HOME, "ogląda się na nim wiadomości i filmy", "w pokoju", "ma ekran", "Wieczorem włączam film – oglądam ___."),
        p("📱", "telefon", Cat.HOME, "dzwoni się nim do ludzi", "w kieszeni, w torebce", "płaski, z ekranem", "Dzwonię do córki – biorę ___.", "komórka"),
        p("⏰", "budzik", Cat.HOME, "budzi rano", "przy łóżku", "ma wskazówki albo cyfry", "Rano dzwoni i budzi mnie ___.", "zegar", "zegarek"),
        p("👓", "okulary", Cat.HOME, "zakłada się je, żeby lepiej widzieć", "na nosie, w etui", "mają szkła i zauszniki", "Żeby czytać, zakładam ___."),
        p("🧼", "mydło", Cat.HOME, "myje się nim ręce", "w łazience", "pachnące, pieni się", "Przy umywalce leży pachnące ___."),
        p("✂️", "nożyczki", Cat.HOME, "tnie się nimi papier", "w szufladzie", "mają dwa ostrza", "Papier tną ostre ___."),
        p("🪥", "szczoteczka", Cat.HOME, "myje się nią zęby", "w łazience, w kubku", "ma włosie i rączkę", "Zęby myję – potrzebna mi ___."),
        // ubrania
        p("👟", "buty", Cat.CLOTHES, "zakłada się je na stopy", "w przedpokoju", "mają sznurówki i podeszwę", "Na spacer zakładam wygodne ___.", "but"),
        p("🧦", "skarpetki", Cat.CLOTHES, "zakłada się je na stopy pod buty", "w szufladzie", "miękkie, z bawełny", "Na stopy pod buty zakładam ___.", "skarpety"),
        p("🧤", "rękawiczki", Cat.CLOTHES, "grzeją ręce", "w kieszeni kurtki", "mają palce", "Zimą na ręce zakładam ___."),
        p("🧣", "szalik", Cat.CLOTHES, "grzeje szyję", "na szyi, w szafie", "długi i ciepły", "Zimą szyję grzeje ciepły ___."),
        p("👕", "koszulka", Cat.CLOTHES, "ubiera się ją na siebie", "w szafie", "ma krótkie rękawy", "Bawełniana, z krótkim rękawem – to ___.", "bluzka", "podkoszulek"),
        p("☂️", "parasol", Cat.CLOTHES, "chroni przed deszczem", "w przedpokoju", "rozkłada się go nad głową", "Pada deszcz – otwieram ___.", "parasolka"),
        // pojazdy
        p("🚗", "samochód", Cat.VEHICLE, "jeździ się nim", "na ulicy, w garażu", "ma cztery koła i kierownicę", "Tata prowadzi nowy ___.", "auto"),
        p("🚌", "autobus", Cat.VEHICLE, "wozi wielu ludzi", "na przystanku", "długi, ma wiele okien", "Na przystanek podjeżdża ___."),
        p("🚲", "rower", Cat.VEHICLE, "jeździ się nim, pedałując", "w garażu, na ścieżce", "ma dwa koła i pedały", "Na wycieczkę jadę na dwóch kołach – to ___."),
        p("✈️", "samolot", Cat.VEHICLE, "lata w powietrzu", "na lotnisku", "ma skrzydła", "Nad chmurami leci ___."),
        p("🚂", "pociąg", Cat.VEHICLE, "jeździ po torach", "na dworcu", "ma lokomotywę i wagony", "Na peron wjeżdża ___."),
        // przyroda
        p("☀️", "słońce", Cat.NATURE, "świeci i grzeje", "na niebie", "żółte, okrągłe", "Na niebie świeci jasne ___."),
        p("🌳", "drzewo", Cat.NATURE, "daje cień", "w lesie, w parku", "ma pień, gałęzie i liście", "W parku rośnie wysokie ___."),
        p("🌸", "kwiat", Cat.NATURE, "pięknie pachnie", "w ogrodzie, w wazonie", "ma kolorowe płatki", "W wazonie stoi piękny ___.", "kwiatek"),
        p("🌙", "księżyc", Cat.NATURE, "świeci w nocy", "na niebie", "biały, czasem jak rogalik", "W nocy na niebie świeci ___."),
        p("⛄", "bałwan", Cat.NATURE, "lepi się go zimą ze śniegu", "na podwórku", "trzy kule śniegu, nos z marchewki", "Ze śniegu, z nosem z marchewki – to ___.", "bałwanek"),
        // ciało
        p("👁", "oko", Cat.BODY, "patrzy się nim", "na twarzy", "ma źrenicę i rzęsy", "Widzę, bo mam zdrowe ___."),
        p("👂", "ucho", Cat.BODY, "słyszy się nim", "z boku głowy", "ma małżowinę", "Słucham muzyki – słyszy ją ___."),
        p("👃", "nos", Cat.BODY, "wącha się nim", "na środku twarzy", "ma dwie dziurki", "Zapach kwiatów czuje ___."),
        p("✋", "ręka", Cat.BODY, "trzyma się nią rzeczy", "przy ramieniu", "ma pięć palców", "Ma pięć palców i trzyma kubek – to ___.", "dłoń"),
        p("🦶", "stopa", Cat.BODY, "chodzi się na niej", "na końcu nogi", "ma pięć palców i piętę", "Na końcu nogi jest ___.")
    )

    /** Wszystkie nazwy obrazków (z wariantami) – słownik do rozpoznawania z ograniczonym słownictwem. */
    val ALL_NAMES: List<String> get() = PICS.flatMap { it.names }.distinct()

    fun picByName(n: String): Pic? {
        val k = WordMatcher.normalize(n)
        return PICS.firstOrNull { p -> p.names.any { WordMatcher.normalize(it) == k } }
    }

    // ------------------------------------------------------------------ czasowniki (VNeST)

    /** Czasownik, przykładowe pary (kto, co) i pytania rozszerzające. */
    class Verb(val emoji: String, val verb: String, val form: String, val pairs: List<Pair<String, String>>, val where: String, val why: String)

    val VERBS = listOf(
        Verb("🔪", "kroić", "kroi", listOf("mama" to "chleb", "kucharz" to "mięso", "dziadek" to "jabłko"), "w kuchni", "żeby zrobić kanapki"),
        Verb("☕", "pić", "pije", listOf("babcia" to "herbatę", "dziecko" to "mleko", "sąsiad" to "kawę"), "przy stole", "bo chce mu się pić"),
        Verb("📖", "czytać", "czyta", listOf("dziadek" to "gazetę", "uczeń" to "książkę", "mama" to "list"), "w fotelu", "bo lubi wiedzieć, co słychać"),
        Verb("✍️", "pisać", "pisze", listOf("córka" to "list", "nauczyciel" to "zadanie", "lekarz" to "receptę"), "przy biurku", "żeby nie zapomnieć"),
        Verb("🚗", "prowadzić", "prowadzi", listOf("tata" to "samochód", "kierowca" to "autobus", "maszynista" to "pociąg"), "na ulicy", "bo jedzie do pracy"),
        Verb("🧽", "myć", "myje", listOf("mama" to "naczynia", "syn" to "samochód", "babcia" to "okna"), "w domu", "bo są brudne"),
        Verb("🍲", "gotować", "gotuje", listOf("babcia" to "zupę", "kucharz" to "obiad", "tata" to "jajka"), "w kuchni", "bo goście są głodni"),
        Verb("🎨", "malować", "maluje", listOf("malarz" to "obraz", "dziecko" to "dom", "sąsiad" to "płot"), "na podwórku", "bo chce, żeby było ładnie"),
        Verb("🔧", "naprawiać", "naprawia", listOf("mechanik" to "samochód", "dziadek" to "rower", "hydraulik" to "kran"), "w garażu", "bo się zepsuł"),
        Verb("🛒", "kupować", "kupuje", listOf("mama" to "chleb", "sąsiadka" to "owoce", "dziadek" to "gazetę"), "w sklepie", "bo skończyło się w domu"),
        Verb("💧", "podlewać", "podlewa", listOf("ogrodnik" to "kwiaty", "babcia" to "pomidory", "dziecko" to "trawę"), "w ogrodzie", "bo jest sucho"),
        Verb("🧺", "nieść", "niesie", listOf("listonosz" to "list", "mama" to "zakupy", "kelner" to "talerz"), "po schodach", "bo trzeba to zanieść do domu"),
        Verb("👕", "prasować", "prasuje", listOf("mama" to "koszulę", "dziadek" to "spodnie", "córka" to "sukienkę"), "w pokoju", "bo jutro jest święto"),
        Verb("🍽", "jeść", "je", listOf("dziecko" to "zupę", "pies" to "kość", "dziadek" to "obiad"), "przy stole", "bo jest głodny")
    )

    // ------------------------------------------------------------------ rozbudowywanie odpowiedzi (RET)

    /** Scena: obrazek, czynność oraz pytania kto/gdzie/dlaczego z wyborem z dwóch możliwości (pierwsza poprawna). */
    class Scene(val emoji: String, val action: String, val who: Pair<String, String>, val where: Pair<String, String>, val why: Pair<String, String>) {
        val step1 get() = "${who.first.cap()} $action."
        val step2 get() = "${who.first.cap()} $action ${where.first}."
        val step3 get() = "${who.first.cap()} $action ${where.first}, ${why.first}."
    }

    private fun String.cap() = replaceFirstChar { it.uppercase() }

    val SCENES = listOf(
        Scene("👨‍🍳🍲", "gotuje zupę", "kucharz" to "listonosz", "w kuchni" to "w lesie", "bo goście są głodni" to "bo pada śnieg"),
        Scene("👵🌸", "podlewa kwiaty", "babcia" to "kierowca", "w ogrodzie" to "w autobusie", "bo jest gorąco" to "bo jest późno"),
        Scene("👨‍🔧🚗", "naprawia samochód", "mechanik" to "fryzjer", "w warsztacie" to "w kościele", "bo się zepsuł" to "bo jest niedziela"),
        Scene("👧📖", "czyta książkę", "dziewczynka" to "rybak", "w bibliotece" to "na basenie", "bo lubi bajki" to "bo boli ją ząb"),
        Scene("👴🎣", "łowi ryby", "dziadek" to "lekarz", "nad jeziorem" to "w sklepie", "bo chce zrobić kolację" to "bo zgubił klucze"),
        Scene("👩‍⚕️💉", "robi zastrzyk", "pielęgniarka" to "piekarz", "w przychodni" to "na plaży", "bo pacjent jest chory" to "bo jest wesoło"),
        Scene("👨🏃", "biegnie", "mężczyzna" to "kot", "w parku" to "w łóżku", "bo spieszy się na autobus" to "bo jest zmęczony"),
        Scene("👩🛒", "robi zakupy", "kobieta" to "pies", "w sklepie" to "na dachu", "bo lodówka jest pusta" to "bo świeci słońce"),
        Scene("👦⚽", "gra w piłkę", "chłopiec" to "dziadek", "na boisku" to "w kuchni", "bo ma wolne" to "bo jest chory"),
        Scene("👨‍🌾🚜", "jedzie traktorem", "rolnik" to "aktor", "po polu" to "po sklepie", "bo zaczyna się żniwa" to "bo ma urodziny"),
        Scene("👩‍🍳🍰", "piecze ciasto", "mama" to "listonosz", "w kuchni" to "w samochodzie", "bo są urodziny" to "bo pada deszcz"),
        Scene("👮🚦", "kieruje ruchem", "policjant" to "kucharz", "na skrzyżowaniu" to "w kuchni", "bo zepsuły się światła" to "bo jest głodny")
    )

    // ------------------------------------------------------------------ odmiana

    /** Zadanie na odmianę: zachęta, poprawne formy, formy błędne (do rozpoznania pomyłki). */
    class Inflect(val group: String, val prompt: String, val answers: List<String>, val wrong: List<String>)

    private fun i(g: String, pr: String, ans: String, wrong: String) =
        Inflect(g, pr, ans.split("|"), wrong.split("|"))

    val INFLECT = listOf(
        // czas
        i("Czas", "Dziś czytam. Wczoraj…", "czytałem|czytałam", "czytam|czytać|będę"),
        i("Czas", "Dziś piszę. Wczoraj…", "pisałem|pisałam", "piszę|pisać"),
        i("Czas", "Dziś gotuję. Wczoraj…", "gotowałem|gotowałam", "gotuję|gotować"),
        i("Czas", "Dziś idę. Wczoraj…", "szedłem|szłam", "idę|iść"),
        i("Czas", "Dziś jem. Jutro…", "zjem|będę jeść|będę jadł|będę jadła", "jem|jadłem|jadłam"),
        i("Czas", "Dziś śpię. Jutro…", "będę spać|będę spał|będę spała|wyśpię", "spałem|śpię"),
        i("Czas", "Teraz piję. Wczoraj…", "piłem|piłam", "piję|pić"),
        i("Czas", "Teraz pracuję. Jutro…", "będę pracować|będę pracował|będę pracowała", "pracowałem|pracuję"),
        // osoba
        i("Osoba", "Ja idę, a ty…", "idziesz", "idę|idzie|iść"),
        i("Osoba", "Ja mówię, a on…", "mówi", "mówię|mówisz"),
        i("Osoba", "Ja piszę, a my…", "piszemy", "piszę|pisze"),
        i("Osoba", "Ja mam, a oni…", "mają", "mam|ma"),
        // liczba
        i("Liczba", "Jeden kot, dwa…", "koty", "kot|kotów|kota"),
        i("Liczba", "Jeden dom, trzy…", "domy", "dom|domów"),
        i("Liczba", "Jedna ręka, dwie…", "ręce", "ręka|rąk|ręki"),
        i("Liczba", "Jeden pies, pięć…", "psów", "psy|pies"),
        i("Liczba", "Jedno jabłko, dwa…", "jabłka", "jabłko|jabłek"),
        i("Liczba", "Jedno dziecko, dwoje…", "dzieci", "dziecko|dziecka"),
        // przypadki
        i("Przypadek", "To jest kot. Widzę…", "kota", "kot|kotem|kotu"),
        i("Przypadek", "To jest mama. Idę z…", "mamą", "mama|mamę|mamy"),
        i("Przypadek", "To jest dom. Wracam do…", "domu", "dom|domem"),
        i("Przypadek", "To jest woda. Piję…", "wodę", "woda|wodą|wody"),
        i("Przypadek", "To jest brat. Dzwonię do…", "brata", "brat|bratem"),
        i("Przypadek", "To jest sklep. Jestem w…", "sklepie", "sklep|sklepu"),
        i("Przypadek", "To jest lekarz. Rozmawiam z…", "lekarzem", "lekarz|lekarza"),
        i("Przypadek", "To jest herbata. Nie ma…", "herbaty", "herbata|herbatę"),
        i("Przypadek", "To jest Warszawa. Jadę do…", "Warszawy", "Warszawa|Warszawie")
    )

    // ------------------------------------------------------------------ drille (apraksja)

    /**
     * Słowa do drilli (własne), według pierwszej głoski. Do nich dochodzą pasujące słowa z [WordSets].
     * Zestawy po 10 słów, od jednosylabowych do wielosylabowych.
     */
    private val DRILL_POOL = mapOf(
        "p" to "pan pies pas płot pot puch pień pióro pole pani pasek paczka pudełko pomidor parasol poduszka papuga pantofel podłoga pomarańcza paluszek piekarnia",
        "b" to "but bal bas bok bób bank bitwa butla babka bałwan beczka bluzka banan budzik balkon bocian borówka biedronka bułeczka bananowy batonik buraczki",
        "m" to "mak mur miś mam miód most mama mapa mleko masło miska mucha młotek motyl medal motocykl marchewka maszyna malina melodia muzyka mandarynka",
        "t" to "tak ton tor tort tam tata teczka tama taca torba talerz telefon tablica tulipan taksówka temperatura telewizor truskawka",
        "d" to "dom dym dąb dach dar duch dzwon dama dynia deska droga dziadek dywan delfin dworzec domowy dorosły dyrektor dzwonek",
        "k" to "kot koc kosz kot kran kran kawa kura kosa kapeć kartka kubek kogut kotlet koszyk kanapa kapusta kalendarz kolorowy kukurydza",
        "g" to "gol gaz góra gęś gąbka garnek gazeta głowa gitara gołąb gruszka grzebień garaż gimnastyka gotowanie gumka",
        "f" to "fala fotel farba film figa foka firma fartuch fasola fontanna fryzjer festyn futerał filiżanka fotograf",
        "w" to "wóz wąs wór woda waga wata wazon worek widelec wiadro walizka wiewiórka wisienka winogrono wiatrak wakacje",
        "s" to "sok ser sen sad sowa sanki sałata serce sosna sukienka samolot sandały samochód słonecznik spodnie skarpetka",
        "l" to "las lot lód lampa lala lato lody lustro lekarz lisek latarka lodówka lokomotywa listonosz",
        "ch" to "chleb chór chmura chata chusta chomik chorągiew chodnik chustka choinka chryzantema"
    )

    val DRILL_SOUNDS = DRILL_POOL.keys.toList()

    /** Zestawy po 10 słów dla głoski: najpierw jednosylabowe, potem dwu-, potem wielosylabowe. */
    fun drillSets(sound: String): List<List<String>> {
        val fromSets = WordSets.SETS.flatMap { it.words }.filter { !it.contains(' ') }
        val pool = (DRILL_POOL[sound].orEmpty().split(" ") + fromSets)
            .map { it.lowercase() }
            .filter { it.isNotBlank() && startsWithSound(it, sound) }
            .distinct()
        fun syl(w: String) = VoiceAnalysis.syllabify(w).size.coerceAtLeast(1)
        val out = ArrayList<List<String>>()
        for (group in listOf(pool.filter { syl(it) == 1 }, pool.filter { syl(it) == 2 }, pool.filter { syl(it) >= 3 })) {
            group.chunked(10).filter { it.size >= 6 }.forEach { out.add(it) }
        }
        return out
    }

    private fun startsWithSound(w: String, s: String): Boolean = when (s) {
        "s" -> w.startsWith("s") && !w.startsWith("sz") && !w.startsWith("si")
        "c" -> w.startsWith("c") && !w.startsWith("ch") && !w.startsWith("cz")
        "d" -> w.startsWith("d") && !w.startsWith("dz") && !w.startsWith("dż") && !w.startsWith("dź")
        "k" -> w.startsWith("k")
        else -> w.startsWith(s)
    }

    fun drillTitle(set: List<String>): String {
        val s = VoiceAnalysis.syllabify(set.first()).size
        return when { s <= 1 -> "jednosylabowe"; s == 2 -> "dwusylabowe"; else -> "dłuższe" }
    }

    // ------------------------------------------------------------------ słowa i frazy do „patrz, słuchaj, mów razem”

    val IMITATE = listOf(
        "mama", "tata", "dom", "woda", "pa pa", "dobrze", "nie wiem", "tak", "nie", "dziękuję",
        "dzień dobry", "do widzenia", "proszę", "poproszę wodę", "jestem zmęczony", "boli mnie głowa",
        "chcę pić", "gdzie są okulary", "pomóż mi", "zadzwoń do mnie", "dobranoc", "smacznego"
    )

    // ------------------------------------------------------------------ terapia melodyczna (MIT)

    /** Zwrot do śpiewania na dwóch dźwiękach i pytanie, na które jest odpowiedzią. */
    class MitPhrase(val phrase: String, val question: String)

    val MIT = listOf(
        MitPhrase("dzień dobry", "Co mówisz, gdy rano kogoś spotykasz?"),
        MitPhrase("dziękuję bardzo", "Co mówisz, gdy ktoś ci pomoże?"),
        MitPhrase("poproszę wodę", "Co mówisz, gdy chce ci się pić?"),
        MitPhrase("dobranoc", "Co mówisz wieczorem przed snem?"),
        MitPhrase("do widzenia", "Co mówisz, gdy wychodzisz?"),
        MitPhrase("smacznego", "Co mówisz przed obiadem?"),
        MitPhrase("jestem głodny", "Co powiesz, gdy chcesz jeść?"),
        MitPhrase("pomóż mi proszę", "Jak poprosisz o pomoc?"),
        MitPhrase("gdzie jest łazienka", "Jak zapytasz o łazienkę?"),
        MitPhrase("zadzwoń do mnie", "Co powiesz, gdy chcesz, żeby ktoś zadzwonił?"),
        MitPhrase("jestem zmęczony", "Co powiesz, gdy chcesz odpocząć?"),
        MitPhrase("kocham was bardzo", "Co powiesz rodzinie na pożegnanie?"),
        MitPhrase("otwórz okno", "Jak poprosisz o świeże powietrze?"),
        MitPhrase("boli mnie głowa", "Co powiesz lekarzowi, gdy boli cię głowa?"),
        MitPhrase("chcę herbaty", "Co powiesz, gdy masz ochotę na herbatę?"),
        MitPhrase("idę na spacer", "Co powiesz, gdy wychodzisz się przejść?")
    )

    // ------------------------------------------------------------------ skrypty

    class Script(val title: String, val text: String)

    val DEFAULT_SCRIPTS = listOf(
        Script("Przedstawiam się", "Dzień dobry. Nazywam się [imię]. Miałem udar i mówię wolniej. Proszę o chwilę cierpliwości."),
        Script("Telefon do przychodni", "Dzień dobry. Chciałbym umówić wizytę u lekarza. Najlepiej w tym tygodniu, rano. Dziękuję bardzo."),
        Script("W sklepie", "Dzień dobry. Poproszę chleb, masło i mleko. Ile płacę? Dziękuję, do widzenia."),
        Script("Prośba o pomoc", "Przepraszam, czy może mi pan pomóc? Nie mogę znaleźć przystanku. Dziękuję za pomoc."),
        Script("O moim dniu", "Rano wstałem i zjadłem śniadanie. Potem ćwiczyłem mowę. Po obiedzie poszedłem na spacer.")
    )

    // ------------------------------------------------------------------ tablica komunikacyjna

    val BOARD = listOf(
        "👍" to "Tak", "👎" to "Nie", "🤷" to "Nie wiem", "🔁" to "Powtórz, proszę",
        "⏳" to "Poczekaj, mówię wolno", "📝" to "Napisz to, proszę", "🥤" to "Chce mi się pić", "🍽" to "Jestem głodny",
        "🚻" to "Muszę do toalety", "🤕" to "Boli mnie", "😴" to "Jestem zmęczony", "🥶" to "Zimno mi",
        "🥵" to "Gorąco mi", "💊" to "Moje leki", "👓" to "Podaj okulary", "📞" to "Zadzwoń do rodziny",
        "🆘" to "Pomóż mi", "🚶" to "Chcę na spacer", "📺" to "Włącz telewizor", "🙏" to "Dziękuję",
        "❤️" to "Kocham cię", "😊" to "Dobrze się czuję", "😟" to "Źle się czuję", "🏠" to "Chcę do domu"
    )

    const val CARD_TEXT = "Miałem udar. Mam kłopot z mówieniem (afazję).\n\n" +
        "Rozumiem więcej, niż mogę powiedzieć.\n\n" +
        "Proszę: mów wolno, krótkimi zdaniami, daj mi czas na odpowiedź. " +
        "Możesz pytać tak/nie albo pokazać na kartce."

    // ------------------------------------------------------------------ porady dla opiekuna

    val CAREGIVER_TIPS = listOf(
        "🐢 Mów wolniej i krótkimi zdaniami – jedna myśl w jednym zdaniu.",
        "⏳ Czekaj na odpowiedź. Policz w myślach do 10, zanim podpowiesz.",
        "❓ Zadawaj pytania, na które można odpowiedzieć „tak” albo „nie”, albo daj wybór z dwóch: „Herbata czy kawa?”.",
        "✋ Nie kończ zdań za chorego, chyba że o to prosi. Podpowiedz najpierw pierwszą głoskę, a nie całe słowo.",
        "🖼 Pokazuj rzeczy, gesty, obrazki, pisz kluczowe słowa na kartce.",
        "🔇 Rozmawiajcie w ciszy – wyłącz telewizor i radio.",
        "🧑 Mów jak do dorosłego – kłopot z mową to nie kłopot z rozumem.",
        "👏 Chwal za próbę, nie tylko za sukces. Nie poprawiaj każdego błędu.",
        "😴 Ćwiczcie krótko i często – zmęczenie szybko pogarsza mowę.",
        "✅ Sprawdzaj, czy dobrze rozumiesz: „Chodzi ci o lekarza – tak?”.",
        "📒 Prowadźcie zeszyt: słowa, które wracają, i sytuacje, w których jest trudno – pokażcie logopedzie."
    )

    // ------------------------------------------------------------------ rozumienie

    /** Pytania tak/nie (odpowiedź poprawna). */
    val YES_NO = listOf(
        "Czy ryba pływa?" to true, "Czy kot szczeka?" to false, "Czy śnieg jest zimny?" to true,
        "Czy jabłko jest zwierzęciem?" to false, "Czy w nocy świeci słońce?" to false, "Czy chleb się je?" to true,
        "Czy samochód ma koła?" to true, "Czy krowa daje mleko?" to true, "Czy kamień pływa po wodzie?" to false,
        "Czy latem jest ciepło?" to true, "Czy nożem się pije?" to false, "Czy ptaki mają skrzydła?" to true,
        "Czy w zimie rosną truskawki w ogrodzie?" to false, "Czy parasol chroni przed deszczem?" to true,
        "Czy cytryna jest słodka?" to false, "Czy w tygodniu jest siedem dni?" to true,
        "Czy pies ma cztery łapy?" to true, "Czy telewizor je obiad?" to false,
        "Czy woda jest mokra?" to true, "Czy ziemniaki rosną na drzewie?" to false,
        "Czy przed jedzeniem myjemy ręce?" to true, "Czy budzik budzi rano?" to true,
        "Czy słoń jest mniejszy niż mysz?" to false, "Czy okulary zakłada się na nos?" to true
    )

    // ------------------------------------------------------------------ czytanie

    /** Zdanie z luką i dwie formy do wyboru (pierwsza poprawna). */
    val HOMOPHONES = listOf(
        Triple("Latem jedziemy nad ___.", "morze", "może"),
        Triple("Jutro ___ będzie padać.", "może", "morze"),
        Triple("Na kanapie śpi ___.", "kot", "kod"),
        Triple("Wpisz ___ do domofonu.", "kod", "kot"),
        Triple("W szklance pływa ___.", "lód", "lud"),
        Triple("W lesie rośnie wysoki ___.", "buk", "bóg"),
        Triple("Zakładam lewy ___.", "but", "bud"),
        Triple("Po deszczu płynie ___.", "rzeka", "żeka"),
        Triple("Wchodzimy na wysoką ___.", "górę", "gurę"),
        Triple("Kupiłem świeży ___.", "chleb", "hleb"),
        Triple("Piszę list ___.", "ołówkiem", "ołufkiem"),
        Triple("W stawie skacze ___.", "żaba", "rzaba"),
        Triple("Na drzewie siedzi ___.", "wróbel", "wrubel"),
        Triple("Dziecko je ___.", "lody", "lodi"),
        Triple("Na niebie są ___.", "chmury", "hmury"),
        Triple("Zimą pada ___.", "śnieg", "śnięg")
    )

    // ------------------------------------------------------------------ wyraźna mowa krok po kroku (dyzartria)

    enum class ClearLevel(val icon: String, val title: String, val selfCheck: Boolean, val sentences: Boolean) {
        WORDS("🔤", "Słowa", false, false),
        PHRASES("💬", "Krótkie zwroty", false, true),
        SENTENCES("📝", "Zdania", false, true),
        PARAGRAPH("📄", "Akapit", false, true),
        PICTURE("🖼", "Opis obrazka", true, false),
        TALK("🗣", "Rozmowa", true, false)
    }

    val CLEAR_ITEMS: Map<ClearLevel, List<String>> = mapOf(
        ClearLevel.WORDS to listOf("woda", "herbata", "lekarz", "telefon", "okulary", "spacer", "łazienka", "obiad",
            "pomoc", "rodzina", "apteka", "kolacja"),
        ClearLevel.PHRASES to listOf("dzień dobry", "dziękuję bardzo", "proszę wody", "nie wiem", "zadzwoń do mnie",
            "jestem zmęczony", "do zobaczenia", "chcę odpocząć", "gdzie jest pilot", "otwórz okno"),
        ClearLevel.SENTENCES to listOf("Poproszę szklankę ciepłej wody.", "Chciałbym dziś wyjść na krótki spacer.",
            "Proszę mówić trochę wolniej.", "Zadzwonię do córki po obiedzie.", "Gdzie położyłem moje okulary?",
            "Jutro mam wizytę u lekarza.", "Czy możesz zamknąć drzwi?", "Na obiad zjem zupę pomidorową.",
            "Dzisiaj czuję się dużo lepiej.", "Wieczorem obejrzę wiadomości."),
        ClearLevel.PARAGRAPH to listOf(
            "Rano wstałem wcześnie. Zjadłem śniadanie i wypiłem herbatę. Potem poszedłem na krótki spacer do parku.",
            "Dzisiaj odwiedziła mnie córka. Przyniosła świeże bułki i owoce. Długo rozmawialiśmy przy stole.",
            "W sobotę pojedziemy na działkę. Posadzimy pomidory i podlejemy kwiaty. Wieczorem zrobimy ognisko.",
            "W przychodni było dużo ludzi. Czekałem na swoją kolej prawie godzinę. Lekarz powiedział, że jest lepiej."),
        ClearLevel.PICTURE to listOf("👨‍🍳🍲", "👵🌸", "👴🎣", "👩🛒", "👦⚽", "👩‍🍳🍰"),
        ClearLevel.TALK to listOf("Opowiedz, co dziś jadłeś i co ci najbardziej smakowało.",
            "Opowiedz o swoim ulubionym miejscu.", "Jak wyglądał twój poranek?", "Opowiedz o kimś z rodziny.",
            "Co chciałbyś robić w weekend?")
    )

    const val CLEAR_PASS_PCT = 80.0

    fun clearKey(lv: ClearLevel) = "STROKE_CLEAR_${lv.name}"

    // ------------------------------------------------------------------ klucze historii

    const val K_NAMING = "STROKE_NAMING"
    const val K_SFA = "STROKE_SFA"
    const val K_PCA = "STROKE_PCA"
    const val K_VNEST = "STROKE_VNEST"
    const val K_RET = "STROKE_RET"
    const val K_INFLECT = "STROKE_INFLECT"
    const val K_DRILL = "STROKE_DRILL"
    const val K_IMITATE = "STROKE_IMITATE"
    const val K_MIT = "STROKE_MIT"
    const val K_AUTO = "STROKE_AUTO"
    const val K_SCRIPT = "STROKE_SCRIPT"
    const val K_COMPREHEND = "STROKE_COMPREHEND"
    const val K_READ = "STROKE_READ"
    const val K_WRITE = "STROKE_WRITE"
}
