# Senior TV: guide for Claude

The person talking to you probably wants to set up a TV for a parent or grandparent. They may not be
technical. You run the scripts; they hold the remote. Explain each step in plain words, one at a time.

## 1. Find out (ask only what you need)

- Which device: **Chromecast with Google TV** or **Amazon Fire TV Stick**? (Google TV: Settings > System >
  About. Fire TV: Settings > My Fire TV > About.) Other boxes are untested: say so and stop unless they want to experiment.
- Which apps does the person watch, in what order? Suggest 6 or fewer.
- Anything about their eyesight, hearing or hands that should change the defaults (text size, contrast, captions)?
- Is this computer on the same network as the TV? If not, a Fire TV can still be reached through a phone that is: `REMOTE.md`.

Write the answers in `profile/profile.conf` (create it; it overrides `config/*.conf`). Never put names, addresses,
IPs or passwords in files that go to a public repo.

## 2. Connect (needs `adb`: `brew install android-platform-tools`, or Google's Platform Tools)

**Chromecast**
1. Settings > System > About > press OK 7 times on "Android TV OS build".
2. Settings > System > Developer options > Wireless debugging > ON > Pair device with pairing code.
3. `adb pair <ip:port on that screen> <code>`. The code expires when the screen closes.
4. The *connection* port is different: it is on the main Wireless debugging screen. `adb connect <ip:port>`.
   It changes at every restart, and the switch may turn itself off.

**Fire TV**: Settings > My Fire TV > About > press OK 7 times on the stick's name, then Developer Options >
ADB debugging ON. Port is always 5555. They must tick "Always allow from this computer" on the TV.

## 3. Run

- Fire TV: before asking which apps to keep, run `scripts/app-usage.sh <ip>` and show them the result. Others in the home
  may use an app they don't. Ask before filling `REMOVE_AMAZON_APPS`: some people use Photos or Music.
- Chromecast needs `home-app/build/seniorhome.apk`: download `seniorhome.apk` from this repo's GitHub
  Releases into that folder, or build it with `home-app/scripts/build.sh` (JDK 17+ and Android build-tools).
- Dry run first, tell the person what will change, get their OK, then run for real:
  `scripts/setup-chromecast.sh <ip:port> --dry-run` or `scripts/setup-stick.sh <ip> --dry-run`.
- Undo: `scripts/restore-chromecast.sh` / `scripts/restore-stick.sh`.

## 4. Check, then hand over

- Take a screenshot (`adb -s <dev> exec-out screencap -p > tmp/home.png`) and look at it.
- Have them press Home with the real remote, open each app, and unplug the TV device for 10 seconds:
  the home screen must come back by itself.
- They sign in to the apps themselves. Never ask for or type their passwords.
- Fire TV: `scripts/check-restart.sh <ip>` does the restart test. Then finish `SETUP.md`: the on-screen privacy check is
  required, because Amazon turns settings back on by itself.

## Rules

- Only disable packages, never uninstall system ones. `config/never-disable.txt` is off limits.
- Check what is on screen (`dumpsys window | grep mCurrentFocus`) before pressing keys or opening apps: someone may be watching.
- Never tell them to turn off Play Protect. If it blocks an install, explain it and let them decide on the TV.
- Never forward ADB's port on a router. For help from far away, use a VPN or `REMOTE.md`.
- On weak Wi-Fi plain `adb install` can hang forever. Use `install_apk` and `tv` from `scripts/lib-adb.sh`.

## How the pieces fit

- `home-app/`: the Chromecast home screen (plain Java, no Gradle, no internet permission). Options are listed at the top of
  `HomeActivity.java`; `ConfigProvider` receives them over ADB. Play Store and Settings are hidden until **Up is pressed 5 times**.
- Google TV: the Home button only opens our app once `launcherx` *and* `setupwraith` are disabled. The script checks and rolls back.
- Fire TV keeps using FireFrame: Amazon's launcher cannot be disabled, and FireFrame handles the Home button.
- One person's choices live in `profile/` on their own private branch, never on `main`.
