# HisabBondhu on iPhone (iOS)

The app now runs on **Android and iOS from one codebase** (Kotlin Multiplatform + Compose Multiplatform).
Every screen, the voice parser, the ledger logic and the database are shared, so both apps look and
behave the same.

## Project layout

```
app/        Android app (MainActivity only – unchanged behaviour, same database & settings files)
shared/     All shared code
  commonMain/   screens, ViewModel, voice parser, Room database, PIN lock, fonts (composeResources)
  androidMain/  Android pieces (speech, SMS, Toast, SharedPreferences) – the original Android code
  iosMain/      iPhone pieces (NSUserDefaults, dates, share sheet, SMS/WhatsApp links, Swift speech bridge)
iosApp/     iPhone app shell (SwiftUI) + Apple Speech bridge + app icon + XcodeGen spec
.github/workflows/build-ios.yml   cloud Mac build (no Mac needed)
```

## Build without a Mac (GitHub Actions)

1. Create a **private** GitHub repository and push this project to it.
2. Open the repository → **Actions** → *Build iOS & Android* → it runs automatically on every push
   (or press **Run workflow**).
3. When it finishes (about 20–40 min the first time), open the run and download the artifacts:
   - **HisabBondhu-unsigned-ipa** → `HisabBondhu-unsigned.ipa`
   - **HisabBondhu-simulator** → app for the iOS Simulator
4. Install the `.ipa` on your iPhone from a Windows PC with **Sideloadly** (or AltStore):
   connect the iPhone by USB, drag the `.ipa` into Sideloadly, sign in with your Apple ID, press Start.
   On the iPhone: *Settings → General → VPN & Device Management* → trust your Apple ID.
   On iOS 16+ also turn on *Settings → Privacy & Security → Developer Mode*.
   - With a **free Apple ID** the app must be re-installed every 7 days.
   - With a paid **Apple Developer account ($99/year)** it lasts a year and can go to TestFlight / App Store.

The workflow also compiles the Android app from the same code, so a red ❌ on either job shows
exactly which file needs attention.

## Build on a Mac (optional)

```bash
brew install xcodegen
cd iosApp && xcodegen generate && open iosApp.xcodeproj
```
Select your team in *Signing & Capabilities* and press **Run**. Xcode compiles the Kotlin code
automatically (build phase "Compile Kotlin (shared module)").

## App Store submission (later)

Needs the paid Apple Developer account. In Xcode: *Product → Archive → Distribute App*.
Bundle ID: `com.aistudio.hisabbondhu.ai` (change in `iosApp/project.yml` if you prefer another).

## What differs on iPhone (Apple platform rules)

| Feature | Android | iPhone |
|---|---|---|
| Due reminder by SMS | Sends directly in the background | Opens Messages with the text filled in; user taps **Send** (Apple doesn't allow background SMS) |
| Voice entry | Google speech (bn-BD) | Apple Speech. If the iPhone has no Bangla speech model, the app says so and the user types instead (the typing box works the same) |
| WhatsApp / Share reminders | Same | Same |
| PIN lock | PBKDF2 PIN, SharedPreferences | Same algorithm (verified byte-for-byte), stored in NSUserDefaults |
| Hide content in Recents | FLAG_SECURE | Not applied (iOS shows the last screen in the app switcher) |
| Status-bar colour on lock screen | Light icons | System default |

Data is **not** shared between an Android phone and an iPhone — each device keeps its own ledger.
