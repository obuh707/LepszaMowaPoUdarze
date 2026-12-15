# Trening wymowy (Android)

Aplikacja pokazuje kolejne słowa z listy, odczytuje je głosem (synteza mowy, polski głos),
a potem nagrywa użytkownika i sprawdza, czy słowo zostało wypowiedziane wyraźnie.
Jeśli nagranie jest niewyraźne albo rozpoznano inne słowo – prosi o powtórzenie (do 3 prób).
Na końcu pokazuje podsumowanie, które można udostępnić (np. mailem) albo powtórzyć tylko nieudane słowa.

## Budowanie
1. Otwórz folder `TreningWymowy` w Android Studio (Ladybug lub nowsze).
2. Poczekaj na synchronizację Gradle.
3. Podłącz telefon (włączone debugowanie USB) i naciśnij ▶ Run,
   albo: Build → Build App Bundle(s) / APK(s) → Build APK(s).

## Tryby i ustawienia (ekran startowy)
- **Słowa / Zdania** – co ćwiczymy. Zdanie oceniane jest słowo po słowie: po próbie słowa
  podświetlają się na zielono (dobrze), pomarańczowo (niewyraźnie), czerwono (błędne lub pominięte),
  szaro (nie do sprawdzenia). Zdanie jest zaliczone przy ≥ 85% poprawnych słów (`PASS_SCORE`
  w `SentenceMatcher.kt`).
- **✏️ Edytuj listę** – własna lista słów lub zdań (jedna pozycja w linii), zapisywana w telefonie.
  „Przywróć domyślne” wraca do listy wbudowanej (`ExerciseLists.kt`).
- **Lektor czyta na głos przed nagraniem** – po wyłączeniu pozycja jest tylko wyświetlana i po chwili
  włącza się mikrofon. Przycisk „🔊 Odsłuchaj” nadal pozwala posłuchać wzorca na żądanie.

## Ćwiczenie akcentu w zdaniu
Włącz „Ćwiczenie akcentu w zdaniu” (tryb Zdania, rozpoznawanie w telefonie).
- Aplikacja losuje słowo do zaakcentowania i wyróżnia je (pogrubione, podkreślone).
  **Dotknięcie innego słowa** zmienia wybór.
- Lektor czyta zdanie z naciskiem na to słowo (wyższy ton, wolniej, głośniej).
- Po nagraniu rozpoznawanie podaje czas każdego słowa, a `ProsodyAnalyzer.kt` mierzy dla każdego:
  wysokość tonu (F0, z korektą naturalnego opadania tonu w zdaniu), głośność i długość na sylabę.
  Słowo o największej łącznej wyrazistości = słowo zaakcentowane.
- Wynik: wielkość słów odpowiada zmierzonej wyrazistości, najmocniejsze słowo jest pogrubione,
  kolory oznaczają wymowę. Komunikaty: „dobrze”, „akcent za słaby”, „akcent padł na …”.
- Strojenie: wagi `W_PITCH`, `W_ENERGY`, `W_DURATION` i wymagana przewaga `CLEAR_MARGIN`.

## Mowa spontaniczna (przycisk „🗣 Mowa spontaniczna”)
Pięć zadań (wszystkie analizowane w telefonie, model Vosk bez ograniczania słownictwa):
1. **Pytania otwarte** – 30 pytań („Jak przygotowujesz herbatę?”).
2. **Historyjka z trzech słów** – słowa losowane z Twojej listy słów; sprawdzane, czy padły (z odmianą: apteka/aptece).
3. **Opis obrazka** – zdjęcia wybrane z galerii („Moje zdjęcia do opisu”).
4. **Wymień jak najwięcej** – minuta na kategorię (zwierzęta, owoce, …); liczone różne słowa.
5. **Opowiedz własnymi słowami** – lektor czyta historyjkę (8 historyjek), sprawdzane słowa kluczowe.

