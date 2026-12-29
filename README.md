# FitPlan

FitPlan to aplikacja na Androida napisana w Kotlinie i Jetpack Compose. Generator planów korzysta z Gemini przez Firebase AI Logic. Plany treningowe zawierają ćwiczenia, serie, powtórzenia i odpoczynek.

## Jak uruchomić generator AI

Do pierwszego uruchomienia potrzebujesz projektu Firebase. Plik konfiguracyjny pobrany z Firebase dodasz lokalnie do projektu. Nie wklejaj do aplikacji klucza Gemini — Firebase AI Logic pośredniczy w połączeniu z modelem i korzysta z Firebase App Check.

### 1. Utwórz projekt Firebase i dodaj aplikację

1. Otwórz [Firebase Console](https://console.firebase.google.com/) i zaloguj się na konto Google.
2. Wybierz **Utwórz projekt** i przejdź przez konfigurację. Google Analytics nie jest potrzebny.
3. Na stronie projektu wybierz **Dodaj aplikację** → **Android**.
4. Jako nazwę pakietu wpisz dokładnie:

   `com.example.fitplan`

5. Zarejestruj aplikację. SHA-1 nie jest potrzebny do samego generatora.
6. Pobierz plik `google-services.json` i skopiuj go do katalogu `app` w projekcie. Pełna ścieżka powinna wyglądać tak:

   `FitPlan/app/google-services.json`

   Nie zmieniaj nazwy pliku. Jest wykluczony z Git.

Jeśli Firebase prosi o SHA-256, uruchom `.\gradlew.bat :app:signingReport`. Skopiuj wiersz `SHA-256` z sekcji `Variant: debug` i dodaj go w Firebase Console: **Project settings** → **General** → aplikacja FitPlan → **SHA certificate fingerprints** → **Add fingerprint**. SHA-256 klucza debugowego dotyczy lokalnej wersji debug. Dla wersji release potrzebny jest odcisk certyfikatu, którym podpisujesz release.

### 2. Włącz Gemini w Firebase

1. W Firebase Console otwórz **AI Services** → **AI Logic**.
2. Wybierz **Get started**.
3. Jako dostawcę wybierz **Gemini Developer API**. To najprostsza opcja na początek; Firebase opisuje ją jako dostępną bezpłatnie. Limity i warunki mogą się zmieniać.
4. Dokończ konfigurację AI Logic. Firebase włączy też Firebase App Check.

### 3. Uruchom aplikację i zarejestruj token testowy

1. Otwórz projekt `FitPlan` w Android Studio.
2. Poczekaj na synchronizację Gradle.
3. Uruchom wariant `app` na emulatorze albo telefonie z Androidem i internetem. Do emulatora zaloguj się do Sklepu Play, jeśli Firebase wymaga usług Google Play.
4. Po pierwszym uruchomieniu otwórz w Android Studio okno **Logcat**.
5. Wyszukaj tekst `DebugAppCheckProvider` albo `debug secret`. Aplikacja wypisze token testowy App Check.
6. W Firebase Console otwórz **App Check** → **Apps**. Przy aplikacji FitPlan wybierz menu **⋮** → **Manage debug tokens** i dodaj token z Logcat.
7. Zamknij i uruchom aplikację ponownie.
8. Na ekranie głównym wpisz opis treningu albo wybierz jeden z przykładów, a potem naciśnij **Generuj plan**.

Token debugowy traktuj jak sekret: nie dodawaj go do kodu ani repozytorium i nie używaj go w wersji produkcyjnej.

### Uruchomienie z terminala

Po dodaniu `app/google-services.json` można zbudować aplikację poleceniem:

```powershell
.\gradlew.bat :app:assembleDebug
```

Gotowy plik APK znajdziesz tutaj:

`app/build/outputs/apk/debug/app-debug.apk`

Do testów przez Android Studio wygodniej użyć przycisku **Run** — Logcat jest wtedy dostępny od razu do skopiowania tokenu App Check.

## Jeśli generator nie działa

- **Komunikat o `google-services.json`** — sprawdź, czy plik jest w `app/google-services.json` i czy nazywa się dokładnie `google-services.json`.
- **Brak pasującego klienta / package name** — w Firebase aplikacja Android musi mieć identyfikator `com.example.fitplan`.
- **Błąd App Check lub odpowiedź 403** — dodaj świeży debug token z Logcat do listy tokenów debugowych w Firebase Console, a potem uruchom apkę ponownie.
- **Brak połączenia** — sprawdź internet emulatora lub telefonu oraz czy AI Logic jest włączone dla projektu.
- **Gemini jest przeciążone albo przekracza limit czasu** — aplikacja najpierw używa szybszego `gemini-3.5-flash-lite`, a przy przeciążeniu lub timeoutcie próbuje `gemini-3.8-flash`. Jeśli oba modele są zajęte, odczekaj chwilę i spróbuj ponownie.
- **Limit żądań** — darmowa ścieżka ma limity zależne od aktualnych zasad i dostępności usługi.

## Co robi generator

Aplikacja wysyła do Gemini opis treningu i ustawiony system jednostek. Model dobiera cel, poziom i czas do opisu oraz respektuje podaną liczbę ćwiczeń; jeśli jej nie ma, dobiera liczbę do czasu treningu. Plan zwraca po polsku jako JSON. Aplikacja sprawdza liczbę ćwiczeń, serie i długość przerw, a dopiero potem pokazuje wynik. Jeśli odpowiedź jest niepoprawna albo Firebase nie jest skonfigurowany, ekran wyświetla błąd zamiast udawać, że plan został wygenerowany.

W ustawieniach można zmienić motyw oraz jednostki używane przy generowaniu nowych planów. Aplikacja nie pokazuje przełączników przypomnień, bo nie ma jeszcze harmonogramu powiadomień.

Firebase AI Logic nie umieszcza klucza Gemini w kodzie aplikacji. Wariant debug używa tokenu testowego App Check; ten token wystarcza do lokalnego testu i sam nie wymaga SHA-256. Wariant release korzysta z Play Integrity. Przed jego użyciem skonfiguruj Play Integrity w Firebase Console i Google Play Console oraz zarejestruj SHA-256 certyfikatu release.

Opis żądania treningowego jest przesyłany do usługi Gemini w celu wygenerowania planu. Ostatni wygenerowany plan, historia ukończonych treningów i bieżąca sesja treningu są przechowywane lokalnie jako JSON w SharedPreferences, w prywatnym katalogu aplikacji. Aplikacja nie korzysta z osobnej bazy danych. Historia jest grupowana według dni, a strzałki pozwalają wybierać tygodnie. Kliknięcie dnia w pasku tygodnia filtruje historię w ekranie Moje plany; ponowne kliknięcie dnia albo wybór opcji Cała historia przywraca pełną listę. Statystyki i podsumowanie tygodnia używają tego samego wyboru tygodnia. Wykres ma osobny obszar na słupki i nazwy dni, a ich wysokość dopasowuje się do liczby treningów w wybranym tygodniu. Nowe wpisy przechowują kopię planu, dzięki czemu można otworzyć szczegóły i powtórzyć trening. Wpisy z poprzednich wersji nie zawierają planu. Po opuszczeniu treningu albo ponownym uruchomieniu aplikacji można wznowić tę samą sesję. Czas treningu w historii jest mierzony od rozpoczęcia do zakończenia sesji.

## Główne pliki

- `app/src/main/java/com/example/fitplan/MainActivity.kt` — start aplikacji i inicjalizacja Firebase.
- `app/src/main/java/com/example/fitplan/FitPlanApp.kt` — stan ekranów, nawigacja, timer i obsługa generowania.
- `app/src/main/java/com/example/fitplan/HomeScreen.kt` — ekran główny i formularz planera AI.
- `app/src/main/java/com/example/fitplan/PlanScreen.kt` — podgląd planu i ekran wykonywania treningu.
- `app/src/main/java/com/example/fitplan/PlansScreen.kt` — aktywny plan, tygodniowa aktywność i historia treningów.
- `app/src/main/java/com/example/fitplan/StatsScreen.kt` — statystyki i wykres aktywności.
- `app/src/main/java/com/example/fitplan/SettingsScreen.kt` — ustawienia aplikacji.
- `app/src/main/java/com/example/fitplan/CommonComponents.kt` i `AppNavigation.kt` — współdzielone komponenty i dolna nawigacja.
- `app/src/main/java/com/example/fitplan/WorkoutModels.kt` — modele planu, ćwiczenia i historii.
- `app/src/main/java/com/example/fitplan/PlanStorage.kt` — `WorkoutPlanRepository` zapisujący plan i historię lokalnie.
- `app/src/main/java/com/example/fitplan/GeminiWorkoutPlanGenerator.kt` — połączenie z Gemini, schemat odpowiedzi JSON i jej walidacja.
- `app/build.gradle.kts` — biblioteki Firebase AI Logic i Firebase App Check.

## Dokumentacja Firebase

- [Konfiguracja Firebase AI Logic na Androidzie](https://firebase.google.com/docs/ai-logic/get-started?platform=android)
- [Modele dostępne w Firebase AI Logic](https://firebase.google.com/docs/ai-logic/models)
- [Firebase App Check](https://firebase.google.com/docs/app-check/android/debug-provider)
