# Senior TV

Turns a **Chromecast with Google TV** or an **Amazon Fire TV Stick** into a TV an older person can use
without help: big tiles, large clock and date, no ads, much less tracking. No root, everything reversible.

## Easiest way: let Claude Code do it

On a computer on the same Wi-Fi as the TV:

```
git clone https://github.com/pjleduc/senior-tv.git
cd senior-tv
```

Open [Claude Code](https://claude.com/claude-code) there and say:

> Set up my grandmother's TV.

It reads [CLAUDE.md](CLAUDE.md), asks which apps they watch, tells you what to press on the remote, and does the rest.

## Chromecast with Google TV

- **A home screen made for this** (`home-app/`): a grid of big tiles with their names, a yellow ring around the
  selected one, a large clock with the day and date, and calm nature photos. The Home button opens it.
- **Wi-Fi button**: says "Wi-Fi OK", or turns red with "No internet: press here".
- **Hard to get lost**: Play Store and Settings are hidden. A helper presses **Up 5 times** to show them.
- Google's home screen, its ads, ad services and usage reports are turned off. TalkBack, casting and updates still work.
- The app has no internet permission, so it cannot send anything anywhere. English and French.

By hand: pair with `adb pair` (steps in [CLAUDE.md](CLAUDE.md)), put `seniorhome.apk` from
[Releases](https://github.com/pjleduc/senior-tv/releases/latest) in `home-app/build/` (create the folder), edit `config/chromecast.conf` if you like, then:

```
scripts/setup-chromecast.sh <ip:port> --dry-run
scripts/setup-chromecast.sh <ip:port>
scripts/restore-chromecast.sh <ip:port>     # undo
```

Tested on two Chromecasts with Google TV 4K, Android 14, one of them through a restart. **Not tested yet:** the undo script
on a real device, a brand-new Chromecast, and the "No internet" message. Reports are welcome.

The rest of this page is about the Fire TV Stick.

# Fire TV Stick

One script over ADB. It installs no streaming apps: which apps a person wants is up to them
(see "One person's setup" below).

## What it does

**Simple to use**
- [FireFrame](https://github.com/dyascj/FireFrame) replaces Amazon's home screen: one row of big tiles,
  large clock and date, optional weather and your own wallpaper, no ads or autoplaying trailers.
  The Home button keeps bringing it back. Amazon's launcher is not removed.
- Optional larger system text (`FONT_SCALE`). The default is normal size, because at 1.3 some apps (Helix TV)
  cut off their titles.
- A **Wi-Fi tile** (built here, `wifi-tile/`) that opens the Wi-Fi settings in one press, for the most
  common "it doesn't work" call.
- Amazon's featured-content autoplay off, no pop-up notifications over the show, no FireFrame
  "update available" messages, faster menu animations.
- Optional: high-contrast text, a friendlier device name (`config/stick.conf`).

**Private**
- Device usage data, app usage data and interest-based ads off; a fresh advertising ID. Amazon can turn some
  of this back on (see Known limits).
- Location off, Alexa wake word off.
- About 30 Amazon ad, tracking (including ACR screen fingerprinting), telemetry and demo packages
  disabled (`config/packages.txt`). Packages Amazon won't let you disable get no background running and
  no background data (`config/protected.txt`). Settings, remote pairing, input switching and the
  Appstore are never touched (`config/never-disable.txt`). The Fire OS updater is one of the restricted
  packages, so check for updates by hand now and then.
- Optional: Amazon's Kids, Luna, miniTV, Music, Photos, Game Center and Smart Home apps off
  (`REMOVE_AMAZON_APPS`, names in `config/optional-apps.txt`).

## Use

1. On the stick: Settings > My Fire TV > About, press OK 7 times on the stick's name. Then Developer
   Options > **ADB debugging ON**. Note the IP under About > Network.
2. Edit `config/stick.conf` if you like (clock, text size, dock and icon style, weather city, wallpaper).
   `scripts/app-usage.sh <stick-ip>` shows which apps were really used in the past year.
3. `scripts/setup-stick.sh <stick-ip> --dry-run`, then without `--dry-run`. On the TV, tick
   **Always allow from this computer**.
4. Finish at the TV: [SETUP.md](SETUP.md). Everything the script can do remotely, it does; SETUP.md is
   only what needs a person with the remote, plus optional extras.
5. `scripts/check-restart.sh <stick-ip>` restarts the stick and checks that the home screen comes back.

Not on the same network as the stick? [REMOTE.md](REMOTE.md) does it through a phone, with no router changes.

Needs `adb` and, for the Wi-Fi tile, a JDK and the Android build tools (see `wifi-tile/scripts/build.sh`).

**Tested on** the Fire TV Stick 4K Max 2nd gen (AFTKRT), Fire OS 8.1.8.6, including reboots. Other
Fire OS 7/8 sticks should work; packages missing on a model are skipped. Fire OS 6 is untested.

## Undo

- `scripts/restore-stick.sh <stick-ip>` re-enables every package it disabled and puts back the settings saved
  before the first run (`state/<ip>/backup-*/`, not committed). That includes the privacy settings.
- Uninstall `com.fireframe.home` to go back to Amazon's home screen.

## Known limits

- **The remote can't be simplified without root.** The app buttons (Prime Video, Netflix, Disney+...),
  Live/Guide, Recents and Settings are handled inside Amazon's system before any app sees them.
  Amazon's one switch that disables the app buttons (`com.amazon.tv.oobe.RESTRICT_REMOTE_BUTTONS`, used
  during first setup) also disables the Home button, so it is not usable. SETUP.md has the physical
  workarounds.

- FireFrame's dock order, folders and hidden apps can only be set with the remote (SETUP.md).
- Amazon turns app usage collection (`pact_usage_collection_enabled`) and the Alexa wake word
  (`alexa_wake_word_disabled`) back on, after a reboot and sometimes without one. Re-running the script only
  helps for a while. ADB can't open the Privacy screen, so check its three switches on the TV (SETUP.md).
- Amazon's core metrics and messaging services keep running: some can't be disabled, and disabling others can
  stop the stick from starting. Streaming apps also collect their own data.
- A Fire OS update may re-enable a few packages. Re-run the script after updates.
- "Unable to Detect Your Remote" right after a reboot is the remote waking up; OK dismisses it.

## One person's setup

Keep `main` generic. For a specific person, make a branch and add a `profile/` folder:
- `profile/profile.conf` overrides `config/stick.conf` (their city, their wallpaper).
- `profile/apps.sh` installs their apps; it runs inside setup-stick.sh with `IP`, `ROOT`, `CACHE` and
  the helpers `run`, `tv`, `has`, `fetch` available.
- `profile/SETUP.md` lists their hand steps (dock order, folders, sign-ins).

Merge `main` into the branch to pick up improvements. A branch with personal details belongs in a private copy of the repo (GitHub visibility is per repository, not per branch).
