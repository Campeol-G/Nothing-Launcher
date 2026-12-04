# Nothing Launcher

Single-screen Android launcher: no icons, no widgets, no pages. Solid background,
the clock on top, a list of favorites below. Plus a separate screen with the apps
open on the system, text only.

Runs on Android 8.0 or later.

---

## Alpha. Read this before installing

This is personal-use software, under construction. It is not on the Play Store and
has no signed build.

What that means in practice:

- **It was tested on a single device** — a Samsung on Android 13. There is no
  testing on other brands or other Android versions.
- **The recents screen depends on Shizuku** and on a shell command (`dumpsys`)
  whose output format is not a stable API. It may stop working on a ROM update. It
  has not broken yet, but it is the app's most fragile point.
- **Shizuku dies on every device reboot** and has to be started again over ADB.
  Without it, the recents screen shows a notice and the other two screens work
  normally.
- **There is no automated UI test.** There are 34 pure logic tests (list parser,
  ranking, the "do not kill yourself" guard, the side drag policy). The rest — the
  look, the gestures — was checked by hand on one device, and that is what can
  surprise you.

If losing the device for good because you use this as your main launcher is not
acceptable, do not install it yet.

---

## Screens

**Home** — the clock, the date and the favorites.

![Home screen](images/homescreen11.png)

**Search** — the app that best answers the text, right above the keyboard, and how
many others were left out. The ranking accepts a half-typed name: `gmb` finds
*Gaming Hub*, `tk` finds TikTok.

![Search](images/searchScreen11.png)

**Recent apps** — the apps open on the system, in text. Each row leaves in two
ways: through the X, or by dragging a finger sideways over it.

![Recent apps](images/activitScreen11.png)

### List position

The favorites list sits on the dominant hand's side, left or right — or in the
middle of the screen, for people who use both hands. Switch it in *Settings → List
position*.

Text size has five steps, from *Minimum* to *Extra large*, in *Settings → Font
size*. It changes the clock, the date and the names in the list; how many favorites
fit on screen is recalculated along with it.

### The colors

There are 11 background and text combinations, defined in [`colors.md`](colors.md)
and [`searchScreen.md`](searchScreen.md). Switching color is in *Settings →
Background color*. The screen background **is** the chosen color — there is no
wallpaper.

The eight screens below were taken on the real device. One caveat: combo **11 (OLED
Black) is only black at night**. During the day the app swaps OLED for off-white
because black under sunlight is uncomfortable — and during the day it looks
identical to 10. That is why the photos of 11 are at night and the photos of 10 are
in daylight.

| Color | Home | Search | Recents |
|---|---|---|---|
| 1. Cream + Brown | [home](images/homescreen1.png) | [search](images/searchScreen1.png) | [recents](images/activitScreen1.png) |
| 2. Beige + Dark brown | [home](images/homescreen2.png) | [search](images/searchScreen2.png) | [recents](images/activitScreen2.png) |
| 3. Light gray + Graphite | [home](images/homescreen3.png) | [search](images/searchScreen3.png) | [recents](images/activitScreen3.png) |
| 4. Steel + Cool graphite | [home](images/homescreen4.png) | [search](images/searchScreen4.png) | [recents](images/activitScreen4.png) |
| 6. Sand + Brown | [home](images/homescreen6.png) | [search](images/searchScreen6.png) | [recents](images/activitScreen6.png) |
| 9. Sky blue + Petroleum blue | [home](images/homescreen9.png) | [search](images/searchScreen9.png) | [recents](images/activitScreen9.png) |
| 10. Off-white + Soft black | [home](images/homescreen10.png) | [search](images/searchScreen10.png) | [recents](images/activitScreen10.png) |
| 11. OLED Black (default) | [home](images/homescreen11.png) | [search](images/searchScreen11.png) | [recents](images/activitScreen11.png) |

The screenshots are taken again with `./shots.sh`, and `conferir_cores.py`
measures each file's color and compares it with the palette — a screenshot with
the wrong color would slip by otherwise.

---

## Running it

### What you need

| Item | Version |
|---|---|
| JDK | 17 or later (the build was made with 27) |
| Android SDK | platform **android-37** and a compatible build-tools |
| Gradle | 9.8 or later — the Android plugin used here is **9.4.1** |

**Android Studio** already ships with a JDK, Gradle and the SDK Manager, so if you
have it installed it is the shortest path: open the project folder and wait for
the sync.

