# Reel Blocker

- **Instagram:** Reels are blocked (the app presses Back whenever the Reels player opens). Stories, DMs and the home feed still work.
- **YouTube:** shows a live "Shorts today: N" counter in the top-right corner and counts every Short you swipe to. The count resets each day.

## Get the APK (no coding needed, free)
1. Sign in at github.com and create a new **empty** repository (the "+" at top right → New repository).
2. On the new repo page click **"uploading an existing file"**, then drag in **all** the files and folders from this zip, including the `.github` folder. Click **Commit**.
   - If your browser hides `.github`: open Actions → "set up a workflow yourself", paste the contents of `.github/workflows/build-apk.yml`, and commit.
3. Open the **Actions** tab. Wait about 3–5 minutes for "Build APK" to show a green tick.
4. Click the run, scroll to **Artifacts**, and download **ReelBlocker-apk**. Unzip it to get `ReelBlocker.apk`.

## Install on your phone
1. Open `ReelBlocker.apk`, then allow "Install unknown apps" if your phone asks.
2. Open **Reel Blocker** → tap **Turn on in Accessibility settings** → Installed apps → Reel Blocker → On.
3. **If the switch is greyed out (Android 13+):** Settings → Apps → Reel Blocker → ⋮ (top right) → **Allow restricted settings**, then turn it on again.
4. Some phones (Xiaomi, Oppo, Vivo, Realme) close background apps. Set Reel Blocker's battery mode to **No restrictions** so it stays on.

## Notes
- It reads only Instagram and YouTube screens, and nothing leaves your phone.
- When Instagram or YouTube update their apps, the internal screen IDs can change. If blocking or counting stops working, update the ID lists at the top of `BlockerService.java`.
