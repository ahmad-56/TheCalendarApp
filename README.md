# Peak Calendar

Peak is an Android calendar for planning the next few days and remembering past ones. It opens on the current month. You can use your calendar and journal offline without an account. The optional map in a written note loads tiles from OpenStreetMap.

## Try the Android build

This is a development build for Android 8.0 and newer. Phones are the first release target. Other compatible devices can install it. Google Play publication is pending.

1. Install the evaluation APK on a test phone or emulator using `adb install -r app/build/outputs/apk/debug/app-debug.apk`. An update requires the same signing certificate as the installed app. Keep a backup before changing installation or signing keys.
2. Read **Today** and **Tomorrow** side by side below the current month. Tap an event to edit it, or a day heading to see locations, preparation notes and the full agenda. **Add event** starts a new event for today. The pinned countdown appears 20 minutes before a timed event.
3. Open **Settings → My calendars** to create calendars, hide them, or change default reminders. Individual events can have multiple alerts. Enable notifications when prompted.
4. Tap **Journal** or swipe left to open it on the selected day. Tap a date to select it. Use **Add photo** for today or an earlier date. **New note** beside **Written notes** works on any date, including future ones.
5. Tap a photo preview to open the viewer. Swipe the image or drag the thumbnail strip. Use the pencil for captions and replacements, or expand to see the uncropped photo. Swipe right from the Journal grid to return to Calendar.
6. Tap the magnifier on Calendar or Journal to find events, photos and notes. Try a title, location, preparation note, caption or date such as `2028-02-29`. Calendar and starred filters apply to events.

### Week and Year in 0.2.7

| [Week](docs/screenshots/0.2.7/week.png) | [Find time](docs/screenshots/0.2.7/find-time.png) | [Year](docs/screenshots/0.2.7/year.png) | [Key dates](docs/screenshots/0.2.7/key-dates.png) |
| --- | --- | --- | --- |
| <img src="docs/screenshots/0.2.7/week.png" alt="Seven-day agenda" width="185"> | <img src="docs/screenshots/0.2.7/find-time.png" alt="Available times" width="185"> | <img src="docs/screenshots/0.2.7/year.png" alt="Year progress and next star" width="185"> | <img src="docs/screenshots/0.2.7/key-dates.png" alt="Starred events in order" width="185"> |

- In **Week**, tap a date for its agenda or a warning for [overlapping plans](docs/screenshots/0.2.7/overlap.png). **Find time** checks visible calendars. Pick a duration and time range, then tap an opening to start an editable draft.
- In **Year**, **Key dates** follows the events you star. **See all** opens the timeline. Tap a date to open the event in Month. After closing it, Back returns to Year.
- See [Week and Year](docs/WEEK-YEAR.md) for scheduling rules and edge cases.

### Month and Journal in 0.2.5

| [Calendar](docs/screenshots/0.2.5/calendar.png) | [First use](docs/screenshots/0.2.5/empty.png) | [Journal](docs/screenshots/0.2.5/journal.png) |
| --- | --- | --- |
| <img src="docs/screenshots/0.2.5/calendar.png" alt="Today and Tomorrow with five sample events" width="220"> | <img src="docs/screenshots/0.2.5/empty.png" alt="Two open days and Import calendar" width="220"> | <img src="docs/screenshots/0.2.5/journal.png" alt="Journal opens on the date selected in Calendar" width="220"> |

- Try **Import calendar** on an empty calendar or use **Settings → Import and export**. Hidden calendars stay out of the day lists. Events spanning midnight appear on both days.
- On [smaller phones](docs/screenshots/0.2.5/compact.png), scroll for later events. Very large text or narrow windows can move the cards into one column.
- [Drag partway toward Journal](docs/screenshots/0.2.5/swipe.png) and release near the starting edge to cancel. Use Back to return to the calendar. **Reduce motion** skips page movement.

### Permissions and developer tools in 0.2.4

See [Permissions](docs/screenshots/0.2.4/permissions.png), [photo consent](docs/screenshots/0.2.4/photo-consent.png), [Developer mode](docs/screenshots/0.2.4/developer.png) and [the 20-minute countdown](docs/screenshots/0.2.4/now-bar.png) on a test phone in Sorbet.

- Open **Settings → Developer mode → Add event in 20 minutes** to test the pinned countdown. Each tap saves a real **Now bar test** event in Personal or another visible calendar. Delete it normally when finished. **Send test notification** is separate.
- Use **Settings → Permissions** to review access and control notifications. Peak asks before opening the photo picker or loading the online map. Choose one photo or file at a time with Android.
- Use **Settings → Appearance → Reduce motion** to limit animations. This also pauses automatic banner changes. Button vibration has its own setting.
- In Search, the × clears the query. **Reset filters** keeps the text and clears the active filters.

### Try the photo banner

