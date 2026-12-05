# Peak Calendar design and development guide

Peak Calendar is a local-first Android calendar. Its neobrutalist design uses thick outlines, offset shadows, a dotted paper background, bold type, and illustrated seasonal covers. The calendar grid and agenda are the primary interface.

## Screens and behavior

| Screen or control | Design and behavior |
| --- | --- |
| Masthead | Shows the Peak mark, the app name, the palette picker, and Settings. |
| Month | Shows five rows of dates. If the month extends into a sixth week, move those dates into the first row while retaining their weekday columns. Adjacent-month dates use muted ink. |
| Week | Shows seven dates in the configured week order. Selecting a date updates the agenda. Previous and Next move a week at a time. |
| Year | Shows year progress and twelve month tiles built from the same compact month rows. A tile opens its month. |
| Today and upcoming | Today returns to the current date. Week mode stays in Week. Year progress uses the displayed year and includes leap days. Upcoming shows the next event by start time. |
| Agenda | Shows every event whose date range includes the selected date, with all-day entries first. A date with events is underlined and announces the count. Clock faces show start times, and a sun marks all-day entries. |
| Event editor | Supports timed and all-day events, start and end dates, five event colors, notes, and confirmation before deletion. Start-only imports retain their empty end time until the user sets one. |
| Settings and import | Settings offers a device-default or explicit first weekday, an import entry, and export instructions. Import previews new, duplicate, and skipped entries before saving. |

## Visual system

| Palette | Paper | Surface | Ink | Highlight | Card radius |
| --- | --- | --- | --- | --- | --- |
| Sorbet | `#F8F5EF` | `#FFFEFB` | `#211F26` | `#392949` | 16 dp |
| Citrus | `#FFF5DC` | `#FFFCF2` | `#272318` | `#263D2B` | 16 dp |
| Midnight | `#191821` | `#26242F` | `#F6F0E7` | `#F7DA93` | 16 dp |

- Use `CalendarStyle.kt` as the source of palette colors, outlines, shadows, radii, and reusable view styling. Midnight follows device dark mode until the user chooses a palette.
- Use DM Sans for interface text and Rubik for the month and week cover lettering. The bundled font and motion-reference licenses live under `app/src/main/assets/licenses/`.
- Keep the cover lettering in the reserved start-side area and mirror the composition for right-to-left layouts. The seasonal scene stays on a static drawing layer while the motifs animate separately. Motion pauses out of view and follows Android's animator settings.
- Keep controls and event information legible across palettes, font scales, and screen widths. Use accessible control names, selected states, and date or time descriptions. Give primary touch targets a 48 dp minimum where space permits.
- Put user-facing text and plural forms in Android resources. Format day names, dates, numbers, and times for the device locale and 12- or 24-hour setting.

## Code and data

| Area | Files and responsibilities |
| --- | --- |
| Navigation and preferences | `MainActivity.kt` owns the current date, selected page, and independent palette and weekday preferences. `CalendarPage.kt` and `CalendarMonth.kt` implement date and period calculations. |
| Rendering | `CalendarScreen.kt` builds the screen. `MonthGrid.kt` and `AgendaPanel.kt` render date cells and event rows. `MonthCover.kt`, `SeasonIllustration.kt`, `SeasonShapes.kt`, and `PeakArtwork.kt` own the illustrations. |
| Shared dialogs | `CalendarPopup.kt` supplies popup styling and actions. `PickerWheel.kt` is shared by the date, time, and week-start controls. |
| Events | `CalendarEvent.kt` defines the model and date-range operations. `EventStore.kt` serializes SQLite reads and writes on one worker and publishes state on the main thread. |
| Import | `CalendarImport.kt` parses text iCalendar files and ZIPs containing them. `CalendarImportDialog.kt` presents preview, progress, errors, and results. |

- Keep date calculations in the model and drawing in the views. Reuse the calendar grid, palette, popup, and wheel helpers when changing related behavior.
- Keep event IDs stable through edits and re-imports. Store event dates as an inclusive range. Convert iCalendar's exclusive all-day end to an inclusive last day on import.
- Use a null start time for all-day events. A timed event can omit its end time. When an end time exists, its date and time must follow the start.
- Keep SQLite work on the database worker and parse calendar files on the import worker so event saves can continue during parsing. Check import duplicates against SQLite and put bulk inserts in a transaction. Publish UI state on the main thread, roll back only failed pending changes, and keep existing rows readable across SQLite migrations.
- Imports are local copies. Timed imports are converted to device-local date and time. Ongoing recurrences are expanded from one year back through two years ahead and stored as individual events. The importer bounds input and expanded ZIP data to 8 MB, counts up to 256 ZIP entries, and caps imported events at 10,000.
- Keep draw methods free of avoidable allocations. Keep date-grid event counting scoped to the displayed range.

## Build and verify

Use Android Studio's configured JDK and Android SDK 36. The app supports Android API 26 and above. From the repo root on Windows, run:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The VS Code emulator task builds and tests the app, then runs `scripts/run-emulator.ps1`. For UI changes, verify date selection across month and year boundaries, Today, the agenda, all-day and overnight events, the first-weekday override, and import with a synthetic file. Check dialog restoration after rotation, a large font size, Midnight, and a right-to-left locale when changing the affected UI.

## What belongs in Git

- Commit Kotlin, Android resources used by the app, approved design assets, their licenses, the Gradle wrapper, shared editor tasks, and documentation.
- Store local ChatGPT or Codex drafts under `ai-output/` and chat downloads under `chatgpt-exports/`. Use `design-previews/` for generated screenshots and comparison boards, and `calendar-exports/` for personal ICS or ZIP exports. Git ignores these directories.
- Keep build output, IDE state, `local.properties`, signing keys, credentials, and debug logs local. Commit reviewed synthetic calendar fixtures when a regression test needs them.
