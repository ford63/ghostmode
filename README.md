# Ghost Mode

A manual Android launcher with profiles. Each profile is its own home screen: pick its apps, give it a color, switch with one tap.

## Run it

1. Open this folder in Android Studio (Ladybug or newer) and let Gradle sync.
2. If sync reports a missing Gradle wrapper, run `gradle wrapper --gradle-version 8.9` in this folder.
3. On your Galaxy, turn on Developer options and USB debugging, then press Run.
4. In the app, tap **Set up** on the banner and choose Ghost Mode as the home app.
   If no prompt appears, open Settings, search for "default apps", and pick Ghost Mode for the home screen.

## Structure

- `data/GhostDatabase.kt`: Room tables (profiles, profile apps, preferences) and the DAO.
- `LauncherViewModel.kt`: profile state, active profile, installed app discovery.
- `MainActivity.kt`: launcher activity, home-app role request, screen navigation.
- `HomeScreen.kt`: home grid and the profile switcher sheet.
- `ProfileScreens.kt`: profile editor and app picker.
- `Common.kt`: icon cache, app launching, color palette.

## Notes

- Minimum Android 10 (API 29). Targets API 35.
- Only permission: `QUERY_ALL_PACKAGES`, so the launcher can list installed apps.
- No account and no network. Everything stays on the device.
- Long-press an app to remove it from the current profile. Undo is in the snackbar. Apps are never uninstalled.
- Before publishing to Google Play, raise `targetSdk` to the version Play currently requires.
