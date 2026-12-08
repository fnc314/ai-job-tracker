# Implementation Plan: Web Google Auth Integration (Firebase `signInWithPopup`)

**Status:** Completed  
**Date:** 2026-12-08  
**Target:** frontend  
**Harness:** Antigravity  
**Model:** gemini-4-neon  
**Session:** dd24c906-e6ef-4870-96d0-40d67645c1eb  

---

## 1. Executive Summary & Goals

Integrate Google Sign-In on the Web targets (`jsMain` and `wasmJsMain`) using Firebase Auth's official Web SDK (`signInWithPopup` + `GoogleAuthProvider`) via a lightweight `window.__aiJobTrackerAuth` ESM bridge.

All shared MVI/DI plumbing (`SignInViewModel`, `AuthRepositoryImpl`, `CoreAuthModule`) is already wired for Web. Only 4 platform stubs remain:

- `frontend/core/auth/src/jsMain/kotlin/dev/fnc314/aijobtracker/frontend/core/auth/JsAuthTokenProvider.kt`
- `frontend/core/auth/src/wasmJsMain/kotlin/dev/fnc314/aijobtracker/frontend/core/auth/WasmJsAuthTokenProvider.kt`
- `frontend/features/sign-in/data/src/jsMain/kotlin/dev/fnc314/aijobtracker/frontend/features/signin/data/PlatformSignInHandler.js.kt`
- `frontend/features/sign-in/data/src/wasmJsMain/kotlin/dev/fnc314/aijobtracker/frontend/features/signin/data/PlatformSignInHandler.wasmJs.kt`

## 2. Architecture & Design Principles

- **Shared ESM Bridge (`window.__aiJobTrackerAuth`):** Exposing 4 Promise-returning functions (`signInWithGoogle()`, `getCurrentUser()`, `getIdToken(forceRefresh)`, `signOut()`) on `window.__aiJobTrackerAuth` keeps `jsMain` and `wasmJsMain` Kotlin interop minimal, avoids bundling Node/Firebase polyfills into Kotlin/Wasm, and leverages Firebase Web SDK's built-in IndexedDB session persistence and automatic ID token refresh.
- **Gitignored Config Hygiene:** Firebase Web config (`firebaseConfig`) is loaded from the gitignored config file (`firebase-config.js`, with `firebase.js.example` providing the template) so real project keys are never committed.

## 3. Proposed Changes & Implementation Steps

### Web Bridge (`frontend/apps/web`)

1. **[NEW] `frontend/apps/web/src/webMain/resources/firebase-auth-bridge.js`**
   - Import `initializeApp` (`firebase/app`) and `getAuth`, `GoogleAuthProvider`, `signInWithPopup`, `signOut` (`firebase/auth`) from Firebase's official CDN ESM (`https://www.gstatic.com/firebasejs/...`).
   - Initialize Firebase with `window.__firebaseConfig` (or exported `firebaseConfig`) and attach `window.__aiJobTrackerAuth` with `signInWithGoogle()`, `getCurrentUser()`, `getIdToken(forceRefresh)`, and `signOut()`.
2. **[MODIFY] `frontend/apps/web/src/webMain/resources/index.html`**
   - Load `firebase-auth-bridge.js` (`<script type="module" src="firebase-auth-bridge.js"></script>`) before `webApp.js`.
3. **[MODIFY] `frontend/apps/web/firebase.js.example`** (and local `firebase.js`)
   - Export `firebaseConfig` (or assign `window.__firebaseConfig`) cleanly for the module bridge.

### Token Providers (`frontend/core/auth`)

4. **[MODIFY] `JsAuthTokenProvider.kt` (`jsMain`) & `WasmJsAuthTokenProvider.kt` (`wasmJsMain`)**
   - Await `window.__aiJobTrackerAuth.getIdToken(forceRefresh)` and return `String?`.

### Sign-In Handlers (`frontend/features/sign-in/data`)

5. **[MODIFY] `PlatformSignInHandler.js.kt` (`jsMain`) & `PlatformSignInHandler.wasmJs.kt` (`wasmJsMain`)**
   - Implement `signIn()`, `getCurrentUser()`, and `signOut()` by awaiting `window.__aiJobTrackerAuth` and mapping the JS object (`uid`, `email`, `displayName`, `photoUrl`) into `Result<UserAccount>` / `UserAccount?`.

## 4. Verification Plan & Testing Checklist

- `./gradlew -p frontend :apps:web:jsBrowserDevelopmentWebpack :apps:web:wasmJsBrowserDevelopmentWebpack --quiet`
- `mise run detekt`
- Manual verification in Chrome at `http://localhost:8080` (`mise run frontend:web:js:dev`):
  1. Click **Sign in with Google**, complete popup, verify authenticated state.
  2. Verify backend API calls include `Authorization: Bearer <idToken>`.
  3. Reload page and verify session persists via `getCurrentUser()`.
  4. Click **Sign out** and verify session clears.

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-08/024700_web-google-auth-integration.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
- [x] Cut minor release `5.6.0` via `mise run release 5.6.0`
