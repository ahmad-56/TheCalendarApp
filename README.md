# Peak Calendar

Peak is an Android calendar with a photo journal. Month shows **Today** and **Tomorrow** side by side. Prefer to start in Week or Year? Choose **Settings → Calendar → Default view**. It works offline without an account.

| Month | Week | Year | Journal |
| --- | --- | --- | --- |
| <img src="docs/screenshots/0.2.11/month.png" alt="December with the fox and gondola above the calendar and two-day agenda" width="190"> | <img src="docs/screenshots/0.2.11/week.png" alt="Seven-day agenda with Thursday expanded" width="190"> | <img src="docs/screenshots/0.2.11/year.png" alt="Year progress, key dates and month tiles" width="190"> | <img src="docs/screenshots/0.2.5/journal.png" alt="Daily photos in the journal" width="190"> |

Need an hour this week? **Find time** looks for gaps across your visible calendars. Tap a free slot to start an event, add a reminder, or jot down what to bring. Star an event to see it in **Year** under **Key dates**.

Swipe left from the calendar to open **Journal** on the same day. Save a photo, add a caption, or write a note. Search finds both plans and memories.

Meet **Scout**, Peak’s fox. You can spot Scout in [all twelve monthly scenes](docs/screenshots/0.2.8/banners-sorbet.png).

Long-press your home screen and choose **Widgets → Peak Calendar**. Pin a small date, tomorrow’s agenda, or [Peak Seasons](docs/screenshots/0.2.10/widgets-sorbet.png) for an illustrated date that changes with the month.

## Run it on Android

Peak is in development for phones running Android 8.0 or newer. **Distribution is paused** while we investigate a [Play Protect warning](docs/SECURITY.md). Keep Play Protect enabled and stop if it blocks installation. Use an isolated emulator for development.

Open the project folder in Android Studio, install Android SDK Platform 36, and let Gradle sync. Select **app**, choose the emulator, and click **Run**.

You can also build and install it from PowerShell with JDK 21 and the Android SDK set up.

```powershell
.\gradlew.bat :app:assembleDebug
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
```

## Your data

Peak keeps your data on your phone. The optional map in written notes loads tiles from OpenStreetMap with your permission.

**Before uninstalling**, export your visible events and journal photos. Android automatic backup is off. Exports are unencrypted and omit written notes, so keep a separate copy of those. See the [privacy draft](docs/PRIVACY.md) for details.

## Project guides

[Roadmap](docs/ROADMAP.md) · [Design](docs/DESIGN.md) · [Week and Year](docs/WEEK-YEAR.md) · [Interaction checklist](check/README.md) · [Testing and releases](docs/RELEASE.md) · [Licenses](app/src/main/assets/licenses/)
