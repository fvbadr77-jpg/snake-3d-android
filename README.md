# Snake

A colorful, perspective-rendered Snake game for Android. Built with Java and OpenGL ES 2.0.

## Play

Tap **Play game**, then swipe on the board or use the arrow buttons. Collect apples to grow and earn points. Avoid the walls and the snake's body. Pause, resume, or restart at any time.

The opening animation shows the snake collecting an apple. Tap **Skip intro** to go straight to the game. You can replay it from the console.

At score 10, the Snake boss offers a choice. Apologize to continue normally, or choose the other response to enter faster boss mode. A moving boss patrols the edge of the board. This also works in the handset games.

## Player and console

**Profile** saves a player name and username on the device. The username accepts 3–20 letters, numbers, or underscores. No account or network connection is required.

**Console** displays recent session events. Turn on **Debug logging** for movement and tick details. The log is held in memory and does not include profile names.

## Login and terminal

Open **Login / Terminal** from the main screen. Create a local account with a username and a password of at least 8 characters, then sign in. Accounts and sign-in state are stored on this device. Passwords are salted and hashed. Clearing app data removes local accounts.

To open the owner terminal, sign in with username `owner` and code `TERMINAL222HR`. Type `help` to see the available game commands. The terminal provides game status, scores, memory information, logs, debug logging, and update checks. It does not execute operating-system commands.

The owner code is public in the source and can be recovered from the APK. It only unlocks local game features and must not be used to protect online accounts or sensitive data. Server-backed authentication would require a separate deployed service.

## Debug release updates

Snake checks public GitHub releases for a newer published debug APK when the app opens, at most once every six hours. The alert opens the matching GitHub release page only if you choose **View download**. Choose **Later** to dismiss it for 24 hours. You can also use **Console → Check for Snake updates** to check immediately. Snake never installs updates automatically or deletes files to make room. Internet access is needed to check GitHub.

The on-device chat model needs approximately 550 MB of free storage to download. When a chat request needs to load the model, Snake waits for Android to report at least 1.5 GiB of available RAM and retries while the chat screen is open. You can cancel the wait. A device with 3 GB of total RAM may have less available at a given time. Android manages RAM and storage separately, and Snake does not close other apps or clear system files. Available RAM is an estimate, and some devices may never reach the threshold.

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

The app connects to Google Play Billing, loads localized prices from Play, launches Play checkout, acknowledges completed one-time purchases, and restores owned products. Pending purchases do not unlock access. The app never collects card numbers. A Play-installed build and active products are needed for checkout. A GitHub APK alone cannot charge a card.

Set up checkout

1. Create the app in [Play Console](https://play.google.com/console/) and upload a signed Android App Bundle to a testing or production track. Create and activate one-time buy products with IDs `snake_ai_pro`, `snake_ai_premium`, and `snake_ai_ultra`.
2. Set the prices and regions in Play Console. The requested amounts are 20, 90, and 129. SAR and USD are different currencies, so choose the base currency and regional prices there.
3. Install the build through the Play test track and use license testers to check checkout, pending purchases, and restoration. Play displays the actual price and handles payment methods.
4. For stronger verification, enable the Google Play Developer API and give a service account permission to view orders and manage purchases for this app. Configure Application Default Credentials on a server. Keep credentials out of the repository and APK.
5. Install `billing-server/requirements.txt` and run `gunicorn --bind 127.0.0.1:8000 verify:application` from `billing-server` behind an HTTPS reverse proxy. Rate-limit requests and avoid logging tokens. The endpoint is `/verify`. Set `SNAKE_ALLOW_TEST_PURCHASES=1` only on a test server.
6. Build the app with `./gradlew :app:bundleRelease -PsnakeVerificationUrl=https://YOUR_HOST/verify` and sign the bundle privately for Play. On Windows use `gradlew.bat`. Without a server URL, the app uses BillingClient purchase results and acknowledges locally. You can additionally set `-PsnakePlayLicenseKey=YOUR_PLAY_PUBLIC_KEY` for client-side receipt signature checks. Server verification is recommended for production.

Purchased plans are restored by Google Play. An already verified tier remains available offline until the next successful ownership sync. For commercial use, add account-bound server entitlements and server-side coin accounting for cross-device balances and stronger protection against modified APKs. The public unlock codes also allow free access.

References [Play Billing integration](https://developer.android.com/google/play/billing/integrate) and [purchase security](https://developer.android.com/google/play/billing/security).

## Talk to Snake Ai

After unlocking a plan, tap **Talk to Snake Ai** on the main screen. Type a message or use **Voice input** if the device has a speech service. **Read aloud** uses the device's text-to-speech service. Chat history is stored on the device and can be cleared in the chat screen.

Tap **Install on-device AI** in chat to download the Qwen2.5 0.5B Instruct Q4_K_M model. The download is 491 MB and needs about 550 MB of free storage. It is optional and verified with a pinned SHA-256 checksum. Once installed, the model generates replies on the phone without an API key or internet connection. Supported devices need at least 1.5 GB RAM and an included ABI. The small model can make mistakes and may be slow on older phones. Built-in Snake tips remain available before installation.

The model is [Qwen2.5-0.5B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF), under Apache 2.0. The inference library uses [llama.cpp](https://github.com/ggml-org/llama.cpp), under MIT. License files are included in the app's assets. The model weights are downloaded from the pinned upstream revision and are not included in the APK.

For optional hosted conversation, deploy the chat server and build with an HTTPS URL. Online chat is opt-in inside the app. Enabling it sends the next message and up to seven recent messages to the configured server and its AI provider.

1. Install `chat-server/requirements.txt` on a server. Set `OPENAI_API_KEY`, `SNAKE_CHAT_MODEL` to a model available to your API project, and `SNAKE_CHAT_RATE_SECRET` to a random server-only secret. API usage is billed separately.
2. Run `gunicorn --bind 127.0.0.1:8001 chat:application` from `chat-server` behind HTTPS. Set `SNAKE_CHAT_RATE_DB` to a writable persistent SQLite path. Configure the trusted proxy so `REMOTE_ADDR` is the actual client address. Apply additional proxy rate limits and spending limits for public deployments. The server limits requests per minute and globally per day.
3. Build with `-PsnakeChatUrl=https://YOUR_HOST/chat`. Never put API keys in the app. Test with a private deployment before publishing.

References [OpenAI API quickstart](https://developers.openai.com/api/docs/quickstart) and [API key guidance](https://developers.openai.com/api/docs/guides/api-keys).

## Native inference build

Prebuilt native libraries for arm64-v8a, armeabi-v7a, and x86_64 are included in `app/src/main/jniLibs`, so normal Android Studio builds do not need an NDK. To rebuild them, install Android NDK r27c, CMake, Ninja, and Git, then run the following on Windows.

```powershell
.\native-ai\build.ps1 -NdkPath C:\path\to\android-ndk-r27c -WorkDir C:\path\to\build-cache
```

The script checks out the pinned llama.cpp revision. The JNI wrapper lives in `native-ai/snake_llm.cpp`.
