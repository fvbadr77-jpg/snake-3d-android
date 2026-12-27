# Snake

A colorful, perspective-rendered Snake game for Android. Built with Java and OpenGL ES 2.0.

## Play

Tap **Play game**, then swipe on the board or use the arrow buttons. Collect apples to grow and earn points. Avoid the walls and the snake's body. Pause, resume, or restart at any time.

The opening animation shows the snake collecting an apple. Tap **Skip intro** to go straight to the game. You can replay it from the console.

At score 10, the Snake boss offers a choice. Apologize to continue normally, or choose the other response to enter faster boss mode. A moving boss patrols the edge of the board. This also works in the handset games.

## Player and console

**Profile** saves a player name and username on the device. The username accepts 3–20 letters, numbers, or underscores. No account or network connection is required.

**Console** displays recent session events. Turn on **Debug logging** for movement and tick details. The log is held in memory and does not include profile names.

## Handset images and footage

The playable handset displays use photographs with locally rendered Snake games.

- Classic Nokia 3310 photograph by J-P Kärnä, edited by Ausis, [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/). [Source](https://commons.wikimedia.org/wiki/File:Nokia_3310.png). The image is displayed with a game overlay.
- Nokia 3310 (2017) photograph by bijutoha, [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). [Source](https://commons.wikimedia.org/wiki/File:Nokia_3310_2017.png). Resized and displayed with a game overlay.

The classic photograph and its adapted display are available under CC BY-SA 3.0. Nokia is a trademark of its owner. This project is an independent game.

Real handset footage is available from [Handheld Gameplayer](https://www.youtube.com/watch?v=WIQxLnCLzHM) and [The Verge](https://www.youtube.com/watch?v=7hEZYA0FVso).


## Build

Open this folder in Android Studio and run the `app` configuration on an Android device or emulator with OpenGL ES 2.0 support. The minimum Android version is 7.0 (API 24).

From a terminal with the Android SDK and a compatible JDK installed

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows, use `gradlew.bat`. The debug APK is generated under `app/build/outputs/apk/debug/`.
