package pl.treningwymowy.app

/** Treści zadań mowy spontanicznej. */
object SpontaneousContent {

    /** Sekcje menu (w kolejności). */
    class Section(val title: String, val info: String)
    val SECTIONS = mapOf(
        "basic" to Section("Podstawy", ""),
        "clear" to Section("Mów jasno i na luzie", "Gotowe plany wypowiedzi i zabawy na myślenie w biegu. Nie musi być idealnie – ma być jasno."),
        "story" to Section("Opowiadanie", "Jak zacząć, żeby słuchacz chciał słuchać dalej, i jak sprawić, by zobaczył to, o czym mówisz."),
        "talk" to Section("Rozmowa", "Przedstawianie się, pogawędka, dobre pytania, słuchanie ze zrozumieniem i spokojna rozmowa o tym, co przeszkadza."),
        "humor" to Section("Z humorem", "Humor zbliża ludzi. Tu ćwiczysz pomysły i wyczucie chwili – pauzę przed puentą."),
        "public" to Section("Wystąpienia", "Jak zacząć i jak skończyć, główny przekaz w jednym zdaniu, pytania z sali i prosty język – na wzór „Mówcy doskonałego”."),
        "memory" to Section("Słowa i pamięć", "Szukanie słów, pamięć słuchowa i mowa automatyczna – pomocne m.in. po udarze i przy kłopotach ze znajdowaniem słów.")
    )

    enum class Task(val title: String, val icon: String, val instruction: String, val section: String = "basic") {
        FREE("Wolny temat (free style)", "🎙",
            "Wymyśl własny temat i opowiedz o nim – tyle, ile chcesz (do 5 minut). Potem dostaniesz analizę wypowiedzi."),
        QUESTION("Pytania otwarte", "💬",
            "Odpowiedz na pytanie pełnymi zdaniami. Mów spokojnie, około minuty."),
        STORY3("Historyjka z trzech słów", "🧩",
            "Wymyśl krótką historyjkę, w której użyjesz wszystkich trzech słów."),
        PICTURE("Opis obrazka", "🖼",
            "Opisz zdjęcie: kto lub co na nim jest, co się dzieje, gdzie to jest, jakie są kolory."),
        CATEGORY("Wymień jak najwięcej", "⏱",
            "Masz minutę. Wymieniaj jak najwięcej różnych słów z kategorii."),
        RETELL("Opowiedz własnymi słowami", "📖",
            "Posłuchaj historyjki, a potem opowiedz ją własnymi słowami."),
        // --- mów jasno i na luzie ---
        STRUCTURE("Mów według planu", "🧭",
            "Mów krok po kroku według planu. Gdy przechodzisz do kolejnego kroku, naciśnij duży przycisk.", "clear"),
        SELL("Sprzedaj to!", "🛒",
            "Przekonaj tę osobę do zakupu: jaki ma problem, jak go rozwiąże ta rzecz i co dzięki temu zyska.", "clear"),
        BREVITY("Krócej i krócej", "✂️",
            "Powiedz to samo trzy razy: najpierw w ok. 50 słowach, potem w 25, na koniec w 12.", "clear"),
        SUMMARY("Krótko mówiąc", "🎯",
            "Posłuchaj rozwlekłej wypowiedzi. Streść ją jednym zdaniem, zaczynając od „Krótko mówiąc…”.", "clear"),
        BREATH("Oddech przed odpowiedzią", "🌬",
            "Po pytaniu nie zaczynaj od razu. Naciśnij przycisk, weź spokojny wdech nosem i dopiero wtedy odpowiedz – bez „yyy” na początku.", "clear"),
        SIMILAR("Co je łączy?", "🔗",
            "Dwie rzeczy, które nic ze sobą nie łączy. Znajdź jak najwięcej podobieństw – śmiało, im zabawniej, tym lepiej: „Oba…”, „Tak samo jak…”.", "clear"),
        FLOW("Strumień myśli", "🌊",
            "Mów przez około minutę o tym, co widzisz, słyszysz i myślisz – tu i teraz. Nie zatrzymuj się i nie oceniaj, liczy się płynność.", "clear"),
        EXPLAIN("Wyjaśnij prosto", "🧭",
            "Wyjaśnij codzienną czynność tak, żeby zrozumiał ją ktoś, kto robi to pierwszy raz. Najpierw w jednym zdaniu o co chodzi, potem kroki po kolei.", "clear"),
        WRONG_NAME("Zła nazwa", "🙃",
            "Na ekranie pojawiają się przedmioty. Nazwij każdy szybko i ŹLE – byle jak, byle nie prawdziwą nazwą.", "clear"),
        // --- opowiadanie ---
        SPINE("Oś opowieści", "🪢",
            "Opowiedz bajkę, zaczynając każdą część od podanych słów. Przyciskiem przechodzisz dalej.", "story"),
        WORD_INJECT("Niespodziewane słowo", "🎲",
            "Opowiadaj historię na podany temat. Co 20 sekund pojawi się nowe słowo – wpleć je w opowieść, nawet jeśli nie pasuje!", "story"),
        STORY_START("Dokończ historię", "📖",
            "Masz pierwsze zdanie historii. Opowiadaj dalej – co się stało, kto się pojawił, jak to się skończyło.", "story"),
        MORAL("Historia z morałem", "💡",
            "Opowiedz prawdziwą historię w trzech krokach: co się wydarzyło, co się przez to zmieniło i jaki z tego wniosek. Przyciskiem przechodzisz dalej.", "story"),
        OPENING("Mocny początek", "🎬",
            "Masz 30 sekund na początek opowieści. Zacznij od razu od sceny – bez „Dzień dobry, chciałbym opowiedzieć…”.", "story"),
        SENSES("Film w głowie", "👁",
            "Opisz wspomnienie tak, żeby słuchacz je zobaczył, usłyszał, poczuł zapach, smak i dotyk.", "story"),
        // --- rozmowa ---
        COMPLIMENT("Przyjmij komplement", "🌷",
            "Ktoś mówi Ci komplement. Podziękuj, nie zbywaj go („e tam”, „to nic takiego”) i pociągnij rozmowę jednym zdaniem.", "talk"),
        PRAISE("Pochwal konkretnie", "👏",
            "Pochwal kogoś konkretnie: co dokładnie zrobił i co to dla Ciebie znaczyło. Zamiast „super” – „Dzięki temu, że…”.", "talk"),
        INTRODUCE("Przedstaw się", "👋",
            "Wyobraź sobie sytuację i zacznij rozmowę: pierwsze zdanie, przedstaw się i powiedz, o co chodzi. Głośno i pewnie.", "talk"),
        YES_AND("Tak, i…", "🤝",
            "Posłuchaj pomysłu. Przyjmij go, zaczynając od „Tak, i…”, i dodaj coś od siebie. Bez „ale”!", "talk"),
        SMALL_TALK("Pogawędka", "☕",
            "Ktoś zagaduje. Nie odbijaj jak lustro – dorzuć coś od siebie i zakończ pytaniem, które otwiera rozmowę.", "talk"),
        OPEN_QUESTION("Pytanie, które otwiera", "❓",
            "Zamień nudne pytanie na takie, po którym rozmówca opowie historię. Nie zaczynaj od „czy”.", "talk"),
        RALLY("Odbij piłeczkę", "🎾",
            "Rozmowa jest jak tenis. Posłuchaj, co mówi rozmówca: zareaguj, dorzuć coś od siebie i odbij pytaniem. Przyciskiem przechodzisz dalej.", "talk"),
        PARAPHRASE("Czy dobrze rozumiem?", "👂",
            "Posłuchaj rozmówcy. Oddaj sens jego słów własnymi słowami („Jeśli dobrze rozumiem…”) i zadaj jedno pytanie, które pogłębia temat.", "talk"),
        CALM_REPLY("Spokojnie pod ostrzałem", "🥋",
            "Ktoś jest zdenerwowany. Odpowiedz spokojnie, krok po kroku – przyciskiem przechodzisz do kolejnego kroku.", "talk"),
        NAME("Zapamiętaj imię", "📛",
            "Ktoś się przedstawia. Odpowiedz, używając jego imienia, nawiąż do tego, co powiedział, i zadaj pytanie. Imię powtórzone na głos łatwiej zapamiętać.", "talk"),
        JOIN("Dołącz do rozmowy", "🙋",
            "Obok rozmawia grupa ludzi. Włącz się: komentarz albo pytanie do tematu, przedstaw się i zapytaj, czy możesz dołączyć. Przyciskiem przechodzisz dalej.", "talk"),
        GOODBYE("Zakończ z wdziękiem", "👋",
            "Zakończ rozmowę tak, by zostawić dobre wrażenie: sygnał końca, wspólny temat na później, coś miłego i umówienie się na kontakt. Przyciskiem przechodzisz dalej.", "talk"),
        I_MESSAGE("Powiedz, co Ci przeszkadza", "🕊",
            "Powiedz spokojnie, co Ci przeszkadza: co się stało, jak się z tym czujesz i o co prosisz. Bez oskarżeń. Przyciskiem przechodzisz dalej.", "talk"),
        // --- humor ---
        HUMOR("Z przymrużeniem oka", "😄",
            "Powiedz coś zabawnego o codziennej sprawie: najpierw prawda, potem za co jej nie znosisz, a na koniec – za co ją uwielbiasz.", "humor"),
        PUNCHLINE("Pauza przed puentą", "⏸",
            "Przeczytaj żart. Przed puentą (pogrubioną) zrób krótką pauzę, a puentę powiedz wyraźnie i nie ciszej.", "humor"),
        // --- wystąpienia ---
        OPEN_STYLE("Otwarcie w stylu…", "🎬",
            "Zacznij krótkie wystąpienie (30–60 s) na podany temat w wylosowanym stylu otwarcia. Analiza AI oceni, czy styl było słychać.", "public"),
        CLOSE_STYLE("Zakończenie w stylu…", "🏁",
            "Powiedz samo zakończenie wystąpienia (30–60 s) na podany temat w wylosowanym stylu – tak, żeby słuchacze je zapamiętali.", "public"),
        MAIN_MESSAGE("Główny przekaz", "📌",
            "Mów na temat przez około minutę, a na koniec podaj sedno w jednym zdaniu, zaczynając od „Krótko mówiąc…”.", "public"),
        AUDIENCE_Q("Pytanie z sali", "🙋",
            "Właśnie skończyłeś wystąpienie i ktoś z sali zadaje pytanie. Odpowiedz tak, jak radzi podpowiedź dla tego rodzaju pytania.", "public"),
        PLAIN("Prosto zamiast żargonu", "🗣",
            "Przeczytaj w myślach urzędowe, napuszone zdanie i powiedz to samo prostymi słowami – tak, jak powiedziałbyś sąsiadowi.", "public"),
        // --- słowa i pamięć ---
        LETTER("Słowa na literę", "🔤",
            "Masz minutę. Wymieniaj jak najwięcej różnych słów zaczynających się na podaną literę. Bez imion i nazw własnych.", "memory"),
        SPAN("Coraz dłuższe zdania", "🧠",
            "Posłuchaj zdania i powtórz je dokładnie. Po udanej próbie zdanie się wydłuża. Dwie nieudane próby z rzędu kończą ćwiczenie.", "memory"),
        AUTOMATIC("Mowa automatyczna", "🔁",
            "Wymień po kolei to, o co prosi zadanie – albo dokończ przysłowie. To mowa „z pamięci”, bez szukania słów.", "memory")
    }

