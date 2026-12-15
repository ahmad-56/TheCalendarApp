# Week and Year design proposal

**Status** · For review against Peak Calendar 0.2.6. These screens are planned. The Android app is unchanged. The [Phase B interaction plan](../check/README.md) stays on hold.

| Tab | Question it should answer | Main action |
| --- | --- | --- |
| Month | What is happening today and tomorrow? | Read both agendas and add an event. Keep this as home. |
| Week | Where can I fit an hour, and which plans overlap? | Find time in the displayed week. |
| Year | Which important dates should I plan around? | See the next starred event and the year's timeline. |

Week and Year currently repeat the Today and Tomorrow shortcuts. Use that space for one action specific to each tab. Keep the Today button, period arrows, Journal gesture and contextual Now bar. Preserve the date when switching tabs.

## Week

Keep the illustrated landscape and show the full week range, including both months or years when needed. Use the chosen first weekday. Underline dates with events in the seven-day strip. A tap highlights that day and scrolls to it. Keep the other six days reachable, including empty ones.

**Find time** shows one useful opening on the selected day. If that day is over or has no suitable gap, offer to check the rest of the week. For a wholly past week, give the agenda the space instead.

1. Tap **Find time**. Pick 30, 60 or 90 minutes and a time range. Start with one hour between 9 AM and 5 PM. Let the user change these assumptions.
2. Group matching windows by date. Each row shows the full opening and its length. Put the selected day in view.
3. Tap an opening to prefill the existing editor at the beginning of that window for the requested duration. Allow changes before saving. Never save automatically.

**Weekly agenda** keeps all events in chronological groups with time, title, color and location. Retain the star and preparation note where present. Give a conflicting day one compact warning with the overlap duration. Tapping it shows the affected events and their shared interval. Offer to find another time. Only the user can reschedule an event.

**Example** · On Tuesday, a design review ends at 11 AM and lunch begins at 1 PM. Choosing 90 minutes in that gap proposes 11 AM to 12:30 PM. On Wednesday, a lab ending at 10:30 AM conflicts with a meeting starting at 10 AM for 30 minutes.

### Planning rules

- Use visible calendars only and label the scope. A gap means no known event in those calendars. Avoid implying that other people are available.
- Split overnight events at local day boundaries. Exclude elapsed time. Treat the end of an event as available for the next one. Merge overlapping intervals before calculating gaps.
- Conservatively exclude all-day events from suggestions for that day. For a start without a known end, flag the uncertainty and offer no automatic suggestion after that start on the affected day. Preserve the event as imported.
- If nothing fits, suggest a shorter duration or a different range. Recheck the chosen interval when opening the editor and before saving. Warn about new conflicts without moving existing plans.

## Year

Retain the year illustration, progress bar and all twelve equal-sized month tiles. The bar follows the displayed year. Show remaining days for the current year, the year's length for a future year and a completed year for a past one. Keep the mini calendars clean, with no event dots or heatmap. Tapping a month still opens Month with light feedback when enabled.

**Key dates** uses the existing star on an event. Show the total number of starred events in the displayed year and the nearest upcoming one with its date, time, title and countdown. Use the event's start year and count a multi-day event once. Use calendar days for countdowns.

- **See all** opens a chronological timeline. Start at the next event, with earlier entries available above it. A tap opens the event on its date in Month. Back restores the Year position.
- For a past year or a year with no remaining dates, show the last starred event and its date. Use past-tense labels. For an event happening today, show **Today** or **Earlier today**.
- With no stars, use one compact line explaining how to star an event. Offer a shortcut to search existing events. With no events, leave the grid prominent.
- Recompute the list when the user changes year, edits or deletes an event, hides a calendar or crosses midnight.

**Example** · On March 17, 2026 the progress bar reads 21% with 289 days left. A starred science fair on March 28 appears with **In 11 days**. The same event can be found through Search, with no second list to maintain.

## Visual continuity

Use the [Month design](DESIGN.md) as the reference. Keep DM Sans, Rubik headings, the dotted paper background, 16 dp cards, 10 dp controls and crisp offset shadows. A trail and cabin distinguish Week. A summit flag distinguishes Year. Carry Sorbet, Citrus and Midnight through both. Use the same themed sheets and respect reduced motion and vibration settings.

Keep date navigation within reach as the weekly agenda scrolls. In landscape, put the week strip and Find time on the left and the agenda on the right. Let the year grid gain columns as space allows. Prioritize 48 dp targets, readable wrapping and spoken labels for the selected day, conflicts, duration and countdowns.

## Proposed build order after approval

1. **Week** · Reuse CalendarPage, the configured week start and the existing event groups. Test day selection and the interval calculations independently before connecting Find time to the event editor.
2. **Year** · Reuse YearProgress, the month grid and the existing starred field. Derive the timeline locally. No account, new permission or database migration is expected.
3. **Review** · Check back-to-back and overlapping events, midnight, missing end times, daylight saving changes, year boundaries, leap years, hidden calendars and empty calendars. Verify all three palettes, portrait and landscape, large text, TalkBack and return navigation. Compare Month against 0.2.6 and share a tested APK for each approved milestone.
