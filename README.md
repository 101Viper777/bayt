# Bayt

**A calm home screen for Fire TV, made for Muslim households that use Jellyfin.**

Bayt (بيت, "home") replaces Amazon's home screen with one that puts your own library first, shows
the day's prayer times, and plays a short adhan over whatever is on at each prayer time. There are no
ads, no sponsored rows and no account other than your own Jellyfin.

- **Prayer times** across the top, computed on the stick for your location, with the method your mosque
  uses, the Asr rule, and minute-by-minute adjustments.
- **Adhan banner**: at each prayer time a banner slides over whatever is playing, video pauses, a short
  adhan (the opening takbirs, 12 seconds) plays, and the video carries on. It can be switched on or off
  for each prayer, or set to banner only.
- **Quran and Adhkar row**: the reciters in your Jellyfin Quran libraries, and the morning or evening
  adhkar depending on the time of day. Recitations play in Bayt's own player and remember where you
  stopped.
- **Your Jellyfin library**: libraries, Continue watching, Next up, Recently added, a few unwatched
  picks, and Live TV, which plays straight away in Bayt.
- **Your apps**, and Fire TV settings, one row away.
- **Home button**: Home opens Bayt instead of Amazon's screen. Waking the stick lands on Bayt and asks
  the TV to switch to it (HDMI-CEC).
- **Gregorian and Hijri dates**, and a 12- or 24-hour clock.

Everything above can be turned off in **Settings** (the ☰ Menu button on the remote).

> Built and used daily on a Fire TV Stick 4K (2nd gen, Fire OS 8.1). Other Fire OS 7/8 devices (Fire TV
> Stick, 4K Max, Lite, Cube) should work. Fire TV devices on **Vega OS** (such as the Fire TV Stick 4K
> Select) can't install Android apps, so Bayt can't run on them.

## Install