In a debug build, turn on **Settings → Developer mode → Month banner slideshow**. Month view shows Journal photos from the month and year on screen, starting with the latest. Tap the banner to advance or let it change every six seconds. For manual browsing only, turn off **Settings → Appearance → Animate calendar banners**. A single photo stays in place. Months without photos keep their seasonal illustration.

The slideshow is off by default. It crops only the display and uses the private copies already in Journal. Enabling it makes those photos visible on your calendar home screen.

## Screenshots

The earlier examples below were captured on an API 37 phone emulator in Citrus with sample events, photos and notes. The calendar, [slideshow switch](docs/screenshots/0.2.3/developer.png) and [Tomorrow agenda](docs/screenshots/0.2.3/tomorrow.png) are from 0.2.3. Journal is from 0.2.2. Search and Settings are from 0.2.1.

| Calendar | Journal | Search | Settings |
| --- | --- | --- | --- |
| ![Month with a photo banner and daily agenda counts](docs/screenshots/0.2.3/calendar.png) | ![December photo grid with a note](docs/screenshots/0.2.2/journal.png) | ![Search and filters](docs/screenshots/0.2.1/search.png) | ![Settings sections](docs/screenshots/0.2.1/settings.png) |

See the [4:5 photo viewer](docs/screenshots/0.2.2/viewer.png) and [note editor](docs/screenshots/0.2.2/notes.png).

## More in this build

- Month, Week and Year views, configurable first weekday, optional Hijri date with a two-day adjustment in either direction, and three palettes.
- Calendar and event colors, starred events, preparation notes, locations, templates, deletion with Undo, and an optional evening agenda.
- Date and agenda home screen widgets. Android settings control notification and widget visibility.
- Calendar file import with duplicate preview. Peak reads ICS and ZIP files containing ICS. Export writes visible events to an ICS file.
- Local photo replacement, removal and captions. Open **Settings → Journal** to export a ZIP or restore photos and choose how to handle matching dates. Restore skips future dates and reports how many were skipped.

## Data and backup limits

The app stores data in private SQLite databases and app files. Android automatic backup is disabled. Clearing app data or uninstalling can erase the only copy. An exported ZIP holds journal photos and captions. It excludes written notes. Calendar export omits templates, notification history, reminder rules and calendar settings. Neither export is encrypted. Treat the files as private.

New imports go to Personal without automatic reminders. Hiding a calendar removes its events from the agenda, search and widgets. It leaves scheduled reminders enabled. All-day reminders use 9 AM local time. Read the [privacy draft](docs/PRIVACY.md) before testing the map.

## Open in Android Studio

1. Choose **File → Open** and select the repository root containing `settings.gradle.kts`. The project has a single Android module named `app`.
2. Let Gradle sync with Android Studio’s bundled JDK and Android SDK Platform 36. The first sync may download dependencies.
3. Choose **app**, select a phone in Device Manager, then click **Run ▶**. The calendar is built with Kotlin views. Run it on a device or emulator to see the full interface.

## Project layout

| Path | Contents |
| --- | --- |
| [app/src/main/java/com/peakcalendar/app](app/src/main/java/com/peakcalendar/app/) | Kotlin code. Start with [MainActivity.kt](app/src/main/java/com/peakcalendar/app/MainActivity.kt) and [CalendarScreen.kt](app/src/main/java/com/peakcalendar/app/CalendarScreen.kt). |
| [app/src/main/res](app/src/main/res/) and [assets](app/src/main/assets/) | Layouts, icons, fonts, strings, map files and licenses |
| [app/src/test](app/src/test/) and [app/src/androidTest](app/src/androidTest/) | Local tests and device tests |
| [docs](docs/) | Product guides, screenshots and Play Store materials |
| [scripts](scripts/) | Windows emulator and release build helpers |
| [gradle/wrapper](gradle/wrapper/) | Gradle version and bootstrap files |

## Build from the command line

Use a compatible JDK such as JDK 21, Android SDK Platform 36, Android platform tools and the checked-in Gradle wrapper. Set `JAVA_HOME` and `ANDROID_HOME` or point `sdk.dir` in untracked `local.properties` to your SDK.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Run device tests on a disposable emulator with notification permission and widget binding available. See [release verification](docs/RELEASE.md). The app uses Kotlin and Android Views. `MainActivity` coordinates navigation, `EventStore` and `JournalStore` own the background database workers, and `PhotoLibrary` manages private copies and archives.

## Project guides

- [Interaction checklist and remaining phases](check/README.md)
- [Feature status and roadmap](docs/ROADMAP.md)
- [Visual system, screen structure and development rules](docs/DESIGN.md)
- [Play release checklist and signing](docs/RELEASE.md)
- [Bundled font and library notices](app/src/main/assets/licenses/)

Cloud accounts, synchronization and collaboration remain future work.
