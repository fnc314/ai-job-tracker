import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut as firebaseSignOut
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";

const config = window.__firebaseConfig;
const auth = config ? getAuth(initializeApp(config)) : null;

function serializeUser(user) {
  if (!user) return null;
  return JSON.stringify({
    uid: user.uid,
    email: user.email ?? null,
    displayName: user.displayName ?? null,
    photoUrl: user.photoURL ?? null
  });
}

window.__aiJobTrackerAuth = {
  async signInWithGoogleJson() {
    if (!auth) {
      throw new Error("Firebase Web config is not loaded (missing firebase-config.js).");
    }
    const provider = new GoogleAuthProvider();
    const result = await signInWithPopup(auth, provider);
    return serializeUser(result.user);
  },

  async getCurrentUserJson() {
    if (!auth) return null;
    await auth.authStateReady();
    return serializeUser(auth.currentUser);
  },

  async getIdToken(forceRefresh) {
    if (!auth) return null;
    await auth.authStateReady();
    if (!auth.currentUser) return null;
    return await auth.currentUser.getIdToken(Boolean(forceRefresh));
  },

  async signOut() {
    if (!auth) return;
    await firebaseSignOut(auth);
  }
};
