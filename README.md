# Bruckerr

An Android app for your home media server. It puts Jellyfin, Seerr, the *arrs, qBittorrent and friends in
tabs, one WebView each. Tabs remember where you were, and back works inside each tab.

| Tab | Default port |
| --- | --- |
| Jellyfin | 8096 |
| Seerr | 5055 |
| Sonarr | 8989 |
| Radarr | 7878 |
| Lidarr | 8686 |
| Sportarr | 1867 |
| Prowlarr | 9696 |
| qBittorrent | 8080 |
| VueTorrent | 8080 |
| FlareSolverr | 8191 |

Everything is configured in the app under **Settings** in the drawer.

## Features

- Multiple servers, each with its own host and HTTPS switch. Tabs pick a server.
- Turn tabs on or off, change ports, reorder them, or add custom ones (up to 10) with your own icon or a
  Material Symbol. Two tabs on the same server can't share a port.
- Language (English, German), theme, accent color, menu side, and whether inactive tabs show names.
- Pull to refresh. Unreachable pages say why, with a **Try again** button.
- **Check connection**, **Reload all tabs**, **Clear cache** and **Clear cookies** under Troubleshooting.
- The drawer shows what you're playing on Jellyfin, on any device.
- Logins stick between launches. The app can save one login per tab, encrypted with the Android Keystore,
  and fill it in later. Android autofill works too.
- Links to other hosts open in the browser. Back twice to exit.

## Requirements

- JDK 21, with `JAVA_HOME` set.
- Android SDK platform 36. Gradle finds it through `local.properties` or `ANDROID_HOME`.
- Android 7.0+ on a phone that can reach the server.

Gradle and dependencies come through the wrapper.

## Setup

Commands are for Git Bash, macOS or Linux. If `local.properties` doesn't exist:

```bash
echo "sdk.dir=$(cygpath -m "$LOCALAPPDATA")/Android/Sdk" > local.properties
```

## Run

Android Studio: open the folder, let it sync, press **Run**.

Command line: connect a phone (USB debugging on) or start an emulator (`emulator -avd <name>`), then:

```bash
./gradlew installDebug
```
```bash
adb shell am start -n com.mikebrucker.bruckerr/.MainActivity
```
```bash
./gradlew installDebug && adb shell am start -n com.mikebrucker.bruckerr/.MainActivity
```

`adb` and `emulator` live in `<sdk>/platform-tools` and `<sdk>/emulator`.

## Build

```bash
./gradlew assembleDebug
```

Output is `app/build/outputs/apk/debug/bruckerr-debug.apk`, debug-signed and fine for sideloading.

```bash
./gradlew assembleRelease
```

The release APK is unsigned. Make a keystore once and sign it:

```bash
keytool -genkeypair -v -keystore bruckerr.jks -alias bruckerr -keyalg RSA -keysize 2048 -validity 10000
"$ANDROID_HOME/build-tools/36.0.0/apksigner.bat" sign --ks bruckerr.jks --out bruckerr-release.apk app/build/outputs/apk/release/bruckerr-release-unsigned.apk
```

Don't lose the keystore. Updates need the same key. `*.jks` is gitignored.

## VS Code

The Java extension can't import Android projects. This writes `app/.classpath` instead. Rerun it after
dependency changes or a clean:

```bash
./gradlew :app:vscodeClasspath
```

## Layout

```
app/src/main/java/com/mikebrucker/bruckerr/
  MainActivity.java      WebViews, tabs, drawer, back
  SettingsActivity.java  servers, tabs, ports, logins
  Service.java           tab definitions and default ports
  App.java               saved preferences
  Logins.java            encrypted saved logins
  LoginForms.java        fills and saves logins on sign-in pages
  NowPlaying.java        Jellyfin now playing
  ConnectionCheck.java   connection checks
sourceArt/               logos, icons, fonts
LOG.md                   how and why it was built
```

## Changing things

- **New app:** add it to `Service` (instance plus `MAIN` list), a string in `res/values/strings.xml`
  and a logo in `res/drawable/`. For a one-off, use a custom tab.
- **App id:** `applicationId` in `app/build.gradle`. Leave `namespace` alone.
- **App name:** `app_name` in `res/values/strings.xml`.

## Troubleshooting

- **"Can't reach …":** same network? Try the IP. Open the URL in the phone's browser.
- **No tabs:** set a host in Settings and turn a tab on.
- **"SDK location not found":** see [Setup](#setup).
- **`.gradlew.bat: command not found`:** you're in Git Bash. Use `./gradlew`.
- **No devices found:** check `adb devices`. If it says `unauthorized`, accept the prompt on the phone.
  If it says `offline`, replug or `adb kill-server`.
- **More than one device:** add `-d` (USB), `-e` (emulator) or `-s <serial>` to adb.
- **Plex sign-in in Seerr:** plex.tv opens in the browser and probably won't complete. Use Jellyfin or a
  local account.