    /** Zadania z planem wypowiedzi zaznaczanym przyciskiem (kroki). */
    val STEP_TASKS = setOf(Task.STRUCTURE, Task.SELL, Task.SPINE, Task.CALM_REPLY, Task.HUMOR, Task.RALLY, Task.I_MESSAGE, Task.MORAL,
        Task.JOIN, Task.GOODBYE)

    // ------------------------------------------------- imię, dołączenie, pożegnanie

    /** (imię, jak się przedstawia) – lektor czyta, użytkownik odpowiada z imieniem. */
    val NAME_INTROS = listOf(
        "Halina" to "Dzień dobry, jestem Halina. Prowadzę kwiaciarnię na rogu.",
        "Marek" to "Cześć, mam na imię Marek. Wprowadziłem się niedawno pod siódemkę.",
        "Zofia" to "Miło mi, Zofia. Uczę angielskiego w szkole przy parku.",
        "Tomasz" to "Tomasz jestem. Przyjechałem tu na wakacje z Wrocławia.",
        "Krystyna" to "Dzień dobry, Krystyna. Chodzę na te zajęcia od roku i bardzo je lubię.",
        "Paweł" to "Cześć, jestem Paweł, kuzyn Ani. Gram z nią czasem w szachy.",
        "Barbara" to "Barbara, bardzo mi miło. Ten ogródek obok jest mój.",
        "Andrzej" to "Andrzej jestem, mieszkam piętro wyżej. Pewnie słyszy pan czasem mojego psa.",
        "Ewa" to "Dzień dobry, mam na imię Ewa. Pracuję w bibliotece i organizuję tam spotkania.",
        "Jerzy" to "Jerzy, emerytowany kolejarz. Lubię opowiadać o starych pociągach.",
        "Magda" to "Hej, jestem Magda. Pierwszy raz przyszłam na ten spacer z przewodnikiem.",
        "Stanisław" to "Stanisław, miło mi. Od lat zbieram grzyby w tych lasach."
    )
    val JOIN_SITUATIONS = listOf(
        "Na imieninach u sąsiadki kilka osób rozmawia o wakacjach nad morzem.",
        "W poczekalni dwie panie dyskutują o nowym rozkładzie autobusów.",
        "Na spotkaniu w klubie seniora grupa rozmawia o ulubionych przepisach na ciasto.",
        "Na weselu przy stole kilka osób wspomina, jak się poznali młodzi.",
        "Przed kościołem sąsiedzi rozmawiają o remoncie ulicy.",
        "Na działkach kilka osób porównuje swoje pomidory.",
        "Na wycieczce grupa rozmawia o tym, gdzie zjeść obiad.",
        "W pracy przy kawie koledzy rozmawiają o wczorajszym meczu."
    )
    val JOIN_STEPS = listOf("Komentarz albo pytanie do tematu rozmowy", "Przedstaw się", "Zapytaj, czy możesz dołączyć")
    val JOIN_ASK = listOf("przyłączyć", "przyłączę", "dołączyć", "dołączę", "dosiąść", "dosiądę", "nie przeszkadzam",
        "nie macie nic przeciwko", "nie mają państwo nic przeciwko", "mogę z wami", "mogę z państwem", "pozwolicie", "pozwolą państwo")
    val GOODBYE_SITUATIONS = listOf(
        "Rozmawiasz z sąsiadką na klatce schodowej, a za chwilę musisz wyjść do lekarza.",
        "Na przyjęciu długo rozmawiasz z nowo poznaną osobą, a chcesz jeszcze przywitać się z gospodarzem.",
        "Kolega dzwoni i opowiada o wakacjach, a Ty musisz już kończyć – obiad na gazie.",
        "Po zajęciach rozmawiasz z osobą, która też lubi wędkowanie; zaraz odjeżdża Twój autobus.",
        "Spotkałeś na targu dawnego znajomego ze szkoły; śpieszysz się na pociąg.",
        "W poczekalni rozmawiałeś z sympatyczną panią, a właśnie wywołują Twoje nazwisko."
    )
    val GOODBYE_STEPS = listOf("Sygnał końca – np. „Bardzo miło mi się rozmawiało…”", "Wspólny temat na później – do czego wrócicie",
        "Coś miłego na koniec", "Jak się skontaktujecie – „Zadzwonię…”, „Do zobaczenia w…”")
    val END_SIGNALS = listOf("miło", "fajnie się", "dobrze się rozmawiało", "muszę już", "muszę lecieć", "muszę iść", "uciekam",
        "na mnie już czas", "będę leciał", "będę leciała", "pora na mnie", "niestety muszę")
    val CONTACT_WORDS = listOf("do zobaczenia", "do usłyszenia", "zadzwonię", "zadzwoń", "napiszę", "napisz", "spotkamy",
        "zobaczymy się", "umówmy", "wpadnij", "wpadnę", "numer", "następnym razem", "w przyszłym tygodniu", "jutro")

    // ------------------------------------------------------- zadania z inspiracji książkami (materiał własny)

    /** „Niespodziewane słowo”: co tyle sekund pojawia się nowe słowo do wplecenia w opowieść. */
    const val INJECT_EVERY_S = 20
    const val INJECT_MAX = 5
    val INJECT_TOPICS = listOf("Mój najdziwniejszy dzień", "Wycieczka, która poszła nie tak", "Wizyta u sąsiada",
        "Zwykły poranek, który zrobił się niezwykły", "Zakupy na targu", "Podróż pociągiem")
    val INJECT_WORDS = listOf("parasol", "słoń", "rakieta", "babcia", "pizza", "latarnia", "pingwin", "zegarek", "rower",
        "tort", "kapelusz", "ogórek", "list", "gitara", "smok", "deszcz", "telefon", "wiadro", "fortepian", "kaktus",
        "balon", "klucz", "krowa", "pociąg", "lody")

    /** „Co je łączy?”: para rzeczy bez związku – szukamy podobieństw. */
    val SIMILAR_PAIRS = listOf("kot i fotel", "pies i parasol", "babcia i biblioteka", "ryba i rower", "słoń i szafa",
        "pszczoła i fabryka", "dziecko i ogród", "żółw i autobus", "kura i budzik", "koń i pociąg", "kwiat i telefon",
        "ptak i samolot", "chleb i książka", "księżyc i zegar")
    val SIMILAR_MARKERS = listOf("oba", "obie", "obydwa", "oboje", "też", "również", "tak samo", "podobnie", "zarówno",
        "tak jak", "jeden i drugi", "każdy z nich", "i to", "też ma", "też jest", "też może")

    /** „Dokończ historię”: pierwsze zdanie, dalej opowiada użytkownik. */
    val STORY_STARTS = listOf(
        "Otworzyłem drzwi, a na wycieraczce leżała paczka z moim imieniem – ale bez nadawcy…",
        "Telefon zadzwonił o trzeciej w nocy. Odezwał się głos, którego nie słyszałem od lat…",
        "W autobusie ktoś zostawił walizkę. Kierowca spojrzał na mnie i powiedział: „Pan ją weźmie”…",
        "Pies sąsiadów przyniósł mi rano stary, zardzewiały klucz…",
        "Na strychu, pod starym kocem, znalazłam zeszyt z napisem „Nie otwierać przed świętami”…",
        "Wysiadłem z pociągu na stacji, której nie było na żadnej mapie…",
        "Babcia powiedziała: „Mam dla ciebie tajemnicę, ale musisz mi coś obiecać”…",
        "Kiedy wróciłem z wakacji, w moim ogrodzie stał namiot…")

    /** „Strumień myśli”: długie przerwy liczymy od tylu sekund (jak w miarach mowy). */
    const val FLOW_TARGET_S = 60

    /** „Wyjaśnij prosto”: codzienne czynności do wyjaśnienia krok po kroku. */
    val EXPLAIN_TOPICS = listOf("Jak zaparzyć herbatę?", "Jak ugotować jajko na miękko?", "Jak wysłać SMS?",
        "Jak dojść z Twojego domu do najbliższego sklepu?", "Jak zasadzić kwiatek w doniczce?", "Jak przyszyć guzik?",
        "Jak zrobić dobrą kanapkę?", "Jak włączyć pralkę?", "Jak przygotować się do wizyty u lekarza?",
        "Jak zrobić zdjęcie telefonem i wysłać je rodzinie?")
    val ORDER_WORDS = listOf("najpierw", "na początku", "potem", "następnie", "później", "po czym", "po tym",
        "na koniec", "na końcu", "wreszcie", "dopiero", "kiedy", "gdy", "teraz", "zanim")

    /** „Historia z morałem”: iskra – zmiana – wniosek. */
    val MORAL_TOPICS = listOf("Raz, kiedy się pomyliłem…", "Dzień, w którym ktoś mi pomógł",
        "Coś, czego nauczyło mnie dziecko albo wnuk", "Sytuacja, w której się bałem, a jednak spróbowałem",
        "Rada, którą dostałem i która się sprawdziła", "Pierwszy dzień w nowym miejscu")
    val MORAL_STEPS = listOf("Iskra – co się wydarzyło (konkretna sytuacja)", "Zmiana – co się zmieniło w Tobie albo w bohaterze",
        "Wniosek – czego to uczy słuchacza")

    /** Komplementy do przyjęcia. */
    val COMPLIMENTS = listOf("Ale ładnie dziś wyglądasz!", "Świetnie to wczoraj ugotowałeś!", "Masz naprawdę piękny ogród.",
        "Bardzo mądrze to powiedziałeś na zebraniu.", "Ładny sweter – bardzo ci pasuje.", "Ale ładnie śpiewasz!",
        "Dzięki tobie wszystko się udało.", "Pięknie mówisz – wyraźnie i spokojnie.", "Masz świetną pamięć do imion!")
    val THANKS = listOf("dziękuję", "dzięki", "miło mi", "cieszę się", "to miłe", "bardzo mi miło", "dziękuje")
    /** Zbywanie komplementu – umniejsza i sygnalizuje, że opinia drugiej osoby się nie liczy. */
    val DISMISS = listOf("e tam", "nic takiego", "to nic", "nie przesadzaj", "bez przesady", "daj spokój", "coś ty",
        "każdy by", "przesadzasz", "to nie ja", "gdzie tam", "skądże")
    val COUNTER = listOf("ty też", "pan też", "pani też", "ty również", "pan również", "pani również")

