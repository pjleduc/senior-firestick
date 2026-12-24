# At the TV

`setup-stick.sh` does everything that can be done remotely. This is what needs a person with the remote.

## Needed (about 10 minutes)

1. **Install the apps the person uses** from Amazon's Appstore, and sign in to each with them.
2. **Arrange the dock** (press Home). Most used app first, Wi-Fi last, 6 tiles or fewer
   (`DOCK_SIZE=compact` fits 7, but long names get cut off).
   - Add an app: grid icon (top right) > select the app > Menu > Add to Home.
   - Move a tile: select it > Menu > Left/Right > OK.
   - Remove a tile: select it > Menu > Up to "Remove from Home" > OK.
3. **Group the extras** in a folder so the dock stays short: select an app > Menu > Create folder, open the
   folder and press **+** to add more, then Menu > Rename (e.g. "More").
4. **Hide apps they shouldn't land in** (Downloader, test apps): grid icon > select > Menu > Hide app.
5. **Restart the stick** (Settings > My Fire TV > Restart) and press Home with the real remote: FireFrame
   should come back. Long-press Home opens FireFrame's quick menu. (`scripts/check-restart.sh` does the
   restart and the checks from the computer; still press Home with the real remote.)
6. **Open each app and look for cut-off text.** If a title doesn't fit, set `FONT_SCALE=1.0` and run the
   script again.
7. **Check privacy on screen, after the restart**: Settings > Preferences > Privacy Settings. Device Usage
   Data, Collect App Usage Data and Interest-based Ads must all read OFF. The script can't confirm this:
   Amazon turns some of it back on by itself.
8. **Turn ADB debugging OFF** if nobody will manage the stick remotely.

## Additional features (recommended)

- **Purchase PIN.** Settings > Preferences > Parental Controls: ON, set a PIN, and PIN-protect purchases.
  One wrong press in Prime Video can rent or buy a movie.
- **One Amazon profile only.** With two or more, the stick asks "Who's watching?" every time it wakes.
- **Captions** for someone hard of hearing: Settings > Accessibility > Captions.
- **Use the TV's own remote.** HDMI-CEC is on by default: the TV remote's arrows, OK and Back drive the
  stick, so a person who knows their TV remote may not need the Fire TV one at all. Check that the TV's
  CEC option (Anynet+, Bravia Sync, SimpLink...) is on.
- **Tame the Fire TV remote.** Its app buttons, Live/Guide, Recents and Settings buttons can't be turned
  off without root (see README). Cover the ones they don't need (tape, or a remote cover), or install the
  app behind each app button so a stray press opens something they use.
- **Check for Fire OS updates** now and then (Settings > My Fire TV > About > Check for Updates): the
  script restricts the automatic updater. Run the script again after an update.
