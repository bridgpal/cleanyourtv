# Chromecast Home

This fork builds `com.gathin.tvhome.personal` on top of [CleanYourTV](https://github.com/Gathin23/cleanyourtv). These screenshots are from a Chromecast running Android TV 14 at 1080p.

![Aurora and the six-app dock](aurora.jpg)

## Home and App Library

The [Chromecast preset](preset.json) pins Apple TV, YouTube, Prime Video, Hulu, Max and Tubi. The dock has no second row. New installs stay in the library. The focused tile grows in place, and the dock and header adapt to the background.

Open the grid icon for **Beyond the Dock**. Streaming and Utilities omit dock apps and the Pipes screensaver. Press OK to open an app or hold OK for options. BrowseHere comes first in Utilities for hotel Wi-Fi sign-in.

![App Library with streaming apps and utilities](library.jpg)

## Wallpaper

Press or hold the gear and choose **Wallpaper**. Choose a single scene to keep it all day. **Both** switches to the first scene at 6 AM and the second at 5 PM using the launcher's local time.

| Default theme | Animated wallpaper |
| --- | --- |
| ![Dusk Dunes and Graphite Dunes choices](default-picker.jpg) | ![Liquid and Aurora choices](animated-picker.jpg) |
| ![Dusk Dunes on Home](dunes.jpg) | ![Liquid on Home](liquid.jpg) |

All four scenes are drawn in code. Pictures and Shuffle can use personal images placed in the app's `files/wallpapers/` directory. Shuffle can run on boot, on return from another app, or both. No personal image collection is included.

## Hotel Wi-Fi

Press the Wi-Fi icon for the usual network shortcut. Hold OK on it for three options.

- **Open captive portal** opens BrowseHere, or another browser if needed, at `http://neverssl.com/`. Hotel Wi-Fi can redirect that request to its sign-in page. If you see NeverSSL itself, the network did not redirect the request. Check the network and hotel instructions.
- **Google Cast** shows whether the receiver app is enabled. Choose it, then select **Disable** or **Enable** on Android’s App info screen and confirm. This option appears on TVs with the Google Cast receiver and an App info screen.
- **Network** opens Android’s Wi-Fi settings directly.

![Wi-Fi hold menu with captive portal, Google Cast and network settings](wifi-menu.jpg)

## Travel clock and privacy

This build uses the Internet while Home is active. [TravelHeader](../../launcher/app/src/main/java/com/gathin/tvhome/TravelHeader.java) asks [ipwho.is](https://ipwho.is/) for a time zone and approximate coordinates based on the public IP. It sends coordinates rounded to two decimal places to [Open-Meteo](https://open-meteo.com/) for current conditions in Fahrenheit. The clock falls back to its saved time zone or the device setting. It leaves Android's time zone unchanged. A VPN can affect the detected location.

## Reproduce this setup

Use JDK 17 and Android SDK 34. From the repository root, with one authorized Android TV connected, build and install the personal package. Updates require the same signing key.

```sh
cd launcher
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
cd ..
```

### Rust animation build for 32-bit Chromecast

For the faster Liquid and Aurora renderer, use a Linux shell with Rust installed through rustup. Check that `adb shell getprop ro.product.cpu.abilist` includes `armeabi-v7a`. Run the following from the repository root instead of the portable build above.

```sh
rustup target add armv7-linux-androideabi
cd launcher
rustc --edition 2021 --test motion/motion.rs -o /tmp/tvhome-motion-tests
/tmp/tvhome-motion-tests
./gradlew --no-daemon -PrustMotion testReleaseUnitTest lintRelease assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
cd ..
```

The [Rust renderer](../../launcher/motion/motion.rs) computes both light textures on a worker thread. Android scales a separate 320 × 180 surface while the skyline, clock and dock stay at the display resolution. The portable build keeps the Java calculations and requires no Rust toolchain.

### Apply the preset

On a fresh setup, copy the preset before opening Home. On an existing setup, save your own config first because the push replaces it. The preset targets Google TV. Remove the stock_home_redirect entry on devices with a different system launcher.

```sh
files=/sdcard/Android/data/com.gathin.tvhome.personal/files
adb shell mkdir -p "$files"
adb push docs/chromecast/preset.json "$files/config.json"
adb shell am start -n com.gathin.tvhome.personal/com.gathin.tvhome.MainActivity
```

Open the gear menu and select a built-in wallpaper. Home redirection uses the launcher's accessibility service. Enable it in Android accessibility settings if desired and test the physical Home button. Keep the system launcher available. [Pipes TV](https://github.com/TheWombRaider/pipes-tv) and Button Mapper are separate apps.

### Optional logo artwork

The launcher falls back to each app's artwork. To reproduce the screenshots, download [SicMundus86's Projectivy Icon Pack 1.1.9](https://github.com/SicMundus86/ProjectivyIconPack/releases). Run the [importer](import_logos.py) with the local APK and a new output directory. It checks the [17 image hashes](logos.json) before writing any files. The APK stays on your computer.

```sh
tmp=$(mktemp -d)
python3 docs/chromecast/import_logos.py /path/to/pack.apk "$tmp/dock-logos"
adb push "$tmp/dock-logos" "$files/"
```

Restart the launcher from the gear menu to refresh the artwork. For another app, use a transparent 320 × 180 PNG named after its Android package in `dock-logos/`.
