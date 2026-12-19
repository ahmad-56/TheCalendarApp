# Peak Calendar

Peak Calendar is an Android calendar with animated seasonal illustrations and a photo journal. Twenty minutes before a timed event, its countdown moves into the monthly banner. If you set an end time, the banner shows [Live](docs/screenshots/0.2.15/live.png) while the event is in progress.

**Hack Club review** · [GitHub Releases](https://github.com/ahmad-56/TheCalendarApp/releases) · [Root APK](./Peak-Calendar-review.apk) · [Walkthrough and checksum](docs/REVIEW.md)

> **Emulator review only.** Play Protect blocked an earlier build (0.2.13). The [investigation](docs/SECURITY.md) is open. Keep Play Protect enabled and stop if it warns you. You can review the screenshots and source without installing anything.

| Month | Week | Year | Journal (Beta) |
| --- | --- | --- | --- |
| <img src="docs/screenshots/0.2.15/month.png" alt="Upcoming event in the December banner above the two-day agenda" width="190"> | <img src="docs/screenshots/0.2.11/week.png" alt="Seven-day agenda with Thursday expanded" width="190"> | <img src="docs/screenshots/0.2.11/year.png" alt="Year progress, key dates and month tiles" width="190"> | <img src="docs/screenshots/0.2.5/journal.png" alt="Daily photos in the journal" width="190"> |

Need an hour this week? **Find time** looks for gaps across your visible calendars. Tap a free slot to start an event, add a reminder, or jot down what to bring. Star an event to see it in **Year** under **Key dates**.

Swipe left from the calendar to open **Journal** on the same day. Save a photo, add a caption, or write a note. Search finds both plans and memories.

Meet **Scout**, Peak’s fox. You can spot Scout in [all twelve monthly scenes](docs/screenshots/0.2.8/banners-sorbet.png).

Long-press your home screen and choose **Widgets → Peak Calendar**. Pin a small date, tomorrow’s agenda, or [Peak Seasons](docs/screenshots/0.2.10/widgets-sorbet.png) for an illustrated date that changes with the month.

## Build from source

Open the repository root in Android Studio, install Android SDK Platform 36 and let Gradle sync. Select **app**, choose a fresh emulator and click **Run**.

To build and run unit tests from PowerShell, use JDK 21 and the Android SDK.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

## Your data

Peak keeps your data on your phone. The optional map in written notes loads tiles from OpenStreetMap with your permission.

**Before uninstalling**, export your visible events and journal photos. Android automatic backup is off. Exports are unencrypted and omit written notes, so keep a separate copy of those. See the [privacy draft](docs/PRIVACY.md) for details.

## Project layout

| Folder | What’s inside |
| --- | --- |
| [Kotlin source](app/src/main/java/com/peakcalendar/app/) | Start with [MainActivity](app/src/main/java/com/peakcalendar/app/MainActivity.kt). Open a feature folder to follow a screen. |
| [Resources](app/src/main/res/) | Layouts, icons, fonts and strings |
| [Unit tests](app/src/test/) and [emulator tests](app/src/androidTest/) | Calendar logic and Android interactions |
| [Scripts](scripts/) | PowerShell helpers for the emulator and release builds |
| [Docs](docs/) | [Review guide](docs/REVIEW.md), [design](docs/DESIGN.md), [roadmap](docs/ROADMAP.md), [checklist](docs/CHECK.md) and [release checks](docs/RELEASE.md) |

[Privacy](docs/PRIVACY.md) · [Third-party licenses](app/src/main/assets/licenses/)
