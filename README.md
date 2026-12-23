# Chromecast Home

My personal fork of [CleanYourTV](https://github.com/Gathin23/cleanyourtv), based on version 3.8. I travel with a Chromecast and wanted the same six apps, a clock that follows me, and a home screen that stays quiet between trips.

[Build and set up my version](docs/chromecast/README.md#reproduce-this-setup) · [Chromecast preset](docs/chromecast/preset.json) · [Original CleanYourTV README](README.upstream.md)

![Aurora over the mountains, with a travel clock and six-app dock](docs/chromecast/aurora.jpg)

## What I changed

- **Six-app dock.** Apple TV, YouTube, Prime Video, Hulu, Max and Tubi stay in one row. The focused icon grows in place. The glass tint and header contrast follow the wallpaper. No greeting, second row or automatic additions.
- **Travel clock and weather.** The launcher shows the local time, date, temperature and conditions without changing the Chromecast’s system time zone.
- **Home button.** I use CleanYourTV’s Home redirect with Google TV still installed. A short or long press on the gear opens the same menu, with Wallpaper first.
- **Matching artwork.** The dock and library can use original-color Projectivy logos. [Import the 17 logos](docs/chromecast/README.md#optional-logo-artwork) from a local icon pack or keep the apps’ own artwork.

## Beyond the Dock

The App Library shows what’s left after the dock. Streaming apps come first. BrowseHere leads Utilities so I can sign in to hotel Wi-Fi. OK opens the app, and holding OK brings up options. [Pipes TV](https://github.com/TheWombRaider/pipes-tv) stays available as my screensaver without taking up a tile.

![App Library showing five streaming apps and six utilities](docs/chromecast/library.jpg)

## Wallpaper picker

I added a sidebar picker with thumbnail previews so I can change the background with the remote. Aurora now drifts 40% faster. Liquid keeps its original pace.

1. On Home, select the **gear** and choose **Wallpaper**.
2. Use **Up** and **Down** to browse modes. Press **Right** or **OK** to move into the choices.
3. Highlight a scene or picture and press **OK** to apply it. **Back** returns to the sidebar without changing your selection.

For **Default theme** or **Animated wallpaper**, choose one scene to keep it all day. **Both** switches to the daytime scene at 6 AM and the evening scene at 5 PM in the detected local time zone.

| Default theme | Animated wallpaper |
| --- | --- |
| ![Dusk Dunes and Graphite Dunes in the picker](docs/chromecast/default-picker.jpg) | ![Liquid and Aurora in the picker](docs/chromecast/animated-picker.jpg) |
| Dusk Dunes by day, Graphite Dunes by night | Liquid by day, Aurora by night |
| ![Dusk Dunes on Home](docs/chromecast/dunes.jpg) | ![Liquid on Home](docs/chromecast/liquid.jpg) |

### Add your own pictures

The four built-in scenes work without any files. My personal wallpaper folder is excluded. To add a photo or illustration, connect one authorized TV over ADB, replace the example path with your image and run these commands on your computer.

```sh
folder=/sdcard/Android/data/com.gathin.tvhome.personal/files/wallpapers
adb shell mkdir -p "$folder"
adb push "/path/to/landscape.jpg" "$folder/"
```

Reopen **Gear → Wallpaper → Pictures** to browse thumbnails. The picker reads up to 500 JPG, JPEG, PNG or WebP files directly in that folder, up to 10 MiB each. It skips subfolders.

Under **Shuffle**, choose to change pictures on boot, when returning from another app, or both. Select **Off · Keep current picture** to stop shuffling.

## Running this fork

I tested this build on a Chromecast with Google TV running Android TV 14 at 1080p. The personal package is `com.gathin.tvhome.personal`. The [setup guide](docs/chromecast/README.md) covers building, installing, copying the preset and enabling the Home shortcut. Pipes TV and Button Mapper are separate apps.

**Privacy** — My travel features add Internet access. While Home is active, the launcher uses ipwho.is to estimate the time zone and location, then sends rounded coordinates to Open-Meteo for weather. [How the travel clock handles location](docs/chromecast/README.md#travel-clock-and-privacy).

## Original project

Thanks to [Gathin23 and the CleanYourTV contributors](https://github.com/Gathin23/cleanyourtv) for the launcher and TV tools. I’ve kept the [original README](README.upstream.md) for the upstream setup, device lists and documentation. Its offline-only description applies to the original launcher. [MIT license](LICENSE).
