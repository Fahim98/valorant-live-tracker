# VALORANT Live Esports Tracker 🎮

A sleek, premium, dark-themed Manifest V3 Chrome Extension to track live VALORANT tournament matches and scores directly inside your browser. 

---

## Key Features 🚀

- **Real-Time Score Toolbar Badge:** Pin a match to display its live map score (e.g. `1-0`, `2-1`) on the extension toolbar icon. The badge turns red when the match is live and grey when completed.
- **Windows-Compatible Flags:** Replaced native emojis with flag images from **FlagCDN** so country flag indicators render properly on all operating systems, including Windows.
- **Dynamic Team Logos:** Match cards automatically scrape and inject official team logos from the details page when expanded, cached in memory to ensure fast subsequent loads.
- **Map-by-Map Details:** Expand any match card to see map names, durations, and map-by-map round scores (e.g. Pearl 13:6, Ascent 14:12).
- **Desktop Notifications:** Receive push notifications immediately when the overall match status changes or when map scores update.
- **Advanced Search & Filtering:** Filter matches instantly by team name or tournament, with quick-toggle tabs for *All*, *Live*, *Upcoming*, and *Tracked*.
- **No Proxy Server Needed:** Runs entirely in the browser utilizing Manifest V3 host permissions and declarative rules to request VLR.gg data directly without CORS blocks.

---

## Visual HUD Preview 🎨

The extension is styled to match the official modern Valorant gaming HUD, utilizing midnight navy backdrops and bright coral red accents.

---

## Installation Guide 🛠️

Follow these simple steps to load the extension locally:

1. **Download/Clone the Repo:**
   ```bash
   git clone https://github.com/Fahim98/valorant-live-tracker.git
   ```
2. **Open Extensions Page:**
   Open Google Chrome and navigate to `chrome://extensions/` in the URL bar.
3. **Enable Developer Mode:**
   Toggle the **Developer mode** switch in the top-right corner.
4. **Load the Extension:**
   - Click the **Load unpacked** button in the top-left corner.
   - Select the `valorant-live-tracker` folder.
5. **Pin to Toolbar:**
   Click the extension puzzle piece icon in the Chrome toolbar and pin **VALORANT Live Esports Tracker**.

---

## Disclaimer & Attribution ⚠️

- **Unofficial Tool:** This is a community open-source project and is **not** affiliated with, authorized, maintained, sponsored, or endorsed by **VLR.gg**, **Riot Games**, or any of their partners.
- **Data Attribution:** All esports match results, schedules, and team assets belong to their respective owners and are fetched directly from [VLR.gg](https://www.vlr.gg/).
- **Trademarks:** VALORANT and all related titles, logos, and characters are trademarks of Riot Games.
- **License:** Distributed under the MIT License. See [LICENSE](LICENSE) for more details.
