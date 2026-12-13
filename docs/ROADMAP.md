# Peak Calendar roadmap

A checked box means the feature is present in the Android evaluation build. Launch verification and publishing are tracked separately in [RELEASE.md](RELEASE.md). Open refinement items need additional device coverage. The first release prioritizes Android phones, API 26 and above.

## Phase 1 · Google Play launch

### Calendar and productivity

- [x] 1. Save reusable event templates and instantiate them on a new date.
- [x] 2. Display an optional Hijri date with manual adjustment while retaining Gregorian dates.
- [x] 3. Schedule independent reminders per event and preserve delivery state.
- [x] 4. Configure default reminders for newly created events.
- [x] 5. Search titles, notes, preparation notes, locations, dates and journal captions.
- [x] 6. Manage Personal, Work, School and custom calendars, including visibility and color.
- [x] 7. Inherit or override notification defaults by calendar. Preserve existing and imported events.

### Picture journal

- [x] 8. Pick one photograph per day and store a private copy.
- [x] 9. Browse a seven-column monthly photo grid. Keep existing entries under Written notes.
- [x] 10. Save an optional short caption.
- [x] 11. Swipe through dated memories in a full-screen viewer.
- [x] 12. Replace a picture or remove its local copy and caption.
- [x] 13. Export photos and captions to ZIP and preview conflicts before restoration.

### Launch refinements

- [x] 14. Separate navigation, screen headings, event details and secondary actions.
- [ ] 15. Finish [motion, sheet and control consistency checks](../check/README.md) in all palettes.
- [x] 16. Preserve locations and colors on import, preview duplicates and test ICS round trips.
- [ ] 17. Validate reminder delivery, reboot, timezone changes and power saving on physical phones.
- [ ] 18. Benchmark startup and scrolling with large calendars and photo libraries.
- [ ] 19. Check screen reader traversal, large fonts, RTL, and touch targets on small screens.
- [ ] 20. Finish privacy controls and data handling review, publish the policy and validate deletion and export limits.

## Phase 2 · Personalization and automation

- [ ] 21. Switch calendar views on a schedule, with a manual override.
- [ ] 22. Save reusable calendar groups.
- [ ] 23. Combine color, date range and importance filters with current search controls.
- [ ] 24. Search events by participant.
- [ ] 25. Offer Hebrew and Chinese secondary calendars.

## Phase 3 · Sharing and collaboration

Design optional accounts, encryption, key recovery, invitations and revocation before enabling private synchronization. Local data must remain usable offline.

- [ ] 26. Share selected calendars with family and friends.
- [ ] 27. Invite people to shared photo albums.
- [ ] 28. Collaborate on memos attached to events.
- [ ] 29. Publish opt-in appointment booking links with limited availability.
- [ ] 30. Block busy times across linked calendars without revealing event details.
- [ ] 31. Protect synchronized private content with end-to-end encryption and tested key recovery.

## Delivery sequence

Stability and documentation → navigation → picture journal → reminders and calendar ownership → search and templates → Hijri dates → accessibility and performance → Play launch → automation → encrypted collaboration.

Review screenshot previews before major visual revisions. For each milestone, retain an evaluation APK, test results, known limitations and device screenshots.
