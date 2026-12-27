# Snake

A colorful, perspective-rendered Snake game for Android. Built with Java and OpenGL ES 2.0.

## Play

Tap **Play game**, then swipe on the board or use the arrow buttons. Collect apples to grow and earn points. Avoid the walls and the snake's body. Pause, resume, or restart at any time.

The opening animation shows the snake collecting an apple. Tap **Skip intro** to go straight to the game. You can replay it from the console.

## Player and console

**Profile** saves a player name and username on the device. The username accepts 3–20 letters, numbers, or underscores. No account or network connection is required.

**Console** displays recent session events. Turn on **Debug logging** for movement and tick details. The log is held in memory and does not include profile names.


## Build

Open this folder in Android Studio and run the `app` configuration on an Android device or emulator with OpenGL ES 2.0 support. The minimum Android version is 7.0 (API 24).

From a terminal with the Android SDK and a compatible JDK installed

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows, use `gradlew.bat`. The debug APK is generated under `app/build/outputs/apk/debug/`.
