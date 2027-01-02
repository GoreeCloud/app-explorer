# App Explorer for Android

The Android app, in Kotlin and Jetpack Compose, for Android 12 and later. **Development version. There is no release.**

| Part | What it does |
| --- | --- |
| `engine` | Plain Kotlin without Android. Checks the signature of a source, reads its list, applies differences, and explains permissions in words |
| `app` | The approved screens, one private database for the lists, and the way from a source to Android's installer |

## How a list is checked

1. `entry.jar` has to be signed with the one certificate whose fingerprint is fixed in [`Rules.kt`](engine/src/main/kotlin/com/goreecloud/appexplorer/engine/Rules.kt). Addresses and keys never come from a downloaded file.
2. The entry must not be older than the one this phone accepted before, not too old, and not from the future.
3. The list, or the difference to the last one, must have exactly the size and SHA-256 that the signed entry names.
4. It is read app by app, so not even the largest list has to fit into memory. Names twice, odd file paths, missing signers and wrong counts are refusals.
5. Everything from one list is stored at once or not at all. If a difference doesn't fit, the whole list is read instead.

A source whose publisher has not updated it for 30 days is hidden. A source with a contradiction is hidden until a whole list proves it right.

## How an app is installed

The installer comes from [App Store](https://github.com/GoreeCloud/app-store/tree/main/android/install), which has it from [APK Installer](https://github.com/GoreeCloud/apk-installer). It gets exactly the listed number of bytes, checks the SHA-256, lets Android read name, version, signer and permissions, and only then hands the file to Android, checked once more on the way. Android always asks the person. Nothing is ever removed.

Permissions that Android itself adds for apps made for older versions are taken from Android's own list. Anything else that the source doesn't name is a refusal.

## What leaves the phone

Requests to the sources that are on: their lists, pictures and app files. They see the phone's internet address. There is no account, no tracking and no server of ours. The list of installed apps stays on the phone. Redirects are not followed, and everything is encrypted.

## Not there yet

- Widgets, tablet details beyond list and page side by side, and a choice of language
- Downloads that go on after Android stops the app
- The language of GoreeCloud, Codi, for the engine. Its bridge to Android isn't qualified
- Mesh, Identity, Open Sync, Wardveil and GoreeShield. None is claimed
- Checks for known security holes. Each app's page says so

## Build and test

Needs JDK 21, Gradle 9.5.0, and the Android SDK with platform 37.1 and build tools 36.0.0.

```sh
cd android
gradle :engine:test          # forged keys, changed lists, rollbacks, broken records
gradle :app:lintDebug :app:assembleDebug
```
