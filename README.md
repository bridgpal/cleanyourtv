# Chromecast Home

This is the launcher I use on my Chromecast with Google TV 4K. I started with [CleanYourTV 3.8](https://github.com/Gathin23/cleanyourtv) and built out the parts I use every day, from a six-app Apple TV–style dock to animated wallpapers, a fireplace shortcut and a clock that follows me when I travel.

[Build my setup](docs/chromecast/README.md#reproduce-this-setup) · [Agent setup](docs/chromecast/AGENT-SETUP.md) · [My preset](docs/chromecast/preset.json) · [Customize the icons](docs/chromecast/README.md#optional-logo-artwork) · [Original CleanYourTV guide](README.upstream.md)

![Aurora moving above the mountain skyline on my Chromecast](docs/chromecast/aurora.webp)

A fresh install starts on **Aurora**. I currently use [Marine Reef](#animated-wallpapers). The [setup guide](docs/chromecast/README.md) covers the optional artwork, apps and remote settings that complete this setup.

## A near-pixel-perfect Apple TV dock

I measured the tile size, spacing and bottom margin against tvOS 27 screenshots. At 1080p each tile is 250 × 150 pixels. The focused icon grows **22%** in place. The other five stay put.

The detail I cared most about was the rounding at the ends. Focus **Apple TV** and only the left end extends 12 pixels toward the edge of the screen. Its corner radius tightens from 77 to 66 pixels to wrap the larger tile.

![Apple TV focused, with the glass dock rounded around the first tile](docs/chromecast/dock-first.jpg)

Move across to **Tubi** and the right end does the same thing. The left end returns to its resting shape.

![Tubi focused, with the glass dock rounded around the last tile](docs/chromecast/dock-last.jpg)

My row is **Apple TV · YouTube · Prime Video · Hulu · Max · Tubi**. I use 50% dock opacity, no greeting and no second row. New installs stay in the App Library.

Choose **Gear → Edit dock** and press OK on a tile, or hold OK on it directly. Choose **Move** to slide it with the arrows, press OK to place it, then Back to finish. Choose **Replace** to pick another app from the App Library. The old app stays installed.

## Animated wallpapers

**Marine Reef** is my current Home wallpaper. The fish swim across the reef while the clock, shortcuts and dock stay in place.

![Marine Reef running on my Chromecast with the clock, four shortcuts and six-app dock](docs/chromecast/reef.jpg)

Open **Gear → Appearance → Animated wallpaper**. Press Right, choose a scene and press OK. Back returns to the sidebar. Animated wallpapers now keep one selection all day.

![Six animated wallpaper choices in the Appearance menu](docs/chromecast/animated-picker.jpg)

Neon Harbor, Marine Reef, Night Train and Afterglow use a [small pack of local artwork](docs/chromecast/README.md#install-the-four-extra-scenes). My Chromecast uses the [Rust build](docs/chromecast/README.md#rust-animation-build-for-32-bit-chromecast) for all six animations. Rust calculates the movement and Android draws the scenes on a separate surface. The clock and dock stay sharp. Home stops drawing when another app covers it.

| Neon Harbor | Marine Reef |
| --- | --- |
| Rain falls over the bridge as traffic and city lights reflect on the water. | Schools of tropical fish swim past the coral at different depths. |
| ![Neon Harbor on Home](docs/chromecast/neon-harbor.webp) | ![Marine Reef on Home](docs/chromecast/marine-reef.webp) |
| **Night Train** | **Afterglow** |
| A lit train crosses a viaduct through falling snow. | Birds glide over the mountains as the sunset shimmers on the lake. |
| ![Night Train on Home](docs/chromecast/night-train.webp) | ![Afterglow on Home](docs/chromecast/afterglow.webp) |

**Aurora** and **Liquid** are built in. All six wallpapers work offline.

| Aurora | Liquid |
| --- | --- |
| ![Aurora on Home](docs/chromecast/aurora.jpg) | ![Liquid wallpaper on Home](docs/chromecast/liquid.jpg) |

On my Chromecast running Android TV 14 at 1080p, the four extra scenes measured **57–59.5 fps** in short SurfaceFlinger samples with Home idle. The recordings above are smaller loops for the web. [See how I measured them](docs/chromecast/README.md#on-device-checks).

## Day and night themes

Under **Appearance → Default theme**, choose Dusk Dunes or Graphite Dunes. **Both** switches to Dusk Dunes at 6 AM and Graphite Dunes at 5 PM local time.

| Default theme picker | Dusk Dunes on Home |
| --- | --- |
| ![Dunes choices including Both](docs/chromecast/default-picker.jpg) | ![Dusk Dunes behind the dock](docs/chromecast/dunes.jpg) |

## Animated screensaver · 3D Pipes

Press **Back** on Home to start the screensaver selected in Android settings. Press **Back** again or tap **Home** with the Home button service enabled to return to the dock. My Chromecast runs **3D Pipes** and also starts it automatically after 30 minutes of inactivity. The TV goes to sleep after three hours. Pipes runs as Android's system screensaver, independently of the Home wallpaper. I keep it out of the App Library.

| Screenshot from my Chromecast | Animated preview |
| --- | --- |
| ![Green 3D Pipes against a black background](docs/chromecast/pipes.jpg) | ![3D Pipes preview recorded on the Chromecast](docs/chromecast/pipes.webp) |

Credit goes to **[TheWombRaider](https://github.com/TheWombRaider/pipes-tv)** for 3D Pipes for Android TV. The [source](screensavers/pipes-tv) is pinned as a Git submodule. It retains the author's [MIT license](https://github.com/TheWombRaider/pipes-tv/blob/ccd27cca00dda54aec9fa05302f4316b7fdab420/LICENSE) and [third-party notices](https://github.com/TheWombRaider/pipes-tv/blob/ccd27cca00dda54aec9fa05302f4316b7fdab420/NOTICE). [Build and select Pipes](docs/chromecast/README.md#3d-pipes-screensaver).

## Fire button

Press the flame to open [my fireplace video](https://www.youtube.com/watch?v=2wYtJwDkKIk) in YouTube for Android TV. It needs YouTube and an internet connection.

When Spotify for Android TV is installed, the music note next to the flame opens Spotify. Playback stays under your control.

![Fire button highlighted in the earlier top bar layout](docs/chromecast/fireplace.jpg)

## Icons and App Library

I use **[SicMundus86’s Projectivy Icon Pack 1.1.9](https://github.com/SicMundus86/ProjectivyIconPack/releases)** for the original-color logos in the dock and library. The [importer](docs/chromecast/import_logos.py) matches [19 logos](docs/chromecast/logos.json), including JustWatch, from a local copy of the pack. No need to install Projectivy Launcher. You can also use your own transparent 320 × 180 PNGs, one per Android package. [Import the pack or replace one icon](docs/chromecast/README.md#optional-logo-artwork).

The grid button opens the **App library**. The Streaming row includes The Roku Channel, Netflix and Pluto TV. BrowseHere leads Utilities for hotel Wi-Fi sign-in. New apps get a **New** badge for seven days. Press OK to launch or hold OK for options.

![App library with JustWatch, BrowseHere and streaming apps](docs/chromecast/library.jpg)

## Traveling with the Chromecast

### Hotel Wi-Fi

Press or hold OK on the round **Wi-Fi** button to open the [menu for hotel sign-in, Google Cast and network settings](docs/chromecast/README.md#hotel-wi-fi). I keep BrowseHere installed for captive portals.

![Wi-Fi menu with Open captive portal, Google Cast and Network](docs/chromecast/wifi-menu.jpg)

### Travel clock and weather

The clock shows local time, date and Fahrenheit conditions without changing Android’s clock or time zone. When Android detects a captive portal, **Sign in to hotel Wi-Fi** replaces the weather. Choose **Wi-Fi → Hotel sign-in**. Once Android confirms internet access, the [travel header](docs/chromecast/README.md#travel-clock-and-privacy) checks the time zone and weather again.

![Local time, date and snowy weather in the top left of Home](docs/chromecast/travel-clock.jpg)

### Home button

With the [Home button service](docs/chromecast/README.md#first-launch) enabled, I tap Home for my launcher and hold it for the Google TV dashboard. The dock keeps the last app selected. If I open HBO Max and tap Home, HBO Max is still highlighted. I keep stock Google TV available as a fallback.

## Add your own pictures

My personal photo collection stays off GitHub. To add your own photos, connect one authorized Chromecast over ADB and run the following from your computer.

```sh
folder=/sdcard/Android/data/com.gathin.tvhome.personal/files/wallpapers
adb shell mkdir -p "$folder"
adb push "/path/to/landscape.jpg" "$folder/"
```

Open **Gear → Appearance → Pictures**. The picker reads up to 500 JPG, JPEG, PNG or WebP files, up to 10 MiB each. Under **Shuffle**, choose boot, return to Home or both. Select **Off · Keep current picture** to stop shuffling.

![Shuffle options with Return to Home selected](docs/chromecast/shuffle.jpg)

## Set up your own Chromecast

Follow the [build and installation guide](docs/chromecast/README.md#reproduce-this-setup) or give a coding agent this request.

> Set up https://github.com/bridgpal/cleanyourtv on my Chromecast. Read AGENTS.md and docs/chromecast/AGENT-SETUP.md. Back up my current setup, keep stock Home available and help me choose the dock apps, wallpaper, icons and screensaver.

## Original CleanYourTV resources

The [upstream guide](README.upstream.md) covers the original launcher, device lists and cleanup tools. The [agent instructions](AGENTS.md) explain which procedure to use.

- <a id="quick-start"></a>[Quick start](README.upstream.md#quick-start) · <a id="doing-it-by-hand"></a>[Manual setup](README.upstream.md#doing-it-by-hand) · <a id="the-launcher"></a>[Original launcher](README.upstream.md#the-launcher)
- <a id="restoring-your-tv"></a>[Restore your TV](README.upstream.md#restoring-your-tv) · <a id="after-a-firmware-update"></a>[Firmware updates](README.upstream.md#after-a-firmware-update) · <a id="the-microphone-and-what-can-be-said-about-it"></a>[Microphone privacy](README.upstream.md#the-microphone-and-what-can-be-said-about-it)
- <a id="questions-people-ask"></a>[FAQ](README.upstream.md#questions-people-ask) · <a id="contact"></a>[Contact](README.upstream.md#contact) · <a id="legal"></a>[Legal](README.upstream.md#legal)
