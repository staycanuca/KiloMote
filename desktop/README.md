# KiloMote Desktop (Windows)

A Windows desktop remote for LG webOS TVs, rebuilt from the Android remote's
network core. It is a separate Gradle project so it does not touch the Android app.

## What works

- **Pairing** over SSAP (`wss://<tv-ip>:3001`) with the TV's on-screen prompt,
  using the same permission list as the Android remote. The TV prompts once.
- **Remote**: D-pad (hold to repeat), touchpad (move + click + scroll wheel), number pad,
  volume rocker, mute (shows its state), channel up/down,
  Back/Home/Menu/Exit, Input/Type/Info/More,
  media keys (rewind/play/pause/stop/fast-forward).
- **PC keyboard control**: drive the remote from the keyboard — arrows = D-pad,
  Enter = OK, Backspace = Back, Esc = Exit, Home = Home, `+`/`-` = volume,
  `M` = mute, Page Up/Down = channel, `0`–`9` = number keys, and media keys
  (play/pause/stop/rewind/fast-forward) where the keyboard sends them. Shortcuts
  fire only while a TV is connected and never while you type in a text field.
- **TV discovery**: SSDP multicast + TCP port-3001 scan of the local subnets,
  or entering the TV IP manually.
- **Favourites**: pick up to 8 TV apps and launch them with one click.
- **All apps**: browse and search every app on the TV and launch any of them
  (the grid icon next to Favourites).
- **Light / dark theme** toggle in the top bar (also in settings).
- **Keep window on top**: an option in settings pins the remote above other windows.
- **More**: picture mode, sound mode, audio output, screen off/on, send a message
  to the TV, Guide, color keys, brightness slider.
- **Keyboard**: type into the focused field on the TV (text is diffed), Enter key.
- **Wake-on-LAN**: turns the TV on. Need the TV's MAC (fetched automatically
  during pairing; editable in TV details). Requires "Mobile TV On"/wake-on-LAN
  enabled on the TV.
- **Multiple TVs** with per-TV name, IP, MAC and pairing key, stored in
  `%APPDATA%\KiloMote\config.json`.

## Window layout

- The app opens as a **narrow phone-remote-like window** (~330dp wide) that is
  **docked to the right edge** of the screen, centred vertically inside the work
  area (taskbar-aware).
- If the window is **maximised / widened**, the layout automatically rearranges
  into a wide, ergonomic full-screen remote with three zones:
  - left: media keys, navigation, colour keys;
  - centre: a larger D-pad/touchpad/number pad with a mode selector;
  - right: TV quick controls (picture/sound/audio/screen), brightness slider and
    favourites.

## Tray mode

When the window still runs, closing it (the **X**) hides it to the Windows
**system tray** instead of quitting, so the remote is one click away. The tray
icon's screen glows **green when the TV is connected** and grey otherwise, and
its tooltip shows the active TV and status. The menu offers:

- a **status line** at the top (active TV · status),
- **Show Remote** (also double-click the tray icon),
- **Turn TV on / off** (wake-on-LAN or power off),
- **Mute** (a checkbox that reflects the current mute state),
- **Volume Up / Volume Down**,
- **Channel Up / Channel Down**,
- **Switch TV** (a submenu, when more than one TV is saved),
- **Exit**.

Use **Exit** in the tray menu to actually quit the app. If a tray is not
available, the X closes the app as usual.

## Requirements

- Windows 10/11.
- The PC and the TV must be on the same Wi-Fi / LAN.
- Java 17+ to build from source. To just run the app, use the packaged
  distribution (see Packaging) so no Java install is needed.

## Build and run from source

From this folder:

```powershell
# point JAVA_HOME at a JDK 17 (or 21), e.g.:
$env:JAVA_HOME = "C:\Path\To\jdk-17"
gradlew.bat run
```

Or from the repository root:

```powershell
.\gradlew.bat -p desktop run
```

The window opens at 540x920 (a phone-remote-like portrait window).

First run:
1. Click **Add TV** (or the gear > **Add a TV**).
2. Pick your TV from the scan list, or type its IP (Settings > Network on the TV).
3. Accept the pairing prompt on the TV with the TV remote.
4. The TV is saved and the remote connects.

Windows Firewall: on first launch Windows asks whether KiloMote may communicate.
Allow it **on private networks** (this lets discovery and the connection to the
TV's port 3001 work). Do not allow it on public networks.

## Run the tests

```powershell
gradlew.bat test
```

The tests cover the protocol helpers that are shared with the Android core
(WebSocket framing/RFC 6455, SSDP-precise IPv4 subnets, SSAP frame parsing,
pointer queue, key gate), the desktop config store, and the PC-keyboard
shortcut mapping.

## Packaging

The Compose plugin can produce a self-contained app with the JRE bundled, so
users do not need Java installed.

```powershell
gradlew.bat packageMsi     # MSI installer (needs the WiX download on first run)
gradlew.bat packageExe     # EXE installer
gradlew.bat createDistributable   # portable folder under build/compose/binaries
```

`createDistributable` writes a runnable folder
(`desktop/build/compose/binaries/main/app/KiloMote/`) with `KiloMote.exe`.

The installers, the `.exe`, the Start-menu shortcut and the app window all use
the KiloMote icon (`src/main/resources/kilomote.ico` for packaging,
`kilomote.png` for the window). The icons are generated from
`tools/MakeIcon.java` (a small remote glyph); regenerate with:

```powershell
# from the desktop folder, with the JDK on JAVA_HOME
& "$env:JAVA_HOME\bin\javac" -d build\icontool tools\MakeIcon.java
& "$env:JAVA_HOME\bin\java" -cp build\icontool MakeIcon src\main\resources\kilomote.ico
```

## Layout

| Area | File(s) |
|---|---|
| webOS SSAP/WebSocket client | `src/main/kotlin/com/kilomote/desktop/net/WebOsClient.kt`, `MiniWebSocket.kt` |
| TV discovery (SSDP + scan) | `net/TvDiscovery.kt`, `net/Ipv4Subnet.kt` |
| Settings persistence (JSON) | `Config.kt` |
| Controller + state | `RemoteController.kt` |
| Compose UI | `ui/RemoteScreen.kt`, `ui/Components.kt`, `ui/Dialogs.kt`, `ui/Theme.kt` |
| Window/docking/tray | `Main.kt`, `Tray.kt` |

The `net/*` helpers for WebSocket, subnets, pointer queue, key gate and SSAP
frame parsing are copied from the Android app (`app/src/.../com/kilomote/tv/net/`),
with `Context`/`SharedPreferences` removed so they run on a plain JVM.

## Limitations vs the Android app

- No home-screen widgets, Quick Settings tile, haptics, or wallpaper dynamic color.
- The LG **Cast** player (DLNA / HTTP proxy / Kodi) is not part of this desktop
  MVP; this project is the **remote** only.
- Brightness uses `luna://com.webos.settingsservice/setSystemSettings` and needs
  the TV to accept LUNA permission prompts (the same as Android).
- Pointer movement uses drag deltas; there is no absolute-position pointer mode.
