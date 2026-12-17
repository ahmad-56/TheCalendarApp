# Peak Calendar privacy policy · draft for review

**Scope** — Android build 0.2.13. Before publication, identify the responsible developer, add a monitored privacy contact and effective date, and publish this document at a stable public URL.

## What stays on the phone

The optional name you enter during setup is used for the welcome message. Android can keep it in the temporary screen state if setup is interrupted. Peak does not add it to your calendar or create an account.

When the app opens on today, event titles and times for today and tomorrow are visible below the month. Hide calendars in Settings → My calendars to exclude their events from this view.

In debug builds, you can choose to display your Journal photos in the calendar banner. Anyone who can see the open calendar can then see those images. The slideshow is off by default and uses local photos without additional gallery access.

Peak stores your events, calendars, templates, notification choices, search history, journal notes, optional pins, photos and captions in app-private storage. The app works without an account. It contains no advertising or analytics SDK. The calendar, search and journal can be used offline. Android automatic app backup and transfer are disabled in this build.

Peak asks before opening the photo picker for each addition or replacement. When you select a picture, Peak creates an oriented JPEG copy and a small preview. Peak also creates new JPEG copies when restoring a photo archive. This removes embedded metadata and can reduce image quality. The original archive stays unchanged. Peak requests access to the selected image through Android’s picker. It does not ask for broad gallery access. Deleting the copy leaves the original in your gallery.

## When data can leave the device

- The optional map in **Written notes** requests tiles from OpenStreetMap after you confirm that you want to open it. Those requests disclose the network address and requested map area to the tile service. The area can correspond to a saved pin. No device location permission is requested. [OpenStreetMap Foundation privacy policy](https://osmfoundation.org/wiki/Privacy_Policy)
- Opening feedback or privacy links launches another app or browser. Its own privacy practices apply. A GitHub issue can be public. Avoid including personal event details.
- Android’s document picker writes exports wherever you choose, including cloud-backed file providers. Exports are unencrypted. Peak does not run its own cloud sync service.
- Notification text and widget content can be visible on the lock screen or home screen. Change notification visibility in Android settings and remove widgets as needed.

## Control and retention

Use **Settings → Permissions** to review how Peak handles photos and files, control notifications and open Android settings. On Android 12 and 12L, you can manage precise alarm access here. In developer builds, the 20-minute test event stays in the selected calendar until you delete it.

Peak keeps local data until you remove it or clear the app’s storage. Delete events or entries in their editors, remove photos in the viewer and clear history in **Settings → Privacy**. For a complete reset, open Android app settings and clear storage. This removes local data including notes and preferences. It cannot remove files you exported elsewhere.

An ICS export contains visible events. A photo ZIP contains images and captions. Neither is a complete device backup. Keep separate copies of anything you need before uninstalling. Review any files before sharing them.
