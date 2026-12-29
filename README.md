# Skull Summoner

An Android app: tap the top right corner of the screen 5 times to summon a dark red 3D skull that wanders over whatever you are doing. Tap 5 more times to banish it.

## The skull

The app draws the skull live with OpenGL ES 3. `art/bake.py` builds the model, `assets/skull.bin`, from the skull bones and teeth of BodyParts3D (STL files from [Kevin-Mattheus-Moerman/BodyParts3D](https://github.com/Kevin-Mattheus-Moerman/BodyParts3D)). `art/render.py` and `art/pack.py` make the icons.

To see the real shaders and model on a computer, run `build.sh`, then `node test/look.js . look.png` (needs Playwright).

> BodyParts3D, (c) The Database Center for Life Science licensed under CC Attribution-Share Alike 2.1 Japan

The model and icons are adaptations of that work (simplified, colored, lit and rendered) and are shared under the same license, [CC BY-SA 2.1 JP](https://creativecommons.org/licenses/by-sa/2.1/jp/deed.en).

## Releasing an update

Installed apps read `version.json` on `main` and install the file it names if its `versionCode` is higher than their own.

1. Raise `versionCode` and `versionName` in `AndroidManifest.xml`.
2. Put the original `skull.keystore` next to `build.sh` (it is ignored by git; never commit it), set `SKULL_KEY_PASS`, and run `./build.sh path/to/android-all-14.jar`. The jar is `org.robolectric:android-all:14-robolectric-10818077` on Maven Central.
3. Copy `SkullSummoner.apk` to `SkullSummoner-<versionCode>.apk` and point `version.json` at it. Use a new file name each time, so caches cannot serve an old file.
4. Push to `main`. The repository must be public for the app to reach it.
