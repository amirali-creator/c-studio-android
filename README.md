# C Studio — Native Android Project (Kotlin + Jetpack Compose)

Standalone high-contrast dark C IDE built with **Kotlin 2.0 + Jetpack Compose**, designed for landscape tablets such as **Xiaomi Pad 7** with physical keyboard, mouse, and touch support.

---

## Option A: Build the `.apk` WITHOUT a PC (GitHub Actions — works right from Xiaomi Pad 7!)

This project includes `.github/workflows/build-apk.yml` (plus a visible non-hidden copy named `GITHUB_WORKFLOW_build-apk.yml` at the project root, because Android/Xiaomi/macOS file managers hide folders starting with `.`).

1. Create a new empty repository on [GitHub](https://github.com/new) (e.g., `c-studio-android`).
2. Extract `CStudio-Android-v1.0.zip` and upload the contents of `CStudio-Android/` to your repo.
3. If your file manager skipped the hidden `.github` folder when uploading:
   - In GitHub, click **Add file → Create new file**, enter `.github/workflows/build-apk.yml` as the filename, paste the contents of `GITHUB_WORKFLOW_build-apk.yml`, and click **Commit changes**.
4. Open the **Actions** tab in your GitHub repository → select **Build C Studio APK** → wait ~2 minutes.
5. Download the **`CStudio-v1.0-arm64-debug-apk`** artifact, unzip `app-debug.apk`, and install it directly on your Xiaomi Pad 7.

---

## Option B: Build the `.apk` in Android Studio

1. Open **Android Studio Ladybug (2024.2+)** with JDK 17.
2. Click **Open** and select this `CStudio` folder.
3. Wait for Gradle sync to finish.
4. Go to **Build → Build Bundle(s) / APK(s) → Build APK(s)** (or run `gradle assembleDebug`).
5. Find your APK at: `app/build/outputs/apk/debug/app-debug.apk`.

---

## Bundling ARM64 Clang/LLVM for 100% Offline On-Device C Compilation

Android 10+ enforces W^X (`noexec` on `filesDir`). C Studio is pre-configured with `android:extractNativeLibs="true"` and `useLegacyPackaging = true` so companion ARM64 toolchain binaries can execute natively:

1. Place your ARM64 `clang` binary as:
   `app/src/main/jniLibs/arm64-v8a/libclang.so`
2. Place C standard library headers & sysroot (`include/`, `lib/`) inside the app's `files/toolchain/sysroot/` directory.
3. `CToolchainRunner.kt` automatically detects `nativeLibraryDir/libclang.so` and compiles multi-file `.c` projects offline with selectable C90 / C99 / C11 / C17 / C23 standards and interactive `stdin` support.
