# Peak Calendar

Peak is an Android calendar with a photo journal. Open it to see the current month, with **Today** and **Tomorrow** side by side underneath. It works offline without an account.

| Month | Week | Year | Journal |
| --- | --- | --- | --- |
| <img src="docs/screenshots/0.2.9/gold.png" alt="December with the fox and gondola above the calendar and two-day agenda" width="190"> | <img src="docs/screenshots/0.2.7/week.png" alt="Weekly agenda with overlapping events" width="190"> | <img src="docs/screenshots/0.2.7/year.png" alt="Year progress and the next starred event" width="190"> | <img src="docs/screenshots/0.2.5/journal.png" alt="Daily photos in the journal" width="190"> |

Need an hour this week? **Find time** looks for gaps across your visible calendars. Tap a free slot to start an event, add a reminder, or jot down what to bring. Star an event to see it in **Year** under **Key dates**.

Swipe left from the calendar to open **Journal** on the same day. Save a photo, add a caption, or write a note. Search finds both plans and memories.

Long-press your home screen and choose **Widgets → Peak Calendar**. Pin a small date, tomorrow’s agenda, or [Peak Seasons](docs/screenshots/0.2.10/widgets-sorbet.png) for an illustrated date that changes with the month.

## Run it on Android

Peak is in development for phones running Android 8.0 or newer. It hasn’t launched on Google Play yet.

Open the project folder in Android Studio, install Android SDK Platform 36, and let Gradle sync. Select **app**, choose a phone or emulator, and click **Run**.

You can also build and install it from PowerShell with JDK 21 and the Android SDK set up.

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Your data

Peak keeps your data on your phone. The optional map in written notes loads tiles from OpenStreetMap with your permission.

**Before uninstalling**, export your visible events and journal photos. Android automatic backup is off. Exports are unencrypted and omit written notes, so keep a separate copy of those. See the [privacy draft](docs/PRIVACY.md) for details.

## Project guides

[Roadmap](docs/ROADMAP.md) · [Design](docs/DESIGN.md) · [Week and Year](docs/WEEK-YEAR.md) · [Interaction checklist](check/README.md) · [Testing and releases](docs/RELEASE.md) · [Licenses](app/src/main/assets/licenses/)
