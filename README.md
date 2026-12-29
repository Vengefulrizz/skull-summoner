# Skull Summoner

An Android app: tap the top right corner of the screen 5 times to summon a dark red pixel skull that wanders over whatever you are doing. Tap 5 more times to banish it.

## Releasing an update

Installed apps read `version.json` on `main` and install the file it names if its `versionCode` is higher than their own.

1. Raise `versionCode` and `versionName` in `AndroidManifest.xml`.
2. Put the original `skull.keystore` next to `build.sh` (it is ignored by git; never commit it), set `SKULL_KEY_PASS`, and run `./build.sh path/to/android-all-14.jar`. The jar is `org.robolectric:android-all:14-robolectric-10818077` on Maven Central.
3. Copy `SkullSummoner.apk` to `SkullSummoner-<versionCode>.apk` and point `version.json` at it. Use a new file name each time, so caches cannot serve an old file.
4. Push to `main`. The repository must be public for the app to reach it.
