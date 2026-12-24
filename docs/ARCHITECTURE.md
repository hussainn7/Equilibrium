# Architecture

Equilibrium has no server. Everything a back end would do (sync, storage, scoring) happens on the phone.

```
Fitbit band
   └─ Google Health app
        ├─ Apple Health ────┐
        ├─ Health Connect ──┼─► sync engine ─► day store ─► analyzer ─► app and widgets
        └─ Google Health API ┘                                  └─► AI, if you turn it on
```

| Folder | What it holds |
| --- | --- |
| `ios/Core` | models, scoring, sync and storage; no UI |
| `ios/App` | the SwiftUI app |
| `ios/Widgets` | Home Screen and Lock Screen widgets |
| `android/core` | the same models and scoring in Kotlin |
| `android/app` | the Compose app and widgets |
| `shared/fixtures` | one set of days and expected scores that both platforms are tested against |
| `tools/mock-google-health` | a strict local copy of the Google Health API |
| `site` | the landing page |

## How a sync runs

1. A **source** (Apple Health, Health Connect, Google or the demo) offers one step per metric.
2. The **sync engine** runs a few steps at a time. If one fails, the others still finish, and the failure is shown with its reason in Settings.
3. Each finished step is merged into the **day store**: one record per day, in a file that is left out of backups.
4. The **analyzer** walks through all days in order and turns them into summaries.
5. A small **snapshot** is written for the widgets, which never read the full history.

The first sync loads 90 days, with minute-by-minute heart rate for 28. Later syncs start four days before the last value that arrived, for each metric on its own. So a request that failed, or a band that spent two weeks in a drawer, still gets everything it missed.

When a night or a workout is deleted at the source, it goes away here as well. An empty first reply deletes nothing.

## Decisions worth knowing

- **Never mix HRV types.** Fitbit reports RMSSD, Apple Watch reports SDNN. They are different measurements, so each has its own baseline.
- **A Fitbit wins over other devices** when both wrote the same metric to Apple Health. Mixing sensors would blur your usual range.
- **Days belong to the morning.** A night counts for the day you wake up, and stays there when you travel.
- **Notes are never lost to one bad entry.** What can't be read is skipped, and the original file is kept next to the new one.
- **Two native apps, one set of numbers.** The scoring exists twice, in Swift and Kotlin. The shared fixtures keep them the same.
