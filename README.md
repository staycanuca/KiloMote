# LG Cast & Remote

One Android app for LG webOS TVs that combines:

- **LG Cast Player** ([staycanuca/lg-cast-player](https://github.com/staycanuca/lg-cast-player), MIT): cast links, `.m3u` playlists, local files and Google Drive to the TV through a concurrent HTTP range proxy, a DLNA media server, and Kodi mode.
- **KiloMote** ([staycanuca/KiloMote](https://github.com/staycanuca/KiloMote)): a full remote with D-pad and touchpad, volume and brightness, picture and sound modes, app shortcuts, keyboard, home-screen widgets and a Quick Settings tile.

## Navigation

The **remote is the home screen**. Its bottom bar switches the control pad (**Remote · Touchpad · Numbers**) and opens the caster (**Cast · Drive**). The gear in the top bar opens *Remote settings* or *Cast & app settings*. In the caster, the **Remote** tab returns to the remote.

Layout, top to bottom: the TV picker pill with its connection status, power and settings; the volume rocker on the left, the round D-pad (or touchpad or number pad) in the middle, and mute plus channel up and down on the right; the Back, Home, Menu and Exit keys; the Input, Type, Info and More keys; the media keys; and a **Favourites** grid of TV apps (**+** edits it). **More** opens a sheet with picture and sound modes, audio output, screen off, a message to the TV, the guide, the color keys and brightness. Volume, channel and D-pad keys repeat while held.

Both parts share one blue Material 3 palette (`BrandColors` in `RemoteScreen.kt`, `res/values/colors.xml` for the caster). Wallpaper-based dynamic color is off by default; turning it on in Remote settings recolors only the remote.

## How the two halves fit together

| Area | Where it lives |
|---|---|
| Cast / Drive / Settings tabs | `app/src/main/java/com/lgcast/player/` (Views + Material 3) |
| Remote (home screen) | `app/src/main/java/com/kilomote/tv/` (Jetpack Compose) |
| Widgets and the "TV Power" tile | `com.kilomote.tv.widget` |
| Shared TV pairing | `com.kilomote.tv.data.SharedPairing` |

- **One pairing per TV.** Both webOS clients register with the same permission list and read and write keys through `SharedPairing`. A TV paired from the cast player's quick remote is already paired for the full remote, and the reverse also holds.
- **Same TV.** If the TV selected for casting is one the remote has saved, the **Remote** tab switches the remote to that TV.
- **Sharing a link** to the app offers two targets: *LG Cast & Remote* (cast the video through the proxy) and *Open in TV browser* (open the page in the TV's web browser).
- Remote drawables carry a `km_` prefix to avoid name clashes.

## Build on GitHub Actions (no local SDK needed)

`.github/workflows/android.yml` runs on every branch push, on pull requests, on tags `v*`, and manually from **Actions > Android build > Run workflow**. It runs the unit tests and uploads:

- `app-debug`: debug APK, always.
- `app-release`: signed release APK, when the signing secrets are set.
- A tag such as `v2.0.0` also publishes a GitHub Release with the signed APK.

### Signing

1. Run `./tools/create-keystore.ps1` once. It creates `%USERPROFILE%\.android-keys\lgcastremote-release.jks`, outside the repository.
2. Add the four repository secrets it prints: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.
3. **Back up the keystore and its password.** Android installs an update only if the update is signed with the same key.

The debug APK from CI is signed with a throwaway key that changes on every run, so install it only for testing. Because this app keeps the package name `com.lgcast.player`, uninstall any LG Cast Player you installed earlier with a different key before you install this one.

## Build locally

You need JDK 17 and Android SDK Platform 36 with Build-Tools 35. Point `local.properties` at the SDK, or set `ANDROID_HOME`.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. For a signed release, set `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`, then run `./gradlew assembleRelease`.

Requires Android 8.0 (API 26) or later.

## Desktop (Windows) remote

The `desktop/` folder is a separate Compose Desktop project that reuses the
remote's network core (webOS SSAP over WebSocket) as a Windows remote — pairing,
D-pad/touchpad/numbers, volume, media keys, favourites, TV discovery and
wake-on-LAN. See [desktop/README.md](desktop/README.md) for how to run/test/package it.

```powershell
# from the repo root, with a JDK 17+ on PATH / JAVA_HOME
.\gradlew.bat -p desktop run          # run
.\gradlew.bat -p desktop test         # unit tests
.\gradlew.bat -p desktop createDistributable   # standalone app folder (no Java needed)
```

The desktop app stores TVs and pairing keys in `%APPDATA%\KiloMote\config.json`.
The Android app and the desktop app do not share pairing state — each pairs with
the TV separately (the TV shows a prompt on first use from each app).
