# VALORANT Live Esports Tracker

A combined repository containing a Chrome Extension and a native Android application designed to track live VALORANT tournament matches, scores, and statistics.

---

## 1. VALORANT Chrome Extension

A sleek, premium, dark-themed Manifest V3 Chrome Extension to track live VALORANT tournament matches and scores directly inside your browser.

### Key Features
- **Real-Time Score Toolbar Badge:** Pin a match to display its live map score on the extension toolbar icon. The badge turns red when the match is live and grey when completed.
- **Windows-Compatible Flags:** Replaced native emojis with flag images from FlagCDN so country flag indicators render properly on all operating systems, including Windows.
- **Dynamic Team Logos:** Match cards automatically scrape and inject official team logos from the details page when expanded, cached in memory to ensure fast subsequent loads.
- **Map-by-Map Details:** Expand any match card to see map names, durations, and map-by-map round scores (e.g. Pearl 13:6, Ascent 14:12).
- **Desktop Notifications:** Receive push notifications immediately when the overall match status changes or when map scores update.
- **Advanced Search & Filtering:** Filter matches instantly by team name or tournament, with quick-toggle tabs for All, Live, Upcoming, and Tracked.
- **No Proxy Server Needed:** Runs entirely in the browser utilizing Manifest V3 host permissions and declarative rules to request VLR.gg data directly without CORS blocks.

### Extension Installation Guide
1. **Download or Clone the Repository:**
   ```bash
   git clone https://github.com/Fahim98/valorant-live-tracker.git
   ```
2. **Open Extensions Page:**
   Open Google Chrome and navigate to `chrome://extensions/` in the URL bar.
3. **Enable Developer Mode:**
   Toggle the "Developer mode" switch in the top-right corner.
4. **Load the Extension:**
   - Click the "Load unpacked" button in the top-left corner.
   - Select the `extension` folder in the cloned repository.
5. **Pin to Toolbar:**
   Click the extension puzzle piece icon in the Chrome toolbar and pin VALORANT Live Esports Tracker.

---

## 2. VALORANT Live Score Android App

A native Android application written in Kotlin that lists matches from VLR.gg and allows users to pin a draggable, live-updating score bubble on their home screen (similar to Google's live sports pins) using a foreground WindowManager overlay.

### Key Features
- **Valorant Dark Theme:** Customized dark UI backdrops with red accent styling.
- **Tab Filters:** Instantly view All, Live, Upcoming, or Completed matches.
- **Lazy Scraper:** Fetches data only when matches are clicked to expand. Scrapes map results and player stats tables (Rating, ACS, KDA, and Agent icons) from VLR.gg.
- **Flag & Logo Integration:** Features dynamic logo rendering using the Coil Compose image loading library.
- **Draggable Live Pin:** Spawns a floating scoreboard widget over other apps. Updates scores in the background every 30 seconds.
- **Dynamic Clamping:** Automatically clamps the bubble within the screen boundaries across all resolutions (including high-resolution screens like the OnePlus 12R) to prevent dragging it off-screen.
- **Fluid Animations:** Custom scale animations with overshoot spring on entrance and shrink exit transitions on dismissal.
- **Cypher Spycam Icon:** Custom designed adaptive launcher icon based on Cypher's signature spycam.

### Android Installation Guide
To install and run the Android app on your phone, follow these steps:

1. **Enable Unknown Sources:**
   - Open your Android device Settings.
   - Go to Apps or Security (depending on your OS version).
   - Select "Special app access" or search for "Install unknown apps".
   - Select the app you will use to open the file (such as your File Manager or Browser) and enable "Allow from this source".
2. **Build or Download the APK:**
   - If building from source, set up JDK 17, open a terminal in the `android/` directory and compile:
     ```powershell
     $env:JAVA_HOME = "D:\valorant-android-tracker\jdk\jdk-17.0.19+10"
     .\gradlew.bat assembleDebug
     ```
   - The generated file is located at: `android/app/build/outputs/apk/debug/app-debug.apk`
3. **Transfer the APK:**
   - Connect your Android device to your computer via USB.
   - Copy the `app-debug.apk` file to your device's internal storage (e.g., the Downloads folder).
4. **Install the App:**
   - On your phone, open your File Manager application.
   - Navigate to the folder where you copied the APK.
   - Tap the `app-debug.apk` file and tap "Install".
5. **Grant Draw Over Other Apps Permission:**
   - Launch the VALORANT Tracker app.
   - Tap "Pin Live" on any live or upcoming match card.
   - You will be redirected to the system settings page for "Display over other apps" (or "Draw over other apps").
   - Find "Valorant Tracker" in the list and toggle "Allow display over other apps" to ON.
   - Return to the app and click "Pin Live" again to spawn the draggable score bubble on your screen.

---

## Disclaimer & Attribution

- **Unofficial Tool:** This is a community open-source project and is not affiliated with, authorized, maintained, sponsored, or endorsed by VLR.gg, Riot Games, or any of their partners.
- **Data Attribution:** All esports match results, schedules, and team assets belong to their respective owners and are fetched directly from VLR.gg.
- **Trademarks:** VALORANT and all related titles, logos, and characters are trademarks of Riot Games.
- **License:** Distributed under the MIT License. See LICENSE for details.
