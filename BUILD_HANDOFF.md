# Trinity Phone Upgrade — Build Handoff

## Summary of Changes

### 1. In-Call Audio Routing & Hold/Resume
* **`app/src/main/java/com/sarim/trinity/call/CallAudioRouting.kt`** (new): Pure-JVM audio route model (`CallAudioRouteType`, `CallAudioEndpointOption`, `CallEndpointSnapshot`) and route normalisation for both API 26–33 (`CallAudioState`) and API 34+ (`CallEndpoint`), plus speaker-toggle fallback priority (`Bluetooth -> Wired headset -> Earpiece`).
* **`app/src/main/java/com/sarim/trinity/call/TrinityInCallService.kt`**:
  * Added API 34+ `CallEndpoint` callbacks (`onCallEndpointChanged`, `onAvailableCallEndpointsChanged`, `onMuteStateChanged`) alongside API 26–33 `CallAudioState` / Bluetooth device handling.
  * Added `CallUi.audioEndpoints`, `CallUi.activeAudioEndpoint`, `TrinityInCallService.selectAudioRoute(optionId)`, `TrinityInCallService.hold(on)`, and `TrinityInCallService.toggleHold()`.
  * Preserved `LiveCall.speaker` and `TrinityInCallService.speaker(on)` / `toggleSpeaker()` compatibility for notification controls.
* **`app/src/main/java/com/sarim/trinity/call/CallNotifier.kt`**: Displays active hold / non-earpiece audio route status on the ongoing call notification and handles `ACTION_HOLD` in `CallActionReceiver`.
* **`app/src/main/java/com/sarim/trinity/call/InCallActivity.kt`**:
  * Added **Hold / Resume** control tile and smart **Audio / Speaker** control (one-tap toggle when only Earpiece + Speaker exist; opens `InkSheet` audio picker when Bluetooth or Wired Headset is connected).
  * Added safe modulo accent indexing and `statusBarsPadding()` / `navigationBarsPadding()` for Android 15 (targetSdk 35) edge-to-edge compliance.
* **`app/src/main/AndroidManifest.xml`**: Declared optional `android.permission.BLUETOOTH_CONNECT` for reading connected Bluetooth device labels on API 31–33 (guarded safely if not granted).

### 2. T9 Smart Dialling & Search
* **`app/src/main/java/com/sarim/trinity/data/T9.kt`** (new): Pure-JVM ITU E.161 T9 engine with accent folding, tiered ranking (exact number > name prefix > word boundary > number prefix > initials > name substring > number substring), and exact character highlight index mapping.
* **`app/src/main/java/com/sarim/trinity/ui/screens/DialpadScreen.kt`**:
  * Wired live T9 contact and recent-call suggestions with character-level match highlighting and one-tap call buttons.
  * Fixed suggestion-tap bug that previously appended instead of replacing the dialpad number.
* **`app/src/main/java/com/sarim/trinity/data/Search.kt`** & **`SearchScreen.kt`**: Added T9 name matching for 3+ digit T9 queries in `Search.calls()` and `Search.contacts()` (preserving all existing `Search.rank()` rules) plus T9 match highlighting in `SearchScreen`.
* **`app/src/main/java/com/sarim/trinity/ui/screens/CallsScreen.kt`** & **`ContactsScreen.kt`**: Enabled inline T9 filtering and safe accent indexing.
* **`app/src/main/java/com/sarim/trinity/MainActivity.kt`**: Consumed `dialRequests` and `threadRequests` once processed and handled bare `ACTION_DIAL` intents without a `tel:` URI.

### 3. Unit Tests
* **`app/src/test/java/com/sarim/trinity/call/CallAudioRoutingTest.kt`** (new)
* **`app/src/test/java/com/sarim/trinity/data/T9Test.kt`** (new)
* **`app/src/test/java/com/sarim/trinity/data/SearchTest.kt`** (extended with T9 search tests)

## Local Build & Verification

Gradle / `kotlinc` are not installed in the packaging sandbox, so run the following locally with JDK 17 and Android SDK 35:

```bash
./gradlew testDebugUnitTest assembleDebug
```

### On-Device Checks
1. Set Trinity as default Phone app; place/receive a call and verify **Hold / Resume**, **Mute**, **Keypad**, and **Audio Output** switching (Earpiece, Speaker, Bluetooth headset, Wired headset).
2. Open the dialpad and type T9 digits (e.g., `254` for "Ali") to verify ranked suggestions, highlight spans, row-tap fill (replaces field), and quick-call button.
3. Verify inline T9 filtering in **Calls**, **Contacts**, and **Search**.
