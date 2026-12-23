# MacroTracker (Android)

A local-first native Android app (Kotlin + Jetpack Compose + Material 3 + Room SQLite) designed to replace ad-hoc Gemini meal-tracking chats with a structured daily macro tracker.

## Features

- **Protein & Calories First**: Hero progress rings for Calories and Protein with configurable goal modes (`Cut`, `Maintain`, `Bulk`). Carbs and Fat are automatically extracted, saved, and shown quietly as secondary chips.
- **Manual Day Sessions (No Midnight Reset)**: Each day runs from when you start it until you tap **New Day**, regardless of duration. Past days stay editable, and you can **Reopen Previous Day** if you tapped New Day accidentally (before logging a meal).
- **Hybrid AI Meal Capture**:
  - Snap meal or nutrition label photos with the **Camera** or pick multiple images from the **Gallery**.
  - Describe your meal naturally, get an itemized breakdown from Gemini, and **chat to refine** (*"ate half the rice"*, *"add 1 scoop whey"*).
  - Edit, scale (`0.5×`, `1.5×`, `2×`, custom), add, or delete individual items anytime.
  - Full offline support for manual logging and saved favorites.
- **History, Calendar & Trends**:
  - Browse past days in **List View** or **Calendar View** (showing start→end range, duration, and goal status dots).
  - 7-day / 30-day rolling averages, protein & calorie goal hit rates, protein streak, and a bar chart across your last N logged days.
- **Saved Favorites & One-Tap Re-Log**: Save any meal as a favorite and log it again offline in one tap with zero AI tokens.
- **Local Photo Storage & Cleanup**: Compressed EXIF-corrected photos stored privately on-device with disk usage display, auto-prune options (`Never`, `30`, `90` days), and **Clear All Saved Photos** (preserving macro logs).
- **Local Backup & Export**: Export/restore full **JSON backups** (your Gemini API key is never included in backups) and export **CSV** spreadsheets via Android's file picker.

---

## 1. Build the APK via GitHub Actions (No Android Studio Needed)

This repository includes `.github/workflows/build-apk.yml`.

1. Create a new GitHub repository and push this folder to `main`.
2. Open the **Actions** tab on GitHub.
3. Wait for **Build Android APK** to finish (it runs unit tests and builds the debug APK).
4. Click the completed workflow run → **Artifacts** → download **`MacroTracker-debug-apk`**.
5. Unzip on your computer or phone, copy `app-debug.apk` to your Android phone, and install it (enable *"Install unknown apps"* for your browser/file manager when prompted).

---

## 2. Open Locally in Android Studio

1. Open Android Studio (Ladybug / newer recommended).
2. Select **Open** and choose `d:\Games\MacroTracker`.
3. Let Gradle sync (it downloads Gradle `8.10.2` and dependencies automatically).
4. Connect your Android phone with USB Debugging enabled (or start an emulator) and press **Run**.

---

## 3. Set Up Your Free Gemini API Key

1. Visit [Google AI Studio](https://aistudio.google.com/) and sign in with your Google account.
2. Click **Get API key** → **Create API key** (no credit card required for the Free Tier).
3. Open **MacroTracker** → **Settings** → **Gemini AI (Free Tier)**:
   - Paste your API key (it is encrypted locally on your device using Android Keystore).
   - Tap **Fetch Models** to see available Gemini models for your key (default: `gemini-2.5-flash`).
   - Tap **Test Key**, then **Save AI Settings**.

> **Free-tier privacy note:** Just like free Gemini chats, Google may use free-tier API prompts/images to improve its models. Link a billing account in Google AI Studio only if you later need higher rate limits or paid-tier data privacy.

---

## Architecture Overview

- `domain/` — Pure Kotlin models, `GoalEvaluation`, `TrendCalculator`, and formatters.
- `data/local/` — Room SQLite database (`day_sessions`, `meals`, `meal_items`, `favorite_meals`).
- `data/prefs/` — DataStore Preferences + Android Keystore (`AES/GCM/NoPadding`) API key encryption.
- `data/media/` — EXIF-aware photo compression & storage (`filesDir/meal_photos/`).
- `data/remote/` — Direct Gemini REST API (`generateContent` with structured JSON schema + `models` listing).
- `data/backup/` — Versioned JSON backup/restore (excluding API key) & RFC-4180 CSV exporter.
- `ui/` — Jetpack Compose (Material 3) screens: `Today`, `MealLogger`, `History`, `DayDetail`, `Favorites`, and `Settings`.
