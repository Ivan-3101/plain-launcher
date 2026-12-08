# Plain

A plain, ad-free home screen for Android TV and Google TV, built with Kotlin and Jetpack Compose for TV.

No ads, no recommendations, no accounts, no internet permission: a clock, your favourite apps in a dock, and everything else one press away.

![Plain's home screen: a large clock and date above a dock of favourite apps, with JioHotstar selected](docs/screenshots/dock.png)

## Screenshots

| | |
|---|---|
| ![The long-press menu on a dock app: Move, Remove from favourites, App info](docs/screenshots/app-menu.png) | ![The Inputs strip above the dock: HDMI 1 to 4, AirPlay and TV](docs/screenshots/inputs.png) |
| **App menu:** hold OK on an app | **Inputs:** switch to HDMI or Live TV |
| ![The All apps screen: every installed app as a banner, with stars on favourites](docs/screenshots/all-apps.png) | ![The All apps menu on Spotify, with the red Uninstall button selected](docs/screenshots/uninstall.png) |
| **All apps:** every app, favourites starred | **Uninstall** apps you installed |
| ![Move mode: JioHotstar being slid along the dock, with the hint "to move, OK to finish, Back to cancel"](docs/screenshots/move.png) | |
| **Move:** slide a favourite with ◀ ▶ | |

## Features

- **The dock.** A large clock and date over empty space, and a row of your favourite apps. The selected app lifts, with its name underneath. Small logos sit on a tile tinted with their own colour.
- **Home button.** Pressing Home anywhere (in an app, on an HDMI input, after the TV starts) brings you back to Plain's dock.
- **App menu.** Hold OK on a dock app for **Move**, **Remove from favourites** and **App info**. The selected button shows its name.
- **Move.** Slide a favourite along the dock with ◀ ▶, OK to drop it, Back to cancel.
- **Inputs.** A strip of the TV's inputs (HDMI 1–4, Live TV) to switch to.
- **All apps.** Every installed app as a banner card. Hold OK to add or remove a favourite, open App info, or **Uninstall** apps you installed (Android asks to confirm). A star marks apps in your dock.
- **Live app list.** Installing, removing or disabling an app updates the dock and All apps straight away.
- **Settings** opens Android's settings.
- **Light on the TV.** Animations run only while something moves. Apart from the clock changing once a minute, nothing redraws while the screen is idle.

## Install and set up

Plain needs **Android TV 8.0 (API 26) or newer** and works on 32-bit and 64-bit TVs. You'll need [adb](https://developer.android.com/tools/adb) on a computer, with *USB debugging* turned on in the TV's developer options.

1. **Install.** Download `plain-vX.Y.Z.apk` from [Releases](../../releases) and run:
   ```
   adb install -r plain-vX.Y.Z.apk
   ```
2. **Make Home open Plain.** Turn on **Settings → Accessibility → Plain: Home button**, or run:
   ```
   adb shell settings put secure enabled_accessibility_services io.github.ivan3101.plain/.HomeButtonService
   ```
   If another launcher (for example Projectivy) also takes over the Home button, turn its accessibility service off, so the two don't compete.
3. **TCL TVs only: let it start at boot.** TCL's system blocks background services by default:
   ```
   adb shell appops set io.github.ivan3101.plain AUTO_START allow
   ```
4. **Optional: self-repair.** If Plain is ever force-stopped, Android switches its Home button off. With this permission, Plain switches it back on the next time it opens:
   ```
   adb shell pm grant io.github.ivan3101.plain android.permission.WRITE_SECURE_SETTINGS
   ```

**To go back to Google TV's home screen,** turn off *Plain: Home button* in Settings → Accessibility. Plain leaves it off.

Releases are signed with a debug key: this is a personal project, not on the Play Store.

## How the Home button works

On Google TV, the Home button always opens Google's own launcher, whatever app you choose as the default. So, like other TV launchers, Plain includes a small **accessibility service**:
- It sees remote button presses before Android acts on them. When you press **Home**, it opens Plain and swallows the press, so Google TV's home screen never shows. Every other button passes through untouched.
- As a backup (for example right after the TV starts), when Google TV's home screen comes to the front, it opens Plain instead.

The service **can't read anything on screen**, and it only receives "a screen came to the front" events from the Google TV launcher (`res/xml/home_button_service.xml`). Android may describe it as able to observe your actions, because it sees button presses. Plain has **no internet permission**, so nothing can leave the TV.

## Build from source

You'll need:
- [Android Studio](https://developer.android.com/studio) (its bundled JDK is enough);
- the Android SDK with platform 37.2 (`compileSdk`; Compose needs at least 37.1).

```
git clone https://github.com/Ivan-3101/plain-launcher.git
cd plain-launcher
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew installDebug        # or install a debug build on a connected TV
```

Release builds are shrunk with R8 and signed with the debug key. Judge speed on release builds: debug builds are several times slower on TV hardware.

### Project layout

All code is under `app/src/main/java/io/github/ivan3101/plain/`:

- `MainActivity`: hosts the UI, opens apps, inputs and settings, and turns Home presses into a fresh dock.
- `HomeButtonService`, `HomeButtonRepair`: the Home button (see above).
- `data/`:
  - `AppRepository`: finds launchable apps, loads icons and banners, tints small logos, and listens for app changes;
  - `FavouritesStore`: the dock's apps and order, kept with DataStore;
  - `InputRepository`: the TV's inputs.
- `ui/`:
  - `DockHome`, `DockTiles`: the dock;
  - `AllAppsScreen`, `AppCard`: All apps;
  - `AppMenu`, `InputsPanel`: the two popups;
  - `FavouritesLogic`: Move and selection rules;
  - `HomeViewModel`: combines apps, favourites and inputs;
  - `theme/`: colours and fonts.

## Known limitations

- **After a force-stop.** Android switches the Home button off until Plain is opened once (from the app row) or the TV restarts; with the optional permission above, Plain then switches it back on.
- **Stale icons.** Some launchers keep a copy of app icons and show Plain's old icon until they refresh.
- **Uninstall dialog.** Android's uninstall dialog starts with OK selected, so pressing OK twice quickly uninstalls the app.
- **TCL's TV app.** Leaving an HDMI input or Live TV needs the Home button, because TCL's TV app ignores Back.

Developed and tested on a TCL 55Q6C (Google TV, Android TV 14).

## Licence

Plain's code is under the [MIT License](LICENSE).

It uses the fonts [Inter](https://rsms.me/inter/) and [Space Grotesk](https://github.com/floriankarsten/space-grotesk), both under the SIL Open Font License 1.1. See [`licenses/`](licenses/).
