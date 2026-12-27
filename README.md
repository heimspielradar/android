# HeimspielRadar Android

Native Android-App für **HeimspielRadar** – entdecke Amateur-Basketballspiele (DBB) in deiner Umgebung.

## Tech-Stack
- **Kotlin + Jetpack Compose** (Material 3 / Material You Dynamic Color)
- **Android 12+** (`minSdk = 31`, `targetSdk = 35`)
- **MapLibre Native Android SDK** + kostenlose **OpenFreeMap**-Vektorkarten
- **Retrofit + OkHttp + kotlinx.serialization** gegen `https://api.heimspielradar.app/api`
- **Room** (50 km / 28-Tage Masterpool-Cache, Gefolgte Teams, lokale Tip-off-Erinnerungen)
- **Hilt** + **Navigation Compose** (inkl. Android App Links für `https://heimspielradar.app/matches/{id}`)

## Lokaler Build
```bash
./gradlew assembleDebug testDebugUnitTest
```
