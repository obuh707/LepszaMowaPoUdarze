# Materiały dodatkowe – format pakietu

Aplikacja (telefon i Windows) może korzystać z **własnych materiałów użytkownika**: słów, zdań, łamańców i tekstów,
np. przygotowanych z posiadanych książek. Repozytorium i aplikacja **nie zawierają takich treści** – znają tylko format pliku.
Pakiet importuje się w aplikacji: telefon – „📚 Materiały dodatkowe (import)” na ekranie głównym, Windows – kafelek
„Materiały dodatkowe”. Kopia pliku trafia do prywatnego katalogu aplikacji (telefon: pamięć aplikacji,
Windows: `%APPDATA%\LepszaMowa\materials`) i nigdzie nie jest wysyłana.

> Importuj tylko materiały, z których możesz legalnie korzystać – np. sporządzone na własny użytek z książek, które masz.
> Nie publikuj pakietów z cudzymi treściami w repozytorium ani w wydaniach.

Dla każdego pakietu można w aplikacji włączać i wyłączać ćwiczenia, do których dokłada treści.

## Plik

Plik tekstowy `.json` (UTF-8). Wymagane są tylko `format` i `title` – pozostałe pola są opcjonalne,
puste lub brakujące pomija się.

```json
{
  "format": "lepszamowa-materialy",
  "version": 1,
  "id": "moja-ksiazka",
  "title": "Tytuł książki",
  "author": "Autor",
  "note": "Do użytku własnego.",

  "wordSets": [
    { "id": "zbitki", "title": "Zbitki spółgłoskowe", "hint": "wymawiaj każdą głoskę",
      "words": ["słowo", "…"], "sentences": ["Zdanie.", "…"] }
  ],
  "ladder": [
    { "sound": "r", "syllables": ["tra tre try"], "words": [], "longWords": [],
      "pairs": [["rak", "lak"]], "phrases": [], "sentences": [], "texts": [], "talk": [] },
    { "sound": "ł", "title": "Głoska ł", "letters": "Ł", "howTo": "Wargi w dzióbek…",
      "isolation": ["łłł"], "syllables": ["ła ło łu"], "words": ["łódka"], "sentences": ["…"] }
  ],
  "twisters": ["Łamaniec."],
  "readingTexts": [ { "title": "Tytuł tekstu", "text": "Dłuższy tekst do czytania…" } ],
  "emotionSentences": ["Zdanie do powiedzenia z różnymi emocjami."],
  "melodicPhrases": ["krótki zwrot"],
  "series": [ { "title": "Nazwa szeregu", "items": ["jeden", "dwa", "trzy"] } ],
  "halfBreath": ["Krótkie zdanie na pół wdechu."],
  "softOnset": [ ["Ala", "Ewa", "okno"] ],
  "questions": ["Jakie miejsce najbardziej chciałbyś odwiedzić?"],
  "vowelRows": [ { "title": "Nazwa zestawu", "how": "Jak ćwiczyć", "rows": ["a e i", "o u y"] } ]
}
```

| Pole | Ćwiczenie | Uwagi |
|---|---|---|
| `wordSets` | Słowa i zdania – nowe zestawy (📚 w wyborze zestawu) | `words` – czytanie słów, `sentences` – zdań (też akcent, tempo, rytm) |
| `ladder` | Drabinka głoski | `sound`: `r`, `l`, `s`, `sz`, `si`, `kg`, `pb` dokłada do istniejącej głoski; inna wartość z `title` tworzy nową głoskę |
| `twisters` | Łamańce językowe | |
| `readingTexts` | Dłuższy tekst, zielona strefa, mówienie w hałasie | |
| `emotionSentences` | Emocje w głosie | neutralne zdania mówione z różnymi emocjami |
| `melodicPhrases` | Mowa śpiewana | 2–4 słowa |
| `series` | Szeregi na oddechu | co najmniej 2 pozycje |
| `halfBreath` | Pół wdechu i zdanie | |
| `softOnset` | Miękki początek głosu | grupy słów zaczynających się od samogłoski lub „h” |
| `vowelRows` | Samogłoski: staccato i legato | zestawy rzędów; w rzędzie tylko samogłoski ustne (a e i o u y), rozdzielone spacją |
| `questions` | Mowa spontaniczna – pytania otwarte (też „Oddech przed odpowiedzią”) | pytania, na które odpowiada się pełnymi zdaniami |

Pakiet o tym samym `id` (albo tytule, gdy brak `id`) przy ponownym imporcie zastępuje poprzedni.
Przykład z treściami własnymi: [przyklad-pakietu.json](przyklad-pakietu.json).
