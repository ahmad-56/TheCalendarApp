# Peak Calendar design and development guide

Peak Calendar is a local-first Android calendar. Its neobrutalist design uses thick outlines, offset shadows, a dotted paper background, bold type, and illustrated seasonal covers. The calendar grid and agenda are the primary interface.

## Scout

Scout is Peak’s fox mascot. The current app uses sitting, running and sleeping illustrations in the seasonal scenes and setup. Keep the yellow launcher icon and themed in-app mark.

The onboarding welcome illustration adds a lavender neckerchief with two peaks. Keep the triangular ears, dark plum outline, angular ivory cheeks and single white-tipped tail recognizable at small sizes. The three-second wave is in development after 0.2.13. The seasonal illustrations retain the original fox.

For onboarding, play the wave once, with a blink and a delayed tail flick. Hold the final pose. Use the still artwork when motion is reduced. Keep Scout away from dates, event titles and essential controls. A decorative pose never replaces a status message.

## Navigation and layout

Use soft neobrutalism. Keep bold outlines and a short offset shadow on key surfaces. Leave quieter text and space between groups so primary actions stand out. Keep the yellow launcher icon fixed. Inside Peak, use each palette’s matching icon.

Calendar opens first. Settings → Calendar → Default view sets the initial tab. Restoring a session preserves the open view. Keep a single header with shortcuts for Journal and Search, plus the palette selector and Settings. Tap Journal or swipe left across Calendar to open Journal for the selected date. Back or a rightward swipe returns to the same Calendar page. Mirror these gestures in right-to-left layouts. Back from Search returns to the screen that opened it. Settings occupies a separate, scrollable full screen. In portrait, place the grid before its agenda. In landscape, put event information alongside the grid. On narrow screens let controls wrap before they clip.

## Screens and behavior

