# Mowa po udarze – trening mowy

Aplikacja do ćwiczenia wymowy, głosu i mowy spontanicznej – z oceną nagrań, pomiarami głosu
(m.in. drżenie, jitter, shimmer, głośność, tempo) i tygodniowym raportem dla logopedy.

Ta wersja powstała na bazie [Lepsza Mowa](https://github.com/obuh707/LepszaMowa) (obecnie 2.3.5) i różni się od niej
**ekranem startowym** (nowy kafelek) oraz **modułem „🧠 Po udarze”** – ćwiczeniami dla osób z afazją,
apraksją mowy i dyzartrią po udarze (opis w [android/README.md](android/README.md#po-udarze-kafelek--po-udarze-strokeactivitykt-treści-strokecontentkt)).

**Mowa po udarze to osobna aplikacja** – inna nazwa, ikona (fioletowa, dymek z sercem) i identyfikator, więc można ją
zainstalować **obok Lepszej Mowy** na tym samym telefonie (`pl.mowapoudarze.app`) i komputerze
(menu Start „MowaPoUdarze”, dane w `%APPDATA%\MowaPoUdarze`). Każda z aplikacji ma własną historię ćwiczeń.
Moduł „Po udarze” jest w obu wersjach – na telefonie i na Windows.

| Folder | Co to jest |
|---|---|
| `android/` | aplikacja na telefon (Kotlin, Android 10+) – szczegóły w [android/README.md](android/README.md) |
| `desktop/` | wersja na Windows 10/11 – szczegóły w [desktop/README.md](desktop/README.md) |
| `server/` | serwer wyników dla Windows – zbiera wyniki z wielu urządzeń i pokazuje je w przeglądarce – [server/README.md](server/README.md) |

## Jak wygląda aplikacja

### Telefon (Android)

<table>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-01-start.png" width="240" alt="Ekran startowy"><br><b>Ekran startowy</b><br><sub>seria dni ćwiczeń, postęp planu dnia, najważniejsze pomiary z tygodnia i kafelki ćwiczeń – także nowy kafelek „🧠 Po udarze”</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-02-plan-dnia.png" width="240" alt="Plan dnia"><br><b>Plan dnia</b><br><sub>zestaw na ok. 10 minut, przycisk „Wykonaj plan po kolei” i kalendarz ostatnich 2 tygodni</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-03-zdania.png" width="240" alt="Słowa i zdania"><br><b>Słowa i zdania</b><br><sub>słowa albo zdania, ćwiczenie akcentu, wybór zestawu (także „losowo ze wszystkich”), lektor i długość sesji</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-04-mowa-spontaniczna.png" width="240" alt="Mowa spontaniczna"><br><b>Mowa spontaniczna</b><br><sub>wolny temat, pytania otwarte, historyjki, opis obrazka – z analizą wypowiedzi i oceną AI</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-06-cwiczenia-glosu.png" width="240" alt="Ćwiczenia głosu"><br><b>Ćwiczenia głosu</b><br><sub>oddech, głośność, melodia, tempo i artykulacja – z pomiarem na żywo</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-07-zielona-strefa.png" width="240" alt="Zielona strefa głośności"><br><b>Zielona strefa głośności</b><br><sub>tekst do przeczytania i wskaźnik, który pilnuje właściwej głośności</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-08-oddech-i-luz.png" width="240" alt="Oddech i rozluźnienie"><br><b>Oddech i rozluźnienie</b><br><sub>ćwiczenia oddechowe z mikrofonem, przypomnienie o przełykaniu, gimnastyka buzi</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-09-drabinka.png" width="240" alt="Drabinka głoski"><br><b>Drabinka głoski</b><br><sub>jedna głoska krok po kroku: od samej głoski i sylab po zdania i rozmowę, z lusterkiem</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-10-rozmowa.png" width="240" alt="Rozmowa i porady"><br><b>Rozmowa i porady</b><br><sub>tablica liter, „Powiedz za mnie”, sygnały rozmowy oraz porady dla rodziny</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-11-test-tygodniowy.png" width="240" alt="Test tygodniowy"><br><b>Test tygodniowy</b><br><sub>cztery krótkie próby raz w tygodniu i raport dla logopedy</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-12-postepy.png" width="240" alt="Postępy"><br><b>Postępy</b><br><sub>wykresy wyników każdego ćwiczenia i porównanie z wcześniejszymi</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-13-materialy.png" width="240" alt="Materiały dodatkowe"><br><b>Materiały dodatkowe</b><br><sub>import własnych pakietów słów, zdań i tekstów oraz wybór, do których ćwiczeń trafiają</sub></td>
</tr>
</table>

### Telefon – moduł „🧠 Po udarze”

<table>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-01b-start-kafelki.png" width="240" alt="Ekran startowy – kafelki"><br><b>Ekran startowy – kafelki</b><br><sub>niżej na ekranie startowym: nowy kafelek „🧠 Po udarze”</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-14-po-udarze.png" width="240" alt="Po udarze – menu"><br><b>Po udarze – menu</b><br><sub>szukanie słów, czasowniki i zdania, ćwiczenia przy apraksji</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-15-po-udarze-dalej.png" width="240" alt="Po udarze – menu (dalej)"><br><b>Po udarze – menu (dalej)</b><br><sub>codzienne sytuacje, rozumienie, czytanie, pisanie, wyraźna mowa, ustawienia i raport</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-16-nazywanie.png" width="240" alt="Nazywanie z podpowiedziami"><br><b>Nazywanie z podpowiedziami</b><br><sub>obrazek i coraz mocniejsze podpowiedzi: znaczenie → pierwsza sylaba → zdanie → powtórzenie</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-17-cechy-znaczenia.png" width="240" alt="Cechy znaczenia"><br><b>Cechy znaczenia</b><br><sub>grupa, do czego służy, gdzie, jak wygląda – a na końcu nazwa</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-18-siec-czasownika.png" width="240" alt="Sieć czasownika"><br><b>Sieć czasownika</b><br><sub>kto? co? – a potem całe zdania z tym czasownikiem</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-19-rozbuduj-zdanie.png" width="240" alt="Rozbuduj zdanie"><br><b>Rozbuduj zdanie</b><br><sub>kto → gdzie → dlaczego; gdy brakuje słów – wybór z dwóch</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-20-drille.png" width="240" alt="Drille (apraksja)"><br><b>Drille (apraksja)</b><br><sub>10 słów na tę samą głoskę, czytane bez zatrzymywania aż do 100%</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-21-terapia-melodyczna.png" width="240" alt="Terapia melodyczna"><br><b>Terapia melodyczna</b><br><sub>sylaby wysokie i niskie, melodia, stukanie dużym przyciskiem i wibracja</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-22-skrypt.png" width="240" alt="Skrypty"><br><b>Skrypty</b><br><sub>wyuczone wypowiedzi w 5 etapach – tu „z lukami”</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-23-tablica.png" width="240" alt="Tablica komunikacyjna"><br><b>Tablica komunikacyjna</b><br><sub>dotknij, a lektor powie; własne zwroty</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-24-karta-afazja.png" width="240" alt="Karta „Mam afazję”"><br><b>Karta „Mam afazję”</b><br><sub>do pokazania rozmówcy albo przeczytania na głos</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-25-rozumienie.png" width="240" alt="Rozumienie ze słuchu"><br><b>Rozumienie ze słuchu</b><br><sub>lektor mówi, Ty wskazujesz obrazek</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-26-pisanie.png" width="240" alt="Pisanie"><br><b>Pisanie</b><br><sub>ułóż słowo z liter; także przepisywanie z pamięci i dyktando</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-27-wyrazna-mowa.png" width="240" alt="Wyraźna mowa krok po kroku"><br><b>Wyraźna mowa krok po kroku</b><br><sub>od słów do rozmowy, poziom zaliczony przy 80%</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-28-ustawienia.png" width="240" alt="Tryb „po udarze”"><br><b>Tryb „po udarze”</b><br><sub>duże przyciski, dłuższy czas na odpowiedź, wolny lektor, ocena przez opiekuna</sub></td>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-29-raport.png" width="240" alt="Raport dla logopedy"><br><b>Raport dla logopedy</b><br><sub>14 dni: wyniki, trudne słowa, potrzebne podpowiedzi – do wysłania mailem</sub></td>
</tr>
</table>

### Komputer (Windows)

<table>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-01-start.png" width="420" alt="Ekran startowy"><br><b>Ekran startowy</b><br><sub>kafelki wszystkich działów (także „Po udarze”), seria dni i termin testu tygodniowego</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-02-slowa-i-zdania.png" width="420" alt="Słowa i zdania"><br><b>Słowa i zdania</b><br><sub>ustawienia sesji: słowa lub zdania, zestaw, lektor, akcent w zdaniu</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-03-mowa-spontaniczna.png" width="420" alt="Mowa spontaniczna"><br><b>Mowa spontaniczna</b><br><sub>zadania od wolnego tematu po zabawy z myśleniem w biegu</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-04-cwiczenia-glosu.png" width="420" alt="Ćwiczenia głosu"><br><b>Ćwiczenia głosu</b><br><sub>oddech, głośność, melodia i rytm</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-05-oddech-i-luz.png" width="420" alt="Oddech i luz"><br><b>Oddech i luz</b><br><sub>rozluźnienie i oddech z lektorem</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-06-test-tygodniowy.png" width="420" alt="Test tygodniowy"><br><b>Test tygodniowy</b><br><sub>te same cztery próby co na telefonie – wyniki da się porównać</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-07-postepy.png" width="420" alt="Postępy"><br><b>Postępy</b><br><sub>wykres wybranej miary dla wybranego ćwiczenia</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-08-drabinka.png" width="420" alt="Drabinka głoski"><br><b>Drabinka głoski</b><br><sub>dziewięć poziomów jednej głoski z oceną rozpoznawaniem mowy</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-09-rozmowa-i-porady.png" width="420" alt="Rozmowa i porady"><br><b>Rozmowa i porady</b><br><sub>narzędzia do rozmowy, porady i lista kontrolna</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-10-materialy.png" width="420" alt="Materiały dodatkowe"><br><b>Materiały dodatkowe</b><br><sub>zaimportowane pakiety i ich przydział do ćwiczeń</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-11-po-udarze.png" width="420" alt="Po udarze – menu"><br><b>Po udarze – menu</b><br><sub>te same ćwiczenia co w telefonie, w sześciu działach</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-12-nazywanie.png" width="420" alt="Nazywanie z podpowiedziami"><br><b>Nazywanie z podpowiedziami</b><br><sub>obrazek i coraz mocniejsze podpowiedzi</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-13-terapia-melodyczna.png" width="420" alt="Terapia melodyczna"><br><b>Terapia melodyczna</b><br><sub>sylaby wysokie i niskie, melodia i duży przycisk do stukania</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-14-drille.png" width="420" alt="Drille (apraksja)"><br><b>Drille (apraksja)</b><br><sub>10 słów na tę samą głoskę; po próbie kolory: wyraźne / niewyraźne</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-15-skrypt.png" width="420" alt="Skrypty"><br><b>Skrypty</b><br><sub>wyuczone wypowiedzi w 5 etapach – tu „z lukami”</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-16-tablica.png" width="420" alt="Tablica komunikacyjna"><br><b>Tablica komunikacyjna</b><br><sub>kliknij, a lektor powie; własne zwroty; karta „Mam afazję”</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-17-rozumienie.png" width="420" alt="Rozumienie ze słuchu"><br><b>Rozumienie ze słuchu</b><br><sub>lektor mówi, Ty wskazujesz obrazek</sub></td>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-18-raport.png" width="420" alt="Raport dla logopedy"><br><b>Raport dla logopedy</b><br><sub>14 dni wyników – do skopiowania albo zapisania w pliku</sub></td>
</tr>
</table>

<sub>Zrzuty pokazują przykładowe dane (historia ćwiczeń z 3 tygodni, przykładowy pakiet materiałów).
Robi je automatycznie workflow **„Zrzuty ekranu”** (zakładka Actions → „Run workflow”, albo push do gałęzi `zrzuty…`):
na telefonie test na emulatorze (`android/app/src/androidTest`), na Windows tryb `MowaPoUdarze --screenshots <folder>`.
Gotowe pliki trafiają do `docs/zrzuty`. Domyślnie powstają tylko zrzuty ekranu startowego i modułu „Po udarze”
(pozostałe są takie same jak w LepszaMowa); wszystkie – „Run workflow” z zaznaczonym „Wszystkie zrzuty”.
Ekrany „Po udarze” są też w wersji na Windows (pc-11 … pc-18).</sub>

## Pobieranie gotowych plików
Po każdej zmianie GitHub sam buduje aplikację. Gotowe pliki są w zakładce
**Releases → „Najnowsza wersja”** (po prawej stronie strony repozytorium):

- `MowaPoUdarze-android.apk` – telefon (Android 10+),
- `MowaPoUdarze-windows.msi` – instalator dla Windows,
- `MowaPoUdarze-windows.zip` – Windows bez instalacji (rozpakuj, uruchom `MowaPoUdarze.exe`),
- `LepszaMowaSerwer-windows.zip` – serwer zbierający wyniki z wielu telefonów i komputerów i pokazujący je
  w przeglądarce (rozpakuj, uruchom `LepszaMowaSerwer.exe`) – szczegóły w [server/README.md](server/README.md).

Aplikacja na Androida jest podpisana stałym kluczem (`android/keystore/debug.jks`), więc kolejne wersje
instalują się jedna na drugiej bez utraty historii ćwiczeń.

Wspólny kod (analiza głosu, ocena wymowy, treści) jest w `android/app/src/main/java/pl/treningwymowy/app`
i jest używany przez obie wersje.
