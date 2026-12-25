# Bayt

**A calm home screen for Fire TV, made for Muslim households.**

![Bayt on a Fire TV: the clock, Gregorian and Hijri dates, the day's prayer times with Asr highlighted, the morning adhkar, Quran reciters and the Library row](docs/home.jpg)

Bayt (بيت, "home") replaces Amazon's ad-filled home screen with one built around the day: the prayer
times across the top, a short adhan at each prayer, your own Jellyfin library, and your apps. It is free
and open source: install it from a computer once, then set everything up with the remote.

## Why Bayt

🕌 **The adhan comes to you.** At each prayer time a banner slides over whatever is playing, video
pauses, and a 12-second adhan plays before the show carries on. Prayer times are worked out on the stick
for your city with your mosque's method, and each one can be nudged to the minute.

🚫 **Your TV, not Amazon's shop window.** No ads, no sponsored rows, no autoplaying trailers, and no
account other than your own Jellyfin.

⚡ **A faster, quieter stick.** An optional clean-up switches off the Amazon services that run in the
background, including one that recognises what is on your screen. On our Fire TV Stick 4K:

| | Before | After Bayt and the clean-up |
|---|---:|---:|
| Free memory | 386 MB | **571 MB** (+185 MB) |
| Swap in use | 733 MB | **377 MB** (about half) |
| Ads and tracking services | running | **off** |

([How it was measured, and what gets switched off](#optional-a-lighter-quieter-fire-tv).)

🔒 **Private.** Prayer times need no internet. Bayt has no analytics and talks only to your own Jellyfin
server, plus a city search or YouTube channels if you use them ([details](#privacy)).

🎛️ **Yours to shape.** Every row, the adhan for each prayer, the clock, the calculation method and the
Hijri date can be changed or turned off from the remote. Everything can be undone, back to Amazon's home.

## Contents

- [Features](#features)
- [What you need](#what-you-need)
- [Quick start](#quick-start)
- [Installing, step by step](#installing-step-by-step)
- [First start](#first-start)
- [Settings](#settings)
- [Prayer times](#prayer-times)
- [The adhan](#the-adhan)
- [Quran and Adhkar (optional)](#quran-and-adhkar-optional)
- [Troubleshooting](#troubleshooting)
- [How it works on Fire TV](#how-it-works-on-fire-tv)
- [Optional: a lighter, quieter Fire TV](#optional-a-lighter-quieter-fire-tv)
- [Build from source](#build-from-source)
- [Privacy](#privacy)
- [Credits and licence](#credits-and-licence)

## Features

| | |
|---|---|
| 🕌 **Prayer times** | The five prayers across the top, with the next one highlighted and a countdown. Worked out on the stick for your location, using your mosque's method. Adjustable to the minute. |
| 🔔 **Adhan banner** | At each prayer time a banner slides over whatever is playing and video pauses. A 12-second adhan (the opening takbirs) plays, then the video carries on. It can be set per prayer, or to banner only. |
| 📅 **Dates** | Gregorian and Hijri dates, and a 12- or 24-hour clock. |
| 🎬 **Jellyfin** | Your libraries, Continue watching, Next up, Recently added, and a few unwatched picks. Live TV plays straight away in Bayt. Al Mashhad (Arabic news) and Dot TV (Lebanon) can be added from YouTube; they play in SmartTube. |
| 📖 **Quran and Adhkar** | *Optional, needs your own recordings in Jellyfin.* Reciters, plus the morning or evening adhkar depending on the time of day. |
| 📱 **Apps** | Every installed app, and Fire TV settings, one row away. |
| 🏠 **Home button** | Home opens Bayt instead of Amazon's screen. Waking the stick lands on Bayt and switches the TV to it. |
| 🧹 **Lighter stick** | *Optional.* Switch off Amazon's ads, tracking and background services: on our stick, about 185 MB more free memory. See [before and after](#before-and-after). |
| ⚙️ **Settings** | Everything above can be changed or turned off with the remote. |

## What you need

- **A Fire TV running Fire OS 7 or 8.** Built and used daily on a Fire TV Stick 4K (2nd gen). The Fire
  TV Stick, 4K Max, Lite and Cube should work too.
  - Not supported: models running **Vega OS**, such as the Fire TV Stick 4K Select. They can't install
    Android apps.
- **A computer, once, for installing.** It needs [adb](https://developer.android.com/tools/releases/platform-tools)
  and a bash shell (macOS, Linux, or Git Bash/WSL on Windows).
- **A Jellyfin server.** This is optional: without one, Bayt is a home screen with prayer times, the
  adhan and your apps.

## Quick start

1. On the Fire TV, turn on **ADB debugging** (see [step 1 below](#installing-step-by-step)).
2. Download `bayt.apk` and the source zip from the [latest release](../../releases/latest). Unzip, put
   `bayt.apk` in the folder, and run:
   ```sh
   ./install.sh 192.168.1.50      # your Fire TV's IP address
   ```
3. On the TV, follow the three setup screens: connect to Jellyfin, sign in, set your location.

## Installing, step by step

1. **Turn on developer options on the Fire TV.**
   - Go to *Settings › My Fire TV › About* and press OK on the device name 7 times.
   - Then go to *Settings › My Fire TV › Developer options › ADB debugging* and turn it **On**.
2. **Find the Fire TV's IP address** under *Settings › My Fire TV › About › Network*.
3. **On the computer**, run `./install.sh <IP address>` from the unzipped folder. The first time, the TV
   asks whether to allow the computer: choose **Allow**.

`install.sh` does three things:

- installs Bayt;
- turns on Bayt's accessibility service. Fire OS gives apps no other way to take the Home button or
  show the adhan over other apps;
- lets Bayt's Home alarms fire at once instead of after Android's usual 5-second wait.

Your other accessibility services are kept.

| To… | Run |
|---|---|
| **Update** | `./install.sh <IP>` again with the new `bayt.apk`. Fire OS switches the accessibility service off whenever an app is updated; the script switches it back on. |
| **Give Home back to Amazon** | `./undo.sh <IP>` |
| **Remove Bayt** | `./undo.sh <IP>`, then `adb uninstall app.bayt` |

> ⚠️ Never run `adb shell am force-stop app.bayt`: Fire OS then turns Bayt's accessibility service off.
> `./install.sh` turns it back on.

## First start

Bayt walks you through three screens. Each can be skipped and changed later in Settings.

**1. Connect to Jellyfin.**

- Servers on your network appear by themselves. (They're found with Jellyfin's discovery on UDP port
  7359; a server in Docker only answers if that port is published.)
- Otherwise, type the address you open Jellyfin with in a browser, such as `192.168.1.20:8096` or
  `https://jellyfin.example.com`.
- No server? Choose **Use Bayt without Jellyfin**.

**2. Sign in.** Choose one:

- **Quick Connect.** The TV shows a 6-digit code. On your phone, open Jellyfin, go to your profile ›
  **Quick Connect**, and enter the code. The server needs Quick Connect switched on (*Dashboard ›
  General*).
- **Username and password**, typed with the remote.

Bayt keeps only the session token Jellyfin gives it. Your password is never stored, and it goes only to
your server. Films and episodes open in the Jellyfin app (from the Amazon Appstore), which has its own
sign-in.

**3. Your location**, for prayer times. Choose one:

- search for your city or suburb;
- let Bayt look up your internet connection's city;
- type latitude and longitude.

<p align="center"><img src="docs/location.jpg" width="720" alt="The location screen: a city search box, a button to use the internet connection's location, and latitude and longitude fields"></p>

## Settings

Open Settings with the **☰ Menu** button on the home screen, or the **Bayt settings** tile in the Apps
row. The menu on the left lists the sections; the one you're on shows on the right.

- **Right** or **OK** goes into a section. **Left** or **Back** returns to the menu.
- **OK** changes a setting: it flips a switch, or lists the choices to pick from.
- For minutes and days, press **OK**, change the number with **Left/Right**, then press **OK** again.

| Section | What you can change |
|---|---|
| **Jellyfin** | Server address, account |
| **Prayer times** | Location, calculation method, Asr (standard or Hanafi), rule for far north/south, 24-hour clock. A *Today* line shows the result. |
| **Fine-tune times** | ± minutes per prayer, ± days for the Hijri date |
| **Adhan** | On/off, short adhan or silent banner, on/off for each of the five prayers, *Try it now* |
| **Home screen** | Show or hide each row: prayer times bar, Quran and Adhkar, Library, Continue watching, Next up, Recently added, Something new tonight, Live TV. *YouTube channels* (off at first) adds Al Mashhad and Dot TV to Live TV and needs the [SmartTube](https://github.com/yuliskov/SmartTube) app. |
| **Fire TV** | Home button opens Bayt, waking the stick opens Bayt, close apps while asleep, and shortcuts to Fire TV settings and Amazon's home screen |

## Prayer times

Times are calculated on the stick with the [Adhan](https://github.com/batoulapps/Adhan) library, the
same one many prayer apps use. Once the location is set, no internet is needed.

**Methods:**

- Muslim World League
- ISNA (North America)
- Egyptian General Authority
- Umm al-Qura
- Karachi
- Dubai
- Qatar
- Kuwait
- Singapore/Malaysia/Indonesia
- Moonsighting Committee

**Automatic choice:** when you pick a city, Bayt sets the method most mosques in that country use,
unless you have already chosen one yourself.

| Country | Method |
|---|---|
| US, Canada | ISNA |
| Saudi Arabia | Umm al-Qura |
| Egypt and much of the Arab world | Egyptian |
| Pakistan, India, Bangladesh | Karachi |
| UK | Moonsighting Committee |
| Anywhere else | Muslim World League |

**Matching your mosque:** compare *Settings › Prayer times › Today* with your mosque's timetable, then
use *Settings › Fine-tune times* to move any prayer by a few minutes.

## The adhan

At each prayer time, while the TV is on, Bayt shows a banner with the prayer's icon and plays the
adhan.

- **Video pauses and resumes by itself.** Jellyfin, Netflix, YouTube apps and most others pause through
  Android audio focus.
- **Stop it early** with **Back**, **OK** or **Play/Pause**. The key stops only the adhan; it doesn't
  reach the app underneath.
- **If the stick is asleep**, that prayer's adhan is skipped, never played late.
- **To try it:** go to *Settings › Adhan › Try it now*, or from a computer:
  ```sh
  adb shell am broadcast -n app.bayt/.Adhan -a app.bayt.ADHAN_TEST --ei prayer 2   # 0 Fajr, 2 Dhuhr, 3 Asr, 4 Maghrib, 5 Isha
  adb shell am broadcast -n app.bayt/.Adhan -a app.bayt.ADHAN_TEST --ez silent true # banner only
  ```
- **A different recording:** replace `res/raw/adhan.ogg` and [build from source](#build-from-source).
  Keep it short.

## Quran and Adhkar (optional)

**Most people can skip this section.** The Quran row appears only if your Jellyfin server has Quran
recordings set up as below. If it doesn't, the row stays hidden and nothing else changes. You can also
switch the row off in *Settings › Home screen*.

If you'd like it, Bayt finds things by name:

| What | How to set it up in Jellyfin |
|---|---|
| **Reciters (audio)** | A **Music** library whose name starts with `Quran`. One album artist per reciter, one track per surah. |
| **Reciters (video)** | A **Shows** library whose name starts with `Quran`. One series per reciter, named starting with the reciter's name, and one episode per surah. |
| **Adhkar** | Episodes whose names contain `أذكار` or `Adhkar`, together with `الصباح`, `Sabah` or `Morning` for the morning adhkar, or `المساء`, `Masa` or `Evening` for the evening adhkar. Put them in a series named `Adhkar - <reciter>` so they aren't counted as a reciter. |

For example:

```
Quran/                          ← Music library
  Mishary Alafasy/                (album artist tag: Mishary Alafasy)
    001 Al-Fatiha.mp3
    002 Al-Baqarah.mp3
Quran Videos/                   ← Shows library
  Mishary Alafasy/                (a series; one episode per surah)
  Adhkar - Mishary Alafasy/       (episodes "Morning Adhkar" and "Evening Adhkar")
```

What you then get:

- A reciter who is in both libraries gets one page with video and audio.
- Recitations play in Bayt's own player and remember where you stopped, on any device.
- The adhkar for the time of day come first: the morning adhkar from Fajr until Asr, the evening
  adhkar after that.

**Library covers:** each tile in the Library row uses that library's own cover in Jellyfin (*Edit
images* on the library). If a library has no cover, the tile shows its newest title instead.

## Troubleshooting

| Problem | Fix |
|---|---|
| **Home opens Amazon's screen again** | Run `./install.sh <IP>` again. Fire OS turns the accessibility service off after updates and force-stops. *Settings › Fire TV* shows at the bottom whether the service is on. |
| **No adhan played** | Check that the TV was on (the adhan is skipped while the stick sleeps), that it's on for that prayer in *Settings › Adhan*, and that the accessibility service is on. |
| **Times are a few minutes off from the mosque** | Use *Settings › Fine-tune times*, or try another calculation method. |
| **Hijri date is a day out** | Use *Settings › Fine-tune times › Hijri date*. |
| **Server not found** | Type its address instead. Discovery needs UDP port 7359, which Docker setups often don't publish. |
| **No Quick Connect code on the sign-in screen** | Switch Quick Connect on in Jellyfin (*Dashboard › General*), or sign in with username and password. |
| **The TV doesn't switch to the stick when it wakes** | Turn on *HDMI-CEC* or *One Touch Play* in the TV's own settings. |
| **The TV's own remote doesn't control Bayt** | Some TVs don't pass their remote through to HDMI devices. Use the Fire TV remote, which can also do TV power and volume. |

## How it works on Fire TV

Fire OS ignores the usual "default home app" setting and always sends Home to Amazon's launcher. Bayt
works around this the way [FireFrame](https://github.com/dyascj/FireFrame) and
[dumbtv](https://github.com/humblemuzzu/dumbtv) do:

1. When Amazon's home screen appears, Bayt's accessibility service covers it at once.
2. Amazon's launcher announces the Home press a moment before its window shows, so Bayt can react even
   earlier.
3. Bayt opens its own home screen through a system alarm, which skips Android's usual delay after Home.

The service only watches which app's window is in front. It reads no screen content and doesn't log
your keys. It looks at key presses only while the adhan banner is showing, so that Back or OK can stop
the adhan.

A few more behaviours:

- **Leaving Bayt on purpose.** The *Fire TV settings* and *Amazon home* tiles, and the remote's Apps
  button, stay open until you press Home.
- **Waking the stick** presses Home for you. Fire OS only asks the TV to switch input (HDMI-CEC One
  Touch Play) when Home is pressed, so this both shows Bayt and switches the TV to the stick.
- **Closing apps while asleep.** Five minutes after the stick sleeps, Bayt closes the apps left open,
  so the next session starts with free memory.

An Amazon update could change any of this. If it does, `./undo.sh` always returns you to Amazon's home
screen.

## Optional: a lighter, quieter Fire TV

A Fire TV runs dozens of Amazon services you never see: an ad service, autoplaying previews, shopping,
watch-time tracking, a service that **fingerprints what is on your screen** (`com.amazon.tv.acr`), log
and crash uploads, Alexa, and more. They all sit in the stick's 1.7 GB of RAM. `debloat/` switches them
off, which leaves more memory for the app you are actually watching.

### Before and after

Measured on our Fire TV Stick 4K (2nd gen). In "before" the stick had Amazon's home with Projectivy on
top; in "after" it has Bayt and the debloat.

| | Before | After |
|---|---:|---:|
| Free memory (`MemAvailable`) | 386 MB | **571 MB** (+185 MB, about 50% more) |
| Swap in use | 733 of 800 MB | **377 MB** (about half) |
| Amazon packages switched off | 0 | **62** of 74 (Fire OS protects 11; see below) |
| Ads, sponsored rows, autoplay previews | yes | **none** |
| Screen fingerprinting and usage uploads | on | **off** |

This is one stick, not a lab test. "Before" was 13 days after a restart and "after" a few hours after
one, so expect your numbers to differ. To see your own before and after, run this before `apply.sh` and
again a day later:

```sh
adb shell "grep -E 'MemAvailable|SwapTotal|SwapFree' /proc/meminfo"
```

### What gets switched off

The 74 packages in [`debloat/packages.txt`](debloat/packages.txt), in groups:

| Group | Examples |
|---|---|
| Ads, promos, shopping | ads service, advertising ID, sponsored rows, sneak-peek previews, Live Shopping, upgrade promos |
| Tracking and telemetry | screen content recognition (ACR), watch-time tracking, log and crash uploads, Wi-Fi password backup to Amazon |
| Extras and stubs | demo mode, game hub, Luna stub, tutorials, help videos, Mayday |
| Alexa | the whole voice assistant, calling, multi-room audio, smart home |
| Amazon apps | Prime Video, Amazon Music, Amazon Photos, Silk browser, Live TV guide, Ambient TV |
| Casting | built-in screen mirroring and Amazon's fling receiver |
| Updates | the forced-update nag |

It also turns on "limit ad tracking", turns off usage-data uploads and featured-video autoplay, and sets
animations to half speed so menus feel snappier ([`debloat/settings.txt`](debloat/settings.txt)).

Kept on purpose: Amazon's own launcher (Fire OS needs it to boot), the remote and Bluetooth, the
Appstore (apps check their licence through it), HDMI-CEC, settings and setup.

> ⚠️ **Read `debloat/packages.txt` first and delete the lines for anything you use.** In particular:
>
> - **Alexa stops working**, including the voice button on the remote.
> - **Prime Video, Amazon Music, Amazon Photos and Silk** are switched off.
> - **Amazon Kids profiles** and **screen mirroring** are switched off.
> - Amazon's **forced updates** stop nagging. Install updates yourself now and then from Settings.
>
> The list was put together for a Fire TV Stick 4K (2nd gen). On other models, packages that aren't
> there are skipped.

Fire OS refuses to disable a few protected packages (`apply.sh` reports them as "refused"), and it
can turn a disabled app back on by itself: on our stick Amazon Photos came back a day later. Run
`apply.sh` again after a Fire OS update or if you notice one running.

Nothing is deleted. Packages are disabled (`pm disable-user`), and `undo.sh` turns every one back on:

```sh
STICK_ADB=192.168.1.50:5555 debloat/apply.sh --dry-run   # show what it would do, change nothing
STICK_ADB=192.168.1.50:5555 debloat/apply.sh
STICK_ADB=192.168.1.50:5555 debloat/undo.sh              # turn everything back on
```

## Build from source

Bayt is plain Java, with no Gradle. Its one library, Adhan, is fetched by `build.sh` from Maven Central
and checked against a pinned hash.

```sh
sdkmanager "platforms;android-34" "build-tools;34.0.0"   # once, with JDK 17 installed
./build.sh                                              # → out/bayt.apk (about 240 KB)
./install.sh --build 192.168.1.50                       # build and install in one go
```

- `JAVA_HOME` and `ANDROID_HOME` are used if set.
- The first build creates a signing key, `bayt.keystore`. **Keep it**, because updates must be signed
  with the same key. Set `BAYT_KEYSTORE` to use a different one.
- Optionally, copy `.env.example` to `.env`:
  - `STICK_ADB`: your Fire TV's address, so you don't have to type it.
  - `JELLYFIN_URL`: builds your server in as the default.

| File | What it does |
|---|---|
| `Home.java` | The home screen: top bar, rows, apps |
| `Settings.java`, `Form.java`, `Prefs.java` | The Settings screen, its remote-friendly rows, and the stored choices |
| `Server.java`, `SignIn.java`, `Jf.java` | Server discovery, Quick Connect or password sign-in, and a small Jellyfin client |
| `Place.java`, `Prayer.java` | Location, prayer times and Hijri dates |
| `Adhan.java`, `PrayerIcon.java` | Prayer-time alarms, and the five drawn sky icons on the banner |
| `Guard.java` | Accessibility service: Home button, wake, adhan banner and sound |
| `Player.java`, `Reader.java`, `Live.java` | Quran player, reciter pages, Live TV player |
| `YouTube.java` | Live channels on YouTube: finds the current live video and opens it in SmartTube |
| `Janitor.java` | Closes apps left open while the stick sleeps |

## Privacy

Only these leave the stick:

| What | Where it goes | When |
|---|---|---|
| Your library and playback progress | **Your own Jellyfin server** | Whenever you use it |
| The words of a city search | [Open-Meteo's geocoder](https://open-meteo.com/en/docs/geocoding-api) (place data © GeoNames, CC BY 4.0) | When you search for a location |
| A look-up of the channel's current live video | YouTube | Only if you switch on *YouTube channels*, each time you open one. SmartTube then plays it from YouTube |
| One location lookup | [ipapi.co](https://ipapi.co) | Only if you choose "Use my internet connection's location" |

There are no analytics, no ads and no other servers.

## Credits and licence

- **Adhan recording:** the opening takbirs from *Beautiful Adhan* on the Ilm YouTube channel, trimmed
  to 12 seconds. It is not covered by the MIT licence. If you are the rights holder and want it
  removed, please open an issue.
- **Prayer-time calculation:** [Adhan](https://github.com/batoulapps/Adhan) by Batoul Apps (MIT).
- **Home button approach and debloat lists:** [FireFrame](https://github.com/dyascj/FireFrame) and
  [dumbtv](https://github.com/humblemuzzu/dumbtv) (both MIT).
- Not affiliated with Amazon or Jellyfin. Fire TV is a trademark of Amazon.

Bayt is released under the [MIT licence](LICENSE), except for the adhan recording.