    /** „Pochwal konkretnie”: sytuacje, w których ktoś zasłużył na pochwałę. */
    val PRAISE_SITUATIONS = listOf("Sąsiad pomógł Ci wnieść zakupy na trzecie piętro.",
        "Wnuczka nauczyła Cię wysyłać zdjęcia telefonem.", "Kolega zorganizował wspólne wyjście do kina.",
        "Pani w przychodni spokojnie wszystko Ci wyjaśniła.", "Syn naprawił Ci cieknący kran.",
        "Koleżanka upiekła ciasto na Twoje urodziny.", "Kierowca autobusu poczekał, aż dobiegniesz.",
        "Logopeda cierpliwie powtarzał z Tobą ćwiczenia.")
    val EFFECT_WORDS = listOf("dzięki temu", "dzięki tobie", "dzięki panu", "dzięki pani", "bo ", "teraz mogę",
        "teraz już", "przez to", "bardzo mi", "naprawdę mi", "ułatwił", "ułatwiła", "pomogło", "pomogła", "pomógł")


    // ------------------------------------------------------- rozmowa: nowe zadania

    /** „Przedstaw się”: rodzaj sytuacji, opis i podpowiedź, jak zacząć. */
    class Intro(val kind: String, val situation: String, val tip: String)
    val INTROS = listOf(
        Intro("Wspólny znajomy", "Na imieninach u kuzynki stoi obok Ciebie ktoś, kto – jak słyszałeś – pracuje z Twoim bratem.",
            "Zacznij od wspólnej osoby: „Pan chyba zna mojego brata…?”, potem imię."),
        Intro("Wspólny znajomy", "Na weselu przy stole siedzi osoba, o której przyjaciółka mówiła, że razem chodziły do szkoły.",
            "Wspólna znajoma to gotowy temat: „Słyszałem, że zna pani Basię…”."),
        Intro("Wprost", "Na zebraniu wspólnoty siada obok Ciebie nowy sąsiad. Jeszcze się nie znacie.",
            "Najprościej: „Dzień dobry, jestem … z trzeciego piętra”, i jedno pytanie."),
        Intro("Wprost", "Pierwszy dzień na zajęciach (np. basen, chór, kurs komputerowy). Obok stoi ktoś, kto też jest tu nowy.",
            "Powitanie, imię i coś o sytuacji: „Też pierwszy raz?”."),
        Intro("Sprawa do załatwienia", "Podchodzisz do kierownika sklepu, bo chcesz porozmawiać o reklamacji pralki.",
            "Konkretnie: powitanie, imię i nazwisko, sprawa w jednym zdaniu, prośba o chwilę rozmowy."),
        Intro("Sprawa do załatwienia", "Dzwonisz do przychodni, żeby umówić wizytę u nowego lekarza.",
            "Bez długiego wstępu: kim jesteś i czego potrzebujesz."),
        Intro("Sprawa do załatwienia", "Zaczepiasz administratora budynku na korytarzu, bo od tygodnia nie działa światło na klatce.",
            "Powitanie, kim jesteś, sprawa w jednym zdaniu i prośba."),
        Intro("Przypomnienie", "W sklepie widzisz osobę, którą poznałeś latem na wczasach. Ona chyba Cię nie poznaje.",
            "„Chyba się znamy – poznaliśmy się w …”, potem imię i szczegół z tamtego spotkania."),
        Intro("Przypomnienie", "Na festynie podchodzisz do dawnego kolegi z pracy, którego nie widziałeś kilka lat.",
            "Przypomnij, skąd się znacie, i zapytaj, co u niego."),
        Intro("Pytanie o drogę", "Jesteś w obcym mieście i szukasz poczty. Na przystanku czeka starsza pani.",
            "„Przepraszam, czy wie pani, gdzie…?” – a potem możesz dorzucić coś od siebie."),
        Intro("Pytanie o drogę", "Na dużym festynie szukasz stoiska z miodem. Obok przechodzi ktoś z identyfikatorem organizatora.",
            "Krótko, uprzejmie, z podziękowaniem na końcu."),
        Intro("Komplement", "Na wystawie w domu kultury ktoś długo ogląda ten sam obraz co Ty.",
            "Zacznij od tego, co widzicie oboje: „Piękne kolory, prawda? Co pan o tym myśli?”.")
    )
    val INTRO_PHRASES = listOf("nazywam się", "mam na imię", "jestem", "to ja", "moje nazwisko", "z tej strony")
    val GREETINGS = listOf("dzień dobry", "dobry wieczór", "cześć", "witam", "witaj", "przepraszam", "dobry")

    /** „Odbij piłeczkę”: rozmówca mówi coś o sobie. */
    val RALLY_LINES = listOf(
        "W weekend byłem na rybach nad jeziorem.",
        "Wczoraj upiekłam pierwszy raz chleb na zakwasie.",
        "Zapisałam się na kurs tańca.",
        "Wnuczka nauczyła mnie robić zdjęcia telefonem.",
        "Byliśmy w niedzielę w górach, ale pogoda nas zaskoczyła.",
        "Kupiłem rower elektryczny.",
        "Oglądałam wczoraj stary film z młodości.",
        "Posadziłem w ogródku pomidory.",
        "Mój pies nauczył się nowej sztuczki.",
        "Wróciłam właśnie z sanatorium.",
        "Czytam teraz książkę o historii naszego miasta.",
        "Przeprowadzamy się w przyszłym miesiącu."
    )
    val RALLY_STEPS = listOf("Reakcja – co o tym myślisz albo czujesz", "Coś od siebie na ten temat", "Pytanie z powrotem")

    /** „Czy dobrze rozumiem?”: wypowiedzi rozmówcy do sparafrazowania. */
    val PARAPHRASE_LINES = listOf(
        "Mam już dość tych remontów na naszej ulicy. Codziennie stoję w korku, a autobus i tak się spóźnia.",
        "Nie wiem, czy iść na to spotkanie klasowe. Niby chcę wszystkich zobaczyć, ale boję się, że nikogo nie poznam.",
        "Syn chce, żebym przeprowadziła się bliżej nich, ale tu mam przyjaciół, działkę i swoje miejsca.",
        "Lekarz kazał mi więcej chodzić, ale jak jest zimno i ślisko, to po prostu boję się wyjść z domu.",
        "W pracy dostałem nowe zadanie i niby to wyróżnienie, ale mam wrażenie, że nikt mi nie wyjaśnił, o co chodzi.",
        "Wnuki przyjeżdżają coraz rzadziej. Rozumiem, że mają swoje sprawy, ale trochę mi przykro.",
        "Chciałbym nauczyć się obsługi komputera, ale wszystko tam jest takie szybkie i nie chcę ciągle prosić o pomoc.",
        "Sąsiadka zaproponowała, żebyśmy razem chodzili na spacery. Fajny pomysł, tylko ona chodzi bardzo szybko.",
        "Zastanawiam się, czy nie kupić psa. Byłoby mi raźniej, ale nie wiem, czy dam radę z codziennymi spacerami.",
        "Na zebraniu znowu nikt mnie nie słuchał. Mówiłem o ważnej sprawie, a wszyscy rozmawiali o czymś innym."
    )
    val PARAPHRASE_STARTS = listOf("jeśli dobrze rozumiem", "dobrze rozumiem", "rozumiem że", "czyli", "chodzi o to",
        "mówisz że", "mówi pan że", "mówi pani że", "jeżeli dobrze", "z tego co mówisz", "z tego co pan mówi", "z tego co pani mówi")

    /** „Powiedz, co Ci przeszkadza”: sytuacje do spokojnej rozmowy. */
    val I_SITUATIONS = listOf(
        "Sąsiad z góry od tygodnia słucha głośno muzyki późnym wieczorem.",
        "Znajomy znowu spóźnił się pół godziny i nie dał znać.",
        "Ktoś w rodzinie ciągle przerywa Ci, gdy mówisz.",
        "Sąsiad kolejny raz zastawił samochodem Twój wyjazd z garażu.",
        "Kolega pożyczył od Ciebie książkę pół roku temu i jej nie oddaje.",
        "Ktoś bliski robi wszystko za Ciebie, choć chcesz radzić sobie sam.",
        "W kolejce do lekarza ktoś wchodzi przed Tobą „tylko na chwilkę”.",
        "Wnuk przy każdym obiedzie siedzi z nosem w telefonie."
    )
    val I_STEPS = listOf("Co się stało – same fakty, bez ocen", "Jak się z tym czujesz albo jaki to ma skutek",
        "O co prosisz – konkretnie i uprzejmie")
    /** Zwroty oskarżające – zwykle wywołują obronę zamiast rozmowy. */
    val BLAME_PHRASES = listOf("zawsze", "nigdy", "znowu", "jak zwykle", "przez ciebie", "przez pana", "przez panią",
        "co ty sobie", "nie da się z tobą", "w ogóle cię nie obchodzi", "egoista", "egoistka")
    /** Zwroty „ja” i prośby – mówią o sobie, nie atakują. */
    val I_GOOD = listOf("czuję", "martwi mnie", "przeszkadza mi", "zależy mi", "jest mi", "przykro mi",
        "proszę", "czy mógłbyś", "czy mogłabyś", "czy mógłby pan", "czy mogłaby pani", "czy moglibyśmy", "dziękuję",
        "byłoby mi", "wolałbym", "wolałabym")

    /** „Oddech przed odpowiedzią”: ile sekund ciszy na wdech przed pierwszym słowem to dobrze. */
    const val BREATH_MIN_S = 1.0
    const val BREATH_MAX_S = 5.0


    // ------------------------------------------------------- plany wypowiedzi

    class Plan(val name: String, val steps: List<String>, val tip: String)
    class Scenario(val plan: Plan, val text: String)

    val PLAN_WHAT = Plan("Co? – I co z tego? – Co dalej?",
        listOf("Co? – o czym mówię", "I co z tego? – dlaczego to ważne", "Co dalej? – co proponuję"),
        "Uniwersalny plan na rozmowę, zebranie i pogawędkę.")
    val PLAN_PSB = Plan("Problem – Rozwiązanie – Korzyść",
        listOf("Problem – co nie działa", "Rozwiązanie – co konkretnie zrobić", "Korzyść – co dzięki temu zyskamy"),
        "Plan na przekonywanie i propozycje.")
    val PLAN_ANSWER = Plan("Odpowiedź – Przykład – Po co",
        listOf("Odpowiedź w jednym zdaniu", "Przykład, który ją ilustruje", "Dlaczego to ważne dla pytającego"),
        "Plan na pytanie z zaskoczenia.")
    val PLAN_COMPARE = Plan("Podobieństwa – Różnice – Wniosek",
        listOf("Co je łączy", "Czym się różnią", "Wniosek – co wybieram i dlaczego"),
        "Plan na porównanie dwóch rzeczy.")
    val PLAN_TOAST = Plan("Toast",
        listOf("Z jakiej okazji się spotykamy", "Co mnie łączy z tą osobą", "Krótkie wspomnienie", "Podziękowanie i życzenia"),
        "Plan na toast, życzenia i przemówienie okolicznościowe.")
    val PLAN_SORRY = Plan("Przeprosiny",
        listOf("Przyznaję, co zrobiłem", "Rozumiem, jak to na Ciebie wpłynęło", "Co zrobię, żeby to naprawić"),
        "Krótko, bez tłumaczenia się i bez „ale”.")
    val PLAN_FEEDBACK = Plan("Życzliwa uwaga",
        listOf("Co zauważyłem – same fakty", "Jaki to ma skutek", "Pytanie: jak Ty to widzisz?", "Co proponuję na przyszłość"),
        "Plan na przekazanie uwagi tak, by nikogo nie urazić.")
    val PLAN_STORY = Plan("Opowieść z puentą",
        listOf("Bohater – kto i gdzie", "Kłopot – co poszło nie tak", "Iskra – co pomogło", "Zmiana – co się zmieniło", "Puenta – czego to uczy"),
        "Plan na osobistą historię, którą ludzie zapamiętają.")
    val PLAN_REQUEST = Plan("Prośba z uzasadnieniem",
        listOf("Poproś uprzejmie", "Wyjaśnij, dlaczego", "Daj wybór", "Upewnij się, że się zgadzamy"),
        "Ludzie chętniej się zgadzają, gdy wiedzą „dlaczego” i mają wybór.")