| Screen or control | Design and behavior |
| --- | --- |
| Masthead | The calendar header scrolls with the page. Center the icon and Peak lettering together in one outlined box. Aim for letters about 80% as tall as the visible icon. Use labeled 48 dp icon controls for Journal, Search, theme and Settings. Keep the **Beta Version** label in Journal and Search. |
| Agenda heading | In Month and Week, put today’s local date beside the heading and a plus button at the end. Move the date below the heading when space is tight. The date always follows the device clock. The plus button uses the selected day. |
| Starred events | Use a gold star and a warm gold background. Keep calendar colors on the event stripe. Unstarring restores the regular surface. |
| Month | Show five rows. Move sixth-week dates into row one under the correct weekday. Use muted ink for adjacent months, a gold fill for days with starred events and a thicker outline for the selection. |
| Month event colors | Underline a single event with its calendar color. For busy dates, show up to four separate dashes in agenda order, including repeated colors. Preserve imported colors and outline low-contrast marks. Show every event in the agenda and announce the full count to screen readers. |
| View selector | Keep Month, Week and Year in one row with equal touch targets. Slide the shared background from its current position. Keep the cover height and control positions stable across tabs. |
| Week | Use seven compact headings. Show a preview and count on collapsed days. Expand one day with up to three rows. Open its complete agenda with View all or a second tap. Find time opens duration and day-part controls. Tap a conflict for the shared times and affected events. |
| Year | Place progress inside the summit banner. Key dates shows the count and next starred title or the last one if all have passed. Tap to open the timeline. Use twelve square tiles with rotating palette colors. Each month shows its occupied weeks in chronological order. A small dot marks the current month and a circle marks today. |
| Month banner | Keep seasonal artwork by default. The debug slideshow uses the displayed year and month. Center-crop the photo inside the existing frame. Shade the text edge for contrast. Crossfade every six seconds while visible. Tap to advance. When motion is off, advance only on tap. Week and Year keep their artwork. |
| Today and Tomorrow | Start with Today and Tomorrow. Selecting a date or changing months keeps the two cards and shows the selected day and the following day. Use short dates for days outside Today and Tomorrow. Show the local day number on a [small yellow calendar beside Today](screenshots/0.2.6/today.png). Keep the folded paper plane beside Tomorrow. Use colored edges, text times and a star where applicable. Stack the cards if the headings and counts need more space. Offer Add event and show Import calendar on an [empty calendar](screenshots/0.2.5/empty.png). |
| Day navigation | Tap a day heading for the agenda sheet. Swipe between the same two dates shown on the cards. Tap an event to edit it directly. Use a plain × with a 48 dp touch target on sheets. Week and Year each have a dedicated action. Today keeps the current mode and reveals the selected day in Week or current month in Year. On the current day in Month mode it opens the sheet. |
| Now bar | At 20 minutes, a compact countdown enters from below. In the current Month it rises into the banner over 1.65 seconds. The date tile springs into place and the title and time settle in. A diagonal edge separates the solid panel from the seasonal art. The glow ends on arrival. |
| Live events | A ticking clock accompanies the countdown. At the start, switch the panel color and show Live with moving bars until the event ends. Without an end time, clear it at the start. Keep the active event in the banner while the next countdown floats below. Use the compact bar when the banner scrolls away or another period is open. Tap the event to edit or its badge to open the agenda. Settings → Appearance → Now bar and live events controls both surfaces. Reduce Motion keeps both states still. |
| Agenda | Show a date badge, weekday and event count above two day tabs with counts. Connect event colors with a dashed line beside the start times. List all-day entries first. Use a gold card and star for important events. Show locations and preparation notes when present. Keep Add event below the scrolling list. On small displays or with large type, move times into the cards. Week’s single-day list omits the tabs. |
| Event details | Search results and calendar events open the editor directly. Hold a Month, Week or daily agenda event for its read-only summary, including location, preparation, reminders and notes when present. |
| Event editor | Keep the unboxed star beside the title with a 48 dp touch target, a bounce and one gold sweep. Cancel on unstar and respect reduced motion. Below All day and the dates, open calendar choices and colour swatches in place, one at a time. More details holds location, what to prepare, notes, extra alerts and reusable templates. Preserve missing end times on imports. |
| Reminder | Preview the delivery date and time in a bottom sheet. Slide the ruler under the center marker or tap a tick. Keep the preview in sync as digits roll. Respect motion and haptic preferences. Swipe the single row of 15 min, 30 min and 1 hr shortcuts to reach 1, 2 or 3 days and 1 week. Tap the fixed pencil to swap presets for a number and Days or Weeks. Whole-day alerts keep the event's local clock time across daylight saving changes. Cancel leaves the draft unchanged. |
| Event feedback | On a successful save, show smiling Scout on the left and a drawn check on the right. After confirmed deletion, show concerned Scout and Undo in the same positions. |
| Settings and import | Expandable groups cover Appearance, Calendar, My calendars, Notifications, Journal, Import and export, Permissions, Privacy and About. Open one section at a time. Use an accent heading, a rotated chevron and a separate inset panel with dividers for related controls. Keep photo backup and restore in Settings → Journal. Only debug builds show Developer mode. Import previews new, duplicate, and skipped entries before saving. |
| Journal | A tap selects a date in the seven-column grid. Keep dates visible while images load. The month heading offers a shortcut to distant dates. Show Add photo only for today or earlier. Keep future days available for written notes. |
| Photo viewer | Tap the preview. Fit a 4:5 frame to the screen and center-crop the display only. Place the weekday, date and caption over a shaded edge. Tap to see the uncropped image or read a longer caption. Swipe the photo or drag the thumbnail strip. The pencil menu groups Replace photo and Edit caption. Confirm removal separately. |
| Written notes | New note beside Written notes opens a note for the selected day. Show the date as read-only text. Separate entries with light rules and keep optional time and location controls together. |
| Search | Query with a search or clear icon, separate filter reset, calendar/date/starred filters, recent queries stored locally, then Events and Journal grouped by date. Tap to open event details, a note or the photo viewer. Calendar and starred filters narrow results to events. With no query or filters, show recent searches or a short prompt. Show both sources together once the latest query completes. |

### Interaction standards

