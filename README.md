# Trivia Quiz – semestrálne zadanie MOBV

Android aplikácia (Kotlin, Jetpack Compose, Material 3): kvíz nad [Open Trivia DB](https://opentdb.com/)
s históriou, štatistikami a gamifikáciou.

**APK:** [`apk/TriviaQuiz-1.0.apk`](apk/TriviaQuiz-1.0.apk)

## Ukážky

| Onboarding | Lobby | Hra |
|---|---|---|
| ![](docs/screenshots/1_onboarding.png) | ![](docs/screenshots/2_lobby.png) | ![](docs/screenshots/3_game.png) |

| Výsledok | História | Výzvy |
|---|---|---|
| ![](docs/screenshots/4_result.png) | ![](docs/screenshots/5_history.png) | ![](docs/screenshots/6_challenges.png) |

## Architektúra (MVVM + Repository)

```
UI (Compose)  →  ViewModel (StateFlow)  →  Repository  →  DataSource  →  Room / DataStore / Retrofit
```

- **UI:** obrazovka zobrazuje stav z `StateFlow` a akcie posiela do ViewModelu (jednosmerný tok dát).
- **Repository:** jediný zdroj pravdy.
  - Kategórie sa ukladajú do Room, takže lobby funguje aj offline.
  - Výsledok hry sa najprv uloží do Room a obrazovka výsledku ho číta z databázy.
- **DI:** Koin (`QuizApplication.kt`).

```
sk.stuba.mobv.zadanie
├── QuizApplication.kt      Koin modul, štart WorkManagera
├── MainActivity.kt         navigácia + spodná lišta
├── ReminderWorker.kt       WorkManager + notifikácie
├── domain/                 modely, QuizSession (herná logika), séria a pravidlá pripomienok
├── data/
│   ├── remote/TriviaApi.kt Retrofit API + TriviaRemoteDataSource (ošetrenie chýb)
│   ├── local/QuizDatabase.kt Room entity, DAO, TypeConverters
│   ├── local/QuizLocalDataSource.kt izolácia DAO od repozitára
│   ├── QuizRepository.kt
│   └── ProfileRepository.kt DataStore
└── ui/                     obrazovky (každá s vlastným ViewModelom)
```

## Room databáza

```mermaid
erDiagram
    quiz_results ||--o{ answers : "1:N, ON DELETE CASCADE"
    quiz_results {
        INTEGER id PK
        INTEGER played_at "Instant (TypeConverter), INDEX"
        INTEGER category_id "INDEX"
        TEXT category_name
        TEXT difficulty
        TEXT mode
        INTEGER duration_millis
        INTEGER total
        INTEGER correct
        INTEGER wrong
    }
    answers {
        INTEGER id PK
        INTEGER result_id FK "INDEX"
        INTEGER position
        TEXT question
        TEXT options "List<String> → JSON (TypeConverter)"
        TEXT correct_answer
        TEXT selected "NULL = vypršal čas"
        INTEGER time_millis
    }
    categories {
        INTEGER id PK
        TEXT name
    }
```

- **Atomický zápis:** výsledok aj všetky odpovede sa ukladajú v jednej transakcii (`@Transaction insertGame`).
- **Detail hry:** načíta sa cez reláciu `@Relation` (`QuizWithAnswers`).
- **Filtrovanie a radenie histórie:** robí priamo SQL dopyt.

## Splnenie zadania

| Požiadavka | Riešenie |
|---|---|
| Profil | Onboarding s menom, avatarom alebo fotkou (`PickVisualMedia`); uložené v DataStore, upraviteľné v záložke Profil |
| Lobby | Kategórie z `api_category.php`, náročnosť, typ otázok, mód |
| Časový limit | 15 s na otázku; po vypršaní sa otázka počíta ako nesprávna |
| Klasický kvíz / Maratón | 10 otázok / hra do prvej chyby |
| Dávky v maratóne | Po 50 otázkach; ďalšia dávka sa sťahuje na pozadí, keď zostáva ≤ 10 otázok. Session token zabráni opakovaniu otázok |
| Chyby siete | Timeout, offline a HTTP chyby sa prekladajú na zrozumiteľné hlášky. Pri limite API (kód 5) sa požiadavka zopakuje |
| HTML entity | `HtmlCompat.fromHtml` v repozitári |
| Časomiera | Čas každej otázky aj celkové trvanie hry |
| História | `LazyColumn`, radenie (najnovšie / najlepšie skóre / najrýchlejšie), filter kategórie, detail s farebným zvýraznením |
| 7 in a row | Každý deň aspoň 1 hra ≥ 80 %, zobrazuje sa postup 0–7; vynechaný deň sériu vynuluje |
| Marathon PB | Pri prekonaní rekordu sa zobrazí hláška na výsledku aj notifikácia |
| WorkManager | Kontrola každé 3 h: od 17:00 pripomenie nesplnenú výzvu, po 3 dňoch nečinnosti pripomenie nové otázky |
| Zdieľanie | `Intent.ACTION_SEND` s textom (skóre, kategória, čas) |

## Zostavenie

Potrebné je JDK 17.

```bash
./gradlew assembleRelease     # APK v app/build/outputs/apk/release/
./gradlew testDebugUnitTest   # unit testy hernej logiky, série a pripomienok
```
