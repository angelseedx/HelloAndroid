# AGENTS.md

## Cursor Cloud specific instructions

This is a legacy Android "Hello World" app (~2015) using Gradle 2.2.1, Android Gradle Plugin 1.1.1, and `appcompat-v7:22.2.0`.

### Environment prerequisites

- **JDK 8** (`/usr/lib/jvm/java-8-openjdk-amd64`): Required. JDK 9+ is incompatible with Gradle 2.2.1 / AGP 1.1.1.
- **Android SDK** (`/opt/android-sdk`): Must include `platforms;android-21`, `build-tools;22.0.1`, `platform-tools`, and `extras;android;m2repository`.
- **32-bit libraries** (`libc6:i386`, `libstdc++6:i386`, `zlib1g:i386`): Build tools 22.0.1 ships 32-bit `aapt`; without these the build fails silently with "A problem occurred starting process 'command aapt'".
- **Gradle init script** (`~/.gradle/init.gradle`): Injects the local Android Support Repository (`$ANDROID_HOME/extras/android/m2repository`) as a Maven repo. Without this, `com.android.support:appcompat-v7:22.2.0` cannot be resolved since jcenter no longer hosts it.

### Key environment variables

Set these before running Gradle (already in `~/.bashrc`):

```
JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64
ANDROID_HOME=/opt/android-sdk
ANDROID_SDK_ROOT=/opt/android-sdk
```

### Build / Lint / Test commands

| Task | Command | Notes |
|------|---------|-------|
| Build debug APK | `./gradlew assembleDebug` | Output: `app/build/outputs/apk/app-debug.apk` |
| Run lint | `./gradlew lint` | Exits non-zero due to 2 pre-existing lint issues (missing API DB + unused resource). Not a code error. |
| Run unit tests | `./gradlew test` | Passes (no unit test code exists beyond a stub). |

### Gotchas

- `sdkmanager` requires JDK 17+ to run, but the build itself requires JDK 8. Use `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` only when invoking `sdkmanager`.
- The project has no emulator or device tests that can run in this headless environment; `connectedAndroidTest` requires a real device/emulator.
- `jcenter()` in `build.gradle` is read-only/deprecated; the `~/.gradle/init.gradle` workaround is essential for resolving Android Support libraries.