- Slide Calendar and Journal together under the header as the finger moves. Keep the calendar selection and scroll position intact. Let short or interrupted drags settle back. Reverse the slide for Back. Leave edge gestures and vertical scrolling to Android. When motion is disabled, switch instantly on release or tap.
- The agenda opens on the tapped day. Keep the tab labels still while the highlight, timeline and sheet height ease into the selected day together. A quick reversal should continue from the current position.
- Set the final popup width before its first frame. Sheets enter vertically with their horizontal edges fixed. Tap the gray handle to dismiss. Follow a downward drag and ease back into place if released early or canceled.
- Animate the reminder slider when a preset changes. Direct dragging stays under the finger. Reduced motion skips these transitions.
- The editor flows from title to calendar/color, all-day toggle, date and time pair, location, star, preparation and reminders. Disclosure reveals notes and template controls. Keep Cancel and Save reachable above the keyboard and place destructive actions away from Save.
- Ask before opening the photo picker or requesting online map tiles. Let the system picker grant access to the chosen file. Keep notification prompts tied to a user action. Refresh permission status on return from Android settings.
- Use one temporary notice per outcome. Confirm successful writes after persistence and report errors in the foreground. Deletion offers a timed Undo with all delivery flags intact.
- Apply the new date, count or search text immediately. Cancel interrupted motion. Keep visual changes local to the label, field or control involved. See the [motion checklist](../check/README.md).
- Respect system animation settings and **Reduce motion**. Keep seasonal banner motion and vibration independently configurable. Pair gestures with visible alternatives. Expose selected states, accessible labels and dates in addition to color cues.
- The optional Hijri line refers to the selected Gregorian date. Use Umm al-Qura with an adjustment from −2 to +2 days for display only.
- Before a major visual revision, show a screenshot preview and collect design feedback. Follow implementation with actual device captures and a tested APK.

## Home screen widgets

| Widget | Layout and action |
| --- | --- |
| Today · 1×1 and 2×2 | Center the weekday, two digits and month on an upright page. Use short names on the small page. Both open Today. |
| Tomorrow’s agenda · 3×2 | Count all visible events. Preview two in agenda order, reserving a place for the first star. Align times in one column and keep notes close to their titles. Tap to see the full day. |
| Peak Seasons · 4×2 | Set the weekday and date in the clear sky of the current month’s landscape. Keep the art proportional when the widget is resized. Tap to open Today. |

The launcher updates live dates through Android TextClock. Only the illustration needs a monthly alarm. It can wait until the phone wakes. Changing Peak’s palette refreshes all four widgets. See [Sorbet](screenshots/0.2.10/widgets-sorbet.png), [Citrus](screenshots/0.2.10/widgets-citrus.png) and [Midnight](screenshots/0.2.10/widgets-midnight.png).

## Visual system

| Type | Face | Size |
| --- | --- | --- |
| Cover | Rubik Bold, fitted to the month name | 36–44 sp target |
| Screen / section | DM Sans Bold | 24 / 20 sp |
| Event title | DM Sans Medium or Bold | 15 sp on home, 16–18 sp in detail |
| Body / supporting | DM Sans | 15–16 / 13–14 sp |

Aim for 16–20 dp screen margins, 20–24 dp between major sections and 14–16 dp card padding. Use 16 dp cards, 10 dp controls and 48 dp touch targets. Verify dense seven-column grids, larger system fonts and landscape controls on a small phone. The [release checklist](RELEASE.md) tracks remaining accessibility validation.


| Palette | Paper | Surface | Ink | Highlight | Card radius |
| --- | --- | --- | --- | --- | --- |
| Sorbet | `#F8F5EF` | `#FFFEFB` | `#211F26` | `#392949` | 16 dp |
| Citrus | `#FFF5DC` | `#FFFCF2` | `#272318` | `#263D2B` | 16 dp |
| Midnight | `#191821` | `#26242F` | `#F6F0E7` | `#F7DA93` | 16 dp |

- Use `CalendarStyle.kt` as the source of palette colors, outlines, shadows, radii, and reusable view styling. Midnight follows device dark mode until the user chooses a palette.
- Use DM Sans for interface text and Rubik for the month and week cover lettering. The bundled font and motion-reference licenses live under `app/src/main/assets/licenses/`.
- Scout, Peak's fox mascot, appears in all twelve Month scenes. See the full year in [Sorbet](screenshots/0.2.8/banners-sorbet.png), [Citrus](screenshots/0.2.8/banners-citrus.png) and [Midnight](screenshots/0.2.8/banners-midnight.png). Midnight replaces the sun with a crescent moon.
- Keep the cover lettering in the reserved start-side area and mirror the composition for right-to-left layouts. The seasonal scene stays on a static drawing layer while the motifs animate separately. Motion pauses out of view and follows Android's animator settings.
- Keep controls and event information legible across palettes, font scales, and screen widths. Use accessible control names, selected states, and date or time descriptions. Give primary touch targets a 48 dp minimum where space permits.
- Put user-facing text and plural forms in Android resources. Format day names, dates, numbers, and times for the device locale and 12- or 24-hour setting.

