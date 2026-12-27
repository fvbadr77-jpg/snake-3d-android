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

## Snake Ai

Open **Snake Ai** on the main screen to redeem a code, inspect plans, or enable the AI on the 3D board. Manual steering turns it off. The local planners use shortest paths, tail and space checks, and a cycle-aware strategy for ULTRA. They are game-search agents, with no online model service. Their strength depends on the board position and boss hazards.

- Snake Pro gives the shortest-path planner.
- Snake Premium adds checks for trapped positions.
- Snake ULTRA adds cycle-aware play and 79 Snake coins per UTC day. Missed days are credited the next time the app opens.

Codes unlock the corresponding tier on this device. Entering a higher tier includes the lower tiers. The codes are in the source and APK, so anyone can discover and reuse them. They are unsuitable for private, single-use sales codes. Code access and coins are stored in app preferences and can be lost if app data is cleared. The codes can be entered again. The device clock controls coin accrual.

### Google Play purchases

The app supports non-consumable Google Play one-time products and verifies purchase tokens with the included server. Google Play handles the payment method and checkout. The app does not collect card numbers. The default GitHub debug APK has no verification URL and therefore cannot charge money.

To enable live checkout

1. Set up the app in Play Console and publish a signed build to an appropriate Play testing or production track. Create and activate one-time buy products with IDs `snake_ai_pro`, `snake_ai_premium`, and `snake_ai_ultra`. Set prices and regions in Play Console. The requested amounts are 20, 90, and 129, but SAR and USD are different currencies. Choose the base currency and regional prices there.
2. Enable the Google Play Developer API and give a service account permission to view orders and manage purchases for this app in Play Console. Configure Application Default Credentials on the server. Keep credentials out of the repository and the APK.
3. Install `billing-server/requirements.txt` on a server. Run `gunicorn --bind 127.0.0.1:8000 verify:application` from `billing-server` behind an HTTPS reverse proxy. Apply rate limiting and avoid logging request bodies or purchase tokens. The endpoint is `/verify`. It checks the purchase with Google and acknowledges valid purchases. For license-test purchases only, set `SNAKE_ALLOW_TEST_PURCHASES=1` on a test server.
4. Build the app with `./gradlew :app:assembleRelease -PsnakeVerificationUrl=https://YOUR_HOST/verify` and sign it for Play. For Windows use `gradlew.bat`. Configure signing privately. Test purchases and restoration using Play license testers before production.

Purchased plans are restored by Google Play and verified on reconnect. An already verified tier remains available offline until the next successful ownership sync. For a commercial rollout, add account-bound server entitlements and server-side coin accounting if you need cross-device balances or stronger protection against clock changes and modified APKs.

References [Play Billing integration](https://developer.android.com/google/play/billing/integrate) and [one-time purchase verification](https://developer.android.com/google/play/billing/lifecycle/one-time).
