# Day 9: iOS 2 — Swift Implementing Kotlin Interfaces

> **On hold (2026-12-02).** The project runs the shared Compose UI on iOS for now, and SwiftUI work is parked until the hybrid phase. Keep this guide as reference. Before using it, re-check versions and the iOS setup (`MainViewController`, umbrella wrappers).


**Goal for today:** pay off the iOS debt list. Each shared port gets a **Swift** implementation, injected into Koin at startup:
- `StorageInfoProvider` → `FileManager` volume capacities
- `CredentialStore` → the Keychain
- `BiometricAuth` → `LocalAuthentication` + Keychain access control
- (`PinHasher` → CommonCrypto, only if Day 6 made it a port)
- Room on iOS: the library survives a restart

By the end of the day you should understand:
1. how a Kotlin `interface` looks in Swift (an Objective-C protocol), and what that means for `suspend` and `ByteArray`,
2. the Keychain's model: items, classes, accessibility, access control,
3. when to implement a port in Swift vs in Kotlin/Native `iosMain`.

**Timebox:** one day.

| Block | Time | What |
|---|---|---|
| 1 | 1 h | Read the 📖 items; read the protocols in `Shared.h` |
| 2 | 45 min | `StorageInfoProvider` in Swift (the warm-up) |
| 3 | 2.5 h | `CredentialStore` with the Keychain |
| 4 | 1.5 h | `BiometricAuth` with Face ID |
| 5 | 1.5 h | Room on iOS check, comparison experiment, learning log, commit + `day-9` tag |

---

## 1. A Kotlin interface in Swift

| Kotlin | In `Shared.h` / Swift | Consequence |
|---|---|---|
| `interface StorageInfoProvider` | `protocol StorageInfoProvider` | A Swift `final class X: StorageInfoProvider` conforms |
| `suspend fun storageInfo(): StorageInfo` | `func storageInfo(completionHandler: @escaping (StorageInfo?, Error?) -> Void)` (and an `async` form) | Swift implements the **completion-handler** signature; check the exact name in the header |
| `ByteArray` | `KotlinByteArray` | Convert to/from `Data` with a small helper (byte loop, or `memcpy` via `usingPinned` in a Kotlin `iosMain` helper) |
| `Long` | `Int64` | |
| A thrown error | `Error` in the completion handler | Kotlin side sees an exception only if declared with `@Throws` |

**Tip:** keep ports Swift-friendly: few methods, simple types. If `ByteArray` conversion is painful, a Kotlin `iosMain` helper (`fun ByteArray.toNSData()`, `fun NSData.toByteArray()`) exported through the umbrella keeps Swift clean.

### Injection

Day 8's `initKoin(platform: IosPlatform)` receives the Swift objects:

```swift
@main struct iOSApp: App {
    init() {
        KoinKt.doInitKoin(platform: IosPlatform(
            storage: AppleStorageInfoProvider(),
            credentials: KeychainCredentialStore(),
            biometrics: FaceIdBiometricAuth()))
    }
    // …
}
```

