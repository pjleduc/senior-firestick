# Set up a Fire TV you can't reach directly

For when you are at the TV with only a phone, and your computer is at home. The phone carries the
connection. Nothing changes on the router, and nothing is opened to the internet.

```
computer 127.0.0.1:8040  <-- SSH from the phone --  phone  -- Wi-Fi -->  Fire TV :5555
```

Tested with an iPhone, Termius and a Mac. Not tested with a Chromecast, whose port changes at every restart.

## Before

- The computer accepts SSH logins (Mac: System Settings > General > Sharing > Remote Login) and has `adb`.
- The phone can reach the computer from outside, through your home VPN. Don't open SSH on the router.
- The phone is on the **same Wi-Fi as the Fire TV**.
- On the Fire TV: ADB debugging ON, and its IP from Settings > My Fire TV > About > Network.

## Connect

1. Turn on the home VPN on the phone and check that Termius can log in to the computer.
2. In Termius: Port Forwarding > new rule.
   - Type: **Remote**. Local is the wrong direction and will not work.
   - Host: your computer. Remote port: `8040`. Bind address: `127.0.0.1`.
   - Destination: the Fire TV's IP, port `5555`.
3. Start the rule and **keep Termius open on screen**. iOS cuts it off about 30 seconds after you leave the app.
   After changing the rule, stop and start it.
4. On the computer: `adb connect 127.0.0.1:8040`, then tick "Always allow" on the TV.
5. Use `127.0.0.1:8040` wherever a script asks for the stick's IP.

If other devices are connected to `adb`, always name this one: `adb -s 127.0.0.1:8040 ...`.

Backups and the undo list are saved in `state/127_0_0_1_8040/`. **Rename that folder when you finish.** The next
stick reached this way would use the same name and mix up both undo lists. To undo later, rename it back first.

## Close it afterwards

1. Turn ADB debugging off on the TV, or `adb -s 127.0.0.1:8040 shell settings put global adb_enabled 0`.
   After this only someone at the TV can turn it back on.
2. Stop and delete the rule in Termius.
3. On the computer, `lsof -nP -iTCP:8040` should print nothing.