## Code and data

| Area | Files and responsibilities |
| --- | --- |
| Navigation and preferences | `MainActivity.kt` owns the current date, selected page, and independent palette and weekday preferences. `CalendarPage.kt` and `CalendarMonth.kt` implement date and period calculations. |
| Rendering | `CalendarScreen.kt` builds the screen. `CalendarSwipeLayout.kt` moves between the two live pages. `HomeAgenda.kt` and `AgendaArtwork.kt` build day cards. `MonthGrid.kt` renders date cells and `WeeklyAgenda.kt` renders seven daily groups. `MonthCover.kt`, `SeasonIllustration.kt`, `SeasonShapes.kt`, and `PeakArtwork.kt` own the illustrations. |
| Shared dialogs | `CalendarPopup.kt` supplies popup styling and actions. `PickerWheel.kt` is shared by the date, time, and week-start controls. |
| Events | `CalendarEvent.kt` defines the model and date-range operations. `EventStore.kt` serializes SQLite reads and writes on one worker and publishes state on the main thread. |
| Import | `CalendarImport.kt` parses text iCalendar files and ZIPs containing them. `CalendarImportDialog.kt` presents preview, progress, errors, and results. |

- Keep date calculations in the model and drawing in the views. Reuse the calendar grid, palette, popup, and wheel helpers when changing related behavior.
- Keep event IDs stable through edits and re-imports. Store event dates as an inclusive range. Convert iCalendar's exclusive all-day end to an inclusive last day on import.
- Use a null start time for all-day events. A timed event can omit its end time. When an end time exists, its date and time must follow the start.
- Keep SQLite work on the database worker and parse calendar files on the import worker so event saves can continue during parsing. Check import duplicates against SQLite and put bulk inserts in a transaction. Publish UI state on the main thread, roll back only failed pending changes, and keep existing rows readable across SQLite migrations.
- Imports are local copies. Timed imports are converted to device-local date and time. Ongoing recurrences are expanded from one year back through two years ahead and stored as individual events. The importer bounds input and expanded ZIP data to 8 MB, counts up to 256 ZIP entries, and caps imported events at 10,000.
- Keep draw methods free of avoidable allocations. Keep date-grid event counting scoped to the displayed range.

### Storage boundaries

- Event schema v5 assigns existing rows to Personal and migrates single reminders to rows keyed by event and minute offset. Keep stable IDs, dates, colors and per-offset delivery. New events start with 30 minutes unless the user or calendar sets other defaults, including no reminders. Skip elapsed automatic alerts and preserve explicit overrides. Imported events receive no default alerts.
- Journal schema v2 keeps the original entries table and indexes one private JPEG and thumbnail per date. Read image data off the UI thread. Validate archive paths, sizes, dates and collisions. Stage imports before one database transaction. Report skipped future dates in the restore preview. Check the local date again before writing photos. Search history stays in private preferences.
- Use the [Android photo picker](https://developer.android.com/training/data-storage/shared/photo-picker) on Android 13 and later and the system document picker as a fallback. Do not request broad gallery access.

## Build and verify

Use Android Studio's configured JDK and Android SDK 36. The app supports Android API 26 and above. From the repo root on Windows, run:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The VS Code emulator task builds and tests the app, then runs `scripts/run-emulator.ps1`. For UI changes, verify date selection across month and year boundaries, Today, the agenda, all-day and overnight events, the first-weekday override, and import with a synthetic file. Check dialog restoration after rotation, a large font size, Midnight, and a right-to-left locale when changing the affected UI.

## What belongs in Git

- Commit Kotlin, Android resources used by the app, approved design assets, their licenses, the Gradle wrapper, shared editor tasks, and documentation.
- Store local ChatGPT or Codex drafts under `ai-output/` and chat downloads under `chatgpt-exports/`. Use `docs/previews/` for generated screenshots and comparison boards, and `calendar-exports/` for personal ICS or ZIP exports. Git ignores these directories.
- Keep build output, IDE state, `local.properties`, signing keys, credentials, and debug logs local. Commit reviewed synthetic calendar fixtures when a regression test needs them.
