<p align="center">
  <img src="docs/icon.svg" width="72" height="72" alt="">
</p>

<h1 align="center">Joy-Con 2 Driver for Android</h1>

I built this driver to make Joy-Con 2 controllers feel native on the AYN Thor. The goal is to pick them up, press a button and start playing, just like on a Nintendo Switch 2.

The driver runs in the background, so you can leave the app closed. Use both Joy-Cons as one gamepad in Android games and emulators, or switch to two players and hand one to a friend.

On Thor firmware 377, [set up button reconnect once](docs/player-guide.md#thor-setup) to use any button on each Joy-Con, even after a restart. If you skip this step, hold <kbd>SYNC</kbd> on each one.

<p align="center">
  <strong><a href="https://github.com/jeannen/joycon2-driver/releases/latest/download/joycon2-driver.apk">Download APK</a></strong>
  · <a href="#install">Obtainium</a>
  · <a href="docs/player-guide.md">Player guide</a>
</p>

<p align="center">
  <a href="docs/screenshots/one-player.png"><img width="382" src="docs/screenshots/one-player.png" alt="Player 1 using both Joy-Cons, with a battery level for each"></a>
  <a href="docs/screenshots/two-players.png"><img width="382" src="docs/screenshots/two-players.png" alt="Two players using one Joy-Con each, with the right Joy-Con assigned to Player 1"></a>
</p>

## What you can do

- **[Play alone or with a friend](docs/player-guide.md#one-or-two-players)**. Hold <kbd>C</kbd> for three seconds to switch between one and two players. Clip both Joy-Cons into the charging grip to play as one again.
- **[Aim and steer](docs/player-guide.md#motion-controls)**. Tilt the right Joy-Con to aim, or steer separately in supported two-player games.
- **[Adjust vibration](docs/player-guide.md#vibration)**. Use the strength Android sends or boost softer effects.
- **[Use a Joy-Con as a mouse](docs/player-guide.md#mouse)**. Slide it across a table with <kbd>SL</kbd> and <kbd>SR</kbd> facing down. Lift it to play again.
- **[Test both controllers](docs/player-guide.md#check-the-batteries)**. Check each battery, press buttons, move the sticks and test each gyro.

## Install

This unofficial driver was tested on the AYN Thor with Android 13. Buttons and sticks work without administrator access. Other Android devices are unverified.

For updates through [Obtainium](https://github.com/ImranR98/Obtainium), tap **Add** and paste this address. Select **Add**, then **Install**.

```text
https://github.com/jeannen/joycon2-driver
```

### Connect your Joy-Cons

1. Turn on Bluetooth. Open **Joy-Con 2 Driver**, choose **Connect Joy-Cons** and allow **Nearby devices**.
2. Hold the round [SYNC button](docs/player-guide.md#connect-your-joy-cons) between <kbd>SL</kbd> and <kbd>SR</kbd> on each Joy-Con. Release it when the lights flash. Keep the sticks centered until both connect.
3. Choose **Keep Joy-Cons connected** and follow the instructions on your Thor. Select **Done**, then open your game.

Some emulators ask you to [assign controllers](docs/player-guide.md#start-a-game) before you play.

### Optional setup for Thor firmware 377

To [reconnect with any button and use motion controls](docs/player-guide.md#thor-setup), you’ll need administrator access during setup. This installs a task that runs each time the Thor starts. [Remove it before uninstalling the driver](docs/player-guide.md#remove-setup).

---

[Report a problem](https://github.com/jeannen/joycon2-driver/issues) · [Releases](https://github.com/jeannen/joycon2-driver/releases) · [Build instructions](docs/README.md#build)
