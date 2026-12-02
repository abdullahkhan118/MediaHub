# Day 6: Accounts, Secure Storage and PIN (Android)

**Goal for today:** a local account protected by a PIN, on Android:
- domain: `Account`, `AuthState`, `AuthRepository`, the `CredentialStore` port, and auth use cases,
- `:shared:auth`: `DefaultAuthRepository` and PIN hashing,
- Android: a `CredentialStore` backed by an Android Keystore key,
- the real sign-up / unlock flow, replacing Day 3's UI-only lock screen.

By the end of the day you should understand:
1. why a lock screen that compares strings is **not** security, and what makes it real (a key the OS releases),
2. how to store a PIN: never the PIN, only a salted, slow hash,
3. how the same `CredentialStore` interface will be implemented on iOS with the Keychain (Day 9).

**Timebox:** one day. iOS gets its Keychain implementation on Day 9.

| Block | Time | What |
|---|---|---|
| 1 | 1 h | Read the 📖 items (the OWASP one carefully) |
| 2 | 1.5 h | Domain types, `:shared:auth` module, PIN hashing |
| 3 | 2 h | Android `CredentialStore` (Keystore + DataStore) |
| 4 | 2 h | `AuthViewModel` and the sign-up / unlock screens |
| 5 | 1 h | Experiments, tests, learning log, commit + `day-6` tag |

---

## 1. The threat model in one paragraph

Someone holding your **unlocked** phone, or a backup of the app's files, shouldn't be able to read MediaHub's private data or learn the PIN. A UI check (`if (pin == "1234")`) protects nothing: the data sits in plain files, and the check can be patched out. Protection comes from two things: the PIN is stored only as a **slow, salted hash** (so a stolen file doesn't reveal it), and secrets are encrypted with a key held by the **OS keystore** (non-exportable, hardware-backed where available). README §6.7 says the same: design it as an app lock first.

---

## 2. Domain and modules

```
domain (exported to Swift):
  data class Account(id, displayName, createdAt)
  sealed interface AuthState { NoAccount; Locked(account); Unlocked(account) }   // nested, Rule 20
  interface AuthRepository { val state: StateFlow<AuthState>; suspend fun signUp(name, pin); suspend fun unlock(pin): UnlockResult; fun lock(); suspend fun signOut() }
  interface CredentialStore { suspend fun put(key, bytes); suspend fun get(key): ByteArray?; suspend fun delete(key); suspend fun clear() }   // port: Android today, Swift Day 9
  use cases: SignUpWithPin, UnlockWithPin, Lock, SignOut, ObserveAuthState

:shared:auth (new; like :shared:data — not exported, no Koin):
  internal DefaultAuthRepository(credentialStore, pinHasher, clock)
  internal PinHasher (PBKDF2 via cryptography-kotlin)
  fun authRepository(credentialStore: CredentialStore, clock: Clock = Clock.System): AuthRepository   // factory

:shared:auth androidMain:
  internal AndroidCredentialStore (Keystore AES-GCM key + DataStore)
  fun androidCredentialStore(context: Context): CredentialStore                                     // factory

:shared:di:  implementation(project(":shared:auth"))
  commonMain:  single<AuthRepository> { authRepository(get()) }, factoryOf(::UnlockWithPinUseCase), …
  androidMain: single<CredentialStore> { androidCredentialStore(androidContext()) }
```

Same design as Day 4: implementations `internal`, factory functions return domain interfaces, and only `:shared:di` calls them. `PinHasher` stays fully hidden: the factory builds it, so no caller can pick weaker parameters.

**Why `CredentialStore` is in domain:** Swift implements it on Day 9, so it must be exported (same reason as `StorageInfoProvider`). It deals only in `ByteArray`, so it's still pure Kotlin.

**`UnlockResult`** is sealed: `Success`, `WrongPin(attemptsLeft)`, `LockedOut(until)`. The UI shows each differently.

---

## 3. PIN hashing

| Rule | Why |
|---|---|
| Store **salt + hash + parameters**, never the PIN | A stolen file reveals nothing directly |
| Random 16-byte salt per account | Same PIN on two devices → different hashes |
| A **slow** KDF: PBKDF2-HMAC-SHA256 (or Argon2id if available) | A 4-digit PIN has only 10,000 values; speed is the only defense against brute force of a stolen file |
| Constant-time comparison | Avoid leaking how many bytes matched |
| Attempt counter + lockout | Limits guessing through the UI |

The OWASP cheat sheet gives current PBKDF2 iteration counts (hundreds of thousands for SHA-256). **Measure on a real mid-range phone**: unlock should take well under a second. Store the iteration count with the hash so you can raise it later.

**Library:** `dev.whyoleg.cryptography` 0.6.0 (`cryptography-core` + a provider: `-provider-jdk` on Android, `-provider-apple`/`-provider-cryptokit` on iOS). It's on Maven Central; **check its Kotlin 2.4.21 compatibility in the README/releases before adding it**. If it doesn't support 2.4.21, make `PinHasher` a port too (Android: `javax.crypto` PBKDF2; iOS: CommonCrypto on Day 9).

---

## 4. Android `CredentialStore`

### On Android

