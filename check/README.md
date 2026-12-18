# Peak Calendar · Motion and interaction check

Phase A covers the main calendar through 0.2.15. Open boxes are follow-up work. The [product roadmap](../docs/ROADMAP.md) tracks the broader feature plan. See [release verification](../docs/RELEASE.md) for the tested build and remaining device coverage.

## Distribution hold · 18 December 2026

- [x] Record the repeated “Harmful app blocked” warning on the signed 0.2.13 build and recheck the archived APK signatures.
- [ ] Compare the original phone download with the archived SHA-256, investigate the classification and resolve it before distribution. See the [security review](../docs/SECURITY.md).
- [ ] Verify the resolution on a separate compatible phone with Play Protect enabled.

## Before Phase B · Finding the next action

- [x] **Home**. Replace counts alone with two day lists. Show all-day and timed events from visible calendars, stars, colors and counts. Make the titles readable before a tap. Keep the full sheet a tap away for notes and locations.
- [x] **Calendar navigation**. Preserve the selected date across modes. Show the selected day and the next day side by side in every month. Let Today open the agenda when the current month is already on today.
- [x] **Getting started**. Use the plus button beside the agenda and show Import calendar when there are no visible events. Keep the import preview and system file picker.
- [x] **Journal and Search**. Use labeled book and magnifier icons in the calendar header. Keep the Journal date shortcut visible. Follow the finger between screens, restore the original page on cancellation and respect Reduce motion.
- [x] **Event details and reminders**. Use the end time on the last day of an overnight appointment in the day lists, sheet, evening summary and agenda widget when known. Keep the Now bar pinned to Calendar.
- [x] **One-tap editing**. Tap the Now bar title or an event row to edit. Keep the agenda on the arrow and swipe up. Float compact Scout messages above the countdown and let the last event scroll clear.
- [x] **Event editor**. Expand colors and calendars in place, group optional fields and add a scrolling reminder ruler. Offer a 30-minute default in onboarding and Settings.
- [x] **Longer reminders**. Swipe one row for minute, hour, day and week presets. Tap the pencil to type a day or week count. Keep the preview and scheduled time consistent across clock changes.
- [x] **Popup placement**. Set the width before opening so the sheet slides up without shifting sideways.
- [x] **Live Month banner**. Carry the countdown into the full banner, show Live through the event's end, and restore the scene afterward. Keep the compact bar available offscreen. Offer an Appearance switch and respect Reduce Motion.
- [x] **Banner arrival**. Settle the date and event details into a solid panel beside the seasonal illustration. Switch from a ticking clock to a moving Live indicator. Keep the next countdown visible during an ongoing event.
- [x] **Month banners**. Give each month its own animated scene. Keep the date readable in all three themes and preserve the Journal slideshow.
- [x] **Widgets**. Center the 1×1 and 2×2 dates, align times with tomorrow’s events, and offer a separate 4×2 seasonal banner. Test the three palettes and local month changes.
- [ ] **Phone review**. Check the swipe with TalkBack, oversized type, gesture navigation and a populated photo library. Check scrolling with a large imported calendar. Confirm people can find the import and event creation actions on first use.

## Phase A · Part 1 · Feedback for everyday actions

1. [x] **Number pop-in** on changed Today and Tomorrow totals, the Now bar countdown and changes to the Year progress percentage. A refresh that keeps the value unchanged stays quiet.
2. [x] **Text swaps** on period navigation, the selected agenda date, Journal month, Today and Tomorrow sheet dates, and the next timed event title. Show the new value immediately and cancel interrupted motion.
3. [x] **Expanding sections** for Settings, file import help, Written notes and extra event fields. Rotate the disclosure arrow and update the expanded state for screen readers.
4. [x] **Drawn check** for successful saves and completed imports. Keep different symbols for errors, deletion and work in progress.
5. [x] **Toast transitions** for entry, replacement and dismissal. Keep one message, the red deletion treatment, Undo and accessible timeouts.
6. [x] **Icon changes** for open sections, search or clear, and the starred event state. The borderless star fills immediately and bounces once. Sweep gold behind the title for 620 ms when starred. Month marks starred dates in gold. Cancel the previous animation on repeat taps. Settings switches keep their standard checked semantics.
7. [x] **Loading and reveal** for the calendar, private Journal thumbnails and slower searches. Show placeholders only when there is work to wait for.
8. [x] **Field-level error feedback** for a missing title, an invalid end date or time and an invalid reminder. Keep the reason readable and bring the affected field into view.

## Phase A · Part 2 · Main calendar

- [x] Keep a shared navigation row and slide one selection pill across Month, Week and Year. Fit all labels at the default font size.
- [x] Add Settings → Calendar → Default view for fresh launches. Preserve open sessions and explicit destinations.
- [x] Keep the five-row Month calendar and align its loading state with the finished layout.
- [x] Show seven compact days in Week with one expanded day, up to three events and access to the full agenda.
- [x] Keep Find time, conflicts and event details accessible in portrait and landscape.
- [x] Put Year progress in the banner, condense Key dates and show twelve square month cards with up to six weeks each. Mark the current month with a dot and today with a circle.
- [x] Keep the logo and Peak lettering aligned. Show the actual date beside the Month and Week agendas even after selecting another day.
- [x] Give starred events a gold background and star while preserving each calendar’s color.
- [x] Check rapid switches, 55 events on one day, the three palettes, 150% text, rotation and the APK on an emulator.
- [ ] Check TalkBack, navigation and performance on physical phones.

## Phase O · Onboarding

The [first-run flow](../docs/ONBOARDING.md) is independent of Phase B. New installs start setup on launcher entry. Existing users can replay it in debug builds.

- [x] **O1 · Visual review**. Preview the illustrated setup screens, tutorial and both endings in Sorbet.
- [x] **O2 · Setup**. Connect first weekday, optional name and confirmed ICS or ZIP import. Respect skip, saved state and upgrades.
- [x] **O3 · Tutorial**. Highlight tomorrow in Month, reveal the sample event and star it. Finish on the imported agenda or Today. Try both paths under Settings → Developer mode → Replay onboarding.
- [ ] **O4 · Verification**. Finish phone and accessibility checks, including TalkBack, reduced motion, all three palettes and duplicate imports.

## Phase B · Journal, Search, Settings and polish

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
- [ ] Preview smoother added reminder rows and a custom settings switch transition. Keep the native switches until the replacements pass accessibility checks.
- [ ] Test a subtle transition between seasonal illustrations and an exit for the Now bar. Expired events must stop receiving taps immediately.

## Phase C · Release verification

- [ ] Exercise all flows, fix regressions and validate upgrades on the supported Android versions.
- [ ] Complete accessibility, privacy, performance and reliability checks on physical phones.
- [ ] Finish the [Google Play checklist](../docs/RELEASE.md) and testing tracks.

## Developer experiments on hold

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
