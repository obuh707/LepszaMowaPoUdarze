# Lepsza Mowa – trening wymowy

Aplikacja do ćwiczenia wymowy, głosu i mowy spontanicznej – z oceną nagrań, pomiarami głosu
(m.in. drżenie, jitter, shimmer, głośność, tempo) i tygodniowym raportem dla logopedy.

| Folder | Co to jest |
|---|---|
| `android/` | aplikacja na telefon (Kotlin, Android 10+) – szczegóły w [android/README.md](android/README.md) |
| `desktop/` | wersja na Windows 10/11 – szczegóły w [desktop/README.md](desktop/README.md) |

## Jak wygląda aplikacja

### Telefon (Android)

<table>
<tr>
<td align="center" valign="top" width="33%"><img src="docs/zrzuty/tel-01-start.png" width="240" alt="Ekran startowy"><br><b>Ekran startowy</b><br><sub>seria dni ćwiczeń, postęp planu dnia, najważniejsze pomiary z tygodnia i kafelki ćwiczeń</sub></td>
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

### Komputer (Windows)

<table>
<tr>
<td align="center" valign="top" width="50%"><img src="docs/zrzuty/pc-01-start.png" width="420" alt="Ekran startowy"><br><b>Ekran startowy</b><br><sub>kafelki wszystkich działów, seria dni i termin testu tygodniowego</sub></td>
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
</table>

<sub>Zrzuty pokazują przykładowe dane (historia ćwiczeń z 3 tygodni, przykładowy pakiet materiałów).
Robi je automatycznie workflow **„Zrzuty ekranu”** (zakładka Actions → „Run workflow”, albo push do gałęzi `zrzuty…`):
na telefonie test na emulatorze (`android/app/src/androidTest`), na Windows tryb `LepszaMowa --screenshots <folder>`.
Gotowe pliki trafiają do `docs/zrzuty`.</sub>

## Pobieranie gotowych plików
Po każdej zmianie GitHub sam buduje aplikację. Gotowe pliki są w zakładce
**Releases → „Najnowsza wersja”** (po prawej stronie strony repozytorium):

- `LepszaMowa-android.apk` – telefon (Android 10+),
- `LepszaMowa-windows.msi` – instalator dla Windows,
- `LepszaMowa-windows.zip` – Windows bez instalacji (rozpakuj, uruchom `LepszaMowa.exe`).

Aplikacja na Androida jest podpisana stałym kluczem (`android/keystore/debug.jks`), więc kolejne wersje
instalują się jedna na drugiej bez utraty historii ćwiczeń.

Wspólny kod (analiza głosu, ocena wymowy, treści) jest w `android/app/src/main/java/pl/treningwymowy/app`
i jest używany przez obie wersje.
