# Chromecast Home

This fork builds `com.gathin.tvhome.personal` on top of [CleanYourTV](https://github.com/Gathin23/cleanyourtv). These screenshots are from a Chromecast running Android TV 14 at 1080p.

![Aurora and the six-app dock](aurora.jpg)

## Home and App Library

The [Chromecast preset](preset.json) pins Apple TV, YouTube, Prime Video, Hulu, Max and Tubi. The dock has no second row. New installs stay in the library. The focused tile grows in place, and the dock and header adapt to the background.

Select the grid icon to open the **App library**. Streaming and Utilities omit dock apps and the Pipes screensaver. Press OK to open an app or hold OK for options. New installs show a New badge for seven days. A chevron beside a shelf title points toward more apps. BrowseHere comes first in Utilities for hotel Wi-Fi sign-in.

![App Library with streaming apps and utilities](library.jpg)

## Wallpaper

Press or hold the gear and choose **Appearance**. **Animated wallpaper** keeps one selection all day. If you used the old animated **Both** mode, the upgrade keeps the scene for your current local hour. Under **Default theme**, **Both** still switches to Dusk Dunes at 6 AM and Graphite Dunes at 5 PM.

| Default theme | Animated wallpaper |
| --- | --- |
| ![Dusk Dunes and Graphite Dunes choices](default-picker.jpg) | ![Six animated choices](animated-picker.jpg) |
| ![Dusk Dunes on Home](dunes.jpg) | ![Liquid on Home](liquid.jpg) |

Changing a wallpaper replaces the background in place. The dock and clock stay on screen. Opening Appearance or the App Library pauses the animation. Leaving for another app saves the scene’s position locally so it can resume when Home returns. Static and animated themes skip the personal photo directory until you open Pictures or Shuffle.

Dusk Dunes, Graphite Dunes, Aurora and Liquid are built in. The other four animations use the [local scene pack](#install-the-four-extra-scenes). Pictures and Shuffle can use personal images placed in the app's `files/wallpapers/` directory. Shuffle can run on boot, on return from another app, or both. No personal image collection is included.

## Fireplace

The top bar runs left to right from **Fireplace** to **Music**, **App Library**, **Wi-Fi** and **Settings**. Press the flame to open the [fireplace video](https://www.youtube.com/watch?v=2wYtJwDkKIk) in YouTube for Android TV. The music note appears when Spotify for Android TV is installed. It opens Spotify without sending playback commands.

![Fireplace shortcut in the earlier top bar layout](fireplace.jpg)

## Hotel Wi-Fi

Press or hold OK on the round Wi-Fi button to open the same menu. Choose **Network settings** to change networks.

- **Hotel sign-in** opens BrowseHere, or another browser if needed, at `http://neverssl.com/`. Hotel Wi-Fi can redirect that request to its sign-in page. If you see NeverSSL itself, the network did not redirect the request. Check the network and hotel instructions.
- **Google Cast** shows whether the receiver app is enabled. Choose it, then select **Disable** or **Enable** on Android’s App info screen and confirm. This option appears on TVs with the Google Cast receiver and an App info screen.
- **Network settings** opens Android’s Wi-Fi settings directly.

[Earlier Wi-Fi menu screenshot](wifi-menu.jpg)

## Travel clock and privacy

The line below the clock follows Android’s connection status. **Sign in to hotel Wi-Fi** means Android detected a captive portal, including when a login expires. Press **Wi-Fi → Hotel sign-in** to open the browser. If the hotel blocks internet access without reporting a portal, you can still use that shortcut while the line says **Offline**.

Home uses the last saved time zone, or Android’s zone on first use, and labels it **(last known)** until it can check the new location. On Android 13 and later, **Time unverified** means Android has no network time available or the system clock differs from it by at least a minute. Home leaves the system clock and time zone unchanged. A hotel or VPN can route traffic through another city and give Home the wrong time zone.

After Android confirms internet access, Home checks the time zone and weather immediately if visible, or when you return. While offline or waiting for sign-in, it makes no new weather requests. If a lookup fails online, retries start after 15 seconds and gradually slow to once every five minutes. A successful time zone lookup still updates the clock if the weather service fails.

[TravelHeader](../../launcher/app/src/main/java/com/gathin/tvhome/TravelHeader.java) asks [ipwho.is](https://ipwho.is/) for a time zone and approximate coordinates based on the public IP. It sends coordinates rounded to two decimal places to [Open-Meteo](https://open-meteo.com/) for current conditions in Fahrenheit. Home saves the time zone and caches the weather text, expiry time, boot count and Android network handle for up to 30 minutes of uninterrupted connectivity. It does not save coordinates or an IP address.

![Travel clock and weather](travel-clock.jpg)

## Reproduce this setup

For guided setup, give your agent [the installation checklist](AGENT-SETUP.md). For a manual setup, use JDK 17, Android SDK platform 34 and build-tools 34.0.0. Keep the stock launcher available. Back up any existing configuration and artwork first. From the repository root, with one authorized Android TV connected, build and install the personal package. Updates require the same signing key.

```sh
cd launcher
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
cd ..
```

### Rust animation build for 32-bit Chromecast

For native Rust animation calculations on all six wallpapers, use a Linux shell with Rust installed through rustup. Check that `adb shell getprop ro.product.cpu.abilist` includes `armeabi-v7a`. Run the following from the repository root instead of the portable build above.

```sh
rustup target add armv7-linux-androideabi
cd launcher
rustc --edition 2021 --test motion/motion.rs -o /tmp/tvhome-motion-tests
/tmp/tvhome-motion-tests
./gradlew --no-daemon -PrustMotion testReleaseUnitTest lintRelease assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
cd ..
```

The [Rust renderer](../../launcher/motion/motion.rs) computes both light textures on a worker thread. Android scales a separate 320 × 180 surface while the skyline, clock and dock stay at the display resolution. For the four extra scenes, [Rust](../../launcher/motion/scenes.rs) writes coordinates into a reusable buffer once per frame. Android draws the cached artwork with a hardware canvas. The portable build keeps the Java calculations and requires no Rust toolchain. Both builds use the same artwork and settings.

### Install the four extra scenes

After installing either build, run this from the repository root. The six [WebP files](motion/) contain four backdrops, a sheet of fish poses and a train. The launcher reads them from its own files directory. They stay separate from your photos and the APK.

```sh
files=/sdcard/Android/data/com.gathin.tvhome.personal/files
adb shell mkdir -p "$files"
adb push docs/chromecast/motion "$files/"
adb shell ls "$files/motion"
```

Reopen **Gear → Appearance → Animated wallpaper**. The complete grid has Liquid, Aurora and Neon Harbor in the first row, then Marine Reef, Night Train and Afterglow. A scene appears only when its files are present. If the art is damaged, replace the pack and reselect the scene. The [scene renderer](../../launcher/app/src/main/java/com/gathin/tvhome/MotionScene.java) uses Android Canvas in both builds. Marine Reef uses an original generated coral backdrop and custom fish artwork.

### On-device checks

I tested the Rust build on a 32-bit Chromecast with Google TV 4K, Android TV 14, firmware `UTTA.260813.002.16086604`, with Home at 1920 × 1080. Aurora uses a 320 × 180 Rust light layer. The four detailed scenes use a 1280 × 720 hardware canvas, cached images, reusable drawing buffers and one frame in flight. The separate wallpaper surface disappears when another app covers Home. With reduced motion, the scene renders once.

For a quick frame pacing check, leave Home idle for a few seconds, then run the following. The second column is the actual presentation timestamp in nanoseconds. Ignore zeros and pending frames.

```sh
layer=$(adb shell dumpsys SurfaceFlinger --list | tr -d '\r' | grep '^SurfaceView.*com.gathin.tvhome.personal.*BLAST' | tail -1)
adb shell "dumpsys SurfaceFlinger --latency '$layer'" |
  awk 'NF==3 && $2>0 && $2<9e18 {if (!n++) first=$2; last=$2} END {if (last>first) printf "%.2f fps\n", (n-1)*1e9/(last-first)}'
```

The steady samples covered about two seconds each. Startup, opening menus and recording can affect the result. Matching frame rates do not imply equal CPU use, memory use or battery cost.

### First launch

Both builds include the [Chromecast preset](preset.json). Open the launcher after installation.

```sh
adb shell am start -n com.gathin.tvhome.personal/com.gathin.tvhome.MainActivity
```

Use the explicit activity command above for manual launches on a Chromecast that keeps Google TV as its default Home. Adding both `ACTION_MAIN` and `CATEGORY_HOME` can create a separate Home task. To check which launcher owns the system Home role, run `adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME`. Test the remote separately.

A clean install starts with **Aurora** all day, six dock slots, 50% dock opacity, the system clock format, animations and advanced effects. Missing apps leave space for you to edit the dock. Existing installs keep their saved wallpaper and layout. An external `config.json` takes precedence over the bundled preset.

**Home shortcut.** Enable the Home button accessibility service in Android settings if you want it to intercept Home. The preset maps a tap to the launcher and a hold to the Google TV dashboard, with the stock redirect as a fallback. Test both on the physical remote. Open an app from the dock and tap Home. The same icon should still be selected. Press Back to start the screensaver, then tap Home once to dismiss it and check the selection again. Keep Google TV available. [Pipes TV](https://github.com/TheWombRaider/pipes-tv) and Button Mapper are separate apps.

**Back shortcut.** On the personal launcher’s Home screen, press Back to start Android’s selected screensaver immediately. Back still dismisses menus and ends dock editing. This shortcut leaves the system idle timer alone. If a theme sets `back_opens_clock`, the launcher’s clock takes priority. The clock is also the fallback when neither system shortcut is available.

### Customize the setup

The gear groups **Appearance** and **Edit dock** above **System settings** and **Restart…**. Restart opens Android’s power options when the Home button service is available.

Choose **Edit dock** and press OK on a tile, or hold OK on the tile from Home. **Move** shifts the tile with the arrows. Press OK to place it and Back to save the order. **Replace** opens the App Library. Press OK on an app to put it in the same slot or Back to cancel. The previous app returns to the library.

Launcher Settings is hidden from the gear and quick settings menus. For one-time access, an agent or developer can open the panel directly on an authorized device.

```sh
adb shell am start -a com.gathin.tvhome.action.LAUNCHER_SETTINGS -n com.gathin.tvhome.personal/com.gathin.tvhome.MainActivity
```

To restore the menu entry, set `"launcher_settings_button": true` in the active config and restart the launcher. Edit the bundled preset before building or use an external config at `/sdcard/Android/data/com.gathin.tvhome.personal/files/config.json`. Start from your existing file if you have one, otherwise copy the linked preset. Back up your config first. Replacing an external config can reset choices made on the TV.

### Optional logo artwork

The launcher falls back to each app's artwork. To reproduce the screenshots, download [SicMundus86's Projectivy Icon Pack 1.1.9](https://github.com/SicMundus86/ProjectivyIconPack/releases). Run the [importer](import_logos.py) with the local APK and a new output directory. It checks the [19 image hashes](logos.json) before writing any files. The APK stays on your computer.

```sh
files=/sdcard/Android/data/com.gathin.tvhome.personal/files
tmp=$(mktemp -d)
python3 docs/chromecast/import_logos.py /path/to/pack.apk "$tmp/dock-logos"
adb push "$tmp/dock-logos" "$files/"
```

The pack is optional and stays on your computer. The importer only writes matching PNGs. The last push replaces any existing logos with the same names, so back up your folder first.

#### Replace one icon

Use **320 × 180** transparent PNGs for a consistent fit. The [loader](../../launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java) accepts images up to 1280 × 768. Find the Android package with `adb shell pm list packages`. For example, to set just the JustWatch icon, use your own PNG and the filename below.

```sh
logos=/sdcard/Android/data/com.gathin.tvhome.personal/files/dock-logos
adb shell mkdir -p "$logos"
adb push /path/to/my-logo.png "$logos/com.justwatch.justwatch.png"
```

Both the dock and library read this folder. They share up to 4 MiB of decoded logos in memory and release the cache when Android needs memory in the background. Move a PNG out of the folder to fall back to the app's artwork. Reboot the Chromecast after changing logos to refresh cached tiles. Keep the original PNGs on your computer so you can restore them.

### 3D Pipes screensaver

[TheWombRaider's Pipes TV](https://github.com/TheWombRaider/pipes-tv) is a separate Java and OpenGL ES Android app. The [pinned source](../../screensavers/pipes-tv) includes its MIT license, NOTICE and teapot credits. Run the following from the repository root if you want it. You can skip this step if Pipes already works.

```sh
git submodule update --init --depth 1 -- screensavers/pipes-tv
(cd screensavers/pipes-tv && sh gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease)
adb install -r screensavers/pipes-tv/app/build/outputs/apk/release/app-release.apk
adb shell am start -n io.github.thewombraider.pipestv/.PipesActivity
```

![3D Pipes preview on my Chromecast](pipes.jpg)

Back exits the preview. To use Pipes when idle, choose **3D Pipes** in Android's screensaver settings if available. Where Google TV hides that choice, first save the current settings, then select the installed dream service.

```sh
save="backup/pipes-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$save"
adb shell settings get secure screensaver_components > "$save/components"
adb shell settings get secure screensaver_enabled > "$save/enabled"
adb shell settings put secure screensaver_components io.github.thewombraider.pipestv/.PipesDream
adb shell settings put secure screensaver_enabled 1
adb shell settings get secure screensaver_components
```

Keep that backup. To undo, restore each saved value with `adb shell settings put secure KEY VALUE`, substituting the original key and value. If a saved value was `null`, use `adb shell settings delete secure KEY` for that key. Leave idle and sleep timers at the owner's preferred values. Verify normal idle activation separately from the app preview.

When finished, close debugging and verify the ports as described in the [agent checklist](AGENT-SETUP.md#finish-and-recover).
