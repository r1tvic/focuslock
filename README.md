# FocusLock

A small, free Android app that blocks the apps you choose — either for a set time starting now (focus timer) or during repeating time windows (schedules). There is no cancel button.

## What it does

- **Focus timer** – pick apps, pick a duration (15 min to 48 h), start. Can't be stopped or shortened, only extended.
- **Schedules** – e.g. "Night: Instagram, YouTube, 11 PM – 7 AM, every day". Overnight windows work. A schedule can't be edited or deleted while it's running.
- **Block screen** – opening a blocked app sends you to the home screen and shows a countdown.
- **Anti-bypass, while any block is running:**
  - FocusLock's App info page (Force stop / Uninstall / Clear storage) is locked.
  - The Accessibility page where FocusLock is switched off is locked.
  - The uninstall dialog for FocusLock is closed.
  - The Date & time settings page is locked, and changing the clock moves timers with it, so you can't skip time.

## Get the APK (no Android Studio needed)

1. Create a **private** repository on GitHub and upload this whole folder to it (keep the `.github` folder).
2. GitHub Actions builds the app automatically (about 5 minutes; watch the **Actions** tab).
3. On your phone, open the repo → **Releases** → **FocusLock - latest build** → download `FocusLock.apk`.

Or open the folder in Android Studio and use **Build → Build APK(s)**.

## Install and turn it on

1. Open `FocusLock.apk` on your phone. Allow "Install unknown apps" for your browser or Files app if asked.
2. Open FocusLock and tap **Open Accessibility settings** → *Downloaded apps* / *Installed apps* → **FocusLock** → turn on.
3. **Android 13+:** if it says *Restricted setting*, go back to FocusLock, tap **Open App info** → **⋮** (top right) → **Allow restricted settings**, then repeat step 2.
4. **Xiaomi / Redmi / Poco, Oppo, Realme, Vivo, OnePlus:** in App info, set Battery to **No restrictions** and turn on **Autostart**, otherwise the phone may silently kill the blocker.

The green "Blocking is ON" line on the main screen confirms it's working.

## Honest limits

- During a block, any Settings screen that shows the word "FocusLock" (for example the full app list) closes. This is on purpose.
- Safe-mode reboot or a computer with ADB can still remove it. Those take real effort, which is the point.
- It blocks apps, not websites. To stop scrolling in the browser too, add Chrome (or your browser) to the block list.
- Updates install over the old version because a fixed signing key (`app/focuslock.jks`) is included. Keep the repo private.

## Design

Warm beige paper (`#F4EFE6`), espresso-brown text (`#3A2A1F`) and a terracotta accent (`#B85C38`).
Headlines use **Source Serif 4** and everything else uses **DM Sans**. Both are free fonts under the SIL Open Font License (see `licenses/`) and look close to the fonts in Claude's app.

## How it works

`BlockerService` is an Android Accessibility Service: Android tells it every time the app on screen changes. If that app is blocked, it presses Home and shows `BlockedActivity`. It also re-checks every 1.5 seconds while a block is running, so a schedule that starts while you're already scrolling still kicks you out. Nothing leaves the phone; everything is stored locally in SharedPreferences.
