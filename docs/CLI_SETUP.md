# Termboard — CLI setup from zero

Everything here is terminal-only: no Android Studio required.
Verified against `compileSdk 35`, `minSdk 26`, Gradle 8.11.1, JDK 17.

Replace `arena/d131fad8-codeboard` with your branch if needed.

---

## 0. Clone the repo

```bash
git clone https://github.com/johnjg75dev/codeboard.git
cd codeboard
git switch arena/d131fad8-codeboard
```

---

## 1. Install JDK 17

The build targets Java/Kotlin 17 (`jvmTarget = "17"`). Newer JDKs work for AGP 8.9,
but 17 is what CI uses.

**macOS (Homebrew)**

```bash
brew install --cask temurin@17
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

**Debian / Ubuntu**

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
```

**Fedora**

```bash
sudo dnf install -y java-17-openjdk-devel
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
```

**Arch**

```bash
sudo pacman -S --needed jdk17-openjdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
```

**Windows (PowerShell, winget)**

```powershell
winget install EclipseAdoptium.Temurin.17.JDK
# then point Gradle at it, e.g. in gradle.properties:
#   org.gradle.java.home=C:\\Program Files\\Eclipse Adoptium\\jdk-17.0.13.11-hotspot
```

Verify:

```bash
java -version    # expect 17.x
echo $JAVA_HOME
```

---

## 2. Install the Android SDK command-line tools

```bash
export ANDROID_HOME="$HOME/Android/Sdk"          # macOS: "$HOME/Library/Android/sdk"
mkdir -p "$ANDROID_HOME/cmdline-tools"
cd "$ANDROID_HOME/cmdline-tools"

curl -fsSL -o tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q tools.zip
mv cmdline-tools latest        # sdkmanager requires the "latest" folder name
rm tools.zip
```

macOS build of the same package:
`commandlinetools-mac-11076708_latest.zip` · Windows: `commandlinetools-win-11076708_latest.zip`

Environment (append to `~/.zshrc` / `~/.bashrc`):

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
```

Reload and accept licenses:

```bash
source ~/.zshrc          # or: source ~/.bashrc
sdkmanager --licenses    # type y for every prompt
```

Install exactly what this project needs:

```bash
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

Optional — an emulator to run it on:

```bash
sdkmanager "emulator" "system-images;android-35;google_apis;x86_64"
```

---

## 3. Point Gradle at the SDK

Gradle finds the SDK through `ANDROID_HOME`, or through `local.properties`
(which is git-ignored). Writing it explicitly is the most reliable:

```bash
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
```

Check:

```bash
cat local.properties
```

---

## 4. Build

```bash
# debug APK (fastest way to see it compile)
./gradlew :app:assembleDebug

# unit tests (17 of them)
./gradlew :app:testDebugUnitTest

# release profile: R8 + resource shrinking, AAB for Play Store
./gradlew :app:assembleRelease :app:bundleRelease

# everything CI does, in one shot
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# override the version without editing the build file
./gradlew :app:assembleRelease -PappVersionName=7.1.0 -PappVersionCode=70100
```

Outputs:

| artifact | path |
|---|---|
| debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| release APK | `app/build/outputs/apk/release/app-release.apk` |
| Play bundle | `app/build/outputs/bundle/release/app-release.aab` |

On Windows use `gradlew.bat` instead of `./gradlew`.

If Gradle complains the wrapper jar is missing:

```bash
gradle wrapper --gradle-version 8.11.1
```

---

## 5. Create a release signing key

`keytool` ships with the JDK, so this works anywhere Java 17 is installed.
Run it **outside** the repo (a keystore must never be committed):

```bash
mkdir -p ~/keystores

keytool -genkeypair -v \
  -keystore ~/keystores/termboard-release.jks \
  -alias termboard \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storetype PKCS12 \
  -dname "CN=Termboard, OU=Mobile, O=Alphabit Labs, L=Rocklin, ST=California, C=US"
```

You will be prompted for a **keystore password** and a **key password**
(PKCS12 uses the same value for both — just press Enter at the second prompt).

Check what you made:

```bash
keytool -list -v -keystore ~/keystores/termboard-release.jks -alias termboard
```

Back it up — losing this key means you can never update the app on the Play Store:

```bash
cp ~/keystores/termboard-release.jks ~/keystores/termboard-release.backup.jks
```

### 5a. Place it for local builds — `key.properties`

The build reads `key.properties` from the **repository root** (git-ignored):

```bash
cat > key.properties <<EOF
storeFile=$HOME/keystores/termboard-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=termboard
keyPassword=YOUR_KEY_PASSWORD
EOF

chmod 600 key.properties
```

`storeFile` may be absolute (recommended) or relative to the repo root.
Confirm it is ignored:

```bash
git check-ignore -v key.properties    # should print a .gitignore rule
git status --short                    # must NOT list key.properties
```

