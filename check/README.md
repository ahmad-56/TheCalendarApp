# Peak Calendar · Motion and interaction check

Checked items are in the 0.2.10 evaluation build. Open boxes are follow-up work. The [product roadmap](../docs/ROADMAP.md) tracks the broader feature plan. See [release verification](../docs/RELEASE.md) for the tested build and remaining device coverage.

## Before Phase B · Finding the next action

- [x] **Home**. Replace counts alone with two day lists. Show all-day and timed events from visible calendars, stars, colors and counts. Make the titles readable before a tap. Keep the full sheet a tap away for notes and locations.
- [x] **Calendar navigation**. Preserve the selected date across modes. Show the selected day and the next day side by side in every month. Let Today open the agenda when the current month is already on today.
- [x] **Getting started**. Show Add event beside the heading and Import calendar when there are no visible events. Keep the import preview and system file picker.
- [x] **Journal and Search**. Label Journal and New note. Keep Search as a magnifier and make the Journal date shortcut visible. Follow the finger between screens, restore the original page on cancellation and respect Reduce motion.
- [x] **Event details and reminders**. Use the end time on the last day of an overnight appointment in the day lists, sheet, evening summary and agenda widget when known. Keep the Now bar pinned to Calendar.
- [x] **Month banners**. Give each month its own animated scene. Keep the date readable in all three themes and preserve the Journal slideshow.
- [x] **Widgets**. Center the 1×1 and 2×2 dates, align times with tomorrow’s events, and offer a separate 4×2 seasonal banner. Test the three palettes and local month changes.
- [ ] **Phone review**. Check the swipe with TalkBack, oversized type, gesture navigation and a populated photo library. Check scrolling with a large imported calendar. Confirm people can find the import and event creation actions on first use.

## Phase A · Feedback for everyday actions

1. [x] **Number pop-in** on changed Today and Tomorrow totals, the Now bar countdown and changes to the Year progress percentage. A refresh that keeps the value unchanged stays quiet.
2. [x] **Text swaps** on period navigation, the selected agenda date, Journal month, Today and Tomorrow sheet dates, and the next timed event title. Show the new value immediately and cancel interrupted motion.
3. [x] **Expanding sections** for Settings, file import help, Written notes and extra event fields. Rotate the disclosure arrow and update the expanded state for screen readers.
4. [x] **Drawn check** for successful saves and completed imports. Keep different symbols for errors, deletion and work in progress.
5. [x] **Toast transitions** for entry, replacement and dismissal. Keep one message, the red deletion treatment, Undo and accessible timeouts.
6. [x] **Icon changes** for open sections, search or clear, and the starred event state. The borderless star fills immediately and bounces once. Sweep gold behind the title for 620 ms when starred. Month marks starred dates in gold. Cancel the previous animation on repeat taps. Settings switches keep their standard checked semantics.
7. [x] **Loading and reveal** for the calendar, private Journal thumbnails and slower searches. Show placeholders only when there is work to wait for.
8. [x] **Field-level error feedback** for a missing title, an invalid end date or time and an invalid reminder. Keep the reason readable and bring the affected field into view.

## Week and Year

- [x] **Week** shows seven daily groups and marks event dates with an underline. Tap a date to scroll the page to it or a conflict to inspect its times.
- [x] **Find time** checks visible calendars and opens a draft for 30, 60 or 90 minutes. Conflicts are rechecked before saving.
- [x] **Year** follows the displayed year and lists starred events in Key dates. Back restores the previous Year position.
- [x] **Sheets** use short headings and controls. Calendar scope is available to screen readers.
- [ ] Check both views with TalkBack and physical devices.

## Phase B · Additional polish

**On hold until requested.** The [Week and Year changes](../docs/WEEK-YEAR.md) are separate from Phase B.

| Order when resumed | Scope |
| --- | --- |
| B1 · Journal | Expand the preview into the 4:5 viewer. Follow the finger between memories, preload adjacent images and return to the right tile. |
| B2 · Controls | Preview checkbox checks, the color menu, reminder rows and switch transitions. Verify native accessibility behavior before replacing controls. |
| B3 · Calendar | Try subtle directional seasonal transitions and a Now bar exit that stops accepting taps immediately. |
| B4 · Verification | Check interrupted gestures, rotation, accessibility, reduced motion, performance and all three palettes. |

Preview major visual changes before implementation. Share a tested APK and update the checklist after each approved milestone.

- [x] Replace the star switch with an outline and filled star. Respect the vibration preference on selection.
- [x] Fade the old query when clearing text. Preserve the active filters. Offer **Reset filters** separately.
- [x] Add **Settings → Appearance → Reduce motion**. Keep it independent of vibration and the seasonal banner switch. Respect disabled Android animators.
- [ ] Draw a custom check in template and reminder checkboxes. Review calendar visibility controls separately so checked state and touch targets stay clear.
- [ ] Expand a Journal preview into the 4:5 viewer and return to the correct tile. Test rotation, a missing photo and a changed selection during swipes.
- [ ] Try a directional photo transition between memories without delaying the new date or caption.
- [ ] Preview an animated color dropdown, smoother added reminder rows and a custom settings switch transition. Keep the native controls until the replacements pass accessibility checks.
- [ ] Test a subtle transition between seasonal illustrations and an exit for the Now bar. Expired events must stop receiving taps immediately.

## Phase C · Developer experiments

- [ ] Prototype a small touch-driven 3D tilt on the seasonal banner or a Journal photo. Keep the grid still.
- [ ] Try a gooey plus reveal only if the same button has several genuinely useful actions.
- [ ] Review previews on a phone with reduced motion, large text and all three palettes before promoting experiments.

## Permissions and developer tools

- [x] Ask before opening the photo picker or online map. Android lets the user choose each photo, file or export destination. Cancelling must leave stored content unchanged.
- [x] Put permission information, notification controls and a link to Android app settings in **Settings → Permissions**. Offer exact alarm access on Android 12 and 12L where the user manages that permission.
- [x] Keep the month photo slideshow and the test notification in the debug build.
- [x] Add **Settings → Developer mode → Add event in 20 minutes**. Create one editable local event per tap in a visible calendar, including across midnight. Do not send a test notification automatically.

## Ideas on hold

- **Widget fonts and alignment** — Try drawing DM Sans and Rubik Bold alongside the artwork on Android Canvas at the size each launcher provides. Compare pinned widgets with the previews on Pixel Launcher and Samsung One UI. Keep the live date fields until the prototype passes midnight, reboot and time zone checks and TalkBack reads the full date.
- Confetti is reserved for a possible meaningful Journal milestone. Keep normal saves quiet.
- Revisit avatar groups when calendar sharing exists. Use tap interactions on phones.
- Leave out card stack hover, Learn more hover, animated text reveals, shimmer text and organic shimmer. They compete with dates and event titles.
- Use the star for important events. A second like button would duplicate its purpose.
