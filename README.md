# Deck Launcher

Launcher Android in stile console/Steam Deck: tab in alto (Preferiti / Collezione / Recenti), carosello di icone con riflesso, barra dei pulsanti in basso. Pensato per gamepad, funziona anche col touch.

## Privacy
- **Nessun permesso** dichiarato nel manifest (niente internet, storage, contatti, `QUERY_ALL_PACKAGES`).
- Nessuna libreria di analytics/pubblicità. Dipendenze: solo Jetpack Compose, Activity, Coroutines.
- Preferiti e recenti restano in locale (SharedPreferences, esclusi da backup).

## Comandi
| Gamepad | Azione |
|---|---|
| D-pad / levetta sx | Naviga |
| L1 / R1 | Cambia tab |
| A | Apri app |
| X | Preferito (o tocco prolungato) |
| Y | App casuale |

## Build
- **GitHub Actions**: ogni push su `main` produce l'APK (Actions → ultimo run → *Artifacts*).
- **Locale**: JDK 17, Android SDK 37, Gradle 9.3.1 → `gradle :app:assembleRelease` (oppure apri la cartella con Android Studio).

Per firmare con la tua chiave aggiungi i secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Target
`minSdk 26` · `targetSdk 37` (Android 17) · `compileSdk 37` · AGP 9.1.1.

## Da personalizzare
Cambia `applicationId`/`namespace` (`com.example.decklauncher`), nome e icona con i tuoi.