    val SCENARIOS: List<Scenario> = listOf(
        Scenario(PLAN_WHAT, "Sąsiad pyta, co słychać na Twoim osiedlu."),
        Scenario(PLAN_WHAT, "Opowiedz rodzinie o wiadomości, którą ostatnio usłyszałeś w radiu lub telewizji."),
        Scenario(PLAN_WHAT, "Na zebraniu wspólnoty proszą Cię o zdanie w sprawie nowego parkingu."),
        Scenario(PLAN_WHAT, "Znajomy pyta, czy warto zapisać się na zajęcia, na które chodzisz."),
        Scenario(PLAN_WHAT, "Lekarz pyta, jak się czujesz od ostatniej wizyty."),
        Scenario(PLAN_WHAT, "Przyjaciel pyta, jak minął Ci weekend."),
        Scenario(PLAN_PSB, "Zaproponuj rodzinie wspólny niedzielny spacer zamiast oglądania telewizji."),
        Scenario(PLAN_PSB, "Przekonaj sąsiadów, żeby razem posadzić kwiaty przed blokiem."),
        Scenario(PLAN_PSB, "Zaproponuj w pracy lub w klubie krótszy sposób prowadzenia zebrań."),
        Scenario(PLAN_PSB, "Przekonaj wnuka lub znajomego, żeby odłożył telefon przy obiedzie."),
        Scenario(PLAN_PSB, "Zaproponuj, jak lepiej podzielić się obowiązkami domowymi."),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Jaka jest Twoja ulubiona pora dnia?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Co najbardziej lubisz w swoim mieście?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Czego nauczyło Cię życie?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Jak radzisz sobie ze stresem?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Jaką radę dałbyś młodszemu sobie?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Po co ćwiczysz wymowę?”"),
        Scenario(PLAN_COMPARE, "Porównaj lato i zimę."),
        Scenario(PLAN_COMPARE, "Porównaj podróż pociągiem i samochodem."),
        Scenario(PLAN_COMPARE, "Porównaj zakupy w sklepie osiedlowym i w dużym markecie."),
        Scenario(PLAN_COMPARE, "Porównaj czytanie książki i oglądanie filmu."),
        Scenario(PLAN_COMPARE, "Porównaj psa i kota jako domowego zwierzaka."),
        Scenario(PLAN_COMPARE, "Lepiej mieszkać na wsi czy w mieście?"),
        Scenario(PLAN_COMPARE, "Lepiej wstawać wcześnie rano czy pracować do późna?"),
        Scenario(PLAN_COMPARE, "Lepiej wakacje nad morzem czy w górach?"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Co jest lepsze – list czy telefon?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Warto mieć w domu ogródek?”"),
        Scenario(PLAN_ANSWER, "Ktoś pyta: „Jaka jest najlepsza pora roku na spacer?”"),
        Scenario(PLAN_TOAST, "Wznieś toast na urodzinach przyjaciela."),
        Scenario(PLAN_TOAST, "Powiedz kilka słów na rocznicy ślubu znajomych."),
        Scenario(PLAN_TOAST, "Pożegnaj kolegę, który przechodzi na emeryturę."),
        Scenario(PLAN_TOAST, "Podziękuj gospodarzom na koniec rodzinnego obiadu."),
        Scenario(PLAN_SORRY, "Spóźniłeś się pół godziny na umówione spotkanie."),
        Scenario(PLAN_SORRY, "Zapomniałeś o urodzinach bliskiej osoby."),
        Scenario(PLAN_SORRY, "Pożyczyłeś książkę i ją zniszczyłeś."),
        Scenario(PLAN_SORRY, "Przerwałeś komuś w pół zdania przy wszystkich."),
        Scenario(PLAN_FEEDBACK, "Sąsiad często gra głośno muzykę późnym wieczorem."),
        Scenario(PLAN_FEEDBACK, "Kolega na spotkaniach często mówi bardzo szybko i trudno go zrozumieć."),
        Scenario(PLAN_FEEDBACK, "Ktoś z rodziny regularnie zostawia bałagan w kuchni."),
        Scenario(PLAN_STORY, "Opowiedz o czasie, gdy czegoś się bałeś, a jednak to zrobiłeś."),
        Scenario(PLAN_STORY, "Opowiedz o czasie, gdy coś poszło zupełnie nie tak, jak planowałeś."),
        Scenario(PLAN_STORY, "Opowiedz o osobie, która dała Ci dobrą radę w trudnej chwili."),
        Scenario(PLAN_STORY, "Opowiedz o tym, jak nauczyłeś się czegoś trudnego."),
        Scenario(PLAN_STORY, "Opowiedz o dniu, który zmienił Twoje plany."),
        Scenario(PLAN_REQUEST, "Poproś sąsiada, żeby nie parkował przed Twoją bramą."),
        Scenario(PLAN_REQUEST, "Poproś rodzinę, żeby w niedzielę rano było ciszej."),
        Scenario(PLAN_REQUEST, "Poproś w sklepie o wymianę towaru bez paragonu."),
        Scenario(PLAN_REQUEST, "Poproś kolegę, żeby oddał pożyczone pieniądze.")
    )

    // ---------------------------------------------------------- sprzedaj to!

    val PRODUCTS = listOf("parasol", "hulajnogę", "odkurzacz", "budzik", "kalosze", "termos", "lornetkę",
        "drabinę", "kosz piknikowy", "latarkę", "fotel bujany", "rower", "czajnik", "słownik",
        "doniczkę z bazylią", "ciepły szalik", "puzzle na tysiąc elementów", "hamak", "krem do opalania",
        "kalendarz ścienny", "rękawice ogrodowe", "pianino", "mapę papierową", "parasolkę dla psa")
    val BUYERS = listOf("strażakowi", "babci", "astronaucie", "nauczycielce", "rybakowi", "klaunowi w cyrku",
        "kucharzowi", "listonoszowi", "studentce", "rolnikowi", "pilotowi samolotu", "bibliotekarce",
        "piłkarzowi", "pingwinowi", "królowej", "detektywowi", "ogrodnikowi", "taksówkarzowi")

    // ------------------------------------------------------- oś opowieści

    val SPINE_STEPS = listOf("Dawno, dawno temu…", "Każdego dnia…", "Aż pewnego dnia…",
        "Przez to…", "A przez to…", "Aż w końcu…", "I od tej pory…")
    val SPINE_HEROES = listOf("stary latarnik nad morzem", "mała sowa w miejskim parku", "zapominalski czarodziej",
        "listonosz w górskiej wiosce", "kot, który nie lubił mleka", "piekarz z małego miasteczka",
        "rozgadana papuga", "nieśmiały smok", "babcia, która uwielbiała rower", "zegarmistrz z Krakowa",
        "jeż, który bał się ciemności", "kapitan statku bez wody", "robot sprzątający", "dziewczynka z latawcem")

    // --------------------------------------------------------- krócej i krócej

    val BREVITY_TOPICS = listOf("Jak minął Ci wczorajszy dzień?", "Opowiedz o swoim ulubionym miejscu.",
        "Jak zrobić dobrą herbatę?", "O czym był ostatni film lub książka, które pamiętasz?",
        "Czym się zajmowałeś zawodowo?", "Opowiedz o swoim hobby.", "Jak wygląda Twoja okolica?",
        "Jak dbać o zdrowie?", "Opowiedz o swojej rodzinie.", "Jak spędzasz niedziele?",
        "Co warto zobaczyć w Twoim mieście?", "Opisz swoje ulubione danie.")
    val BREVITY_TARGETS = listOf(50, 25, 12)

    // -------------------------------------------------------------- tak, i…

    val YES_AND_PROMPTS = listOf(
        "Zróbmy w sobotę piknik nad rzeką.", "Kupmy psa.", "Pomalujmy kuchnię na żółto.",
        "Pojedźmy w wakacje nad morze.", "Upieczmy dziś ciasto.", "Załóżmy na balkonie mały ogródek.",
        "Zróbmy rodzinny wieczór gier.", "Nauczmy się tańczyć.", "Wybierzmy się na koncert.",
        "Zorganizujmy przyjęcie niespodziankę dla sąsiadki.", "Zacznijmy codziennie chodzić na spacery.",
        "Napiszmy razem książkę kucharską.", "Zróbmy porządek w piwnicy.", "Zbudujmy karmnik dla ptaków.",
        "Pojedźmy rowerami do sąsiedniej wsi.", "Nagrajmy wspólną piosenkę.",
        "Przemeblujmy pokój.", "Otwórzmy małą kawiarnię.")

    // -------------------------------------------------------------- krótko mówiąc

    val RAMBLES = listOf(
        Story("Zebranie wspólnoty",
            "No więc, wiesz, byłem wczoraj na tym zebraniu, bo w sumie i tak nie miałem nic do roboty, " +
            "i tam długo rozmawiali o różnych rzeczach, o śmieciach, o tym, kto ma klucz do piwnicy, " +
            "ale najważniejsze było to, że od przyszłego miesiąca winda będzie remontowana i przez dwa tygodnie " +
            "trzeba będzie chodzić po schodach. Więc lepiej zrobić zakupy wcześniej.",
            listOf("winda", "remont", "schody", "tygodnie")),
        Story("Wizyta u lekarza",
            "Słuchaj, poszłam dziś do przychodni, kolejka była taka, że szkoda gadać, pani w rejestracji " +
            "coś mi tłumaczyła o nowym systemie, nic z tego nie zrozumiałam, ale w końcu weszłam do lekarza. " +
            "I on powiedział, że wyniki mam dobre, tylko mam więcej chodzić i pić więcej wody. " +
            "Za pół roku mam przyjść na kontrolę.",
            listOf("wyniki", "dobre", "chodzić", "woda", "kontrola")),
        Story("Wycieczka",
            "Dzwoniła Ania w sprawie tej wycieczki, wiesz, tej do Zakopanego, i mówiła, że autokar był już " +
            "zarezerwowany, ale coś się zmieniło z przewoźnikiem, długo o tym opowiadała, w każdym razie wyjazd " +
            "przesuwa się z piątku na sobotę rano, zbiórka o siódmej pod kościołem, a pieniądze trzeba oddać do środy.",
            listOf("Zakopane", "sobota", "siódma", "kościół", "pieniądze", "środa")),
        Story("Nowy telefon",
            "Kupiłem w końcu ten telefon, ale nie uwierzysz, jak długo wybierałem, chodziłem po sklepach, " +
            "czytałem opinie, pytałem sąsiada, który się zna. I wiesz co? Wziąłem taki z dużymi literami i głośnym " +
            "dzwonkiem, bo w starym nic nie słyszałem, a bateria trzyma prawie tydzień.",
            listOf("telefon", "litery", "dzwonek", "bateria", "tydzień")),
        Story("Ogród działkowy",
            "Byłam na działce i tak sobie myślę, że w tym roku chyba coś jest nie tak, bo pogoda dziwna, raz zimno, " +
            "raz gorąco, sąsiadka mówi, że to przez wiatr, ja tam nie wiem. W każdym razie pomidory w tym roku " +
            "nie urosły, za to truskawek było tyle, że zrobiłam dwadzieścia słoików dżemu.",
            listOf("pomidory", "nie", "truskawki", "słoiki", "dżem")),
        Story("Urodziny dziadka",
            "Mama prosiła, żeby Ci przekazać, ale najpierw opowiadała mi o swoim sąsiedzie i o tym, że w sklepie " +
            "podrożało masło, no i wreszcie powiedziała, że urodziny dziadka robimy w niedzielę o czternastej u cioci " +
            "Basi, a Ty masz przynieść sałatkę.",
            listOf("urodziny", "dziadek", "niedziela", "czternasta", "Basia", "sałatka")),
        Story("Biblioteka",
            "Wiesz, byłem w bibliotece, tej na rogu, gdzie kiedyś była poczta, i pani bibliotekarka, bardzo miła " +
            "zresztą, opowiadała mi, że jej córka studiuje w Poznaniu. Ale do rzeczy: biblioteka będzie zamknięta " +
            "przez cały sierpień, więc książki trzeba oddać do końca lipca.",
            listOf("biblioteka", "zamknięta", "sierpień", "książki", "lipiec"))
    )

    // ------------------------------------------------------------- zła nazwa

    class Thing(val emoji: String, val name: String)

    val THINGS = listOf(
        Thing("🍎", "jabłko"), Thing("🚲", "rower"), Thing("☂️", "parasol"), Thing("🔑", "klucz"),
        Thing("🐟", "ryba"), Thing("⏰", "budzik"), Thing("🥕", "marchewka"), Thing("🪑", "krzesło"),
        Thing("🐶", "pies"), Thing("🚗", "samochód"), Thing("📚", "książki"), Thing("🎈", "balon"),
        Thing("🍌", "banan"), Thing("🏠", "dom"), Thing("✏️", "ołówek"), Thing("🧦", "skarpety"),
        Thing("🥛", "mleko"), Thing("🌳", "drzewo"), Thing("🐱", "kot"), Thing("⚽", "piłka"),
        Thing("🎩", "kapelusz"), Thing("🔨", "młotek"), Thing("🕯️", "świeca"), Thing("🦆", "kaczka"),
        Thing("🍞", "chleb"), Thing("🥄", "łyżka"), Thing("👓", "okulary"), Thing("📞", "telefon"),
        Thing("🌻", "słonecznik"), Thing("🍓", "truskawka"), Thing("🚂", "pociąg"), Thing("✂️", "nożyczki"),
        Thing("🐸", "żaba"), Thing("🧀", "ser"), Thing("🎸", "gitara"), Thing("👟", "but")
    )
    const val WRONG_NAME_MS = 45_000


    /** Pytania otwarte: wbudowane + z zaimportowanych pakietów materiałów. */
    val QUESTIONS: List<String> get() = BASE_QUESTIONS + Materials.questions()
    private val BASE_QUESTIONS = listOf(
        "Kto jest najciekawszą osobą, jaką spotkałeś w życiu?",
        "Dokąd najbardziej chciałbyś pojechać i dlaczego właśnie tam?",
        "Jakie wydarzenie najbardziej zmieniło Twoje życie?",
        "Jaka była najbardziej spontaniczna rzecz, jaką zrobiłeś?",
        "Od kogo nauczyłeś się najwięcej w życiu?",
        "Jakie marzenie chciałbyś jeszcze spełnić?",
        "Jaką cechę masz po mamie albo po tacie?",
        "Jakiej muzyki lubisz słuchać i przy jakiej okazji?",
        "Jakie jest Twoje ulubione danie i kto je najlepiej gotuje?",
        "Jakie zwierzę miałeś albo chciałbyś mieć – i dlaczego?",
        "Jak przygotowujesz swoją ulubioną herbatę lub kawę?",
        "Opowiedz o miejscu, w którym dorastałeś.",
        "Jak wygląda Twój typowy poranek?",
        "Opowiedz o najciekawszej podróży w Twoim życiu.",
        "Jakie jest Twoje ulubione danie i jak się je przygotowuje?",
        "Opowiedz o swojej pierwszej pracy.",
        "Co lubisz robić w wolnym czasie?",
        "Jaką porę roku lubisz najbardziej i dlaczego?",
        "Opowiedz o ważnej osobie w Twoim życiu.",
        "Jak wyglądały święta w Twoim rodzinnym domu?",
        "Opisz swoje mieszkanie lub dom.",
        "Jaką książkę lub film ostatnio pamiętasz? O czym była?",
        "Gdybyś mógł pojechać dokądkolwiek, gdzie byś pojechał i dlaczego?",
        "Opowiedz, jak minął Ci wczorajszy dzień.",
        "Jak wytłumaczyłbyś komuś drogę z Twojego domu do najbliższego sklepu?",
        "Opowiedz o zwierzęciu, które miałeś lub które lubisz.",
        "Czego nauczyłeś się w szkole, co przydaje Ci się do dziś?",
        "Jak zrobić jajecznicę? Opisz wszystkie kroki.",
        "Opowiedz o swoim ulubionym miejscu na spacer.",
        "Jakie zmiany w świecie najbardziej Cię zaskoczyły w ostatnich latach?",
        "Opowiedz o jakimś zabawnym zdarzeniu z przeszłości.",
        "Jak wyglądał dzień Twojego ślubu albo innej ważnej uroczystości?",
        "Jakie masz plany na najbliższy tydzień?",
        "Co zabrałbyś ze sobą na bezludną wyspę i dlaczego?",
        "Opowiedz o swoim hobby – jak się zaczęło?",
        "Jak dbasz o rośliny albo ogród? A jeśli nie masz ogrodu – jaki chciałbyś mieć?",
        "Opisz drogę do pracy albo do szkoły, którą kiedyś pokonywałeś codziennie.",
        "Jaka muzyka Ci się podoba? Kiedy jej słuchasz?",
        "Opowiedz o swoim mieście – co warto w nim zobaczyć?",
        "Jak przygotować się do wyjazdu na wakacje?"
    )

    val CATEGORIES = listOf(
        "zwierzęta", "owoce", "warzywa", "miasta w Polsce", "imiona", "zawody", "meble",
        "części ciała", "kolory", "rzeczy w kuchni", "kwiaty i rośliny", "pojazdy",
        "narzędzia", "dyscypliny sportu", "ubrania", "napoje", "ptaki", "kraje",
        "rzeczy w łazience", "słowa na literę M", "słowa na literę K", "słowa na literę P"
    )

    class Story(val title: String, val text: String, val keywords: List<String>)

    val STORIES = listOf(
        Story("Zgubione klucze",
            "Pani Anna wróciła wieczorem z pracy i nie mogła znaleźć kluczy. Przeszukała torebkę i kieszenie płaszcza. " +
            "Zadzwoniła do sąsiada, który miał zapasowy komplet. Okazało się, że klucze zostawiła rano w drzwiach, " +
            "a sąsiad schował je, żeby nikt ich nie zabrał.",
            listOf("Anna", "praca", "klucze", "torebka", "sąsiad", "zapasowy", "drzwi", "rano", "schował")),
        Story("Wyprawa na grzyby",
            "W sobotę dziadek zabrał wnuka Tomka do lasu na grzyby. Wzięli dwa koszyki i kanapki. " +
            "Tomek znalazł dużego prawdziwka pod starym dębem. W drodze powrotnej zaczął padać deszcz, " +
            "więc schronili się w leśniczówce, gdzie leśniczy poczęstował ich gorącą herbatą.",
            listOf("dziadek", "Tomek", "las", "grzyby", "koszyk", "prawdziwek", "dębem", "deszcz", "leśniczy", "herbata")),
        Story("Urodzinowy tort",
            "Kasia chciała upiec mamie tort na urodziny. Kupiła mąkę, jajka i truskawki. " +
            "Niestety piekarnik się zepsuł w połowie pieczenia. Kasia poprosiła o pomoc babcię, " +
            "która mieszkała piętro niżej. Tort udał się wspaniale, a mama bardzo się wzruszyła.",
            listOf("Kasia", "tort", "mama", "urodziny", "truskawki", "piekarnik", "zepsuł", "babcia", "wzruszyła")),
        Story("Spóźniony pociąg",
            "Pan Marek jechał pociągiem na ważne spotkanie do Krakowa. Pociąg zatrzymał się w polu na godzinę, " +
            "bo na tory spadło drzewo. Pan Marek zadzwonił do szefa i przeprosił. " +
            "Spotkanie przełożono na następny dzień, a wieczór spędził na zwiedzaniu rynku.",
            listOf("Marek", "pociąg", "spotkanie", "Kraków", "drzewo", "tory", "szef", "przełożono", "rynek")),
        Story("Pies w parku",
            "Podczas spaceru w parku pani Zofia zauważyła małego psa bez obroży. Pies był głodny i przestraszony. " +
            "Pani Zofia dała mu kawałek bułki i zaprowadziła do weterynarza. " +
            "Okazało się, że pies ma czip, i po godzinie przyjechał po niego szczęśliwy właściciel.",
            listOf("park", "Zofia", "pies", "obroża", "głodny", "bułka", "weterynarz", "czip", "właściciel")),
        Story("Nowy rower",
            "Janek dostał na komunię nowy czerwony rower. Następnego dnia pojechał nim nad jezioro. " +
            "Po drodze złapał gumę, ale pomógł mu starszy pan, który naprawiał rowery w garażu. " +
            "Janek obiecał, że w wakacje przyjedzie mu pomóc.",
            listOf("Janek", "komunia", "czerwony", "rower", "jezioro", "guma", "garaż", "wakacje", "pomóc")),
        Story("Ogród babci",
            "Babcia Helena co roku sadzi w ogrodzie pomidory, ogórki i fasolę. Tego lata było bardzo sucho, " +
            "więc wnuczki codziennie wieczorem podlewały grządki. Na koniec sierpnia zebrały tyle pomidorów, " +
            "że babcia zrobiła z nich kilkanaście słoików przecieru.",
            listOf("Helena", "ogród", "pomidory", "ogórki", "sucho", "wnuczki", "podlewały", "sierpień", "słoiki")),
        Story("Koncert w szkole",
            "W szkole muzycznej odbywał się koncert. Ola miała zagrać na skrzypcach, ale bardzo się denerwowała. " +
            "Nauczyciel powiedział jej, żeby patrzyła na swoich rodziców. " +
            "Ola zagrała pięknie, a publiczność długo biła brawo.",
            listOf("szkoła", "koncert", "Ola", "skrzypce", "denerwowała", "nauczyciel", "rodzice", "brawo"))
    )

    // -------------------------------------------------------- mocny początek

    val OPENING_TOPICS = listOf("Twoja pierwsza samodzielna podróż", "Dzień, w którym coś się zepsuło w najgorszym momencie",
        "Najzabawniejsza wpadka, jaką pamiętasz", "Pierwszy dzień w nowej pracy lub szkole",
        "Spotkanie, które zmieniło Twój dzień", "Najdziwniejsze miejsce, w którym nocowałeś",
        "Chwila, w której było Ci naprawdę zimno", "Rodzinna uroczystość, o której się opowiada do dziś",
        "Zgubiłeś się w obcym miejscu", "Prezent, którego się nie spodziewałeś")
    /** Nudne otwarcia – zabierają pierwsze, najcenniejsze sekundy. */
    val BORING_OPENERS = listOf("dzień dobry", "nazywam się", "chciałbym", "chciałabym", "opowiem", "dziękuję",
        "witam", "moja historia", "to będzie", "no więc", "więc tak", "zacznę od")
    /** Słowa, od których zwykle zaczyna się scena (czas, miejsce, akcja). */
    val SCENE_STARTERS = listOf("kiedy", "gdy", "było", "była", "byłem", "byłam", "miałem", "miałam", "pewnego", "rano",
        "wieczorem", "nocą", "w", "stałem", "stałam", "siedziałem", "siedziałam", "szedłem", "szłam", "jechałem", "jechałam", "lat")

    // --------------------------------------------------------- film w głowie

    val SENSES_TOPICS = listOf("Opisz swój ulubiony poranek z dzieciństwa.", "Opisz sobotni targ albo bazar.",
        "Opisz Wigilię w Twoim rodzinnym domu.", "Opisz burzę latem.", "Opisz piekarnię wcześnie rano.",
        "Opisz dzień nad morzem albo nad jeziorem.", "Opisz spacer po lesie jesienią.", "Opisz kuchnię babci.",
        "Opisz zimowy wieczór w domu.", "Opisz dworzec albo przystanek w godzinach szczytu.")
    class Sense(val name: String, val icon: String, val stems: List<String>)
    val SENSES = listOf(
        Sense("wzrok", "👁", listOf("widzi", "widać", "widział", "zobacz", "patrz", "wyglą", "kolor", "jasn", "ciemn",
            "czerwon", "zielon", "niebiesk", "żółt", "biał", "czarn", "szar", "złot", "błyszcz", "świeci", "światł", "błysk", "lśni")),
        Sense("słuch", "👂", listOf("słysz", "słychać", "dźwięk", "głos", "cich", "cisz", "głośn", "szum", "śpiew", "dzwon",
            "hałas", "trzask", "szelest", "muzyk", "krzyk", "szept", "stuk", "grzmot", "gwar", "brzęk", "skrzyp")),
        Sense("węch", "👃", listOf("zapach", "pachn", "woń", "smród", "śmierdz", "aromat", "perfum", "wącha")),
        Sense("smak", "👅", listOf("smak", "słodk", "słon", "kwaśn", "gorzk", "pyszn", "chrupi", "soczyst", "ostry", "ostra", "piekąc")),
        Sense("dotyk", "✋", listOf("dotyk", "dotkn", "ciepł", "zimn", "gorąc", "mięk", "tward", "gładk", "szorstk", "mokr",
            "such", "chłod", "lodowat", "lepk", "puszyst", "kłuj", "parzy", "wilgot", "drapi"))
    )

    // --------------------------------------------------------------- pogawędka

    val SMALL_TALK_PROMPTS = listOf("Widział pan wczorajszy mecz?", "Ma pani działkę? Widzę, że ma pani nasiona.",
        "Jaki śliczny pies! Długo go pan ma?", "Coś pysznie pachnie – gotuje pani coś dobrego?",
        "Ładny szalik – sama pani zrobiła?", "Pani też pierwszy raz na tych zajęciach?",
        "Ale dziś zimno, prawda?", "Znowu te korki…", "Wszystko tak zdrożało!",
        "Długo pan czeka na autobus?", "Ładny macie ten ogródek.", "Widział pan, że rozkopali ulicę?",
        "Ten deszcz pada już trzeci dzień.", "Ale tłok w tym sklepie!", "Pierwszy raz pan tutaj?",
        "Piękny pies! Jak się wabi?", "Nareszcie piątek!", "Słyszał pan, że otwierają nowy park?",
        "Ależ dziś słońce!", "Pan też do lekarza?", "Ale ten czas leci, już grudzień.",
        // krótkie rozmowy „w przelocie”: taksówka, fryzjer, winda, poczekalnia, kolejka
        "Dokąd jedziemy? Ładny dzień na przejażdżkę.", "To co, jak zwykle krótko z boku?",
        "Na które piętro? Ta winda to dziś wyjątkowo wolna.", "Długo już pani czeka? Mnie wezwali na dziesiątą.",
        "Pan też po bilety na koncert?", "Przepraszam, czy to miejsce jest wolne?",
        "Ale ta kawa tu dobrze pachnie, często pan tu przychodzi?", "Pani wie, czy ta kolejka jest do kasy numer dwa?")
    val QUESTION_WORDS = setOf("jak", "jaki", "jaka", "jakie", "jakiego", "jakiej", "co", "czego", "czym", "gdzie", "kiedy",
        "dlaczego", "czemu", "który", "która", "które", "ile", "skąd", "dokąd", "kto", "kogo", "komu", "jakim", "jakimi")
    /** Początki pytań/próśb, które zapraszają do opowieści. */
    val OPEN_STARTERS = QUESTION_WORDS + setOf("opowiedz", "opowiedzcie", "powiedz", "ciekawi", "ciekawe")

    class OpenQ(val closed: String, val example: String)
    val OPEN_QUESTIONS = listOf(
        OpenQ("Jak minął weekend?", "Co było najlepszego w ten weekend?"),
        OpenQ("Skąd pan jest?", "Co najbardziej pan pamięta z miejsca, w którym pan dorastał?"),
        OpenQ("Czym się pani zajmuje?", "Jak to się stało, że wybrała pani taką pracę?"),
        OpenQ("Smakowało?", "Co najbardziej smakowało Ci w tym obiedzie?"),
        OpenQ("Było fajnie na wycieczce?", "Co Cię najbardziej zaskoczyło na tej wycieczce?"),
        OpenQ("Lubisz czytać?", "Jaka książka ostatnio Cię wciągnęła i dlaczego?"),
        OpenQ("Dobrze się czujesz?", "Jak się dziś czujesz – co Ci dziś daje energię?"),
        OpenQ("Długo tu mieszkasz?", "Jak zmieniła się ta okolica, odkąd tu mieszkasz?"),
        OpenQ("Masz jakieś hobby?", "Co lubisz robić, kiedy nikt niczego od Ciebie nie chce?"),
        OpenQ("Byłeś kiedyś nad morzem?", "Jakie miejsce nad wodą najmilej wspominasz?"),
        OpenQ("Wszystko w porządku?", "Co dziś zajmuje Twoje myśli?"),
        OpenQ("Oglądałeś ten film?", "Jaki film ostatnio zapadł Ci w pamięć?")
    )

    // ------------------------------------------------------ spokojnie pod ostrzałem

    val COMPLAINTS = listOf(
        "Czekam tu już pół godziny i nikt się mną nie zajmuje! To jakiś skandal!",
        "Znowu zostawiłeś bałagan w kuchni! Ile razy mam to powtarzać?",
        "Pana pies znowu szczekał całą noc! Nie da się spać!",
        "Zamówiłam to dwa tygodnie temu i dalej nic nie przyszło!",
        "Zajął pan moje miejsce parkingowe! Co pan sobie wyobraża?",
        "Ta kolejka w ogóle się nie rusza! Czy ktoś tu w ogóle pracuje?",
        "Obiecałeś, że zadzwonisz, i oczywiście nie zadzwoniłeś!",
        "Z pana mieszkania znowu kapie woda na mój sufit!",
        "Ten sprzęt zepsuł się po tygodniu! Chcę zwrotu pieniędzy!",
        "Dlaczego nikt mnie nie uprzedził, że dziś zamknięte?")
    val CALM_STEPS = listOf("Rozumiem – nazwij jego emocje", "Upewnię się, czy dobrze rozumiem – powtórz swoimi słowami",
        "Wyjaśnij spokojnie, dlaczego tak jest", "Zaproponuj wybór lub rozwiązanie")
    /** Zwroty, które dolewają oliwy do ognia (pierwsze słowa wystarczą do wykrycia). */
    val HOT_PHRASES = listOf("uspokój", "proszę się uspokoić", "niech się pan uspokoi", "niech się pani uspokoi",
        "takie są zasady", "takie są przepisy", "to nie moja sprawa", "nie mój problem", "co mam z tym zrobić",
        "nie zrozumiesz", "nie zrozumie pan", "nie zrozumie pani", "o co ci chodzi", "jaki masz problem",
        "nie będę powtarzać", "nie będę powtarzał", "dla twojego dobra", "ty zawsze", "ty nigdy", "zawsze to samo")
    val CALM_GOOD = listOf("rozumiem", "rozumie", "upewnię", "dobrze rozumiem", "proponuję", "możemy", "mogę", "przepraszam")

    // ----------------------------------------------------------------- humor

    class HTopic(val nom: String, val gen: String, val acc: String)
    val HUMOR_TOPICS = listOf(
        HTopic("korki", "korków", "korki"), HTopic("poniedziałki", "poniedziałków", "poniedziałki"),
        HTopic("odkurzanie", "odkurzania", "odkurzanie"), HTopic("budzik", "budzika", "budzik"),
        HTopic("zakupy w markecie", "zakupów w markecie", "zakupy w markecie"),
        HTopic("prognoza pogody", "prognozy pogody", "prognozę pogody"), HTopic("gotowanie", "gotowania", "gotowanie"),
        HTopic("kolejki", "kolejek", "kolejki"), HTopic("sprzątanie", "sprzątania", "sprzątanie"),
        HTopic("smartfon", "smartfona", "smartfon"), HTopic("remont", "remontu", "remont"),
        HTopic("wczesne wstawanie", "wczesnego wstawania", "wczesne wstawanie"), HTopic("pranie", "prania", "pranie"),
        HTopic("gimnastyka", "gimnastyki", "gimnastykę"), HTopic("zima", "zimy", "zimę"), HTopic("komary", "komarów", "komary"),
        HTopic("dieta", "diety", "dietę"), HTopic("urodziny", "urodzin", "urodziny"))

    /** Żarty do czytania: wstęp i puenta (puenta na końcu). */
    class Joke(val setup: String, val punch: String)
    val JOKES = listOf(
        Joke("Mówią, że sport to zdrowie. Dlatego codziennie oglądam go w", "telewizji."),
        Joke("Postanowiłem przejść na dietę od poniedziałku. Nie ustaliłem tylko, od którego", "poniedziałku."),
        Joke("Mój kot ma bardzo prosty plan dnia: śniadanie, drzemka i", "druga drzemka."),
        Joke("Kupiłem książkę o tym, jak przestać odkładać sprawy na później. Przeczytam ją", "jutro."),
        Joke("Lekarz kazał mi więcej chodzić. Więc teraz częściej chodzę", "do lodówki."),
        Joke("Mój telefon wie, gdzie jestem. Szkoda, że nie wie, gdzie są moje", "okulary."),
        Joke("Moja babcia mówi, że kiedyś wszystko było lepsze. Nawet", "kolejki."),
        Joke("Zapisałem się na siłownię. Chodzę tam regularnie – raz w miesiącu, żeby", "zapłacić."),
        Joke("Wczoraj ugotowałem obiad bez przepisu. Straż pożarna przyjechała", "bez wezwania."),
        Joke("Zawsze sprawdzam prognozę pogody, żeby wiedzieć, jaki parasol", "zapomnę zabrać."),
        Joke("Mój pies zna dwie komendy: siad i", "jednak nie."),
        Joke("Próbowałem medytować, ale cały czas myślałem, czy dobrze", "medytuję."),
        Joke("Kupiłem rower stacjonarny. Po roku jazdy dalej jestem w tym samym", "pokoju."),
        Joke("Mówią, że śmiech to zdrowie. Dlatego mój lekarz przepisał mi", "kabaret."),
        Joke("Sąsiad pożyczył ode mnie wiertarkę. Teraz to ja nie mogę spać przez jego", "remont."),
        Joke("Ustawiłem w telefonie przypomnienie, żeby nie zapominać. Zapomniałem tylko", "hasła.")
    )

    // ------------------------------------------------------------ słowa na literę

    val LETTERS = listOf("K", "P", "M", "B", "D", "T", "W", "G", "L", "R", "N", "O")

    // ------------------------------------------------------------ coraz dłuższe zdania

    /** Zdania do powtarzania, pogrupowane według liczby słów (3–12). */
    val SPAN_SENTENCES: Map<Int, List<String>> = listOf(
        "Kot pije mleko.", "Pada zimny deszcz.", "Słońce mocno grzeje.", "Nasz pies lubi długie spacery.",
        "W sobotę rano idziemy na targ.", "Mój brat gra na starej gitarze.", "Ptaki śpiewają głośno od samego rana.",
        "Babcia zrobiła na obiad pierogi z serem.", "Dzieci budują zamek z piasku na plaży.",
        "Na urlop pojedziemy w góry, bo wszyscy bardzo lubimy chodzić.", "Mama piecze ciasto.", "Dzieci grają w piłkę.",
        "Jutro jedziemy nad morze.", "Babcia czyta gazetę rano.", "Na stole stoi wazon.", "Pies szczeka na listonosza.",
        "W sobotę idziemy do kina.", "Sąsiad naprawia stary rower w garażu.", "Kupiłem świeży chleb w piekarni.", "Wieczorem oglądamy film z dziećmi.",
        "Dziadek codziennie rano spaceruje z psem po parku.", "Na półce w kuchni stoją trzy słoiki dżemu.",
        "Po obiedzie zawsze pijemy herbatę z cytryną.", "Pociąg do Krakowa odjeżdża o siódmej rano.",
        "W ogrodzie za domem rosną jabłonie, grusze i śliwy.", "Moja siostra mieszka w małym domu nad jeziorem.",
        "Każdej niedzieli cała rodzina spotyka się na wspólnym obiedzie.", "Kiedy zaczął padać deszcz, wszyscy schowali się pod drzewem.",
        "Wczoraj wieczorem sąsiadka przyniosła nam talerz ciepłych pączków z różą.", "Na targu kupiłam pomidory, ogórki, rzodkiewki i pęczek szczypiorku.",
        "Lekarz powiedział, że powinienem więcej chodzić i pić więcej wody.", "Nasz kot lubi spać na parapecie, kiedy świeci słońce.",
        "Jeśli jutro będzie ładna pogoda, pojedziemy rowerami do lasu na grzyby.", "Mój wnuk nauczył się jeździć na rowerze w czasie wakacji u nas.",
        "W bibliotece na rogu ulicy można wypożyczyć książki, gazety i filmy.", "Zanim wyjdziesz z domu, sprawdź, czy zamknąłeś okna i drzwi.",
        "Na urodziny babci upiekliśmy duży tort czekoladowy z truskawkami i bitą śmietaną.", "Każdego ranka sąsiad wychodzi z psem na długi spacer brzegiem rzeki.",
        "W zeszłym tygodniu kupiliśmy nową lodówkę, bo stara już przestała dobrze chłodzić.", "Kiedy byłem mały, w wakacje jeździłem do dziadków na wieś nad rzekę.",
        "Proszę kupić w sklepie mleko, chleb, masło, ser i kilka jabłek.", "Mama zadzwoniła, że przyjedzie w sobotę pociągiem i zostanie u nas tydzień."
    ).groupBy { it.split(" ").size }

    // ------------------------------------------------------------ mowa automatyczna

    /** Seria do wymienienia (prompt, oczekiwany tekst) albo przysłowie (początek, zakończenie). */
    class Series(val prompt: String, val expected: String, val proverb: Boolean = false)

    val SERIES = listOf(
        Series("Wymień dni tygodnia, od poniedziałku.", "poniedziałek wtorek środa czwartek piątek sobota niedziela"),
        Series("Wymień miesiące, od stycznia.", "styczeń luty marzec kwiecień maj czerwiec lipiec sierpień wrzesień październik listopad grudzień"),
        Series("Policz od jednego do dwudziestu.", "jeden dwa trzy cztery pięć sześć siedem osiem dziewięć dziesięć jedenaście dwanaście trzynaście czternaście piętnaście szesnaście siedemnaście osiemnaście dziewiętnaście dwadzieścia"),
        Series("Policz wstecz od dwudziestu do jednego.", "dwadzieścia dziewiętnaście osiemnaście siedemnaście szesnaście piętnaście czternaście trzynaście dwanaście jedenaście dziesięć dziewięć osiem siedem sześć pięć cztery trzy dwa jeden"),
        Series("Licz dziesiątkami do stu.", "dziesięć dwadzieścia trzydzieści czterdzieści pięćdziesiąt sześćdziesiąt siedemdziesiąt osiemdziesiąt dziewięćdziesiąt sto"),
        Series("Wymień pory roku, od wiosny.", "wiosna lato jesień zima"),
        Series("Wymień dni tygodnia od niedzieli wstecz.", "niedziela sobota piątek czwartek środa wtorek poniedziałek"),
        Series("Gdzie kucharek sześć…", "tam nie ma co jeść", true),
        Series("Nie chwal dnia…", "przed zachodem słońca", true),
        Series("Kto rano wstaje…", "temu Pan Bóg daje", true),
        Series("Lepszy wróbel w garści…", "niż gołąb na dachu", true),
        Series("Apetyt rośnie…", "w miarę jedzenia", true),
        Series("Co nagle…", "to po diable", true),
        Series("Darowanemu koniowi…", "nie zagląda się w zęby", true),
        Series("Kto pod kim dołki kopie…", "ten sam w nie wpada", true),
        Series("Nie ma tego złego…", "co by na dobre nie wyszło", true),
        Series("Prawdziwych przyjaciół…", "poznaje się w biedzie", true),
        Series("Bez pracy…", "nie ma kołaczy", true),
        Series("Mowa jest srebrem…", "a milczenie złotem", true),
        Series("Nie od razu…", "Kraków zbudowano", true),
        Series("Jak sobie pościelesz…", "tak się wyśpisz", true),
        Series("Czym skorupka za młodu nasiąknie…", "tym na starość trąci", true),
        Series("Ziarnko do ziarnka…", "a zbierze się miarka", true),
        Series("Wszędzie dobrze…", "ale w domu najlepiej", true),
        Series("Kto się czubi…", "ten się lubi", true),
        Series("Gość w dom…", "Bóg w dom", true),
        Series("Fortuna kołem…", "się toczy", true),
        Series("Głodnemu chleb…", "na myśli", true)
    )

    // ------------------------------------------------- wystąpienia (na wzór „Mówcy doskonałego”)

    val PUBLIC_TASKS = setOf(Task.OPEN_STYLE, Task.CLOSE_STYLE, Task.MAIN_MESSAGE, Task.AUDIENCE_Q, Task.PLAIN)

    /** Styl otwarcia/zakończenia: nazwa, jak to zrobić, słowa-ślady w wypowiedzi (do prostego sprawdzenia bez AI). */
    class Style(val name: String, val how: String, val markers: List<String> = emptyList())

    val OPEN_STYLES = listOf(
        Style("Prosto z mostu", "Pierwsze zdanie to od razu Twój główny przekaz – bez wstępów."),
        Style("Gdy byłem małym chłopcem", "Opowiedz konkretną sytuację, od której zaczęło się Twoje zainteresowanie tematem.",
            listOf("było", "kiedy", "gdy", "lat temu", "pamiętam", "pewnego")),
        Style("Opowiem wam o…", "Opowiedz o konkretnej osobie z imieniem, w której słuchacze odnajdą siebie.", listOf("opowiem", "miał na imię", "nazywał")),
        Style("Odkrywczy banał", "Powiedz głośno coś oczywistego, o czym wszyscy wiedzą, ale nikt nie mówi.", listOf("wszyscy", "każdy", "wielu ludzi", "większość")),
        Style("Dalekosiężna wizja", "Poproś słuchaczy, żeby wyobrazili sobie przyszłość, w której już to osiągnęli.", listOf("wyobraź", "wyobraźcie", "za rok", "za kilka lat", "przyszło")),
        Style("Znane i miłe", "Zacznij od czegoś, z czym wszyscy się zgodzą – miłego i oczywistego.", listOf("dziś", "spotykamy", "wszyscy", "cieszę")),
        Style("Bomba między oczy", "Zacznij od zaskakującego faktu albo liczby, która wstrząsa.", listOf("procent", "milion", "tysi", "co trzeci", "co drugi", "codziennie"))
    )

    val CLOSE_STYLES = listOf(
        Style("Dokończenie historii", "Wróć do historii z początku i powiedz, jak się skończyła.", listOf("i wtedy", "okazało się", "w końcu", "do dziś", "skończyło")),
        Style("Krótko mówiąc", "Podsumuj wszystko jednym zdaniem: „Krótko mówiąc, chodzi o to, że…”.", listOf("krótko mówiąc", "podsumowując", "w skrócie", "chodzi o to")),
        Style("Rachunek zysków i strat", "Zestaw plusy i minusy – tak, żeby plusy wyraźnie wygrały.", listOf("plus", "minus", "zysk", "strat", "korzyś", "koszt", "zyskuj")),
        Style("Wielka wizja", "Zakończ obrazem lepszego świata, który da się osiągnąć.", listOf("wyobraź", "świat", "przyszło", "kiedyś", "będzie")),
        Style("Żądanie akcji", "Powiedz wprost, co słuchacze mają teraz zrobić.", listOf("zróbcie", "zapiszcie", "zacznijcie", "weźcie", "spróbujcie", "zachęcam", "proszę", "dziś wieczorem", "jutro")),
        Style("Co z tym teraz zrobisz?", "Zakończ pytaniem, które oddaje decyzję słuchaczom.", listOf("co z tym", "co zrobisz", "jaką decyzję", "co wybierzesz", "a ty", "a wy"))
    )

    val SPEECH_TOPICS = listOf("Dlaczego warto codziennie spacerować", "Mój sposób na stres", "Jak oszczędzać prąd w domu",
        "Dlaczego warto czytać książki", "Życie na wsi czy w mieście", "Jak przygotować się do wizyty u lekarza",
        "Czego nauczyło mnie moje hobby", "Dlaczego warto uczyć się języków", "Jak dbać o głos na co dzień",
        "Najlepszy sposób na niedzielę", "Dlaczego warto pomagać sąsiadom", "Jak namówić rodzinę do ruchu",
        "Gotowanie w domu zamiast jedzenia na mieście", "Jak mądrze robić zakupy", "Dlaczego warto mieć zwierzę")

    /** Rodzaj pytania z sali: nazwa, rada, przykładowe pytania, zwroty dobrej odpowiedzi. */
    class QType(val name: String, val tip: String, val questions: List<String>, val good: List<String>)

    val AUDIENCE_TYPES = listOf(
        QType("Pytanie zamknięte (znasz odpowiedź)",
            "Odpowiedz od razu „tak” albo „nie” i dodaj jedno zdanie uzasadnienia. Nie rozwlekaj.",
            listOf("Czy to dużo kosztuje?", "Czy można to zrobić samemu w domu?", "Czy warto zacząć od razu?",
                "Czy to jest bezpieczne dla starszych osób?", "Czy potrzebny jest specjalny sprzęt?", "Czy da się to robić codziennie?"),
            listOf("tak", "nie", "oczywiście", "owszem", "raczej", "zdecydowanie")),
        QType("Pytanie otwarte (znasz odpowiedź)",
            "Odpowiedz w dwóch–trzech punktach („po pierwsze…, po drugie…”), a na koniec jedno zdanie podsumowania.",
            listOf("Jak najlepiej zacząć?", "Dlaczego to jest takie ważne?", "Co radzi pan komuś, kto ma mało czasu?",
                "Jakie są największe korzyści?", "Od czego zależy, czy się uda?", "Jakie błędy popełniamy najczęściej?"),
            listOf("po pierwsze", "po drugie", "po trzecie", "najpierw", "potem", "na koniec", "podsumowując", "krótko mówiąc")),
        QType("Pytanie, na które nie znasz odpowiedzi",
            "Nie zgaduj. Powiedz uczciwie, że nie masz teraz tej informacji, i zaproponuj, jak ją zdobędziesz: „sprawdzę i dam znać”.",
            listOf("Ile dokładnie osób w Polsce to robi?", "Jaki procent ludzi rezygnuje po miesiącu?", "Kto pierwszy wpadł na ten pomysł?",
                "Co mówią najnowsze badania na ten temat?", "Ile to kosztuje w innych krajach?", "Jak to wyglądało sto lat temu?"),
            listOf("nie wiem", "nie mam", "nie znam", "sprawdzę", "dowiem", "dam znać", "odezwę", "podeślę", "zapytam", "napiszę")),
        QType("Pytanie pozorne (zarzut albo popis pytającego)",
            "To nie jest prawdziwe pytanie, tylko opinia. Podziękuj, spokojnie nazwij, co usłyszałeś, i wróć do swojego tematu – bez kłótni.",
            listOf("Czy nie uważa pan, że to wszystko strata czasu?", "Czy to nie jest po prostu kolejna moda?", "Czy pan naprawdę w to wierzy?",
                "Czy nie lepiej byłoby nic nie zmieniać?", "Czy to nie za proste, żeby działało?", "Czy to nie jest wymysł dla bogatych?"),
            listOf("dziękuję", "rozumiem", "dobre pytanie", "ciekawe", "słuszna uwaga", "rozumiem wątpliwość", "wiele osób", "ma pan rację"))
    )
    val AUDIENCE_BAD = listOf("nieprawda", "bzdura", "pan nie rozumie", "pani nie rozumie", "nie zna się", "głupie", "to pana problem")

    /** Zdanie w żargonie: tekst, „ciężkie” rdzenie słów, przykład prostej wersji. */
    class Jargon(val text: String, val stems: List<String>, val plain: String)

    val JARGON = listOf(
        Jargon("W celu optymalizacji kosztów dokonamy redukcji etatów w obszarze logistyki.",
            listOf("optymaliz", "dokona", "redukc", "etat", "obszar", "logisty"), "Żeby zaoszczędzić, zwolnimy kilka osób z magazynu."),
        Jargon("Prosimy o dokonanie płatności w terminie nieprzekraczającym siedmiu dni.",
            listOf("dokona", "nieprzekracz", "termin"), "Prosimy zapłacić w ciągu tygodnia."),
        Jargon("Implementacja nowego rozwiązania nastąpi w kolejnym kwartale.",
            listOf("implement", "nastąp", "kwarta", "rozwiązani"), "Wprowadzimy to za kilka miesięcy."),
        Jargon("Pacjent zgłasza dolegliwości bólowe w obrębie stawu kolanowego.",
            listOf("zgłasza", "dolegliw", "bólow", "obręb", "staw", "kolanow"), "Pacjenta boli kolano."),
        Jargon("Zespół zrealizował działania o charakterze promocyjnym.",
            listOf("zrealiz", "działani", "charakter", "promocyj"), "Zespół zrobił reklamę."),
        Jargon("W chwili obecnej nie dysponujemy wolnymi zasobami kadrowymi.",
            listOf("chwili", "obecn", "dysponuj", "zasob", "kadrow"), "Teraz nie mamy wolnych ludzi."),
        Jargon("Proszę o przesłanie dokumentacji w formie elektronicznej.",
            listOf("przesłani", "dokumentac", "form", "elektroniczn"), "Proszę wysłać te papiery mailem."),
        Jargon("Należy dokonać weryfikacji poprawności wprowadzonych danych.",
            listOf("dokona", "weryfik", "poprawnoś", "wprowadzon"), "Trzeba sprawdzić, czy dane są dobre."),
        Jargon("Spotkanie ma na celu wypracowanie wspólnego stanowiska.",
            listOf("celu", "wypracowan", "stanowisk"), "Spotkamy się, żeby się dogadać."),
        Jargon("Odnotowano wzrost poziomu niezadowolenia klientów.",
            listOf("odnotow", "wzrost", "poziom", "niezadowoleni"), "Klienci są coraz bardziej niezadowoleni."),
        Jargon("Pojazd uległ uszkodzeniu w wyniku kolizji drogowej.",
            listOf("pojazd", "uległ", "uszkodzeni", "wynik", "kolizj"), "Samochód zepsuł się w wypadku."),
        Jargon("Realizujemy kompleksowe usługi w zakresie prac remontowych.",
            listOf("realizuj", "kompleksow", "zakres", "remontow"), "Robimy wszystkie remonty."),
        Jargon("Uprzejmie informujemy o czasowym wyłączeniu dostaw energii elektrycznej.",
            listOf("uprzejm", "informuj", "czasow", "wyłączeni", "dostaw", "energi", "elektryczn"), "Na chwilę wyłączą prąd."),
        Jargon("Zwracamy się z prośbą o niezaśmiecanie terenu przyległego do budynku.",
            listOf("zwraca", "prośb", "niezaśmiec", "teren", "przyległ"), "Prosimy nie śmiecić koło bloku.")
    )

    /** Wylosowany materiał zadania z sekcji „Wystąpienia”: [kind] – styl / rodzaj pytania / zdanie, [q] – pytanie z sali. */
    data class Pub(val kind: Int = 0, val topic: String = "", val q: String = "")

    fun pubPick(t: Task, prev: Pub?): Pub {
        val topic = SPEECH_TOPICS.filter { it != prev?.topic }.random()
        return when (t) {
            Task.OPEN_STYLE -> Pub(OPEN_STYLES.indices.filter { it != prev?.kind }.random(), topic)
            Task.CLOSE_STYLE -> Pub(CLOSE_STYLES.indices.filter { it != prev?.kind }.random(), topic)
            Task.AUDIENCE_Q -> {
                val k = AUDIENCE_TYPES.indices.filter { it != prev?.kind }.random()
                Pub(k, topic, AUDIENCE_TYPES[k].questions.random())
            }
            Task.PLAIN -> Pub(JARGON.indices.filter { it != prev?.kind }.random())
            else -> Pub(0, topic)
        }
    }

    /** Tekst na ekranie zadania. */
    fun pubPrompt(t: Task, p: Pub): String = when (t) {
        Task.OPEN_STYLE -> "Temat: ${p.topic}\n\nOtwarcie: „${OPEN_STYLES[p.kind].name}”"
        Task.CLOSE_STYLE -> "Temat: ${p.topic}\n\nZakończenie: „${CLOSE_STYLES[p.kind].name}”"
        Task.MAIN_MESSAGE -> "Temat:\n${p.topic}\n\n…a na koniec: „Krótko mówiąc…”"
        Task.AUDIENCE_Q -> "Mówiłeś o: ${p.topic}\n\n🙋 „${p.q}”"
        Task.PLAIN -> "„${JARGON[p.kind].text}”\n\nPowiedz to prosto."
        else -> ""
    }

    /** Podpowiedź pod zadaniem. */
    fun pubHint(t: Task, p: Pub): String = when (t) {
        Task.OPEN_STYLE -> OPEN_STYLES[p.kind].how + " Bez „Dzień dobry, chciałbym powiedzieć…”."
        Task.CLOSE_STYLE -> CLOSE_STYLES[p.kind].how + " Zapowiedz koniec („Na koniec…”) i skończ w ciągu 45 sekund."
        Task.MAIN_MESSAGE -> "Mów swobodnie o temacie, a na końcu jedno krótkie zdanie: „Krótko mówiąc, chodzi o to, że…”."
        Task.AUDIENCE_Q -> "${AUDIENCE_TYPES[p.kind].name}: ${AUDIENCE_TYPES[p.kind].tip}"
        Task.PLAIN -> "Krótkie słowa, czasowniki zamiast rzeczowników („zapłacić” zamiast „dokonać płatności”), bez urzędowych zwrotów."
        else -> ""
    }

    /** Tekst do przeczytania przez lektora. */
    fun pubRead(t: Task, p: Pub): String = when (t) {
        Task.AUDIENCE_Q -> p.q
        Task.PLAIN -> JARGON[p.kind].text + " Powiedz to prosto."
        else -> pubPrompt(t, p).replace("\n", " ")
    }

    /** Nagłówek wyniku i historii. */
    fun pubHeader(t: Task, p: Pub): String = when (t) {
        Task.OPEN_STYLE -> "${p.topic} | otwarcie: ${OPEN_STYLES[p.kind].name}"
        Task.CLOSE_STYLE -> "${p.topic} | zakończenie: ${CLOSE_STYLES[p.kind].name}"
        Task.AUDIENCE_Q -> "${AUDIENCE_TYPES[p.kind].name}: ${p.q}"
        Task.PLAIN -> JARGON[p.kind].text
        else -> p.topic
    }
}