You need the Fire TV and a computer on the same network, once. The computer needs `adb` (Android's
[platform-tools](https://developer.android.com/tools/releases/platform-tools)) and a bash shell
(macOS, Linux, or Git Bash/WSL on Windows).

1. **On the Fire TV**, turn on developer options: *Settings › My Fire TV › About*, then press OK on the
   device name 7 times. Then *Settings › My Fire TV › Developer options › ADB debugging* → **On**.
2. Note the Fire TV's IP address: *Settings › My Fire TV › About › Network*.
3. **On the computer**, download `bayt.apk` and the source zip from the
   [latest release](../../releases/latest), unzip, put `bayt.apk` in the folder, and run:
   ```sh
   ./install.sh 192.168.1.50      # your Fire TV's address
   ```
   The first time, the TV asks whether to allow the computer: choose **Allow**.

`install.sh` installs Bayt and turns on its accessibility service, which is how Bayt takes the Home
button and shows the adhan banner (Fire OS gives apps no other way). It also lets Bayt's Home alarms
fire at once instead of after Android's usual 5-second wait. Your other accessibility services are
kept.

**Updating:** run `./install.sh` again with the new `bayt.apk`. Fire OS switches the accessibility
service off whenever an app is updated, and the script switches it back on.

**Undo:** `./undo.sh 192.168.1.50` hands the Home button back to Amazon. Then
`adb uninstall app.bayt` removes Bayt.

> Never run `adb shell am force-stop app.bayt`. Fire OS then turns Bayt's accessibility service off;
> `./install.sh` turns it back on.

## First start

Bayt walks you through three screens. Each can be skipped and changed later in Settings.

1. **Connect to Jellyfin.** Servers on your network are found by themselves (Jellyfin's discovery on
   UDP port 7359; a server in Docker only answers if that port is published). Otherwise type the
   address you use in a browser, such as `192.168.1.20:8096` or `https://jellyfin.example.com`. Or
   choose **Use Bayt without Jellyfin** for a home screen with prayer times and your apps only.
2. **Sign in.** Either:
   - **Quick Connect** (if your server has it on, under *Dashboard › General*): the TV shows a
     6-digit code. On your phone, open Jellyfin, go to your profile › **Quick Connect**, and enter it.
   - **Username and password**, typed with the remote.

   Bayt keeps only the session token Jellyfin returns. It never stores your password, and it sends it
   to nobody but your server. To switch account, go to *Settings › Account*. Films and episodes open in
   the Jellyfin app (from the Amazon Appstore), which has its own sign-in.
3. **Your location**, for prayer times. Choose one:
   - search for your city or suburb;
   - let Bayt look up your internet connection's city;
   - type latitude and longitude.

## Settings

Open them with the **☰ Menu** button on the home screen, or the **Bayt settings** tile in the Apps row.
Left and Right change a choice, and OK switches it.

| Section | What you can change |
|---|---|
| **Jellyfin** | Server address and account. |
| **Prayer times** | Location; calculation method; Asr (standard or Hanafi); the far north/south rule; ± minutes for each prayer, to match your mosque's timetable; a ± day Hijri adjustment for local moon sighting; 24-hour clock. A *Today* line shows the result as you change things. |
| **Adhan** | On/off; short adhan or silent banner; on/off for each of the five prayers; *Try it now*. |
| **Home screen** | Show or hide each row: prayer times bar, Quran and Adhkar, Library, Continue watching, Next up, Recently added, Something new tonight, Live TV. |
| **Fire TV** | Home button opens Bayt; waking the stick opens Bayt; close apps while asleep; shortcuts to Fire TV settings and Amazon's home screen. |

### Prayer times

Times are calculated on the stick by the [Adhan](https://github.com/batoulapps/Adhan) library, the
same one many prayer apps use. They need no internet once the location is set. The methods offered are:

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

When you pick a city, Bayt chooses the method most mosques in that country follow: ISNA in the US and
Canada, Umm al-Qura in Saudi Arabia, Karachi in Pakistan and India, and so on, with Muslim World League
everywhere else. It only does this if you haven't chosen a method yourself. Compare the *Today* line
with your mosque's timetable and adjust minutes if needed.

### The adhan

The adhan plays at each prayer time while the TV is on. If the stick is asleep it is skipped, not
played late.

- **Other apps:** they pause through Android audio focus (Jellyfin, Netflix, YouTube apps and most
  others) and resume by themselves afterwards.
- **Stopping it early:** press **Back**, **OK** or **Play/Pause**. That key stops the adhan only; it
  doesn't reach the app underneath.
- **Testing:** use *Settings › Adhan › Try it now*, or from the computer:
  ```sh
  adb shell am broadcast -n app.bayt/.Adhan -a app.bayt.ADHAN_TEST --ei prayer 2   # 0 Fajr, 2 Dhuhr, 3 Asr, 4 Maghrib, 5 Isha
  adb shell am broadcast -n app.bayt/.Adhan -a app.bayt.ADHAN_TEST --ez silent true # banner only
  ```
- **A different adhan:** replace `res/raw/adhan.ogg` with your own recording and build from source.
  Keep it short.

### Quran and Adhkar in Jellyfin

Bayt finds these by name, so set your libraries up like this:

- **Reciters:** any Jellyfin library whose name starts with `Quran`.
  - A *music* library gives one album artist per reciter, with a track per surah.
  - A *shows* library gives one series per reciter (its name starting with the reciter's name), with an
    episode per surah.

  When the same reciter is in both, they get one page with video and audio. Series whose names start
  with `Adhkar` aren't treated as reciters.
- **Adhkar:** episodes whose name contains `أذكار` or `Adhkar`, together with `الصباح`, `Sabah` or
  `Morning` (morning) or `المساء`, `Masa` or `Evening` (evening). The one for the current time of day
  comes first: morning from Fajr until Asr, evening after that.

The **Library** row shows each library with its own Jellyfin cover (*Edit images* on the library). If a
library has no cover, it shows the library's newest title instead.

## How it works on Fire TV

Fire OS ignores the usual "default home app" setting and always sends Home to Amazon's launcher. Bayt
works around this the way [FireFrame](https://github.com/dyascj/FireFrame) and
[dumbtv](https://github.com/humblemuzzu/dumbtv) do:

1. When Amazon's home appears, Bayt's accessibility service covers it at once.
2. Amazon's launcher also announces the Home press a moment before its window, which lets Bayt react
   even earlier.
3. Bayt then starts its own home screen through a system alarm, so Android's usual delay after Home
   doesn't apply.

The service only watches which app's window is in front. It reads no screen content and doesn't log
your keys. It looks at key presses only while the adhan banner is showing, so Back/OK can stop the
adhan.

A few things work around Amazon's screens:

- **Leaving Bayt on purpose:** the *Fire TV settings* and *Amazon home* tiles, and the remote's Apps
  button (Amazon's app list), stay open until you press Home.
- **Waking the stick** presses Home for you. Fire OS only asks the TV to switch input (HDMI-CEC One Touch
  Play) on Home, so this both shows Bayt and switches the TV to the stick. *HDMI-CEC* or *One Touch Play*
  must be on in the TV's settings. Note that some TVs don't pass their own remote's buttons through to
  HDMI devices; the Fire TV remote always works.
- **Closing apps while asleep:** five minutes after the stick sleeps, Bayt closes the apps left open, so
  the next session starts with free memory.

An Amazon update could change any of this. If Home ever stops opening Bayt, re-run `./install.sh`, or
`./undo.sh` to go back to Amazon's home screen.

## Optional: remove Amazon's ads and tracking

`debloat/` disables about 70 Amazon packages. They are disabled, never deleted, and some are protected
and get refused. It also turns on "limit ad tracking" and turns off usage-data upload.

**Read `debloat/packages.txt` first and delete the lines for anything you use.** Besides ads, promos,
shopping and telemetry, the list also turns off:

- Prime Video, Amazon Music, Amazon Photos and the Silk browser
- Screen mirroring
- Alexa calling, multi-room audio and smart-home features
- Amazon's forced updates

It was put together for a Fire TV Stick 4K (2nd gen).

```sh
STICK_ADB=192.168.1.50:5555 debloat/apply.sh --dry-run   # shows what it would do
STICK_ADB=192.168.1.50:5555 debloat/apply.sh
STICK_ADB=192.168.1.50:5555 debloat/undo.sh              # turns everything back on
```

## Build from source

Bayt is plain Java with no Gradle. Its one library is Adhan, which `build.sh` fetches from Maven
Central and checks against a pinned hash.

1. Install JDK 17 and the Android SDK command-line tools, then:
   ```sh
   sdkmanager "platforms;android-34" "build-tools;34.0.0"
   ```
2. Build:
   ```sh
   ./build.sh                 # → out/bayt.apk (about 200 KB, most of it the adhan)
   ./install.sh --build 192.168.1.50
   ```
   `JAVA_HOME` and `ANDROID_HOME` are used if set. The first build creates a signing key,
   `bayt.keystore`. Keep it, because updates must be signed with the same key. `BAYT_KEYSTORE` points
   at another one.
3. Optionally, copy `.env.example` to `.env`:
   - `STICK_ADB` is your Fire TV's address, so you don't have to type it.
   - `JELLYFIN_URL` builds your server in as the default.

| File | What it does |
|---|---|
| `Home.java` | The home screen: top bar, rows, apps. |
| `Settings.java`, `Form.java`, `Prefs.java` | The settings screen, its remote-friendly rows, and the stored choices. |
| `Server.java`, `SignIn.java`, `Jf.java` | Server discovery, Quick Connect / password sign-in, and a minimal Jellyfin client. |
| `Place.java`, `Prayer.java` | Location, and prayer times (Adhan library) and Hijri dates. |
| `Adhan.java`, `PrayerIcon.java` | Prayer-time alarms, and the five drawn sky icons on the banner. |
| `Guard.java` | Accessibility service: Home button, wake, adhan banner and sound. |
| `Player.java`, `Reader.java`, `Live.java` | Quran player, reciter pages, Live TV player. |
| `Janitor.java` | Closes apps left open while the stick sleeps. |

## Privacy

Only these leave the stick:

- **Your Jellyfin server:** everything shown from your library, plus playback progress so you can carry
  on from your phone.
- **City search:** the words you type go to [Open-Meteo's geocoder](https://open-meteo.com/en/docs/geocoding-api)
  (place data © GeoNames, CC BY 4.0).
- **"Use my internet connection's location"**, only if you choose it: one request to
  [ipapi.co](https://ipapi.co).

There are no analytics, no ads and no other servers.

## Credits

- **Adhan recording:** the opening takbirs from *Beautiful Adhan* on the Ilm YouTube channel, trimmed
  to 12 seconds. It is not covered by the MIT licence. If you are the rights holder and want it
  removed, please open an issue.
- **Prayer-time calculation:** [Adhan](https://github.com/batoulapps/Adhan) by Batoul Apps (MIT).
- **Home button approach and debloat lists:** [FireFrame](https://github.com/dyascj/FireFrame) and
  [dumbtv](https://github.com/humblemuzzu/dumbtv) (both MIT).
- Not affiliated with Amazon or Jellyfin. Fire TV is a trademark of Amazon.

## Licence

MIT, see [LICENSE](LICENSE), except the adhan recording (see Credits).
