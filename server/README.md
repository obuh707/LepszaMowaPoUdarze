# Lepsza Mowa – serwer wyników

Program dla Windows, który zbiera wyniki ćwiczeń z kilku telefonów i komputerów z aplikacją Lepsza Mowa
i pokazuje je w przeglądarce: kalendarz ćwiczeń, wykresy każdej miary, porównanie urządzeń jednej osoby
i porównanie osób między sobą. Przydaje się np. logopedzie z kilkoma pacjentami albo w domu, gdy ćwiczy się
na telefonie i na komputerze.

<img src="../docs/zrzuty/serwer-panel.png" width="720" alt="Panel wyników">

## Uruchomienie

1. Pobierz `LepszaMowaSerwer-windows.zip` z **Releases → „Najnowsza wersja”**, rozpakuj i uruchom `LepszaMowaSerwer.exe`
   (Java jest w środku, nic nie trzeba instalować).
2. Otworzy się małe okno z **adresem** (np. `192.168.1.10:8765`) i **kluczem dostępu** oraz panel w przeglądarce.
   Jeśli Windows zapyta o zaporę – zezwól na dostęp w **sieciach prywatnych**.
3. W aplikacji:
   - telefon: **Postępy → Wysyłanie wyników na serwer…**,
   - Windows: przycisk **Wysyłanie na serwer** na ekranie startowym (na tym samym komputerze adres `localhost`),

   zaznacz „Wysyłaj wyniki”, wpisz adres, klucz i imię, kliknij **Sprawdź połączenie**, potem **Zapisz i wyślij**.
4. Od tej chwili aplikacja wysyła wyniki sama po każdym ćwiczeniu (i przy starcie). Pierwszy raz – całą historię.

Telefon musi być w tej samej sieci (Wi-Fi) co komputer z serwerem. Zamknięcie okna serwera kończy jego pracę.

## Jak to działa

- Każda instalacja aplikacji ma stały, losowy identyfikator. Urządzenia z tym samym **imieniem** panel łączy w jedną
  osobę (np. „Jan Kowalski” na telefonie i na laptopie); nazwę można też zmienić w panelu.
- Aplikacja wysyła wpisy nowsze niż poprzednio wysłane, z 3-dniowym zapasem (oceny AI dopisują się później).
  Wpis o tym samym czasie i ćwiczeniu jest nadpisywany, więc nic się nie dubluje. Jeśli serwer ma mniej wyników niż
  telefon (nowy serwer, usunięte dane), aplikacja wysyła całą historię od nowa.
- Bez internetu: wszystko dzieje się w sieci lokalnej, dane nie wychodzą poza ten komputer.

## Dane i ustawienia

Folder danych: `%LOCALAPPDATA%\LepszaMowaSerwer` (przycisk „Folder danych” w oknie):

| Plik | Zawartość |
|---|---|
| `serwer.properties` | port (domyślnie 8765), klucz dostępu, hasło panelu, nazwa serwera |
| `urzadzenia\<id>.jsonl` | wyniki urządzenia – ten sam format co historia w aplikacji |
| `urzadzenia\<id>.json` | opis urządzenia (nazwa, system, ostatnia wysyłka) |
| `katalog.json` | nazwy ćwiczeń i miar przysłane przez aplikacje |
| `usuniete\` | urządzenia usunięte w panelu (do ręcznego skasowania) |

**Panel z innego komputera lub telefonu:** domyślnie panel działa tylko na komputerze z serwerem (wyniki to dane
o zdrowiu). Aby oglądać go np. z laptopa, wpisz hasło w linii `haslo=` w `serwer.properties` i uruchom serwer ponownie;
przeglądarka zapyta o nie (nazwa użytkownika dowolna). Połączenie nie jest szyfrowane (HTTP) – używaj tylko w zaufanej
sieci domowej lub gabinetowej.

Kopia zapasowa = skopiowanie całego folderu danych. Wyniki każdego urządzenia można też pobrać z panelu jako CSV (Excel).

## Opcje uruchomienia

```
LepszaMowaSerwer.exe [--dane <folder>] [--port <numer>] [--bez-okna]
```

`--bez-okna` – bez okna, komunikaty w konsoli (np. do uruchamiania jako usługa lub na serwerze z Linuksem:
`bin/LepszaMowaSerwer --bez-okna` z `gradlew installDist`).

## API (dla zainteresowanych)

| Adres | Opis |
|---|---|
| `GET /api/ping` | test połączenia (nagłówek `X-Klucz`) |
| `POST /api/upload` | `{device, name, platform, app, entries:[…], catalog?}` z nagłówkiem `X-Klucz` → `{added, updated, total}` |
| `GET /api/devices`, `/api/device/<id>`, `/api/device/<id>/csv`, `/api/catalog`, `/api/info` | dane dla panelu |

## Budowanie

`server\gradlew.bat windowsApp` → `server\build\windows\LepszaMowaSerwer` (wymaga JDK 17+). GitHub buduje go
automatycznie razem z aplikacją.
