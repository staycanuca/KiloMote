<p align="center">
  <img src="docs/kilomote-logo.svg" alt="" width="72" height="72">
</p>
<h1 align="center">KiloMote: Remote for LG TV</h1>
<p align="center">A 78 KiB Android remote for LG webOS TVs. Pair over Wi-Fi and control your TV from your phone.</p>
<p align="center"><a href="#pair-your-tv">Pair your TV</a> · <a href="#controls">Controls</a> · <a href="#build-and-test">Build and test</a></p>

<p align="center">
  <a href="docs/screenshots/dpad.png"><img src="docs/screenshots/dpad.png" width="224" alt="Dark remote with directional pad, OK button, and volume and brightness sliders"></a>
  <a href="docs/screenshots/touchpad.png"><img src="docs/screenshots/touchpad.png" width="224" alt="Light remote with circular touchpad and the same navigation controls"></a>
</p>
<p align="center"><em>Dark remote with color keys and light touchpad with playback controls. Tap either screenshot for full resolution.</em></p>

<details>
<summary>See the number pad and settings</summary>

<p align="center">
  <a href="docs/screenshots/keypad.png"><img src="docs/screenshots/keypad.png" width="224" alt="Number pad with digits, list, guide, info, and exit controls"></a>
  <a href="docs/screenshots/settings.png"><img src="docs/screenshots/settings.png" width="224" alt="Settings for saved TVs, remote controls, app shortcuts, and appearance"></a>
</p>
</details>

## Pair your TV

1. Turn on your LG webOS TV. Connect your phone to the same local network. The TV can use Wi-Fi or Ethernet.
2. Open KiloMote on Android 8.0 or later and select the TV. If discovery misses it, choose **Enter IP** and enter the address from the TV’s network settings.
3. Accept the pairing prompt on the TV and give it a name on your phone.

For a second TV, open **Settings → Saved TVs → Add a TV**. Tap the TV name at the top of the remote to switch.

## Controls

- **Navigate.** Hold a direction to repeat, press **OK** to select, or choose **Pad** to swipe and tap. **123** opens the number pad.
- **Adjust volume and brightness.** Use your phone’s volume keys, or tap or drag the sliders. A dash means the TV hasn’t reported a level. Settings can replace brightness with channel buttons.
- **Change picture or sound.** Tap **Picture** or **Sound** to request the current input’s available modes. If your TV shares the list, tap a mode to apply it from your phone. **TV settings** provides a fallback, and **Audio** opens the TV’s sound output controls.
- **Launch apps and enter text.** Pin up to eight installed TV apps in Settings. Use **Type** for a focused text field, **Msg TV** for an on-screen message, or Android’s share menu to send a link.
- **Control power.** Use the remote, a home-screen widget, or the Quick Settings tile. Wake-on-LAN requires a TV that supports network wake and its MAC address under **Settings → Saved TVs**. Widgets also support screen-off and app shortcuts.

Pairing details stay on your phone. [Privacy policy](https://kartikeyakotkar.github.io/KiloMote/privacy.html)

## Build and test

Install JDK 17 or later and Android SDK Platform 36. From the repository root, run:

```sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To install it on a USB-connected device with debugging enabled, run `./gradlew installDebug`.

For a release APK and Android App Bundle, run `./gradlew assembleRelease bundleRelease`. Set `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` to use your release key. Without signing credentials, release builds produce unsigned artifacts. Google Play requires an AAB signed with the app’s upload key.

GitHub Actions uploads the release APK and AAB on each successful build. Find them under the workflow run’s **Artifacts** section; builds without signing credentials are uploaded as `kilomote-release-unsigned`.

The main branch uses Jetpack Compose with Material 3 for the remote screen and a Kotlin WebSocket client. [UI](app/src/main/java/com/kilomote/tv/ui) · [Networking](app/src/main/java/com/kilomote/tv/net) · [Protocol tests](app/src/test/java/com/kilomote/tv/net) · [CI workflow](.github/workflows/ci.yml)