From the terminal, the step that haunts people is Gradle. **The repository does not
have `gradlew`** — the `gradle/wrapper/` folder only has
`gradle-wrapper.properties`, without the `gradlew` or the `gradle-wrapper.jar` that
would make the build install itself. In other words: Gradle 9.8+ has to be on your
machine's `PATH`.

| System | How to get Gradle |
|---|---|
| Linux | `sdk install gradle 9.8.1` (SDKMAN) or your distro's package |
| macOS | `brew install gradle`, or the `.zip` from [gradle.org](https://gradle.org/install/) |
| Windows | the `.zip` from [gradle.org](https://gradle.org/install/), unzipped, with its `bin` folder on the `PATH` |

Check with `gradle --version`.

### Building

On Linux and macOS:

```bash
cd ~/Projects/launcher
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

On Windows, in the Command Prompt (`~` does not exist there — use the full path):

```bat
cd C:\Users\you\Projects\launcher
gradle assembleDebug
```

### Where the Android SDK is

Gradle looks for the SDK in three places, in this order: the `sdk.dir` property in
`local.properties`, the `ANDROID_HOME` variable and the platform's default path.
Either of the first two resolves it, and both work on any operating system.

**Way 1 — environment variable** (works on all three, and is what Android Studio
and any CI use):

```bash
export ANDROID_HOME=/path/to/your/Android/Sdk   # Linux and macOS
setx ANDROID_HOME "C:\Users\you\AppData\Local\Android\Sdk"   # Windows, in PowerShell
```

**Way 2 — `local.properties` file** in the project root. It is specific to your
machine and is in `.gitignore` on purpose:

```properties
# Linux
sdk.dir=/home/you/Android/Sdk

# macOS
sdk.dir=/Users/you/Library/Android/sdk

# Windows
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

On Windows the backslashes need escaping because the `:` in `C:` would be read as a
property separator. The form that almost never fails is to use forward slashes:

```properties
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
```

### Installing

From the terminal, with the device in USB mode:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Setting it as the default launcher

From the terminal:

```bash
adb shell cmd package set-home-activity com.minimal.launcher/.HomeActivity
```

Or on the device: **Settings → Apps → Default apps → Home app → Nothing
Launcher**.

---

## Shizuku: required for the recents screen

A regular app cannot see the apps open on the system. Android does not give out that
information — not to the previous launcher, not to yours. Shizuku lends the app the
system's shell privileges, and that is what the list is built with.

**Without Shizuku, nothing breaks**: the home screen, search and settings work the
same. The recents screen shows a notice explaining what is missing.

How to install it:

1. Download [Shizuku](https://github.com/RikkaApps/Shizuku/releases) (the `.apk`
   file) and install it.
2. **Turn on USB debugging** (or wireless debugging, in *Developer options*).
3. Start Shizuku over ADB — the [`shizuku.sh`](shizuku.sh) script does that:

   ```bash
   ./shizuku.sh            # the connected USB device
   ./shizuku.sh SERIAL     # with more than one device
   ```

   The script finds the installed Shizuku, starts the server and checks that it
   stayed up. On Windows, run it in WSL or Git Bash.
4. Open Shizuku, authorize Nothing Launcher, and go back to the launcher.

The script's path is the Shizuku 13 one, where the server is the app's own binary
(`libshizuku.so`) and not the tool app's `start.sh` — which is out of circulation.
The script still works if the device keeps its native libs packed inside the APK
instead of extracted: in that case it takes the binary from there and pushes it to
the device.

**After rebooting the device, repeat step 3.** Shizuku does not survive a boot —
and Samsung reboots the device on its own, once a month, when it installs the
security update. It is the same script, running again.

---

## Backup

The settings live in a single file, inside the app. Two things protect them:

- **Export** — *Settings → Export settings* writes a copy into a file you choose
  (Drive, Downloads, wherever). The file is plain text, and it serves to carry the
  settings to another device.
- **Import** — *Settings → Import settings* replaces the current settings with the
  file's.

Inside the app, the preferences are copied to a mirror on every change. If the
preferences file shows up empty at startup — the case of a device coming back from
some cleanup — the mirror hands everything back on its own.

One log line per startup, in `logcat -s LAUNCHER`, records the user number and the
preferences that were read. The user number matters: each profile on the device has
its own preferences, and a "virgin" screen in the morning may belong to another
profile.

---

## Gestures

| Gesture | Result |
|---|---|
| Tap the name | Opens the app |
| Long press the name | Add to favorites, app info, uninstall |
| Long press the empty area | Opens search |
| Long press the clock or the date | Opens settings |
| Drag up | Opens search |
| Drag sideways | Opens the recents screen |
| Drag down | Closes the search and recents screens |
| Drag sideways, on the recents screen | Closes the screen, if the finger started away from the apps |
| Drag sideways, on top of an app | Takes that app off the list |

The side drag works **anywhere on the screen and in both directions** — it is
ambidextrous and does not depend on the configured hand. It has to cover 8% of the
screen width, which makes for a short thumb drag.

On the recents screen the same drag means two things, and what decides is only
**where the finger started**: on top of a row it dismisses that app, away from the
rows it closes the screen. Away from the rows means the empty space left above the
list (it grows from the bottom up), the side margins and the footer band. With the
list full at the top of the screen, what is left is the **system back button**,
which closes the same way and also leaves sliding from the side the screen entered
from.

The X and the drag do the same thing and both exist on purpose: the X is the target
the finger finds without looking, and the drag is the short gesture for whoever
already knows the row is there. The drag dismisses from one third of the row width,
well under the half that would be the default — dismissing is a reading action, the
person already decided and the finger only confirms.

The recents screen enters sliding from the side **opposite** the finger and leaves
going **with** it, in 200ms — enough for the eye to follow without becoming a wait.

It does not fire on a vertical drag, which belongs to whoever scrolls the list or
pulls search up. The axis lock exists for that.

---

## What it asks the system for

Three permissions, all in the manifest and none with a dialog:

| Permission | What for |
|---|---|
| `QUERY_ALL_PACKAGES` | Reading the list of installed apps, for search and favorites |
| `moe.shizuku.manager.permission.API_V23` | Being able to ask Shizuku for authorization |
| `SET_WALLPAPER` | Painting the device wallpaper, if the person turns on the settings item |

It does not ask for notification access, does not use an accessibility service, does
not use a background service and does not touch the network. None of that exists in
the app.

The launcher only hides the system bars and lets you pull them whenever you want;
notifications keep working as always.

### The wallpaper in the app color

In *Settings → System wallpaper in the app color*. When on, the app paints the
device wallpaper with the screen's current color, and it follows color changes. When
off, it stops touching it.

This is not vanity: it covers the gaps that **are not the app's**. The lock screen,
the system recents window and the transition between apps are system screens, and no
third-party app can take them over — the lock screen requires a restricted
permission and recents lives inside SystemUI. Those are exactly the places where the
device's image showed through the launcher. Changing the wallpaper is the only lever
the app has over them: it does not fix the drawing, it fixes what shows up when the
drawing does not arrive.

The item comes turned off. Android may ask for confirmation when changing the
wallpaper — **on the device tested the launcher is exempt from the dialog** and the
change is immediate.

---

## What it still does not do

- **It does not replace Android's recents screen.** The recents screen lives inside
  SystemUI and has no public API for a third-party app to replace it. This is a
  screen of its own.
- **It has no icon, thumbnail, image or transition animation.** By design.
- **It does not know about an app opened from a notification or a link** — the list
  is that of apps with an open screen, not a usage history.
- **The system gesture is not replaced.** Swapping the official recents gesture for
  this one is the next target, and it has not been done yet.
- **No signed build.** `assembleRelease` needs a key that is not in the repository.

---

## Structure

```
app/src/main/java/com/minimal/launcher/
├── HomeActivity.java        home screen: clock + favorites
├── SearchActivity.java      search
├── EdgeGestureLayout.java   resolves the conflict between gesture and scroll
├── ThemeHelper.java         colors, night inversion, insets
├── ColorCombo.java          the 11 color combinations
├── FontCombo.java           the 8 font combinations
├── Prefs.java               preferences
├── apps/                    app list, favorites, search
├── recents/                 recents screen (real list, through Shizuku)
└── settings/                settings
```

The reasoning behind each decision is in
[`docs/superpowers/specs/`](docs/superpowers/specs/). The technical notes on each
trap found are in [`docs/notas-tecnicas.md`](docs/notas-tecnicas.md) — personal
notes, written in Portuguese.

## Tests

```bash
gradle :app:testDebugUnitTest    # 34 pure logic tests
gradle :app:lintDebug            # static analysis
```

The tests cover the open-apps list parser, the dismissal-by-instant rule, the guard
that keeps the app from killing itself and the side drag policy — including who owns
the gesture when it starts on top of an app. They do not cover the UI.