Po każdej wypowiedzi (`SpeechMetrics.kt`):
- **„Tak Cię zrozumiałem”** – rozpoznany tekst, słowa niepewne podświetlone,
- **zrozumiałość** – % słów rozpoznanych z pewnością ≥ 0,7,
- **głośność** (dB względem pełnej skali mikrofonu) oraz **słabnięcie głosu** pod koniec wypowiedzi i na końcach zdań,
- **tempo** (sylaby/s z przerwami i bez), **przerwy** (≥ 0,3 s; długie ≥ 2 s), wtrącenia „yyy/eee”,
- **melodia** – rozpiętość tonu w półtonach (monotonia < 3).

Wyniki zapisują się w historii; **„📈 Postępy”** pokazuje wykres wybranej miary (z linią trendu),
porównanie ostatnich sesji z wcześniejszymi i eksport CSV. Nagrania (jeśli włączone) trafiają do
`Muzyka/TreningWymowy/Mowa_spontaniczna/`.
Głośność zależy od odległości od telefonu – dla porównywalnych wyników trzymaj go zawsze podobnie (ok. 30 cm).

## Głos lektora – naturalne głosy Piper
Przycisk **„🔊 Głos lektora”** na ekranie głównym (telefon) / **„Głos lektora”** (Windows). Do wyboru głos systemowy
(Google / Microsoft Paulina) albo naturalne polskie głosy **Piper**: Gosia, Żeński, Justyna (kobiece), Męski, Jarvis,
Darkman, Bass (męskie). Każdy pobiera się raz (ok. 20 MB, wersja int8 z wydań sherpa-onnx) i działa bez internetu.
- Synteza: [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 1.13.6 (2.x nie ma już wbudowanej wymowy espeak-ng);
  biblioteka pobierana przy budowaniu do `libs/` (nie ma jej w Maven Central). Wspólny kod: `PiperVoices.kt`.
- Telefon: aplikacja zawiera własny **silnik syntezy mowy Androida** (`PiperTtsService`) – ekrany używają go jak
  silnika Google (tempo, ton i głośność działają, także podkreślenie słowa w ćwiczeniu akcentu). Można go też
  wybrać w Ustawieniach Androida → Zamiana tekstu na mowę dla innych aplikacji.
- Windows: `Piper.kt` – synteza i odtwarzanie w programie; w ćwiczeniu akcentu słowo czytane wolniej, wyżej i głośniej.

## Składnia i sens wypowiedzi (AI, opcjonalnie)
W menu mowy spontanicznej: **„🤖 Składnia i sens (AI)”**. Po włączeniu, w zadaniach z mówieniem pełnymi zdaniami
(pytania, historyjki, opis obrazka, opowiadanie, plany wypowiedzi, rozmowa, humor), rozpoznany **tekst** wypowiedzi
(bez nagrania) trafia do modelu językowego, który zwraca (`SpeechLlm.kt`, kod wspólny z wersją na Windows):
- **Składnia** 1–5 – odmiana, zgoda i rząd, szyk, urwane zdania, ciągi „i… i… i…”,
- **Sens i spójność** 1–5 – logika, kolejność myśli, zrozumiałość dla słuchacza,
- **Zgodność z zadaniem** 1–5 – np. czy streszczenie oddaje sens historyjki, czy padły kroki planu,
- do 3 zdań „Można powiedzieć lepiej” (oryginał → poprawka → dlaczego), mocne strony, wskazówkę i przykładową wersję.

Model wie, że to transkrypcja mowy (bez interpunkcji, możliwe błędy rozpoznawania, wtrącenia „yyy”) i ma ich nie
liczyć jako błędów. Oceny zapisują się w historii (miary „Składnia (AI)”, „Sens i spójność (AI)”,
„Zgodność z zadaniem (AI)” w „Postępach”).

Dostawcy (własny klucz API, zostaje na urządzeniu): **Gemini** (Google AI Studio – jest darmowy limit),
**Claude** (Anthropic), albo dowolny serwer **zgodny z OpenAI** (OpenAI, OpenRouter, Groq; na komputerze także
lokalne Ollama / LM Studio, np. `http://localhost:11434/v1` – wtedy nic nie wychodzi poza komputer).
Nazwę modelu można zmienić; przycisk „Sprawdź” testuje połączenie. Bez klucza aplikacja działa jak dotąd.

## Ćwiczenia głosu (przycisk „🎵 Ćwiczenia głosu”)
Podgląd głosu na żywo (`LiveMeterView`): pasek głośności, a w ćwiczeniach melodii – linia tonu.
1. **Długie „aaaa”** – czas, głośność, równość, słabnięcie, stabilność tonu; rekord.
2. **Liczenie na jednym oddechu** – do ilu doliczono (rozpoznawanie liczb, także „dwadzieścia jeden”).
3. **Zielona strefa głośności** – czytanie tekstu z paskiem i strefą (zmiana ±2 dB); % czasu w strefie.
4. **Zjeżdżalnia tonu** – rozpiętość głosu w półtonach; do wyboru samogłoski (a, o, u, e, i, y), grupy samogłosek zmieniane w trakcie jazdy (u–o–a, a–o–u, i–e–a, u–i, o–i, a–e–i–o–u) albo „losowo”.
5. **Pytanie czy stwierdzenie** – czy ton na końcu poszedł w górę/w dół (24 zdania).
6. **Pa-ta-ka** – 4 warianty; sylaby/s, równość rytmu, słabnięcie.
7. **Łamańce językowe** – 14 łamańców oceniane słowo po słowie (tryb zdań).
8. **Mówienie w rytm** – metronom 2–3,5 sylaby/s, podświetlanie sylab; porównanie tempa z rytmem.
9. **Scenki** – 6 rozmów (kawiarnia, przychodnia, droga, sklep, sąsiad, lekarz); lektor jest rozmówcą.
10. **Dłuższy tekst** – poprawność słów, głośność w kolejnych odcinkach (wykres), tempo, melodia.

Analizy: `VoiceAnalysis.kt`. Treści: `VoiceContent.kt`.

## Oddech i rozluźnienie (przycisk „🧘 Oddech i luz”)
**Pomiar oddechu (mikrofon):**
- **Ile słów na jednym oddechu** – lista słów czytana na jednym wydechu; aplikacja liczy, do którego słowa
  doszedłeś, pamięta rekord i podpowiada, do którego słowa celować następnym razem.
- **Długi wydech („świeca”)** – „ffff” jak najdłużej i najrówniej; czas, równość, słabnięcie.
- **Migający płomień** – krótkie, zmienne wydechy przez 10 s; liczba wydechów.

**Sesje z lektorem** (`RelaxContent.kt`, 12 sesji): rozluźnienie ciała, szyja i ramiona, napnij–rozluźnij,
przeciąganie i ziewanie, oddech usta/nos, zapach róży, ciepły oddech, ramiona i oddech, oddech przeponowy,
napięcie i oddech, relaks na leżąco, „psia rozmowa”. Koło oddechu rośnie przy wdechu, maleje przy wydechu;
lektor może podpowiadać „wdech/wydech”. Pauza, „Dalej”, zapis do historii.

## Plan dnia i postępy
- **📅 Plan dnia** – zestaw ok. 10 minut („aaaa” ×3, pa-ta-ka, zielona strefa, 5 zdań, pytanie otwarte),
  odhaczany automatycznie; seria dni z rzędu, kalendarz 2 tygodni,
  **codzienne przypomnienie** o wybranej godzinie (pomijane, jeśli już ćwiczyłeś tego dnia).
- **📈 Postępy** – jeden ekran dla wszystkich ćwiczeń (także słów, zdań, akcentu i łamańców):
  wybór ćwiczenia i miary, wykres z trendem, eksport CSV.

## Podpowiedzi (cueing) i uspokojenie
- **Pasek głośności z celem** także przy słowach/zdaniach i mowie spontanicznej (strefa jak w „Zielonej strefie”).
- **Mówienie w rytm:** suwak tempa 1,5–4,0 sylaby/s; podpowiedź dźwiękiem, wibracją telefonu (nie trafia do
  nagrania) albo samym podświetlaniem; opcja akcentu (mocniejszy impuls, większa sylaba);
  **wygaszanie podpowiedzi** – po próbie z rytmem to samo zdanie bez rytmu i porównanie tempa.
- **Uspokojenie:** minuta spokojnego oddechu przed sesją (można pominąć), łagodne komunikaty bez czerwieni,
  mikrofon włączany samodzielnie („Mów teraz”), krótkie sesje (10 / 20 / wszystkie),
  na ekranie startowym karta „tydzień do tygodnia” (głośność, tempo, liczba ćwiczeń).

## Rozszerzenia 2.0 (inspirowane rodzajami ćwiczeń dykcyjnych; treści własne)
- **Zestawy słów i zdań wg głosek** (`WordSets.kt`): r, l, syczące, szumiące, ciszące, k/g/ch, p/b/m/f/w,
  nosowe ą/ę, zbitki spółgłoskowe, pary podobnych słów – wybór „📚 Zestaw” w Słowach i zdaniach.
- **Łamańce:** 41 (27 nowych, wg głosek).
- **Sylaby (logotomy):** pa po pe… / apa opo… / pap pop… / tra tro… – liczenie sylab, równość rytmu.
- **Jedno zdanie – różne emocje:** 3 wersje, porównanie tonu i głośności.
- **Gimnastyka buzi i rezonans** (Oddech i luz): język, wargi, żuchwa i podniebienie, mruczenie, wołanie.
- **Protezy językowe** w mowie spontanicznej i scenkach („jakby”, „po prostu”, „w sumie”…).
- Lista „Ile słów na jednym oddechu” – nowa, własna (173 słowa).

## Losowe zdjęcia z Unsplash (Opis obrazka)
Mowa spontaniczna → „🌐 Losowe zdjęcia z Unsplash” → wklej Access Key (unsplash.com/developers → Your apps).
Zdjęcia scen z życia (kuchnia, targ, park, dworzec…), wyświetlane prosto z Unsplash, z podpisem autora
i Unsplash (linki). Tryb demo API: 50 zapytań/h – wystarcza do użytku osobistego. Bez internetu
lub przy błędzie – zdjęcia z Twojej galerii. Kod: `Unsplash.kt`.

## Mów jasno i na luzie (2.2, pomysły z „Think Faster, Talk Smarter”; treści własne)
Nowa sekcja w „Mowie spontanicznej”:
- **🧭 Mów według planu** – losowa sytuacja + gotowy plan (Co? – I co z tego? – Co dalej?; Problem – Rozwiązanie – Korzyść; Odpowiedź – Przykład – Po co; Podobieństwa – Różnice – Wniosek; toast; przeprosiny; życzliwa uwaga). Kolejne kroki zaznacza się dużym przyciskiem; wynik: czas każdego kroku, pominięte kroki, proporcje.
- **🛒 Sprzedaj to!** – losowa rzecz i losowy kupujący, plan Problem – Rozwiązanie – Korzyść.
- **🪢 Oś opowieści** – bajka według zdań-zaczynów („Dawno temu…”, „Aż pewnego dnia…”, „Aż w końcu…”).
- **✂️ Krócej i krócej** – ten sam temat w 3 rundach: ok. 50, 25 i 12 słów.
- **🤝 Tak, i…** – lektor rzuca pomysł; sprawdzane: początek „Tak, i…” i brak „ale”.
- **🎯 Krótko mówiąc** – streszczenie rozwlekłej wypowiedzi jednym zdaniem (najważniejsze informacje + długość).
- **🙃 Zła nazwa** – 45 s nazywania przedmiotów błędnie; liczy nazwane przedmioty, czas reakcji i zawahania (wykrywanie mowy na żywo).
- W „Oddech i luz” nowa sesja **🫶 Przed rozmową** (wydech dwa razy dłuższy niż wdech).

## Opowiadanie, rozmowa, humor (2.3; pomysły z książek o opowiadaniu historii, łagodzeniu konfliktów, pogawędkach i humorze – treści własne)
Menu „Mowy spontanicznej” jest teraz podzielone na sekcje: Podstawy, Mów jasno i na luzie, Opowiadanie, Rozmowa, Z humorem.
- **🎬 Mocny początek** – 30 s na początek opowieści; wykrywa nudne wstępy („dzień dobry”, „chciałbym opowiedzieć”) i czy zaczęto od sceny.
- **👁 Film w głowie** – opis wspomnienia; liczy, ile z 5 zmysłów pojawiło się w opisie (słowa wyróżnione w tekście).
- **☕ Pogawędka** – lektor zagaduje; sprawdza, czy dodano coś od siebie (zamiast „lustra”) i czy na końcu padło pytanie otwarte.
- **❓ Pytanie, które otwiera** – zamiana pytania zamkniętego na takie, po którym ktoś opowiada; przykład w wyniku.
- **🥋 Spokojnie pod ostrzałem** – lektor odczytuje skargę; odpowiedź w 4 krokach (rozumiem – upewnię się – wyjaśniam – proponuję); wykrywa zwroty zaogniające („uspokój się”, „takie są zasady”…) i podniesiony głos względem zielonej strefy.
- **😄 Z przymrużeniem oka** – prawda o codziennej sprawie → „Nie znoszę…, bo…” → „Uwielbiam…, bo…”.
- **⏸ Pauza przed puentą** – czytanie krótkich żartów; mierzy pauzę przed puentą (cel 0,3–1,6 s) i czy puenta nie jest ciszej od wstępu.
- W „Mów według planu” nowe plany: **Opowieść z puentą** (bohater – kłopot – iskra – zmiana – puenta) i **Prośba z uzasadnieniem**.

## Więcej zdań (2.4)
- Każdy zestaw głosek ma teraz 24–28 zdań (wcześniej 8), lista domyślna – 68 zdań.
- Nowe zestawy: **Zdania z życia** (sklep, lekarz, przystanek, telefon – 40 zdań) i **Dłuższe zdania** (oddech i płynność – 20 zdań).
- Intonacja: 30 par pytanie/stwierdzenie; zdania do czytania z emocjami: 30.
- Kolejne sesje nie zaczynają się od tych samych zdań: bez mieszania – start tam, gdzie skończyła się poprzednia sesja; z mieszaniem – zdania z ostatniej sesji idą na koniec.
- Jeśli „Moja lista” była kiedyś edytowana i zapisana, zostaje Twoja wersja; nowe zdania domyślne pojawią się po „Przywróć domyślne” w edycji listy.

## Ćwiczenia dla osób z chorobami neurologicznymi (2.5)
**Ćwiczenia głosu** (menu podzielone na sekcje: Oddech, Głos i głośność, Melodia/rytm/tempo, Artykulacja, Mowa w prawdziwych warunkach, Pomiary):
- **〰 Drżenie głosu** – 7 s spokojnego „aaa”: drżenie tonu i głośności (% i częstotliwość 2,5–12 Hz), jitter, shimmer, wykres wysokości głosu. Lekkie/wyraźne drżenie – progi orientacyjne. Drżenie pokazuje też wynik „Długiego aaaa”.
- **🔋 Test zmęczenia głosu** – liczenie do 50; głośność i wysokość na początku vs na końcu.
- **🔊 Mówienie w hałasie** – szum generowany w aplikacji (gwar kawiarni / ulica / szum, 4 poziomy – od bardzo cichego; po wyniku podpowiedź, czy podnieść lub obniżyć poziom); 2 s pomiaru szumu, potem czytanie; głośność głosu z odjętym szumem, przewaga nad szumem, porównanie z ciszą (ostatnia „Zielona strefa”).
- **🚶 Mówienie w ruchu** – 2 × 30 s: siedząc i idąc (akcelerometr sprawdza ruch); porównanie głośności, tempa, przerw i wyraźności.
- **🎶 Mowa śpiewana** – zwroty na dwóch dźwiękach (sylaba akcentowana wyżej), wzór tonami, rytm wibracją; ton każdej sylaby.
- **🟦 Tablica tempa** – dotknięcie pola przy każdym słowie; równość tempa, tempo, wyraźność.

**Mowa spontaniczna – sekcja „Słowa i pamięć”:** 🔤 Słowa na literę (minuta), 🧠 Coraz dłuższe zdania (3–12 słów, 2 błędy kończą), 🔁 Mowa automatyczna (dni, miesiące, liczenie, przysłowia).

**Nowe kafelki na ekranie głównym:**
- **📋 Test tygodniowy** – „aaa”, pa-ta-ka, stały tekst, 30 s mowy; tabela: teraz / poprzednio / pierwszy pomiar ze strzałkami; **raport PDF** (Pobrane/TreningWymowy) z wykresami trendu, do udostępnienia.
- **💧 Przełykanie** – wibracja co 1–5 min przez 15–120 min, działa w tle (powiadomienie z „Zatrzymaj”); także w „Oddech i luz”.

## Wersja 2.0: drabinka głoski, rozmowa i porady (telefon i Windows; pomysły z ćwiczeń przy dyzartrii i książek o dykcji – treści własne)
- **🪜 Drabinka głoski** (kafelek na ekranie głównym, `LadderActivity`, treści `LadderContent.kt`): jedna głoska (r, l, syczące,
  szumiące, ciszące, k/g/ch, wargowe) od najłatwiejszego do najtrudniejszego – sama głoska → sylaby → krótkie słowa → dłuższe
  słowa → pary podobnych słów → wyrażenia → zdania → krótki tekst → rozmowa. Głoskę, sylaby i rozmowę ocenia się samemu
  (🔊 wzór, 🎤 nagranie i odsłuch, 🪞 lusterko), pozostałe poziomy to zwykła sesja słów/zdań z oceną rozpoznawaniem.
  Poziom zaliczony przy ≥ 80% – drabinka podświetla następny. Wyniki: historia `LADDER_<głoska>_<poziom>`.
- **🪞 Lusterko** (`MirrorView.kt`, CameraX): podgląd z przedniej kamery – w drabince i w sesji słów/zdań (przycisk 🪞).
  Tylko podgląd, obraz nie jest nagrywany ani zapisywany.
- **Czytanie dłuższego tekstu**: przełączniki „／ znaczniki oddechu” (tekst dzielony na grupy oddechowe, sprawdzane, czy pauzy
  wypadły przy „/”) i „💪 dużo · głośno · krótko” (osobna ocena: wyraźność, głośność względem zielonej strefy, słów na oddech).
- Nowe ćwiczenia głosu: **📅 Szeregi na oddechu** (dni, miesiące, liczby, planety, kolory tęczy), **🫁 Pół wdechu i zdanie**
  (prowadzony pełny oddech, potem pół wdechu i coraz dłuższe zdania), **🤲 Głos z oparciem – pchanie dłoni** (3 próby: zwyczajnie,
  z pchaniem, przeniesienie mocy) i **🪶 Miękki początek głosu** (czas narastania głosu na początku słów: < 25 ms = twardy atak,
  ≥ 50 ms = miękki start). Przed pchaniem / miękkim początkiem aplikacja pyta o typ głosu (`VoiceType.kt`) i ostrzega,
  gdy ćwiczenie nie pasuje (pchanie – nie przy głosie napiętym ani nadciśnieniu).
- **🗨 Rozmowa i porady** (`CommunicationActivity`, treści `CommunicationContent.kt`): tablica liter (literowanie / pierwsza litera,
  tak / nie / nie wiem), „powiedz za mnie” (telefon czyta napisane zdanie, gotowe zwroty), sygnały rozmowy na cały ekran
  (początek, temat, chwila, koniec) z **licznikiem prób** (po 2–5 nieudanych – podpowiedź: przerwa, litery, pisanie, pytania tak/nie),
  „zanim zaczniesz mówić”, „mów dużo · głośno · krótko”, **porady dla rodziny** (do udostępnienia) i **lista kontrolna**
  otoczenia i postawy z pomiarem szumu w pokoju – można ją włączyć przed każdą sesją słów i zdań.
- Nowe zestawy słów i zdań: dźwięczne i bezdźwięczne, łączenie słów („w oknie”, „z Ewą”), akcent w wyrazie (matematyka,
  czytaliśmy), samogłoski obok siebie (nauka, poeta), proste zdania na start, zwroty do rozmowy; kilkanaście tradycyjnych łamańców.
- Na Windows (`desktop/`): to samo – drabinka (`LadderScreen`), rozmowa i porady (`CommunicationScreen`, duże napisy na cały
  ekran, porady do schowka lub pliku), nowe ćwiczenia głosu i znaczniki oddechu, lista kontrolna przed sesją słów i zdań
  (`Checklist.kt`). Lusterko na komputerze otwiera aplikację Kamera Windows (okno obok programu).

## Wymagania na telefonie
- Android 10 lub nowszy.
- Polski głos syntezy mowy (Ustawienia → Zamiana tekstu na mowę). Aplikacja podpowie, jeśli go brakuje.

## Rozpoznawanie mowy – dwa sposoby (wybór na ekranie startowym)
1. **W telefonie (zalecane)** – Vosk, polski model `vosk-model-small-pl-0.22` (~50 MB),
   pobierany raz przy pierwszym starcie. Działa bez internetu.
   - Aplikacja sama nagrywa mikrofon i sama wykrywa początek i koniec wypowiedzi
     (`VoiceRecorder.kt`), więc „za cicho” pojawia się tylko, gdy zmierzony głos był naprawdę słaby.
   - Rozpoznawanie wybiera spośród słów z listy (+ „coś innego”), więc rozróżnia pary
     typu naga/noga, okap/okup, oman/omen.
   - Słowa, których nie ma w słowniku modelu, są automatycznie oceniane przez Google
     (na ekranie pojawi się dopisek „ocena: Google”).
2. **Google** – wymaga internetu; nagrania nie są wtedy zapisywane.

## Zapisywanie nagrań
Przy rozpoznawaniu w telefonie zaznacz „Zapisuj nagrania”. Każda próba zapisuje się jako WAV
w `Muzyka/TreningWymowy/<data_godzina>/`, np. `08_naga_proba2.wav`.
Zapisane nagranie to dokładnie ten dźwięk, który został oceniony.
- „▶ Moje nagranie” – odsłuch ostatniej próby; „Odsłuchaj” – wzorzec.
- W podsumowaniu: „▶ próba 1/2/3” przy każdym słowie oraz „Udostępnij nagrania”.

## Jak działa ocena (`WordMatcher.kt`)
- **dobrze** – rozpoznano dokładnie to słowo z wystarczającą pewnością
  (offline: ≥ 0,70 – `VOSK_LOW_CONFIDENCE`; Google: ≥ 0,40 – `LOW_CONFIDENCE`),
- **niewyraźnie** – niska pewność, „coś spoza listy” albo słowo bardzo podobne,
- **inne słowo** – rozpoznano wyraźnie inne słowo,
- **nie usłyszano** – detektor mowy nie wykrył głosu.

Jeśli ocena jest zbyt surowa, obniż `VOSK_LOW_CONFIDENCE` (np. do 0,55).
Liczba prób: `MAX_ATTEMPTS`, lista słów: `DEFAULT_WORDS` (oba w `MainActivity.kt`).

## Po udarze (kafelek „🧠 Po udarze”, `StrokeActivity.kt`, treści: `StrokeContent.kt`)
Ćwiczenia przy afazji, apraksji mowy i dyzartrii po udarze. Rodzaje ćwiczeń wzorowane na opisach metod terapii;
wszystkie słowa, zdania i obrazki (emoji) są własne.

**Szukanie słów**
- **Nazywanie z podpowiedziami** – obrazek → próba → podpowiedzi coraz mocniejsze: znaczenie, pierwsza sylaba,
  zdanie do dokończenia, powtórzenie. Zapis, przy której podpowiedzi się udało. Rozpoznawanie z ograniczonym słownikiem
  (nazwy wszystkich obrazków) + rozpoznawanie swobodne; rodzaj błędu: znaczeniowy („kot” zamiast „pies”), brzmieniowy, inne słowo.
- **Cechy znaczenia** – grupa, do czego służy, gdzie, jak wygląda, skojarzenia → nazwa.
- **Cechy brzmienia** – pierwsza głoska, liczba sylab, ostatnia głoska, słowo na tę samą głoskę → nazwa.

**Czasowniki i zdania**
- **Sieć czasownika** – kto? co? (3 pary), czytanie zdań, gdzie? dlaczego?, całe zdanie.
- **Rozbudowuj zdanie** – „Co się dzieje?” → kto → gdzie → dlaczego (wybór z dwóch, gdy brakuje słów) → całe zdanie samodzielnie;
  porównanie długości wypowiedzi na początku i na końcu.
- **Odmiana** – czas, osoba, liczba, przypadek; rozpoznaje „inną formę tego samego słowa”.

**Apraksja**
- **Drille** – zestawy po 10 słów na tę samą głoskę (jedno-, dwu-, wielosylabowe), czytane bez zatrzymywania aż do 100%;
  aplikacja pamięta zestaw dla każdej głoski. Słowa: własna lista + pasujące słowa z zestawów wg głosek.
- **Patrz, słuchaj, mów razem** – lusterko, wzór, mówienie chórem, echo, samodzielnie.
- **Terapia melodyczna** – zwrot na dwóch dźwiękach, sylaby wysokie/niskie, stukanie (duży przycisk) i wibracja;
  7 kroków od słuchania do odpowiedzi na pytanie.
- **Mowa automatyczna** – serie (dni, miesiące, liczenie) i przysłowia, lektor zaczyna.

**Codzienne sytuacje** – **skrypty** (5 etapów: z lektorem → sam → luki → większe luki → z pamięci; własne skrypty,
słowa w `[ ]` nie są sprawdzane), **tablica komunikacyjna** (lektor mówi zwrot, własne zwroty) i **karta „Mam afazję”**,
**porady dla opiekuna** i **ocena przez opiekuna** (✓/✗ po każdej próbie zamiast samego rozpoznawania).

**Rozumienie, czytanie, pisanie** – wskaż obrazek (słowo, dwa słowa po kolei, „do czego służy”), pytania tak/nie;
czytanie po cichu (słowo, opis, pisownia: morze/może, rzeka/żeka…); pisanie (przepisz 3× i z pamięci, ułóż z liter, dyktando).

**Wyraźna mowa krok po kroku** – słowa → zwroty → zdania → akapit (ocena rozpoznawaniem w zwykłej sesji słów/zdań)
→ opis obrazka → rozmowa (nagranie, odsłuch, samoocena); poziom zaliczony przy 80%.

**Tryb „po udarze”** (⚙️): duże litery i przyciski, dłuższy czas na odpowiedź, wolniejszy lektor, ocena przez opiekuna,
długość serii (5/8/12/20). **📋 Raport dla logopedy** – ostatnie 14 dni: wyniki pierwsze/ostatnie/średnie,
słowa sprawiające trudność i potrzebne podpowiedzi; udostępnianie mailem. Wyniki są też w „📈 Postępy”.
