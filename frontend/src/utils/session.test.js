import { describe, expect, it } from "vitest";
import { getStoredSession, isSessionValid, saveSession, SESSION_STORAGE_KEY } from "./session";

function sessionWithExpiry(expiration) {
  const payload = btoa(JSON.stringify({ exp: expiration }));
  return { accessToken: `header.${payload}.signature`, user: { role: "ROLE_PATIENT" } };
}

describe("session storage", () => {
  it("restores a session with an unexpired JWT payload", () => {
    const session = sessionWithExpiry(Math.floor(Date.now() / 1000) + 60);
    saveSession(session);
    expect(getStoredSession()).toEqual(session);
  });

  it("discards expired or malformed sessions", () => {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(sessionWithExpiry(1)));
    expect(getStoredSession()).toBeNull();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
    expect(isSessionValid({ accessToken: "invalid", user: { role: "ROLE_PATIENT" } })).toBe(false);
  });
});
