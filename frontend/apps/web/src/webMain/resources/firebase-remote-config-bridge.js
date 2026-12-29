import { initializeApp, getApps } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getRemoteConfig,
  fetchAndActivate as firebaseFetchAndActivate,
  getString as firebaseGetString
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-remote-config.js";

const config = window.__firebaseConfig;
let remoteConfig = null;

if (config) {
  const app = getApps().length > 0 ? getApps()[0] : initializeApp(config);
  remoteConfig = getRemoteConfig(app);
  remoteConfig.settings.minimumFetchIntervalMillis = 3600000;
  remoteConfig.defaultConfig = {
    nav_back_stack_behavior: "DEDUPLICATE",
    theme_seed_color_hex: "#2F5597",
    app_icon_variant: "ORIGINAL"
  };
}

window.__aiJobTrackerRemoteConfig = {
  async fetchAndActivate() {
    if (!remoteConfig) return false;
    return await firebaseFetchAndActivate(remoteConfig);
  },

  getString(key) {
    if (!remoteConfig) return null;
    const val = firebaseGetString(remoteConfig, key);
    return val && val.length > 0 ? val : null;
  }
};
