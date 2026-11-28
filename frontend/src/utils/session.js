export const SESSION_STORAGE_KEY = "smartcare.session";
export const SESSION_EXPIRED_EVENT = "smartcare:session-expired";

function decodePayload(token) {
  const payload = token.split(".")[1];
  if (!payload) return null;

  try {
    const base64 = payload.replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(window.atob(base64));
  } catch {
    return null;
  }
}

export function isSessionValid(session, now = Date.now()) {
  if (!session?.accessToken || !session?.user?.role) return false;
  const payload = decodePayload(session.accessToken);
  return Number.isFinite(payload?.exp) && payload.exp * 1000 > now;
}

export function getStoredSession() {
  const stored = sessionStorage.getItem(SESSION_STORAGE_KEY);
  if (!stored) return null;

  try {
    const session = JSON.parse(stored);
    if (isSessionValid(session)) return session;
  } catch {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }

  sessionStorage.removeItem(SESSION_STORAGE_KEY);
  return null;
}

export function saveSession(session) {
  sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
}

export function clearSession() {
  sessionStorage.removeItem(SESSION_STORAGE_KEY);
}
