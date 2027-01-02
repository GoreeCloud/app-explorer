# App Explorer — Android preview evidence

Document revision: rev.2 | Edition: 0.1.0 (development evidence) | Last edited: 2027-01-02T12:45:00+00:00 | Status: Development | Location: docs/ANDROID-EVIDENCE.md

Author self-review only, not an independent review. Previews 0.1.0-dev.1 and 0.1.0-dev.2, signed with a test key. No release.

## On a real phone, Android 17, January 2, 2027
- Installed, started, and updated in place over an earlier build. Choices and lists stayed.
- From an empty start, all 15 sources were read: 6,251 different apps. The last and largest list, F-Droid with 5,302 apps, was done after 56 seconds.
- Highest memory seen while reading: about 245 MB. The host reference needed about 820 MiB for one difference.
- Seen and compared with the approved drawings: the three setup steps, Discover, search, an app page, Library, Updates, Sources, settings, two tips, light and dark.
- Pressing Install without Android's permission stops before any download and explains the switch. **No app was installed on the phone as a test.**

## Automatic tests
- Engine, 14 tests: forged, missing and changed signatures, added files, changed and cut lists, age, future, rollback, two entries for one time, differences, falling back to the whole list, a second address, broken records, strict JSON, and the choice of a version for a phone.
- Installer rules on the build computer, and the installer itself with made-up apps on emulators with Android 12 and 15 in hosted CI. That includes Android's real question, updates with kept data, strangers' keys, changed files and missing permission.
- The database on the same emulators: one app from several sources, the 30-day rule, sources that are off, contradictions, failed changes, differences and filters.
- Android lint: no errors. It found one call that would have failed on Android 12, which was fixed.

## Not tested
A live publisher difference on a phone, installing a real app from a source, the daily check and its message, a tablet, a screen reader, large text, less movement, battery use, and a phone without internet.

## Screenshots, 0.1.0-dev.2, January 2, 2027
- In the lists of 15 sources and one optional source, 5,242 of 6,260 apps have screenshots for phones, and 15 only for tablets. The others have none to show.
- 657 pictures have names that an address can't carry as they are. Eight of them, chosen at random, were loaded with an encoded address, and all had the listed hash.
- Seen on a real phone, Android 17, light theme: upright and wide screenshots, the large view and swiping, those of another source with its name, and an app without any.
- Not seen: the dark theme, a broken connection while they load, and pictures turned off.
