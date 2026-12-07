export const SUPER_SERVICE_DEFAULTS = Object.freeze({
  ORG_ID: "super_service_kolkata",
  ADMIN_EMAIL: "superservice.kolkata@gmail.com",
  COMPANY_NAME: "Super Service",
  TAGLINE: "Debt and Facility Management",
  REGISTERED_OFFICE: "2/H/26, Bipra Das Street, Kolkata-700009",
  GSTIN: "19GOAPS4314R1Z7",
  PHONE: "6290242480",
  EMAIL: "superservice.kolkata@gmail.com",
});

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-superser-ff9eee36-3565-4ea1-8abd-e9b9facee082";

const DEFAULT_WEB_FIREBASE_CONFIG = Object.freeze({
  apiKey: "AIzaSyCFAkmtLh6AQhh89xlHdOiGqd8D3Kw96NU",
  authDomain: "atomic-quasar-383316.firebaseapp.com",
  projectId: "atomic-quasar-383316",
  storageBucket: "atomic-quasar-383316.firebasestorage.app",
  messagingSenderId: "590725843870",
  appId: "1:590725843870:web:superservicewebapp",
});

const STORAGE_KEY = "ss_web_firebase_config_override";

export function getFirebaseConfig() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return { ...DEFAULT_WEB_FIREBASE_CONFIG };
    const parsed = JSON.parse(raw);
    return {
      ...DEFAULT_WEB_FIREBASE_CONFIG,
      ...Object.fromEntries(
        Object.entries(parsed).filter(([, v]) => typeof v === "string" && v.trim() !== "")
      ),
    };
  } catch {
    return { ...DEFAULT_WEB_FIREBASE_CONFIG };
  }
}

export function saveFirebaseConfigOverride(override) {
  window.localStorage.setItem(STORAGE_KEY, JSON.stringify(override));
}

export function clearFirebaseConfigOverride() {
  window.localStorage.removeItem(STORAGE_KEY);
}

export function isAdminEmail(email) {
  return String(email || "").trim().toLowerCase() === SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL;
}