(`init` is a reserved word in Swift, so Kotlin's `initKoin` may appear as `doInitKoin`; check the header.)

---

## 2. `StorageInfoProvider` (warm-up)

```swift
let values = try URL.homeDirectory.resourceValues(forKeys: [
    .volumeTotalCapacityKey,
    .volumeAvailableCapacityForImportantUsageKey,
])
```

`volumeAvailableCapacityForImportantUsage` is what iOS's own Settings shows (it counts purgeable space). Return it as `StorageInfo(totalBytes:availableBytes:)`. Settings and Home on iOS now show real numbers.

---

## 3. `CredentialStore` with the Keychain

### The Keychain model

| Concept | Keychain | Android equivalent |
|---|---|---|
| A stored secret | An **item** (`kSecClassGenericPassword`) identified by `kSecAttrService` + `kSecAttrAccount` | A DataStore entry encrypted with a Keystore key |
| Add / read / update / delete | `SecItemAdd`, `SecItemCopyMatching`, `SecItemUpdate`, `SecItemDelete` (C APIs taking dictionaries, returning `OSStatus`) | `Cipher` + DataStore |
| When it's readable | `kSecAttrAccessible…`: use **`kSecAttrAccessibleWhenUnlockedThisDeviceOnly`** | Keystore `setUnlockedDeviceRequired` |
| In backups / device transfer | `…ThisDeviceOnly` → **no** | Excluded via `dataExtractionRules` |
| Survives app deletion | **Yes** | No |

### Implementation notes

- One `service` string (e.g. the bundle ID); `account` = the `CredentialStore` key.
- `put`: try `SecItemUpdate`; on `errSecItemNotFound`, `SecItemAdd`.
- `get`: `kSecReturnData: true`, `kSecMatchLimit: kSecMatchLimitOne`; `errSecItemNotFound` → `nil`.
- `clear`: `SecItemDelete` with only the class + service.
- **Reinstall trap:** on first launch (a `UserDefaults` flag that's missing), call `clear()`. Otherwise a reinstalled app "remembers" an account whose local data is gone.
- **Every `OSStatus` matters:** map non-success codes to errors instead of ignoring them.

---

## 4. `BiometricAuth` with Face ID

- `availability()`: `LAContext().canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error:)` and `biometryType` (`.faceID` / `.touchID`).
- **Key-bound unlock (matches Android's CryptoObject):** store the unlock secret as a Keychain item with `SecAccessControlCreateWithFlags(…, kSecAttrAccessibleWhenUnlockedThisDeviceOnly, .biometryCurrentSet, …)`. Reading it (`SecItemCopyMatching` with an `LAContext` in `kSecUseAuthenticationContext`) shows Face ID; success returns the secret, cancel returns `errSecUserCanceled`.
- `.biometryCurrentSet`: enrolling a new face invalidates the item, exactly like `setInvalidatedByBiometricEnrollment`.
- **Info.plist:** add `NSFaceIDUsageDescription`, or the app crashes on first use.
- The simulator can simulate Face ID: Features → Face ID → Enrolled / Matching Face.

---

## 5. Room on iOS

The `iosMain` builder from Day 5 now runs in the app: add, delete, kill the app, reopen. Check where the file lives (print the path) and that it's in a directory that's **not** synced to iCloud if it shouldn't be (`isExcludedFromBackup` resource value, or Application Support + exclusion).

---

## 6. Swift vs Kotlin/Native `iosMain`: the comparison experiment

Implement `StorageInfoProvider` a second time in the umbrella's `iosMain`, in Kotlin, using `platform.Foundation.NSFileManager` / `NSURL` resource values.

| | Swift implementation | Kotlin `iosMain` implementation |
|---|---|---|
| Language | Swift, Apple docs map 1:1 | Kotlin calling ObjC APIs (`NSURL.resourceValuesForKeys(…, error = …)`) |
| Errors | `try`/`catch` | `memScoped { alloc<ObjCObjectVar<NSError?>>() }` |
| Testable from | XCTest | `iosTest` with `kotlin.test` |
| Good for | Complex Apple APIs, Swift-only APIs (CryptoKit, SwiftData) | Simple Foundation calls; keeps everything in Kotlin |

Write which you'd choose for each port, and why (README §4 asks you to learn both).

---

## 7. Experiments

1. **Header reading.** Find the three protocols in `Shared.h`. How did `suspend` and `ByteArray` come through?
2. **Reinstall.** Create an account, delete the app, reinstall. Without the first-launch `clear()`, what happens?
3. **New face.** Simulator: Features → Face ID → re-enroll. Does biometric unlock still work?
4. **Lock screen + Keychain.** Lock the simulator (⌘L) and try to read the item from a background task. Which accessibility value makes it fail?

---

## 8. Test ideas

- Kotlin: nothing new for the shared code; it's already covered with fakes.
- Optional XCTest: `KeychainCredentialStore` round trip (put → get → delete → get == nil) on the simulator.

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| Swift "does not conform to protocol" | Implemented the `async` form instead of the completion-handler form (or wrong label) | Copy the exact signature from `Shared.h` |
| `errSecDuplicateItem` (-25299) | `SecItemAdd` on an existing item | Update first, add on not-found |
| `errSecInteractionNotAllowed` (-25308) | Reading while the device is locked | Expected with `WhenUnlocked…`; read only in the foreground |
| Crash on Face ID | Missing `NSFaceIDUsageDescription` | Add it to Info.plist |
| Account "comes back" after reinstall | Keychain survives deletion | First-launch `clear()` |

---

## Done when

- [ ] Every port on the iOS debt list has a Swift (or deliberate `iosMain`) implementation, injected through `initKoin`
- [ ] Storage numbers are real on iOS; the library survives a restart on iOS
- [ ] The comparison experiment's conclusion is in the learning log
- [ ] Committed and tagged `day-9`

**Cut if behind:** the comparison experiment; the biometric part moves to Day 10 (the PIN works without it).

## Reading

📖 Before you start
- [Interoperability with Swift/Objective-C](https://kotlinlang.org/docs/native-objc-interop.html): interfaces, `suspend`, errors
- [Keychain services](https://developer.apple.com/documentation/security/keychain-services)
- [Logging a user into your app with Face ID or Touch ID](https://developer.apple.com/documentation/localauthentication/logging-a-user-into-your-app-with-face-id-or-touch-id)

🔧 While building
- [kSecAttrAccessibleWhenUnlockedThisDeviceOnly](https://developer.apple.com/documentation/security/ksecattraccessiblewhenunlockedthisdeviceonly)
- [LocalAuthentication](https://developer.apple.com/documentation/localauthentication) and [NSFaceIDUsageDescription](https://developer.apple.com/documentation/bundleresources/information-property-list/nsfaceidusagedescription)
- [FileManager](https://developer.apple.com/documentation/foundation/filemanager) and [volumeAvailableCapacityForImportantUsageKey](https://developer.apple.com/documentation/foundation/urlresourcekey/volumeavailablecapacityforimportantusagekey)
- [Room (Kotlin Multiplatform)](https://developer.android.com/kotlin/multiplatform/room): the iOS builder

🔭 Go deeper: [Expected and actual declarations](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html) (the other way to reach platform APIs) and [OWASP MASVS](https://mas.owasp.org/MASVS/) (STORAGE).

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
