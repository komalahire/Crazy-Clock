# Crazy Clock

An Android alarm clock that only stops when you get up and finish a short workout in front of the camera. No snooze button.

- **Package:** `com.skdevstudio.crazyclock`
- **Current version:** 0.2.2 (version code 5)
- **Works on:** Android 8.0 (API 26) and above

## What the app does

1. You set an alarm and pick a mission: **squats**, **push-ups** or **jumping jacks**, with 5 to 50 reps.
2. At the alarm time the phone rings, even when it is locked.
3. The ringing stops only after the front camera has counted all your reps. Half reps do not count.

Other things it has:

- 14 original alarm sounds in five groups (gentle, energetic, nature, loud, crazy), plus the phone's own ringtones
- Repeat on chosen days (once, every day, weekdays, weekends, or any mix)
- Volume and label for each alarm
- A first-time setup that asks for your default sound, volume and exercise
- Light, dark and auto themes
- Alarms come back after a phone restart, a time change or an app update

No account, no ads, no server. The camera pictures are read on the phone and thrown away at once. Alarms and settings stay on the device.

## How it is built

| Part | What we used |
|---|---|
| Language | Kotlin |
| Screens | Jetpack Compose with Material 3 |
| Camera | CameraX |
| Body tracking | Google ML Kit pose detection (runs on the phone) |
| Saved data | DataStore with kotlinx.serialization |
| Build | Gradle (Kotlin scripts), version catalog in `gradle/libs.versions.toml` |

### How the rep counting works

ML Kit gives the positions of the body's joints for every camera frame. `RepCounter` turns these into counted reps:

- It counts only when a real, whole person is in view. Every joint the exercise needs must be clearly visible and the body must have sensible proportions, for several frames in a row. This stops a hand or a blurry shape from being counted.
- Each exercise gives a "depth" from 0 (rest) to 1 (full movement), built from two body movements that must both happen.
- A rep counts only when you go all the way down and come all the way back, and it must take a minimum time.
- A blurry frame or two is forgiven. Losing the body for longer cancels the rep in progress.
- The screen tells you what is missing, for example to go deeper or to step back into the frame.

### How the alarm rings on time

- `AlarmScheduler` sets an exact alarm with Android's `AlarmManager`.
- `AlarmReceiver` starts `AlarmService`, a foreground service that plays the sound and vibrates until the challenge is done.
- `AlarmActivity` opens over the lock screen and turns the screen on.
- `RescheduleReceiver` sets the alarms again after a restart, a time or time-zone change, or an app update.

## Folder guide

```
app/src/main/java/com/skdevstudio/crazyclock/
  alarm/        scheduling, the ringing service, the lock-screen activity
  data/         Alarm, Exercise, AlarmSound, Settings and how they are saved
  pose/         camera frame analysis and the rep counter
  ui/           all screens: home, edit alarm, sound picker, onboarding,
                ringing, challenge, settings, theme
app/src/main/res/raw/   the 14 alarm sounds and the success sound (OGG)
app/src/test/           unit tests for alarm times and rep counting
docs/                   privacy policy
store/                  Play Store listing text, icon, feature graphic, screenshots
tools/make_sounds.py    makes the alarm sounds from code
```

## Set up on a new computer

You need Android Studio (with JDK 17) and the Android SDK for API 37.

```bash
git clone https://github.com/komalahire/Crazy-Clock.git
cd Crazy-Clock
```

Open the folder in Android Studio. It makes `local.properties` (the SDK path) by itself.

```bash
./gradlew test            # run the unit tests
./gradlew installDebug    # put a test copy on a phone connected by USB
```

The test copy installs as `com.skdevstudio.crazyclock.test`, so it sits next to the Play Store version on the same phone.

### Release build

A release build needs two things that are **not** in this repository, on purpose:

- `keystore/crazyclock-upload.jks`: the upload key
- `keystore.properties` in the project root, with these four lines:

```
storeFile=keystore/crazyclock-upload.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Keep both in a safe private place. With them in the project:

```bash
./gradlew bundleRelease     # .aab for the Play Store
./gradlew assembleRelease   # .apk files, one for each processor type
```

## Making the alarm sounds again

The sounds are made by a script, so they are our own and need no licence from anyone.

```bash
pip install soundfile numpy
python3 tools/make_sounds.py
```

The files go to `app/src/main/res/raw/`.

## Credits

- Font: Outfit, under the SIL Open Font License (`tools/licenses/Outfit-OFL.txt`)
- Pose detection: Google ML Kit

## Privacy

See [docs/privacy-policy.md](docs/privacy-policy.md).
