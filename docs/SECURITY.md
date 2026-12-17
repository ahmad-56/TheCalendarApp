# Peak Calendar security review · 17 December 2026

**Release on hold.** Play Protect showed “Harmful app blocked” for the latest evaluation build, presumed to be 0.2.12. The file from the phone and Google's detection details were unavailable. The local review found no evidence of an added malicious payload. It could neither explain the classification nor establish that a later build would be accepted. Keep Play Protect enabled and stop if it warns. [Google's guidance](https://developers.google.com/android/play-protect/warning-dev-guidance)

## What changed in 0.2.12

- Compared the checked-in onboarding change at `fc41908` with `66ad9a6` and the three archived debug APKs for 0.2.10 through 0.2.12. The package, debug certificate, SDK targets, permissions and set of 1,544 classes outside Peak's namespace matched. The tutorial added no SDK or network endpoint. First-run import uses the existing system document picker.
- Rebuilt 0.2.12 offline. All 137 extracted entries, including all four DEX files, matched the archived build by filename and SHA-256. ZIP packaging differed. The whole-file hashes were different. This comparison covers the archived file only.
- The four local APKs from 0.2.10 through 0.2.13 passed signature, ZIP header, entry overlap, duplicate-name and CRC checks. No bundled native library or secondary APK was found.
- The four runtime JARs matched Maven Central downloads. The bundled Leaflet JS and CSS matched Leaflet 1.9.4. Queries for Kotlin stdlib 2.2.10, JetBrains annotations 13.0, biweekly 0.6.8, vinnie 2.0.2 and Leaflet 1.9.4 returned no known matches in [OSV](https://osv.dev/) on the review date. This is a point-in-time dependency check. The Gradle wrapper JAR matched the official checksum.

## Defensive changes in 0.2.13

These changes address risks found during review. None was established as the trigger.

- Check Android's read or write grant before opening a selected content URI. Cap calendar text per event and across recurrence expansion. Re-encode restored journal photos before saving them. This can slightly reduce image quality.
- Replace the platform photo metadata reader flagged by lint on older Android devices with [AndroidX ExifInterface 1.4.2](https://developer.android.com/jetpack/androidx/releases/exifinterface). Its AAR and the annotation-jvm 1.8.1 and jspecify 1.0.0 JARs matched the publishers' downloads. Queries for these versions returned no OSV matches.
- Restrict the optional map to a bundled page and HTTPS map tiles. Remove the JavaScript interface, limit messages to the map's origin and validate coordinates and status. Block cleartext, file and content access. [Android WebView guidance](https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges)
- Keep storage diagnostics in debug builds. Exclude the optional welcome name from autofill. Mark event notifications private. Allow Android to defer the agenda widget refresh while asleep. Fall back to an inexact alarm if exact access is revoked.
- Pin the Gradle distribution checksum and verify that the release APK has the intended package, one expected signer and debugging disabled. [Gradle checksums](https://gradle.org/release-checksums/)

## Permission review

| Permission | User-facing purpose |
| --- | --- |
| INTERNET | Optional OpenStreetMap tiles in the journal after confirmation |
| POST_NOTIFICATIONS | Event reminders and optional evening agenda |
| RECEIVE_BOOT_COMPLETED | Restore locally scheduled alerts and refresh widgets after reboot |
| SCHEDULE_EXACT_ALARM through API 32 | Precise calendar alerts where Android grants special access |
| USE_EXACT_ALARM on supported versions | User-selected calendar notifications. Confirm eligibility in Play Console under [Google Play's exact alarm policy](https://support.google.com/googleplay/android-developer/answer/16558241) |

## Build identity and remaining checks

| Local APK | SHA-256 |
| --- | --- |
| 0.2.12 debug · reported version | `9203e273cb40b3185ebba84a708ab033abf5c32e33520a7150d2047b2aa7f308` |
| 0.2.13 release · test candidate | `05cbf8ca37111b62482cab1a53fc610a348f998c89e5e0de61ca76f35e528c36` |

1. Compare the original phone file with the archived APK using SHA-256 without installing it. If it differs, preserve the actual file and investigate the transfer path.
2. If the evidence supports an appeal, use the exact flagged APK with [Google Play Protect's appeal form](https://support.google.com/googleplay/android-developer/contact/protectappeals). Get explicit approval before sending a build. Standard [VirusTotal submissions](https://docs.virustotal.com/docs/how-it-works) can be shared with others. Nothing was submitted.
3. Test the candidate only on a separate test device or emulator. The release certificate differs from the debug certificate, so Android cannot update that install in place. Uninstalling would erase local data. Calendar and photo exports omit some information, including written notes. [Android app signing](https://developer.android.com/studio/publish/app-signing)
4. Complete the [release checks](RELEASE.md) including Play-delivered testing before distribution. A signature and a successful local install do not establish Play Protect clearance.