### 5b. Or use environment variables instead

Same four values, no file:

```bash
export RELEASE_STORE_FILE="$HOME/keystores/termboard-release.jks"
export RELEASE_STORE_PASSWORD='YOUR_STORE_PASSWORD'
export RELEASE_KEY_ALIAS=termboard
export RELEASE_KEY_PASSWORD='YOUR_KEY_PASSWORD'
./gradlew :app:assembleRelease
```

Precedence: environment variable first, then `key.properties`.
If a keystore file **and** all four credentials are present, the release build is signed;
otherwise the release APK is produced **unsigned** (never silently debug-signed).

Verify the signature:

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

---

## 6. Put the key in GitHub Actions

The release workflow expects four repository secrets. Base64 the keystore first:

**Linux**

```bash
base64 -w0 ~/keystores/termboard-release.jks > /tmp/keystore.b64
```

**macOS** (no `-w0`)

```bash
base64 -i ~/keystores/termboard-release.jks | tr -d '\n' > /tmp/keystore.b64
```

**Windows (PowerShell)**

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\keystores\termboard-release.jks")) |
  Set-Content -NoNewline C:\temp\keystore.b64
```

Upload them (prompts for each value):

```bash
gh secret set RELEASE_KEYSTORE_BASE64 --body "$(cat /tmp/keystore.b64)"
gh secret set RELEASE_STORE_PASSWORD
gh secret set RELEASE_KEY_ALIAS
gh secret set RELEASE_KEY_PASSWORD
```

Or pipe straight from the file:

```bash
gh secret set RELEASE_KEYSTORE_BASE64 < /tmp/keystore.b64
```

Verify and clean up:

```bash
gh secret list
shred -u /tmp/keystore.b64 2>/dev/null || rm -f /tmp/keystore.b64
```

---

## 7. Run the app

### 7a. Physical device

```bash
adb devices                       # authorise the "Allow USB debugging" prompt
./gradlew :app:installDebug
adb shell am start -n com.alphabitlabs.termboard.debug/.MainActivity
```

Enable the keyboard over adb (the debug build has the `.debug` suffix, but the
service class name stays in the base namespace):

```bash
adb shell ime list -s
adb shell ime enable com.alphabitlabs.termboard.debug/com.alphabitlabs.termboard.ime.TermboardIME
adb shell ime set    com.alphabitlabs.termboard.debug/com.alphabitlabs.termboard.ime.TermboardIME
```

Release build, for comparison (package without the suffix):

```bash
adb shell ime enable com.alphabitlabs.termboard/com.alphabitlabs.termboard.ime.TermboardIME
adb shell ime set    com.alphabitlabs.termboard/com.alphabitlabs.termboard.ime.TermboardIME
```

Switch back to the system keyboard:

```bash
adb shell ime set com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME
```

### 7b. Emulator

```bash
avdmanager create avd \
  -n termboard-35 \
  -k "system-images;android-35;google_apis;x86_64" \
  --device "pixel_6"

$ANDROID_HOME/emulator/emulator -avd termboard-35 -no-snapshot &
adb wait-for-device
./gradlew :app:installDebug
adb shell ime enable com.alphabitlabs.termboard.debug/com.alphabitlabs.termboard.ime.TermboardIME
adb shell ime set    com.alphabitlabs.termboard.debug/com.alphabitlabs.termboard.ime.TermboardIME
```

### 7c. Just sideload the release APK

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n com.alphabitlabs.termboard/.MainActivity
```

---

## 8. Ship a release

```bash
git tag v7.0.0
git push origin v7.0.0
```

That triggers `.github/workflows/release.yml`, which builds the release profile and
publishes `Termboard-7.0.0.apk`, `Termboard-7.0.0.aab` and `checksums.txt`.

Or dispatch it manually with a custom version:

```bash
gh workflow run "Termboard Release" \
  -f version=7.1.0 \
  -f prerelease=false \
  -f draft=false

gh run watch
gh release view v7.1.0
```

---

## 9. Quick troubleshooting

| symptom | fix |
|---|---|
| `SDK location not found` | `printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties` |
| `Unsupported class file major version` | wrong JDK — `export JAVA_HOME` to 17 |
| `Failed to install … build-tools` | `sdkmanager --install "build-tools;35.0.0"` after accepting licenses |
| release APK is `-unsigned` | keystore missing/incomplete — check `key.properties` or the four env vars |
| IME not in `ime list -s` | use the `.debug` package id, full component path as shown above |
| `./gradlew: Permission denied` | `chmod +x gradlew` |
| Gradle can't reach `dl.google.com` | corporate proxy — set `systemProp.https.proxyHost` in `gradle.properties` |
| `key.properties` shows in `git status` | it must not — check `.gitignore` contains `key.properties`, `*.jks`, `*.keystore` |
