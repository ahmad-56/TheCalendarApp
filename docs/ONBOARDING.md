# Peak Calendar · First run

Phase O · Development after 0.2.13 · 18 December 2026

## Implemented behavior

On the welcome screen, Scout waves twice and blinks in the December scene. The three-second greeting plays once per setup or developer replay. Returning from the import choice or recreating the screen keeps Scout still. Peak’s Reduce motion preference and Android’s disabled animator setting both select the still pose. The controls work immediately.

On the first launcher entry, Peak checks Android’s install and update times to avoid interrupting existing installations. Widget and reminder destinations bypass setup. After Skip or completion, normal launches go to the configured view. Continue saves the first weekday and default reminders for new events. The starting reminder is 30 minutes before the event. Clear all selections to turn defaults off. Developer replay never changes these settings. The optional name only lives in the current flow and its Android recreation state.

On a fresh install, select an ICS or ZIP file through Android. Review the new, duplicate and skipped counts before confirming. The tutorial temporarily displays a practice event through the live Month grid. After the lesson, **Show imported events** opens the imported date in the agenda. **Open my calendar** returns to Today after starting fresh.

In debug builds, **Settings → Developer mode → Replay onboarding** uses sample import counts and a temporary week start. The replay returns to the calendar without changing events, alerts or preferences. Setup uses the December illustration from the approved design. Month keeps its normal seasonal banner.

## Original design

**First success** — Someone can point to their next plan on the calendar and open it. Someone starting empty can add a plan or leave the calendar empty. No account required.

### The flow

| Moment | What the person sees | What Peak does |
| --- | --- | --- |
| 1 · Welcome to Peak | A seasonal fox peeks over the current month. “What should we call you?” Optional first name. “My week starts on” defaults to the device setting. **Continue** or **Skip setup**. | Reorder a sample week immediately. Use the name once in the handoff, then discard it. Only the weekday choice becomes a preference on Continue. Skip opens Today with defaults. |
| 2 · Bring your plans? | **Import calendar** and **Start fresh**. “You can import later in Settings.” | Open Android’s file picker only on request. Both paths lead to the same short lesson. |
| 3 · Try a date | One skippable popup above Month. In a small example week, tomorrow pulses once. “Tap tomorrow.” | Tapping reveals the Tomorrow card. With an import, show how to open a sample plan. Starting fresh, offer **Add event** with a prefilled example. |
| 4 · See it on the calendar | “Coffee with Sam · 10 AM” slides into Tomorrow. Its date gets an underline. **Star event** turns the date gold and adds a star beside the title. | Keep the result visible until **Open my calendar**. No timers, sample writes or reminder prompts. A single sentence explains each change. |
| 5 · Your calendar | If imported, **Show next event** selects the next visible imported date and opens its agenda. Otherwise show Today with **Add event**. | With no upcoming import, offer the latest visible imported date or Today. Respect hidden calendars. Only a real Save creates a new event. Never put sample coffee on the actual calendar. |

**Import details.** Explain “Peak copies events once. Changes elsewhere won’t sync.” Use the existing ICS or ZIP preview with new, duplicate and skipped totals. Show Personal as the destination and explain that reminders start off. Require explicit confirmation. Cancellation returns to the choice. If nothing can be added, offer another file or Continue. After successful import, Back must never rerun the transaction. Skipping the lesson keeps confirmed events.

**Visual direction.** Two airy setup screens, then one standard Peak popup. Reuse the monthly artwork, DM Sans, palette colors, outlined buttons and current star feedback. Reveal the agenda over about 240 ms. Reduce motion or disabled Android animation shows each result immediately. Keep taps optional with a persistent skip action. Announce changes for TalkBack, give controls 48 dp targets and pair color with text. Leave Journal, Search, widgets, Week and Year for discovery after setup. Ask for notifications only when a reminder needs them.

## Delivery

1. **O1 · Review.** Walk both paths in Developer mode. The prototype simulates import, uses a sample week and exits back to Settings. Review full-screen artwork and the transition to Month before wiring first launch.
2. **O2 · Setup.** Connect the weekday preference and real import preview. Distinguish new installs from upgrades. Keep completion local. Skip and finish suppress future prompts. Resume interrupted setup at a safe step, without reopening a picker or retrying writes. Explicit widget and reminder destinations take priority.
3. **O3 · Lesson and handoff.** Use Month’s actual date and agenda components for the demonstration. Bind the final action to real imported dates or the empty calendar. Preserve the debug replay as an isolated simulation.
4. **O4 · Acceptance.** Test fresh, skipped, resumed and upgraded installs, both branches, invalid and duplicate files, a hidden Personal calendar, month rollover and process recreation. Verify no sample events, alarms or changed preferences after replay. Check three palettes, large type, RTL, TalkBack, motion off and a physical phone. Observe whether someone can open or create an event unassisted.

## References

[Duolingo’s first lesson](https://blog.duolingo.com/what-is-implicit-learning/) gives learners something to do immediately. Peak borrows the interaction by letting a tap reveal a day’s plans. [Google Calendar’s import guide](https://support.google.com/calendar/answer/37118?hl=en) distinguishes copying from ongoing sync. Peak should make that clear before file selection.
