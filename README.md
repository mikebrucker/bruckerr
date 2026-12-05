# Bruckerr

Arr Android app for your home media server services in assigned WebView tabs. 

| Tab | Default port |
| --- | --- |
| Seerr | 5055 |
| Sonarr | 8989 |
| Radarr | 7878 |
| Lidarr | 8686 |
| Prowlarr | 9696 |
| qBittorrent | 8080 |
| VueTorrent | 8080 |
| Tdarr | 8265 |
| FlareSolverr | 8191 |
| Jellyfin | 8096 |
| Sportarr | 1867 |

## Features

- Multi server - https toggle, tabs per server
- Tabs - show/hide, change ports, reorder them, or add custom ones (up to 10) own icon or a Material Symbol. No shared ports.
- Language - (English, German)
- Misc - theme, accent color, menu side, and whether inactive tabs show names.
- Troubleshooting - **Check connection**, **Reload all tabs**, **Clear cache** and **Clear cookies**.
- Drawer shows active Jellyfin media if logged in.
- Remember tab logins.

## Requirements

- JDK 21, with `JAVA_HOME` set.
- Android SDK platform 36. Gradle finds it through `local.properties` or `ANDROID_HOME`.
- Android 7.0+ on a phone that can reach the server.

Gradle and dependencies come through the wrapper.

## Setup

Commands elsewhere in this README are for Git Bash on Windows, or a normal shell on macOS or Linux.

### Windows 11

Install JDK 21 and Android Studio, then in Git Bash, if `local.properties` doesn't exist:

```bash
echo "sdk.dir=$(cygpath -m "$LOCALAPPDATA")/Android/Sdk" > local.properties
```

### Linux (Fedora, GNOME)

Install JDK 21. Gradle 8.14 won't run on newer JDKs, and Fedora 44 only packages 25+, so get Temurin 21
from Adoptium's repo:

```bash
sudo dnf install adoptium-temurin-java-repository
sudo dnf config-manager setopt adoptium-temurin-java-repository.enabled=1
sudo dnf install temurin-21-jdk android-tools
```

Without sudo, unpack Temurin 21 into your home folder instead and use `$HOME/.jdks/jdk-21…` as
`JAVA_HOME` below:

```bash
mkdir -p ~/.jdks
curl -fL "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse" | tar -xz -C ~/.jdks
```

Don't use Android Studio's bundled `jbr`. Current versions ship Java 25.

`android-tools` adds `adb` and udev rules so USB debugging works without root. Install Android Studio
(tarball from developer.android.com, or the `com.google.AndroidStudio` Flatpak), open it once, and use
SDK Manager to install SDK Platform 36. The SDK goes to `~/Android/Sdk`.

Add to `~/.bashrc`, then `source ~/.bashrc`:

```bash
export JAVA_HOME=/usr/lib/jvm/temurin-21-jdk
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator"
```

No `local.properties` needed; Gradle uses `ANDROID_HOME`. If `./gradlew` says `Permission denied`:

```bash
chmod +x gradlew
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
- **`.gradlew.bat: command not found`:** (Windows) you're in Git Bash. Use `./gradlew`.
- **`./gradlew: Permission denied`:** (Linux) `chmod +x gradlew`.
- **`Unsupported class file major version 69`:** `JAVA_HOME` points at Java 25. Point it at JDK 21.
- **`java: command not found` in the VS Code / VSCodium terminal (Linux):** the Flatpak editor's terminal
  is sandboxed. Add a terminal profile that runs `/usr/bin/flatpak-spawn` with
  `["--host", "--env=TERM=xterm-256color", "bash"]` and make it the default, or use GNOME Terminal.
- **No devices found:** check `adb devices`. If it says `unauthorized`, accept the prompt on the phone.
  If it says `offline`, replug or `adb kill-server`.
- **More than one device:** add `-d` (USB), `-e` (emulator) or `-s <serial>` to adb.
- **Plex sign-in in Seerr:** plex.tv opens in the browser and probably won't complete. Use Jellyfin or a
  local account.
