# Set up Chromecast Home with an agent

Use this checklist for [bridgpal/cleanyourtv](https://github.com/bridgpal/cleanyourtv). Read [AGENTS.md](../../AGENTS.md), the device safeguards in [PROMPT.md](../../PROMPT.md) and the [setup guide](README.md) first. Work from the repository root. This job installs the personal launcher alongside stock Home. Leave system packages, existing apps, casting, updates and remote helpers alone. Debloating is a separate request.

## Agree on the setup

- Confirm the owner’s target and whether this is a fresh install or an update. Preserve existing preferences on upgrades. Ask only for choices the owner hasn't already made.
- Offer the [example dock](preset.json) or six installed apps in the owner’s order. Check the preset’s hidden apps and Google TV redirect against this device. Hiding an app from the library leaves it installed.
- Offer Aurora or Liquid, the [four extra scenes](README.md#install-the-four-extra-scenes), or the owner’s pictures. The example in the main README uses Marine Reef. Offer the [icon pack](README.md#optional-logo-artwork), [3D Pipes](README.md#3d-pipes-screensaver) and Home button service separately. Keep existing timers unless asked to change them.
- Explain the [travel clock’s network requests](README.md#travel-clock-and-privacy) before installation. This fork looks up an approximate location by public IP and sends rounded coordinates for weather. The fire shortcut opens YouTube. BrowseHere is useful for hotel sign-in. Keep the owner's browser and streaming apps available.

## Connect and back up

Use current Android platform-tools on a trusted network. For Wireless debugging, use the pairing screen’s address with `adb pair` and enter the code interactively. Use the main Wireless debugging screen’s **connection port** with `adb connect`. Keep that port for the closing check. Never save pairing codes in commands, logs or commits.

Run `adb devices -l`. Set `ANDROID_SERIAL` to the authorized target from that list in this shell. Confirm the model with the owner. Stop for a non-Android TV, an unauthorized target, or SDK below 26. Use the portable build unless the device supports the Rust build’s ABI and the toolchain is available.

```sh
adb shell getprop ro.product.model
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abilist
adb shell pm list features | grep android.software.leanback
```

Before making changes, run these commands in the same shell. Check that the files contain real output. Keep everything under the private backup directory. Never publish a device identifier, screenshot, signing key, APK or settings dump.

```sh
umask 077
pkg=com.gathin.tvhome.personal
files="/sdcard/Android/data/$pkg/files"
save="backup/chromecast-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$save"
adb shell pm list packages > "$save/packages"
adb shell pm list packages -d > "$save/disabled"
adb shell getprop > "$save/properties"
for ns in system secure global; do
  adb shell settings list "$ns" > "$save/$ns"
done
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME > "$save/home"
adb shell settings get secure enabled_accessibility_services > "$save/services"
adb exec-out screencap -p > "$save/before.png"
```

If the personal package is installed, record its current wallpaper, shuffle mode and dock order. Check `adb shell pm path "$pkg"`. For a single APK, save it for rollback with the commands below. For a split installation, save every listed path individually. Inspect the external files directory and pull existing configuration and artwork before overwriting anything. Leave personal photos in place.

```sh
base=$(adb shell pm path "$pkg" | tr -d '\r' | sed -n 's/^package://p' | head -1)
test -n "$base" && adb pull "$base" "$save/previous.apk"
adb shell ls -la "$files"
for name in config.json dock-logos motion; do
  if adb shell test -e "$files/$name"; then adb pull "$files/$name" "$save/"; fi
done
```

Check the backups. Stop if required data could not be saved. Record the build, install and undo commands in private scripts alongside the backup. For an update, compare signing certificates with `apksigner verify --print-certs` on both APKs before installing. A different machine may have a different signing key. Never remove the old app or bypass verification to work around a mismatch.

## Build and personalize

1. Follow [Reproduce this setup](README.md#reproduce-this-setup) using JDK 17, Android SDK 34 and build-tools 34.0.0. Pick one launcher build. Run the tests, lint and release build first. Record the release APK size for reference. Install the locally built APK with the documented update command. Stop if verification fails. Keep stock Home enabled.
2. Follow [First launch](README.md#first-launch). A fresh install includes the preset. Review any existing external configuration before editing. Use **Edit dock** to replace apps and **Reorder apps** to move them. Only if needed, merge approved changes into a private copy of the active configuration using [Customize the setup](README.md#customize-the-setup). Keep other settings intact.
3. For extra scenes, push the [motion folder](motion/) as documented and verify six files directly inside `files/motion/`. Choose the requested scene under **Gear → Appearance → Animated wallpaper**. For icons, use an authorized local pack or the owner’s PNGs. Back up any matching files first. Leave the pack APK on the computer.
4. If requested, follow [3D Pipes](README.md#3d-pipes-screensaver). Reuse a working installation. Save the old screensaver settings before any change. Test the app preview and actual idle start separately. Keep sleep later than the screensaver if the owner wants to see it.
5. Only with the owner’s agreement, have them enable the Home button service in Android Accessibility settings. Keep other services intact. Do not force-stop the launcher. Test a real tap and hold on the physical remote.

## Finish and recover

- Save a private after screenshot with `adb exec-out screencap -p > "$save/after.png"`. Check each dock edge, D-pad navigation, App Library, Settings, opening an app and returning Home. Verify the selected wallpaper persists. Report anything still untested.
- For rollback, turn off only the Home helper enabled in this session and return to the former Home. Restore the previous screensaver values as [documented](README.md#3d-pipes-screensaver). Restore backed-up files and the former wallpaper and dock selections. Move newly added artwork aside if needed. For a compatible single-APK update, use `adb install -r "$save/previous.apk"`. Stop if Android rejects it. For a fresh install, leave the personal app installed and use stock Home. Never clear app data or uninstall packages.
- Turn off Wireless debugging and network ADB. Turn off USB debugging unless explicitly requested otherwise. Revoke debugging authorizations. While the TV is awake, check the recorded connection port **before reboot** with `python3 tools/adb-closed.py <tv-ip> <connection-port>`, substituting the actual values locally.
- Restart the TV. Confirm Wireless debugging is still off and run `python3 tools/adb-closed.py <tv-ip> 5555`. Only a **closed** result counts. If 5555 still answers, check USB debugging too. Have the owner press Home on the physical remote after restart. Report any outstanding checks and the private backup location.
