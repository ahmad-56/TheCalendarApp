# Peak Calendar · Android release checklist

The current evaluation version is **0.2.15** (version code **17**, package `com.peakcalendar.app`). Keep the package name stable and increment the integer version code for every Play upload. Use a new patch, minor or major display version for published builds. Verify the highest existing Play version code before first upload. The first release optimizes for smartphones without excluding other compatible Android devices.

## Distribution hold · 18 December 2026

The tester reported “Harmful app blocked” on 0.2.13 as well. Keep the downloaded APK and existing app data intact. [Identify the exact file and investigate the warning](SECURITY.md#build-identity-and-remaining-checks) before a production release. The [Hack Club APK](REVIEW.md) is for isolated emulator review only.

## Evaluation evidence · 18 December 2026

### 0.2.15 · Local debug build

- The countdown moves into a solid Month banner beside the seasonal artwork. The date tile and event details settle into place. A ticking clock changes to moving bars at the start. The next countdown remains available when events overlap.
- All 45 unit tests and 15 distinct API 37 emulator checks passed during development. After refining the badge touch area, the final APK passed the banner test and four related checks again. Debug lint reported 0 errors and 35 warnings.
- Verified the installed APK on the emulator and after an in-place USB update on the Galaxy S24 FE. The Play Protect investigation remains open.

### 0.2.14 · Local debug build

- One scrolling row holds the reminder shortcuts. The pencil accepts whole days and weeks. Shared popups set their width before opening. The Now bar moves into the full Month banner and shows Live until the scheduled end.
- All 45 unit tests passed. On API 37, 11 of 12 focused tests passed on the first run. The remaining screenshot test outlasted the save message. It passed after keeping the message visible longer in that test and scrolling the banner offscreen to exercise the floating controls. Debug lint reported 0 errors and 36 warnings.
- Verified the debug APK checksum on the emulator and after an in-place USB update on a Galaxy S24 FE. The Play Protect investigation for the signed build remains open.

### 0.2.13 · Security review and signed test candidate

- **Distribution is on hold.** See the [security review](SECURITY.md) for the reported Play Protect block, archived APK checks, defensive changes and next steps. No Play Protect clearance has been established.
- The local release APK is signed with the existing candidate upload certificate, has debugging disabled and passed signature, checksum and alignment checks. It cannot replace an earlier debug install without losing that installation. Keep the existing app and its data intact.
- The signed bundle SHA-256 is `5658160117e704c932106c0521b3c3e0fc06ed8978f5a150f846d7be74cdb0c2`. The [security review](SECURITY.md) records the APK hashes separately.
- All 40 unit tests passed. Release lint found 0 errors and 35 warnings. On API 37, 58 of 60 tests passed on the first run. The two failures came from launching first-run setup in tests that needed the calendar in focus. Both passed in an eight-test rerun with isolated launch intents. After switching to AndroidX ExifInterface, all 18 focused tests passed, covering imports, photo orientation and metadata, the journal, permissions, the offline map, onboarding and notifications. The full suite has not been repeated on the final build.
- A fresh API 37 install of the signed APK matched the archived SHA-256. Confirmed setup, import preview through the system picker, one test event with reminders off, and the correct local time after a cold restart. This emulator check cannot confirm a Google Play Protect verdict.

### 0.2.12 · First launch and guided practice

- [Onboarding](ONBOARDING.md) runs on first launcher entry. Use **Settings → Developer mode → Replay onboarding** on a debug upgrade. Replay uses a simulated import. The first-run file picker imports real events only after confirmation.
- Verified the installed debug APK against SHA-256 `9203e273cb40b3185ebba84a708ab033abf5c32e33520a7150d2047b2aa7f308`. Its signing certificate matches 0.2.11. All 38 unit tests passed. Lint reported 0 errors and 36 warnings, including two layout editor constructor warnings for the programmatically created onboarding views.
- Walked through a fresh install on API 37, tapped the highlighted date, added a practice event and checked the underline, gold star and return to an empty calendar. The import test uses a synthetic ICS file and checks confirmation and completion. The replay test exercises both branches across activity recreation and checks that the event list stays unchanged.
- All 10 targeted API 37 tests passed across onboarding, permissions and developer tools, launch UI and calendar navigation. Before release, test updates on a physical phone, system document providers, TalkBack, oversized text, reduced motion, month boundaries and the remaining palettes. Keep the full release regression suite as a separate gate.

### 0.2.11 · Calendar navigation

- [Month](screenshots/0.2.11/month.png), [Week](screenshots/0.2.11/week.png) and [Year](screenshots/0.2.11/year.png) show the same selected day with sample events. Use **Settings → Calendar → Default view** to choose a start tab. Verify a fresh launch, a restored session and a date opened from a widget or notification.
- Switch rapidly between all three views. Confirm the navigation row stays put, labels fit and the last tap wins. Repeat with Reduce motion. Try selecting a day across a month boundary in Week. Open **View all** on a busy day and check the date when adding an event. In Year, step forward and back, then use Today to reveal this month.
- App source at `f5afc85`. The debug APK retains the 0.2.10 signing certificate. SHA-256 is `a6ab5167bebb32b520314866776631c0ce7bedb6bddc8c7c2c28432582f7f6d8`.
- All 38 unit tests passed. Lint reported 0 errors and 34 warnings. The installed APK matched the evaluation copy. On API 37 the 55-test suite reported no failures. The Journal banner test skipped because a prior installation had interrupted photo cleanup. It passed in a separate run after resetting the temporary emulator’s app data.
- Verified all three palettes in portrait at 412 dp, in landscape and at 360 dp with 150% text. A 55-event day kept three preview rows and a full-day action. Physical phone, TalkBack and Android 8 checks remain open.

## Evaluation evidence · 16 December 2026

### 0.2.10 · Home screen widgets

- [Sorbet](screenshots/0.2.10/widgets-sorbet.png), [Citrus](screenshots/0.2.10/widgets-citrus.png) and [Midnight](screenshots/0.2.10/widgets-midnight.png) show Android widget renders with sample events. The three original providers retain their IDs. Peak Seasons is a separate 4×2 option.
- Verify that both Today sizes and Peak Seasons open today. Check a month boundary, a timezone change and a palette switch. Resize Tomorrow’s agenda and check its empty state, count, starred event, prep note and link to the full day.
- App source at `5ad2f2a`. The installed APK matched `build/evaluation/0.2.10/Peak-Calendar-0.2.10.apk` and retained the 0.2.9 signing certificate. SHA-256 is `5c7d657111bbc5c21a81d91eb7aaa58dacc8cf5a11d498da096e9ee63e4c158b`.
- All 37 unit tests and 52 Android tests passed on the final build. Lint reported 0 errors and 34 warnings. The API 37 Pixel launcher showed all four widgets. Tapping Peak Seasons opened Today, switching to Midnight changed the home screen art, and Android registered the monthly alarm.
- The Pixel launcher rendered slightly lighter lettering than the app-hosted preview. Check placement on physical phones with different home screen grids before release.

### 0.2.9 · Event sheets and agenda

- Every month shows cards for the selected date and the next day. The [agenda](screenshots/0.2.9/agenda.png) uses the Key dates sheet design and opens [event details](screenshots/0.2.9/summary.png) before editing. [Week](screenshots/0.2.9/scroll.png) scrolls as one page.
- The [compact editor](screenshots/0.2.9/editor.png) keeps Save visible. More options reveals location, color, notes, preparation, extra reminders and templates. The [star](screenshots/0.2.9/star.png) fills on tap. Reduce motion skips the bounce and brief [gold sweep](screenshots/0.2.9/shimmer.png) behind the title. Both the star and × have 48 dp touch targets.
- App source at `3e0e9a9`. The APK at `build/evaluation/0.2.9/Peak-Calendar-0.2.9.apk` matches the isolated emulator install and uses the same signing certificate as 0.2.8. SHA-256 is `eb48ee96739960e4314782013e25b1977e75770c5d5005e5379dca45ada0a745`.
- [Month](screenshots/0.2.9/gold.png) marks starred dates in gold. [Journal](screenshots/0.2.9/journal.png) and [Search](screenshots/0.2.9/search.png) carry a beta label.
- The final build passed 37 unit tests and all 48 Android tests in one run on API 37. Lint reported 0 errors and 38 warnings. Cold start took 2.66 seconds after an earlier timeout during compilation. Check launch time on physical phones before release.

## Evaluation evidence · 15 December 2026

### 0.2.8 · Monthly banners

- Each month has a new animated illustration. See [December in portrait](screenshots/0.2.8/calendar.png) and [January in landscape](screenshots/0.2.8/landscape.png) after crossing into 2027.
- Android rendered all twelve scenes in [Sorbet](screenshots/0.2.8/banners-sorbet.png), [Citrus](screenshots/0.2.8/banners-citrus.png) and [Midnight](screenshots/0.2.8/banners-midnight.png). Run `MonthCoverTest` with `-e saveBanners yes` to save the three sheets to the app’s external files directory.
- All 37 JVM tests and 45 instrumentation tests passed on this build. The API 37 emulator checks included compact layouts, large text, motion and the Journal slideshow. Lint reported 0 errors and 44 warnings. Physical phone, Android 8 and TalkBack checks remain open.
- App source at `ff493b9`. The debug APK at `build/evaluation/0.2.8/Peak-Calendar-0.2.8.apk` matches the emulator install and uses the 0.2.7 signing certificate. SHA-256 is `3460adc233f7d175617c2f9779d20c528462da879169e2b20ac5e50ddf58885d`.

### 0.2.7 · Week and Year

- [Week](screenshots/0.2.7/week.png) shows seven daily agendas. [Find time](screenshots/0.2.7/find-time.png) starts an editable draft. [Overlap details](screenshots/0.2.7/overlap.png) show the shared interval.
- [Year](screenshots/0.2.7/year.png) shows progress and the next starred event. [Key dates](screenshots/0.2.7/key-dates.png) lists the year’s stars in order. The screenshots use sample events in Sorbet.
- App source at `4fb0140`. The debug APK at `build/evaluation/0.2.7/Peak-Calendar-0.2.7.apk` matches the emulator install and the signing certificate from 0.2.6. SHA-256 is `e15735623b9e2b684aa98dec23295eedc4c56f4649bf539e9c06539ec452bb08`.
- Passed 37 JVM tests. All 43 instrumentation tests passed on an isolated API 37 phone before the final landscape spacing adjustment. The final APK passed 5 focused checks in landscape and 7 in portrait, including draft times, date selection, Back, and both home agenda cases. Lint reported 0 errors and 44 warnings. Test physical devices, Android 8 and TalkBack before release.

### 0.2.6 · Today icon

- The [Today card](screenshots/0.2.6/today.png) uses a miniature calendar with the local day number. The Tomorrow illustration and the event counts are unchanged.
- Passed 30 JVM tests and both HomeAgendaTest cases on API 37, including December 31 to January 1 with no events. Lint reported 0 errors and 44 warnings. The full instrumentation suite was last run for 0.2.5.
- The evaluation APK at `build/evaluation/0.2.6/Peak-Calendar-0.2.6.apk` uses the same signing certificate as 0.2.5. SHA-256 is `1c0ff5a169e93041945414c11f493a9bb2e7321dff6ff1c436c7c20e3d49c2eb`.

### 0.2.5 · Two-day agenda and Journal navigation

- App source at `259a1e1`. The evaluation file is `build/evaluation/0.2.5/Peak-Calendar-0.2.5.apk`. Its certificate matches 0.2.4 and its SHA-256 matches the installed APK on the test emulator. SHA-256 is `833fd1c34d10232ea423f092153df10259e200945e35aab7059d0c75d7777a37`.
- Passed 30 JVM tests and 40 Android instrumentation tests on an isolated API 37 emulator. Lint reported 0 errors and 44 warnings. The three additional warnings concern two illustrations created in code and a layout that also hosts the dynamically added Now bar.
- Opened a synthetic ICS file from [the empty calendar](screenshots/0.2.5/empty.png). Confirmed that [two events for today and three for tomorrow](screenshots/0.2.5/calendar.png) appeared in order with their original colors. At [630 × 1320](screenshots/0.2.5/compact.png) the first event title in each column was visible before scrolling.
- Recorded entry into [Journal](screenshots/0.2.5/journal.png) and return by tap and [swipe](screenshots/0.2.5/swipe.png) at 720 × 1600. The local recording is `build/evaluation/0.2.5/Peak-Calendar-Journal.mp4`. Regression coverage includes cancelling partway, reducing motion, keeping the selected date and showing a long title on all three palettes.
- Test physical phones, Android 8, large system text, TalkBack and right-to-left gestures before release. Check motion smoothness with a full month of real photo thumbnails.

## Evaluation evidence · 13 December 2026

### 0.2.4 · Motion, permissions and countdown testing

- App source at `d4eee05`. The debug APK at `build/evaluation/0.2.4/Peak-Calendar-0.2.4.apk` uses the same signing certificate as 0.2.3. SHA-256 is `fc1682a79d683cee45d6ec4832af68d5c9d7ca7c16ffebb4fda62e849f81f7d1`.
- Passed 29 JVM unit tests and 38 Android instrumentation tests on an isolated 720 × 1600 API 37 emulator. Lint reported 0 errors and 41 warnings.
- Tested cancellation and recreation of photo consent, independent search clearing and filter reset, star state after rotation, rapid label changes with reduced motion, and the 20-minute shortcut. The live shortcut test opens Settings from Journal, taps the button, checks the Now bar and reads the new event from SQLite. A fixed-time test crosses New Year’s midnight.
- Visually confirmed the [Permissions panel](screenshots/0.2.4/permissions.png), a notification request and the error notice after denial. Tapping [Add event in 20 minutes](screenshots/0.2.4/developer.png) updated the [Now bar](screenshots/0.2.4/now-bar.png) and Today badge.
- Before release, repeat the [interaction checks](CHECK.md) on physical phones. Include Android 8 photo selection, Android 12 exact alarms, Android 13+ notification denial and re-enabling, online map cancellation, large text and TalkBack.

### 0.2.3 · Journal banner and agenda shortcuts

- The debug APK at `build/evaluation/0.2.3/Peak-Calendar-0.2.3.apk` uses the 0.2.2 signing certificate. SHA-256 is `ff636f6dc09ed41fcf46b91f3c4cf4795bf4da357ae051b59612c5c81b82763f`.
- All 29 unit tests and 32 Android instrumentation tests passed, including an equal-width check for stacked agenda shortcuts. Android lint reported 0 errors and 41 warnings. Device testing used an isolated 720 × 1600 API 37 emulator. Physical phones and older Android versions remain unverified for this build.
- Verified that Month crops Journal photos to the cover, advances automatically and on tap, and updates when photos change. Tested the same month in two different years, removal of the final image and the Week fallback. Confirmed that both agenda shortcuts open the correct tabs and update counts after event changes.
- In Citrus, restored nine sample photos and imported five events. Verified that [the two badges](screenshots/0.2.3/calendar.png) showed two events today and three tomorrow. Checked portrait and landscape, reduced motion and the empty January fallback. The [slideshow switch](screenshots/0.2.3/developer.png) defaults to off.

#### Checks before promoting the experiment

1. Check that a fresh install shows the seasonal illustration. Enable the slideshow in **Settings → Developer mode**, restart and check the displayed month. Verify single-photo and empty months, rapid navigation and the transition back to artwork when switched off.
2. Scroll the banner offscreen and return. Check that turning off motion leaves the banner stationary until tapped. Check landscape, large text and screen reader labels.
3. Compare each badge with its agenda, including multi-day events, hidden calendars, imported events and empty days. Repeat across midnight. Check swipe switching and the separate Today control in the navigation row.

### 0.2.2 · Journal

- The debug APK at `build/evaluation/0.2.2/Peak-Calendar-0.2.2.apk` uses the same signing certificate as 0.2.1. SHA-256 is `1a0573a1cea236e0a4b5d1ad158e79500badd142d81d6d6be43389c5a154c953`.
- Built from the app sources at `eda1f74`. All 29 unit tests and 30 Android instrumentation tests passed, including future photo rejection, writing a future note, activity recreation, thumbnail selection, frame proportions and archive filtering. Android lint reported 0 errors and 41 warnings.
- Tested with a 720 × 1600 API 37 phone emulator in English, Citrus and 1.0 font scale. In the restore preview, nine photos were eligible and one future photo was skipped. Checked the Calendar swipe, date selection, saving a note, thumbnail scrolling, full photo expansion and the pencil menu. [Journal screenshots](screenshots/0.2.2/)
- Repeat on physical phones and older Android versions before launch.

#### Journal regression checks

1. Tap tomorrow, add a written note and rotate the phone. Confirm the selected day and expanded notes survive. The photo picker should be unavailable until the phone reaches that date.
2. Select an earlier date with a photo. Open its preview and move between portrait and landscape images by swiping and by dragging the thumbnail strip. Check that the first and last thumbnails center, the frame stays 4:5 and the date and caption follow the image.
3. Expand a photo to see its full edges. Read a long caption, edit it from the pencil and replace the image. Confirm the caption stays with its date and deleting a photo requires confirmation.
4. Restore a ZIP containing past, duplicate and future dates. Confirm the preview reports skipped photos, preserves existing data on cancellation and applies the chosen conflict policy only to eligible dates.

### 0.2.1 · Navigation

Version 0.2.1 is a local debug APK built from the working tree based on `3673e36`. It uses the same signing certificate as the 0.2.0 evaluation APK. The previous release bundle remains a separate build.

- All 28 Android instrumentation tests passed on a 720 × 1600 API 37 phone emulator with US English and 1.0 font scale. Four new regression tests cover rapid month navigation, swiping back to the selected date, changing a query and opening Settings sections.
- All 29 unit tests passed. Android lint reported 0 errors and 42 warnings, including custom view constructors, accessibility and resource warnings.
- The signed evaluation file is `build/evaluation/0.2.1/Peak-Calendar-0.2.1.apk`. Its SHA-256 is `1adbd4486ecaac57cd9d18a1dc0ae117d13245431008c14b59b0c2a013156703`.
- In Citrus, restored a test archive of nine photos with captions through Settings → Journal, verified the selected photo and date grid, then matched the caption “Night drive” from the magnifier. [Screenshots](screenshots/0.2.1/)
- Repeat the navigation and photo checks on a physical Samsung phone and older Android versions before release.

### Navigation regression checks

1. Select a date in Calendar. Use the book and the horizontal swipe separately. Both should open Journal on the selected date. Move to another month and swipe back. Calendar should still show the original date.
2. Move rapidly from January 31 through February and March and back. The day grid should remain visible, February should select its final day, and March should select the 31st. Thumbnails must stay with their own dates.
3. From Journal, tap the magnifier. Type part of a caption, change the query quickly and clear it. Check that dates, event results and journal results reflect the final query. Back should reopen Journal.
4. In Settings, switch between Calendar, Notifications and Journal. Only one inset panel should be visible. Verify the time control follows the evening switch and the day adjustment follows the Hijri switch. Check the ZIP restore preview from the Journal section.

## Evaluation evidence · 12 December 2026

Version 0.2.0 was built from the working tree based on commit `3673e36`. These results cover the local evaluation build. Keep the open launch gates below until the Play build has passed them.

| Check | Observed result |
| --- | --- |
| Local tests | 29 passed, including leap years, import, export, template duration and search |
| Android instrumentation | 24 passed on an API 37 medium phone emulator, including migration from schema v4, template and reminder rotation, archive conflicts, Undo and widgets |
| Lint | 0 errors, 43 warnings. Review accessibility, resources, layout weights, platform APIs and constructors before launch. |
| Manual inspection | Sorbet and Midnight, portrait and landscape, 160% font scale, system photo picker, caption editing, event creation and filtered search |
| Denied permissions | Cold launch in airplane mode with notification permission denied. The local event and photo caption remained searchable. |
| Artifacts | Debug APK verified with apksigner. Release AAB verified against the local upload certificate with jarsigner. |
| Coverage limits | No physical phones, older platform versions, production Play delivery or longitudinal battery and reliability testing in this run. |

The local copies in `build/evaluation/0.2.0/` are ignored by Git. Preserve the artifacts before cleaning the build directory.

- APK SHA-256 `d3bd2ebbfa0e099561f5b013d27f46a3e5bc514021d1ee89e903fa0887c4fb46`
- AAB SHA-256 `ebb05d276ba2f16bc332864291502e0ad11ced61ddc3d93bfe90d01fd99013c3`

## Build and verify locally

Use JDK 17 or 21 and Android SDK 36. Run from the repository root in PowerShell.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
adb devices
adb -s <emulator-id> install -r -g app/build/outputs/apk/debug/app-debug.apk
adb -s <emulator-id> install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s <emulator-id> shell appwidget grantbind --package com.peakcalendar.app --user 0
adb -s <emulator-id> shell am instrument -w com.peakcalendar.app.test/androidx.test.runner.AndroidJUnitRunner
```

Use a disposable test device. Instrumentation writes and deletes synthetic entries. Check the instrumentation summary for failures even if ADB returns success. The happy path above grants notifications. Test denial separately. Inspect `app/build/reports/lint-results-debug.html` and `app/build/reports/tests/testDebugUnitTest/index.html`. Record the commit, build hash, device/API, font scale, locale, palette and test results with each APK.

### Signing

- Build the production variant with `.\scripts\build-release.ps1`. Set `JAVA_HOME` and first populate Gradle’s offline cache. The wrapper invokes Gradle and verifies the AAB signature against the specified upload alias. To also build a signed test APK, run `.\scripts\build-release.ps1 -IncludeApk`. It checks that the package and signer match and that debugging is disabled.
- On this Windows profile the candidate upload keystore and its Windows-protected password live in `%LOCALAPPDATA%\PeakCalendar\signing`. The script can initialize a fresh key once via `-CreateUploadKey` on an unconfigured machine. Reuse the established upload key for subsequent releases. Never create a replacement for an existing Play registration without the Play reset process.
- For an existing key, provide `PEAK_UPLOAD_STORE` (absolute path), `PEAK_UPLOAD_ALIAS`, `PEAK_UPLOAD_PASSWORD` and optionally `PEAK_KEY_PASSWORD` through a secure environment. Leave secrets out of Git, shell history and build logs. Plain Gradle without key configuration does not create a signed release.
- Record the upload certificate fingerprint and keep an independent protected recovery copy of the keystore and credentials. A DPAPI password file alone is tied to the Windows account and machine. Confirm recovery on a second secure machine before enrollment.
- Inspect `app/build/outputs/bundle/release/app-release.aab`. Verify the version and signer and test the Play-delivered split APKs on the internal track. Debug APKs use a different certificate. [Play App Signing](https://developer.android.com/studio/publish/app-signing)

## Launch gates

- [x] Keep minSdk 26 and targetSdk 36. Recheck [Play target requirements](https://support.google.com/googleplay/android-developer/answer/11926878) at submission.
- [x] Hide developer test controls from release builds. Use app-private storage, picker access and explicit local exports.
- [x] Verify the local upload signature against the candidate key.
- [ ] Back up the upload key and password separately and test recovery.
- [ ] Confirm app ownership and package availability. Configure Play App Signing in Play Console and verify the registered upload certificate.
- [ ] Complete the compatibility matrix below. Resolve blocking regressions, review warnings and run the Play pre-launch report.
- [ ] Publish the [privacy policy](PRIVACY.md) with the correct legal developer identity, monitored contact and effective date. Add its public URL to Play and verify that the in-app policy matches.
- [ ] Complete the [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469) for the actual release binary and all active versions. Inspect map traffic and service terms before declaring collection and sharing.
- [ ] Review and declare restricted [exact-alarm permission use](https://support.google.com/googleplay/android-developer/answer/16558241). The calendar posts user-configured event notifications. Supply the reminder flow as evidence. Recheck the final manifest and remove unsupported uses.
- [ ] Complete target audience, content rating, ads, app access and permission declarations. Confirm distribution countries, price, support details and licenses with the owner.
- [ ] Review [store copy and assets](store/LISTING.md). Collect release-build screenshots with synthetic data and no testing tools.
- [ ] Run an internal Play test followed by closed testing. For [qualifying new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465), maintain 12 opted-in testers continuously for 14 days and apply for production access. Record actual tester feedback and changes.
- [ ] Obtain owner approval for public rollout and monitor crashes, responsiveness and missed reminders.

## Data safety worksheet

| Surface | What to check before submitting |
| --- | --- |
| Calendar, written notes, photos and search | SQLite, app files and preferences stay local. Verify no included SDK sends content off-device. Check backup exclusions on a clean device and an upgrade. |
| Gallery, ICS, ZIP | Android picker access is scoped to chosen files. The user chooses the export provider. Confirm no broad media or storage permission in the merged manifest. |
| Optional map | A tile request transmits the viewed region, IP address and request headers to OpenStreetMap over HTTPS. A viewed region can be tied to a pin. Review location precision, retention, sharing and service-provider status. Verify the [tile policy](https://operations.osmfoundation.org/policies/tiles/) and attribution. |
| Notifications and widgets | Inspect lock screen exposure, channel controls and permission denial. Hiding a calendar preserves its scheduled alerts. |
| Links | Feedback opens GitHub in an external app. Confirm the support destination and warn users about public issues. |

## Compatibility matrix

- [ ] API 26, 30, 31–32, 33, 35, 36 and latest available. Include physical devices and representative small, medium and large phones.
- [ ] Portrait and landscape, rotation during editing and picking, gesture and three-button navigation, all palettes, RTL, 12/24-hour time, font scales up to 200%, TalkBack and keyboard traversal.
- [ ] Offline launch, no notification permission, exact alarms denied, notification channels disabled, battery saver, reboot, clock and timezone changes, DST boundaries and date rollover.
- [ ] Fresh install and upgrades from supported schemas, leap day, week boundaries, hidden calendars, templates, multiple reminders, delivery history, deletion and Undo.
- [ ] ICS and ZIP duplicates, malformed files, overnight events, recurring series, colors, empty calendars, large imports and export round trips.
- [ ] Android photo picker and older document fallback, non-JPEG files, rotation metadata, low space, cancellation, captions, viewer swipe, keep/replace conflicts, invalid ZIPs and interrupted restore. Confirm written notes survive.
- [ ] Benchmark startup, long agenda scrolling, photo grid and rapid search on a lower-memory phone. Verify no stalls or private data in logs.
