# VALORANT Live Esports Tracker

Keep track of live, upcoming, and finished VALORANT tournament matches from **VLR.gg** without keeping tabs open. This project includes:
- **A Browser Extension** (Google Chrome, Microsoft Edge, Brave, etc.) that shows live match scores right on your browser toolbar icon.
- **An Android App** that lets you pin a small, draggable live score bubble on top of other apps on your phone.

---

## 1. Browser Extension (Windows, Mac, Linux)

### What It Does
- **Toolbar Live Score:** Pin any match to see the live score directly on the extension icon in your browser bar (red badge = live, cyan = upcoming, grey = finished).
- **Map-by-Map Breakdown:** Click any match card to expand and view each map's round score and duration.
- **Instant Notifications:** Get desktop alerts when a pinned match goes live, updates its score, or finishes.
- **Search & Quick Tabs:** Search by team or tournament name, and switch between **All**, **Live**, **Upcoming**, **Completed**, and **Tracked**.
- **Works Out of the Box:** No accounts, logins, or extra setup needed.

### How to Install (No Coding Tools Needed)
1. **Download the files:**
   - **Fastest way:** Download **`valorant-live-tracker-extension.zip`** from the [Releases](https://github.com/Fahim98/valorant-live-tracker/releases/latest) page and extract it.
   - **Or from the repo:** Scroll to the top of this GitHub page, click the green **`<> Code`** button, choose **Download ZIP**, right-click the downloaded file, and choose **Extract All...** (or unzip it).
2. **Open your browser's Extensions page:**
   - **Chrome:** Type `chrome://extensions` in the address bar and press **Enter**.
   - **Edge:** Type `edge://extensions` in the address bar and press **Enter**.
   - **Brave:** Type `brave://extensions` in the address bar and press **Enter**.
3. **Turn on Developer Mode:**
   - Look for the **Developer mode** toggle switch (usually in the top-right corner of Chrome, or bottom-left in Edge) and turn it **ON**.
4. **Load the extension folder:**
   - Click the **Load unpacked** button (top-left).
   - If you downloaded from **Releases**, select the extracted `valorant-live-tracker-extension` folder.
   - If you downloaded the full repository ZIP, open the unzipped `valorant-live-tracker` folder and select the **`extension`** folder inside it (make sure you select `extension`, not the outer folder).
5. **Pin it to your toolbar:**
   - Click the **puzzle piece icon** at the top-right of your browser, find **VALORANT Live Esports Tracker**, and click the **Pin** icon so it stays visible.

### How to Use It
- Click the extension icon anytime to browse matches.
- Click a match card to see map-by-map scores, click the **Pin** icon on a card to track it on your toolbar badge, or click the external-link icon to open the match on VLR.gg.

---

## 2. Android App

### What It Does
- **Browse All Matches:** Filter between **All**, **Live**, **Upcoming**, and **Completed** matches, or search by team/tournament.
- **Match & Player Stats:** Tap any match card to load map scores and overall player stats (Rating, ACS, KDA, and Agent icons).
- **Floating Score Bubble:** Tap **Pin Live** on any live or upcoming match to float a draggable scoreboard over your other apps. It refreshes automatically every 30 seconds until the match ends.
- **Easy Dismissal:** Drag the bubble anywhere on your screen, or tap **`×`** on the bubble, **Unpin** inside the app, or **Unpin** in the notification shade to close it.

### How to Install on Your Phone (Easy Way)

#### Step 1: Get the APK file onto your phone
- **Option A — Download directly on your phone (Recommended):**
  Open the [Releases](https://github.com/Fahim98/valorant-live-tracker/releases/latest) page on GitHub from your phone's browser and download **`app-release.apk`**.
  *(Note: If you have `v1.1.2` or earlier installed, uninstall the old app first before installing `v1.2.0`+ because the release signing key was updated.)*
- **Option B — Copy from a computer:**
  If you built the APK on a PC (`app-debug.apk` or `app-release.apk`), plug your phone into your PC with a USB cable (choose **File Transfer** on your phone) and copy the `.apk` file into your phone's **Downloads** folder.

#### Step 2: Install the APK
1. Open the **Files** (or **My Files**) app on your Android phone and go to **Downloads**.
2. Tap the `.apk` file.
3. If Android asks *"For your security, your phone currently isn't allowed to install unknown apps from this source"*:
   - Tap **Settings** on that popup.
   - Turn **ON** **"Allow from this source"** (or **"Allow app installs"**).
   - Press the Back button and tap **Install**.
4. If Google Play Protect shows a scan prompt, tap **More details → Install anyway** (since the app is sideloaded outside the Play Store).

#### Step 3: Turn on the Floating Bubble Permission (First Time Only)
Android requires permission before an app can float over other apps:
1. Open **Valorant Tracker** and tap **Pin Live** on any match.
2. Follow the on-screen **Setup Guide** (or system settings prompt) to turn on **"Allow display over other apps"**.
3. **If the switch is greyed out / locked (Android 13, 14, 15, or 16):**
   Android locks this switch by default for apps installed outside the Play Store. To unlock it once:
   1. Open **Settings → Apps → Valorant Tracker** (or tap **Open App Info** inside the app's setup guide).
   2. Tap the **three-dot menu (`⋮`)** in the **top-right corner** of the screen.
   3. Tap **"Allow restricted settings"** and confirm with your fingerprint/PIN.
   4. Return to **Valorant Tracker**, tap **Pin Live** again, and turn on **"Allow display over other apps"**.

Once enabled, tapping **Pin Live** will immediately pop up your draggable score bubble!

---

## 3. For Developers: Building the Android App from Source

<details>
<summary>Expand developer build & release signing instructions</summary>

### Prerequisites
- **JDK 17**
- **Android SDK** (configured via `ANDROID_HOME` or `android/local.properties`)

### Build a Debug APK
Open a terminal inside the `android/` directory and run:

```powershell
.\gradlew.bat assembleDebug
```

Output path: `android/app/build/outputs/apk/debug/app-debug.apk`

### Run Unit Tests
```powershell
.\gradlew.bat testDebugUnitTest
```

### Build a Signed Release APK (R8 Enabled)
Provide your own keystore credentials via `android/keystore.properties` (git-ignored):
```properties
storeFile=path/to/your-release.keystore
storePassword=your_store_password
keyAlias=your_key_alias
keyPassword=your_key_password
```
Or via environment variables (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), then run:

```powershell
.\gradlew.bat assembleRelease
```

### Verify Extension Parser Tests
From the repository root (requires Node.js):
```powershell
node extension/verify_parser.js
```

</details>

---

## Disclaimer & Attribution

- **Unofficial Tool:** This is a community open-source project and is not affiliated with, authorized, maintained, sponsored, or endorsed by VLR.gg, Riot Games, or any of their partners.
- **Data Attribution:** All esports match results, schedules, and team assets belong to their respective owners and are fetched directly from VLR.gg.
- **Trademarks:** VALORANT and all related titles, logos, and characters are trademarks of Riot Games.
- **License:** Distributed under the MIT License. See [LICENSE](LICENSE) for details.
