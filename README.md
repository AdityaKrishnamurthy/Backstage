# Backstage

A widget-first Android app that shows which apps are still in the background, clears them, and tracks storage, battery and network use per app.

## Widgets

| Widget | Size | Shows |
|---|---|---|
| Count | 2×1 | How many apps are in the background, with a one-tap clear |
| List | 4×2 | Background apps with a clear button on each row, plus Clear all and today's data |
| Overview | 4×4 | The list plus storage used, battery level and data today |
| Data | 4×2 | Network use as a bar chart; tap the chip to switch between 24h, 7d, 30d and 12m |

Every widget resizes and shows as many rows as fit.

Each widget has its own style:
- **Theme:** Auto (follows the system), Light, Dark, Black or Glass
- **Accent:** Mint, Sky, Violet, Amber, Rose or Mono
- **Background opacity:** 0–100%

To change a single widget, long-press it and open its settings. The Widgets tab sets the default style and can restyle every widget at once.

Widgets refresh every 30 minutes (the system minimum), when you open the app, and when you tap refresh or clear. Nothing runs between refreshes: no services, no jobs, no alarms.

## App

- **Running**:
  - apps you left in the last three hours, and any app holding a foreground service
  - select any number and clear them, or clear all
  - the info button opens App info for a force stop
- **Apps**: per-app data, battery and screen time over 24 hours, 7 days, 30 days or 12 months, and storage for every installed app (app, data and cache). Each view is sorted by its metric.
- **Data**:
  - network use over time: hourly for 24 hours, daily for 7 and 30 days, monthly for 12 months
  - Wi-Fi and mobile totals
  - per-app list; tap an app to chart only its traffic, tap a bar to read its total
- **Widgets**: style editor with a live preview, and buttons that pin each widget to the home screen

## What Android allows

Backstage uses only public APIs, so a few things are approximations. The app says so where it matters.

- **Clearing** calls `ActivityManager.killBackgroundProcesses`, the only stop switch a normal app has. It ends cached background processes. Apps running a foreground service (music, navigation, downloads) keep going, and Backstage tells you which ones. Use App info to force-stop those.
- **"In the background"** comes from usage events: apps sent to the background in the last three hours, plus apps whose foreground service is still running. Android doesn't let apps list other apps' processes.
- **Battery per app** is private to the system, so Backstage estimates each app's share from three inputs:
  - screen time (1 point per minute)
  - foreground-service time (0.3 per minute)
  - data moved (0.05 per MB)
  
  It is labelled as an estimate and links to the system battery page.
- **Network** comes from `NetworkStatsManager`. The system stores it in buckets of about two hours, and Backstage spreads each bucket evenly over the hours it covers.

The home screen, System UI and Backstage itself are never cleared.

## Permissions

| Permission | Why |
|---|---|
| Usage access (`PACKAGE_USAGE_STATS`) | Recent apps, screen time, per-app data and app sizes. You grant it in Settings; the app links there. |
| `KILL_BACKGROUND_PROCESSES` | Clearing background apps |
| `QUERY_ALL_PACKAGES` | Names and icons for the apps found in usage and network stats |

Nothing leaves the phone. There is no network permission.

## Build

Needs JDK 17 and the Android SDK (platform 35).

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Minimum Android 8.0 (API 26). Built with AGP 8.5, Kotlin 2.0 and Jetpack Compose for the app. The widgets use plain RemoteViews.

## License

MIT
