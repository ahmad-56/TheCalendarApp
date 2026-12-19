# Reviewing Peak Calendar

**Android 8.0 or later · 0.2.15 (17) · Debug build**

> Play Protect blocked version 0.2.13. The [investigation](SECURITY.md) remains open. Use a fresh Android emulator with sample data only. Keep Play Protect enabled and stop if it warns you. No installation is needed to view the screenshots or read the code.

## A quick tour

| Before an event | During an event |
| --- | --- |
| <img src="screenshots/0.2.15/month.png" width="245" alt="December calendar showing a countdown to a studio check-in"> | <img src="screenshots/0.2.15/live.png" width="245" alt="The same event with a green Live banner"> |

1. Choose **Start fresh** in setup. You can skip importing a calendar.
2. Open **Settings → Developer mode → Add event in 20 minutes**. This creates a local test event. The countdown moves into the Month banner right away.
3. Tap the title to edit the event. Star it and save. Open **Year** to find it in **Key dates**, then check **Week** for its place in the agenda.
4. Swipe left from Month to open **Journal**. Try a written note or use a sample photo from the emulator.

## Verify the APK

On the [GitHub Releases page](https://github.com/ahmad-56/TheCalendarApp/releases), open the Hack Club pre-release and select **Peak-Calendar-review.apk** under **Assets**. The source archives contain the project. The [same APK](../Peak-Calendar-review.apk) is also in the repository root.

This is the tested debug build of `com.peakcalendar.app` from [86b36eb](https://github.com/ahmad-56/TheCalendarApp/commit/86b36eb27881bc4785d140945cf3f7a362acd58f). The repository reorganization preserved the Kotlin files and package names. No signing keys are included.

Compare the downloaded file with this SHA-256 using `Get-FileHash .\Peak-Calendar-review.apk` in PowerShell.

```text
8368975269279a1cf623439691eeb9a119cb8d54fcb0e5d003d4c6dc82656cad
```

A matching checksum confirms file identity. The [test results and release checklist](RELEASE.md) explain what has been verified so far.

## Follow the code

All feature folders share the Kotlin package `com.peakcalendar.app`. [MainActivity](../app/src/main/java/com/peakcalendar/app/MainActivity.kt) connects the screens and [SearchScreen](../app/src/main/java/com/peakcalendar/app/SearchScreen.kt) finds events and journal entries.

| Area | Source |
| --- | --- |
| Calendar and agenda | [Calendar views](../app/src/main/java/com/peakcalendar/app/calendar/), [daily agenda](../app/src/main/java/com/peakcalendar/app/agenda/), [monthly banners](../app/src/main/java/com/peakcalendar/app/banners/) |
| Events and alerts | [Event editor](../app/src/main/java/com/peakcalendar/app/events/), [reminders](../app/src/main/java/com/peakcalendar/app/reminders/), [storage and calendar files](../app/src/main/java/com/peakcalendar/app/data/) |
| Photos and home screen | [Journal](../app/src/main/java/com/peakcalendar/app/journal/), [widgets](../app/src/main/java/com/peakcalendar/app/widgets/) |
| Setup and appearance | [Onboarding](../app/src/main/java/com/peakcalendar/app/onboarding/), [settings](../app/src/main/java/com/peakcalendar/app/settings/), [shared controls and artwork](../app/src/main/java/com/peakcalendar/app/ui/) |

See the [build instructions](../README.md#build-from-source) to run your own copy.
