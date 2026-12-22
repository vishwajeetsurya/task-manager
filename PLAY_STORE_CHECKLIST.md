# Daymark — Google Play Store Release Readiness Checklist

**Application ID:** `com.udaya.habittracker` *(kept unchanged for stability during development; update to a dedicated `com.daymark.*` ID as a separate final step before initial Play Store upload)*  
**Version:** `1.0` (`versionCode = 1`)  
**Min SDK:** `29` (Android 10)  
**Target SDK:** `37`  
**Languages:** English (`en`), Marathi (`mr`)

---

## 1. Permission & Manifest Audit

`app/src/main/AndroidManifest.xml` declares only the permissions strictly required for optional reminders and user-enabled continuous alarms:

| Permission | Justification | Type |
| --- | --- | --- |
| `android.permission.POST_NOTIFICATIONS` | Optional morning, task, and habit reminders (requested contextually only when the user enables reminders or Alarm mode). | Runtime (Android 13+) |
| `android.permission.SCHEDULE_EXACT_ALARM` | User-initiated clock-style alarms (`AlarmManager.setAlarmClock()`) for tasks/habits explicitly set to **Alarm** mode. User is guided to system settings only when picking Alarm mode; gracefully falls back if denied. | Special access (Android 12+) |
| `android.permission.USE_FULL_SCREEN_INTENT` | Shows the full-screen Dawn-Calm ringing screen (`AlarmActivity`) on the lock screen for active Alarm mode alerts so users can Mark Done, Snooze, or Dismiss immediately. | Special access (Android 14+) |
| `android.permission.WAKE_LOCK` | Bounded partial wake lock (3-minute auto-stop safety timeout) so an active alarm plays reliably until dismissed or timed out. | Install-time |
| `android.permission.VIBRATE` | Repeating vibration feedback alongside audio for active Alarm mode alerts. | Install-time |
| `android.permission.FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Runs `AlarmRingingService` while a user-scheduled alarm is actively ringing so audio and notification controls remain reliable. | Install-time |
| `android.permission.RECEIVE_BOOT_COMPLETED` | Reschedules active local alarms from Room via `BootReceiver` after device restart, time/timezone change, or app update. | Install-time |

Verified **NOT** declared:
- No `USE_EXACT_ALARM` (Play Console restricts this to dedicated alarm-clock/calendar core apps; Daymark uses user-granted `SCHEDULE_EXACT_ALARM` instead)
- No `INTERNET` / `ACCESS_NETWORK_STATE`
- No `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` / `READ_MEDIA_*` (JSON backup uses zero-permission Storage Access Framework Document Picker)
- No `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`
- No `CAMERA`, `RECORD_AUDIO`, or `READ_CONTACTS`
- Default `WorkManagerInitializer` is cleanly removed so Hilt provides `HiltWorkerFactory`.

---

## 2. Release Build & Signing Setup

Release builds have R8 shrinking enabled (`isMinifyEnabled = true`, `isShrinkResources = true`) with keep rules in `app/proguard-rules.pro` for Room, Hilt, WorkManager, and `kotlinx.serialization`.

No keystore or passwords are hardcoded in source control. Configure signing before building a Play Store `.aab`:

```bash
export KEYSTORE_PATH=/path/to/your-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew :app:bundleRelease
```

---

## 3. Google Play Data Safety Disclosure Checklist

Because Daymark is **100% offline-first** with no backend server, no login, no analytics SDK, and no advertising SDK:

- [x] **Does your app collect or share any required user data types?** → **No**
- [x] **Is data encrypted in transit?** → Not applicable (zero network transmission)
- [x] **Do you provide a way for users to request data deletion?** → **Yes** (in-app *Settings → Delete all data* permanently erases all local records and cancels reminders; uninstalling the app also erases everything)
- [x] **Location, Contacts, Photos/Videos, Audio, Health, Financial info** → **Not collected / Not shared**
- [x] **Crash logs / Diagnostics / Analytics** → **Not collected / Not shared**
- [x] **Device or other IDs / Advertising ID** → **Not collected / Not shared**
- [x] **Local Backups (JSON)** → Created and stored solely by user choice via Android Storage Access Framework; never sent to developer servers.

---

## 4. App Metadata & Store Listing Checks

- [x] **Title (≤ 30 characters):** `Daymark: Day Planner & Habits` (29 characters — no emojis, ALL CAPS, or promotional buzzwords)
- [x] **Launcher name (short):** `Daymark` (7 characters)
- [x] **Short description (≤ 80 characters):** Offline day planner, habit, focus & daily reflection tracker with Marathi support.
- [x] **Custom adaptive launcher icon** configured across all densities (`mipmap-*` and `mipmap-anydpi-v26` with monochrome layer).
- [ ] Upload high-res 512×512 PNG icon & 1024×500 feature graphic.
- [ ] Capture phone & tablet screenshots (Light & Dark themes, English & Marathi).
- [ ] Complete Content Rating questionnaire (Expected: Everyone / PEGI 3).
- [ ] Set Target Audience (13+ or General Audience; no ads, no child-directed tracking).
- [ ] Host the Privacy Policy draft below on a public HTTPS URL and link it in Play Console.

---

## 5. Offline Privacy Policy Draft

> **Privacy Policy for Daymark**  
> *Last updated: December 22, 2026*
>
> **1. Overview**  
> Daymark ("we", "our", "the app") is a private, offline-first day planner, habit, focus, and daily reflection tracker for Android. Your privacy is fundamental: Daymark does **not** require an account, does **not** show ads, does **not** include analytics or tracking SDKs, and does **not** transmit your data to any server.
>
> **2. Data Stored on Your Device**  
> All content you create inside Daymark—tasks, recurrence schedules, task completion logs, habits, habit logs, goals, milestones, focus sessions, daily reflections, and app preferences (such as theme, language, display name, and quiet hours)—is stored strictly on your device using Android's local Room database and DataStore preferences.
>
> **3. Local Backups**  
> When you choose to export or import a JSON backup in Settings, Daymark uses Android's Storage Access Framework (Document Picker). You control where your backup file is saved and who has access to it. Daymark does not request broad storage permissions.
>
> **4. Notifications & Permissions**  
> Daymark requests the `POST_NOTIFICATIONS` permission only if you opt in to morning or habit reminders. Reminders are scheduled locally on your device using WorkManager and respect your Quiet Hours settings.
>
> **5. Data Retention & Deletion**  
> Because your data never leaves your device, you have complete control over it. You can permanently erase all local data at any time via **Settings → Delete all data**, or by uninstalling Daymark from your device.
>
> **6. Contact**  
> If you have questions about this Privacy Policy, contact: `[Insert Developer Support Email]`

---

## 6. Pre-Launch Testing Checklist

- [x] Unit tests for recurrence logic, scheduled-day streaks, quiet hours boundaries, focus timer elapsed-time math, goal progress, strict scheduled-only analytics, routine suggestions, and JSON backup round-trip.
- [x] Room database CRUD & explicit schema migration tests (`v1 → v2 → v3`).
- [x] Compose UI tests for core workflows (Onboarding → Today Dashboard → Quick Add / Complete Task → Habits).
- [ ] Update `applicationId` from `com.udaya.habittracker` to your final Play Store package ID (e.g., `com.daymark.planner`) before the first Play Console upload.
- [ ] Manual smoke test on physical device (Android 10 & Android 14+): Light/Dark/Dynamic Color, English/Marathi switching, SAF Export/Import round-trip, Quiet Hours suppression, notification permission denial path.
