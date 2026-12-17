# Week and Year

**Phase A part 2** · [Interaction checklist](../check/README.md)

Choose **Settings → Calendar → Default view** to open in Month, Week or Year. Month is the initial choice. The preference takes effect on the next fresh launch. Returning to Peak or rotating a phone keeps the open tab and date. A date widget or reminder opens its own date in Month.

| Tab | Question it should answer | Main action |
| --- | --- | --- |
| Month | What is happening today and tomorrow? | Read both agendas and add an event. |
| Week | Where can I fit an hour, and which plans overlap? | Find time in the displayed week. |
| Year | Which important dates should I plan around? | See the next starred event and the year's timeline. |

Today and Tomorrow stay in Month. Week and Year each have one main action. Keep the Today button, period arrows, Journal gesture and contextual Now bar. Preserve the date when switching tabs.

The same navigation row stays below each illustration. One pill slides for 240 ms. The content and cover move 14 dp and fade over 175 ms. Another tap redirects the pill from its current position. With Reduce motion or Android animations off, changes are immediate. Narrow phones and larger text can move the Today and arrow controls onto a second line.

## Week

The week starts on the chosen weekday. Seven headings share one scrolling page. Each closed heading shows the first event and count or “Nothing planned”. Tap a day to select it and close the previous one. Only scroll enough to reveal the selection.

The selected day shows up to three events in time order. Tap an event for details or **View all** for the full day. Tapping the selected heading also opens that day. **Add event** uses the selection. Days with conflicts show a warning. Expand a day and tap the duration to inspect the affected events.

**Find time** shows the first matching opening on the selected day. When none fits, the card shows the first remaining opening in the displayed week and names the day. The card disappears for past weeks.

1. Tap **Find time**. The default is one hour between 9 AM and 5 PM. Choose 30, 60 or 90 minutes and a time range.
2. Review openings grouped by date. Each row shows the full interval and its length.
3. Tap an opening to start a draft at the beginning of that interval. Adjust the event and tap **Save** to confirm.

**Example** · On Tuesday, a design review ends at 11 AM and lunch begins at 1 PM. Choosing 90 minutes in that gap proposes 11 AM to 12:30 PM. On Wednesday, a lab ending at 10:30 AM conflicts with a meeting starting at 10 AM for 30 minutes.

### Planning rules

- Use visible calendars only. Announce the scope to screen readers. Keep subtitles and instructional footers out of the sheets. A gap means no known event in those calendars. Avoid implying that other people are available.
- Split overnight events at local day boundaries. Exclude elapsed time. Treat the end of an event as available for the next one. Merge overlapping intervals before calculating gaps.
- Conservatively exclude all-day events from suggestions for that day. For a start without a known end, flag the uncertainty and offer no automatic suggestion after that start on the affected day. Preserve the event as imported.
- If nothing fits, keep the duration and range controls available. Recheck the chosen interval when opening the editor and before saving. Warn about new conflicts without moving existing plans.

## Year

The summit banner contains the year, percentage, progress track and remaining days. Future years start at zero and show their length. Past years show completion. Today returns to the current year and reveals the current month. Each tile reserves six rows with blanks outside the month. The selected first weekday applies here too. Tap anywhere on a tile to open Month with light feedback when enabled.

**Key dates** shows the starred count and the next title. It counts a multi-day event once by start year. Tap the row to open the chronological timeline with dates, times and countdowns. Tap a timeline row to edit that event in Month. Close the editor and press Back to restore the Year position.

- For a past year or a year with no remaining dates, show the last starred title. Use past-tense labels on the timeline. For an event happening today, show **Today** or **Earlier today**.
- With no stars, show a compact search shortcut. With no events, leave the grid prominent.
- Recompute the list when the user changes year, edits or deletes an event, hides a calendar or crosses midnight.

**Example** · On March 17, 2026 the progress bar reads 21% with 289 days left. A starred science fair on March 28 appears with **In 11 days**. The same event can be found through Search, with no second list to maintain.

## Visual continuity

Use the [Month design](DESIGN.md) as the reference. Keep DM Sans, Rubik headings, the dotted paper background, 16 dp cards, 10 dp controls and crisp offset shadows. A trail and cabin distinguish Week. A summit flag distinguishes Year. Carry Sorbet, Citrus and Midnight through both. Use the same themed sheets and respect reduced motion and vibration settings.

Scroll back to the week strip to select another date. In [landscape](screenshots/0.2.7/landscape.png), the week strip and Find time sit on the left and the agenda on the right. Let the year grid gain columns as space allows. Prioritize 48 dp targets, readable wrapping and spoken labels for the selected day, conflicts, duration and countdowns.