- Generate an **AES-256-GCM key in the Android Keystore** (`KeyGenParameterSpec`, purposes encrypt/decrypt, `setIsStrongBoxBacked(true)` when available, falling back if not). The key never leaves secure hardware.
- Encrypt each value (fresh IV per encryption), store `IV + ciphertext` in **DataStore Preferences** (1.3.0).
- **Jetpack `security-crypto` (EncryptedSharedPreferences) is deprecated**: read its release notes; that's why you're building this by hand.
- Backup: exclude the DataStore file from Auto Backup (`dataExtractionRules`); the Keystore key isn't backed up, so restored ciphertext would be undecryptable anyway.

### On iOS (the native way, built on Day 9)

The **Keychain** *is* the secure store: `SecItemAdd` / `SecItemCopyMatching` with `kSecClassGenericPassword`, and accessibility `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` (not in backups, not after a device transfer). Two iOS-only traps: Keychain items **survive app deletion** (clear them on first launch after a reinstall, using a `UserDefaults` flag), and access groups matter for the future Share Extension.

**iOS debt list:** "CredentialStore — Swift, Keychain (Day 9)" and, if needed, "PinHasher — CommonCrypto (Day 9)".

---

## 5. The real lock flow

```
AuthState.NoAccount → Sign-up screen (name + PIN twice)
AuthState.Locked    → Unlock screen (the Day 3 PIN pad, now calling unlock())
AuthState.Unlocked  → the app (App shell)
```

- `App()` (Compose) switches on `AuthState` at the very top, above the tab shell. The lock screen is no longer a destination in Settings.
- Unlocked state lives **in memory only** (`MutableStateFlow` in `DefaultAuthRepository`). A process restart always starts Locked.
- Remove the "⚠️ UI ONLY" demo behavior from `LockScreen.kt`; keep the visuals.

---

## 6. Android vs iOS: today's concepts

| Concern | Android | iOS | Shared |
|---|---|---|---|
| Secret store | Keystore key + encrypted DataStore | Keychain | `CredentialStore` port |
| Hardware backing | StrongBox / TEE | Secure Enclave (for keys) | — |
| Survives uninstall | No | **Yes** (Keychain) — clear on reinstall | — |
| Backups | Exclude via `dataExtractionRules` | `…ThisDeviceOnly` accessibility | — |
| PIN hash | PBKDF2 | PBKDF2 (CommonCrypto) | `PinHasher` |

---

## 7. Experiments

1. **Read your own file.** `adb shell run-as com.horux.mediahub ls files/datastore`, pull the file, look at it. You should see only ciphertext.
2. **Hash timing.** Log how long `PinHasher` takes at 10k, 100k and the OWASP iteration count on your phone and on the emulator.
3. **Wrong PIN 5×.** Watch the lockout. Kill the app: does the lockout survive? Should it?
4. **Delete the key.** Clear the Keystore key (uninstall/reinstall without clearing DataStore via backup restore if you can). What does the app do with undecryptable data? It must not crash.

---

## 8. Test ideas (write with OpenCode)

- `DefaultAuthRepository` with an in-memory fake `CredentialStore` and a fake clock: sign-up → Locked; right PIN → Unlocked; wrong PIN → attempts decrease; N wrong → LockedOut until time passes; sign-out → NoAccount and store cleared.
- `PinHasher`: same PIN + salt → same hash; different salt → different hash; verify uses constant-time compare (test the API, not timing).
- The PIN never appears in anything written to the store (scan the fake store's bytes for the PIN digits).

---

## Common pitfalls

| Symptom | Cause | Fix |
|---|---|---|
| `KeyStoreException` on some devices | StrongBox requested but not present | Try StrongBox, fall back to TEE |
| Decrypt fails after reinstall from backup | Backup restored ciphertext; key not backed up | Exclude the file from backup; treat decrypt failure as "no account" |
| `AEADBadTagException` | Reused or wrong IV | Fresh IV per encryption, stored with the ciphertext |
| PIN in Logcat or crash reports | Logging the input or the state | Never log PINs; `toString()` of state classes must not include them |
| PIN pad state saved in the Bundle | Day 3's `rememberSaveable` for digits | Use `remember` for PIN digits |

---

## Done when

- [ ] A new user can create a PIN and unlock on Android; the PIN survives a restart; the app always starts locked
- [ ] Nothing in app storage contains the PIN or an unencrypted secret
- [ ] Shared tests pass on JVM and the iOS simulator; the framework links
- [ ] iOS debt list updated
- [ ] Committed and tagged `day-6`

**Cut if behind:** lockout timing (keep a simple attempt counter), StrongBox.

## Reading

📖 Before you start
- [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html): salts, KDFs, iteration counts
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore)
- [Security library release notes](https://developer.android.com/jetpack/androidx/releases/security): the security-crypto deprecation

🔧 While building
- [Cryptography (Android)](https://developer.android.com/privacy-and-security/cryptography): recommended algorithms
- [DataStore](https://developer.android.com/topic/libraries/architecture/datastore)
- [cryptography-kotlin](https://github.com/whyoleg/cryptography-kotlin): multiplatform PBKDF2

🔭 Go deeper: [OWASP MASVS](https://mas.owasp.org/MASVS/) (STORAGE, CRYPTO, AUTH), and the iOS side you'll build on Day 9: [Keychain services](https://developer.apple.com/documentation/security/keychain-services), [kSecAttrAccessibleWhenUnlockedThisDeviceOnly](https://developer.apple.com/documentation/security/ksecattraccessiblewhenunlockedthisdeviceonly)

After each 📖 item, write three bullets in your learning log: one thing learned, one Android mapping, one question.
