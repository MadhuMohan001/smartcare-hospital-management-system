import { describe, expect, it } from "vitest";
import axiosInstance from "./axiosInstance";
import { getApiErrorMessage } from "../utils/apiErrors";
import { saveSession } from "../utils/session";

function makeSession() {
  const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 600 }));
  saveSession({ accessToken: `header.${payload}.signature`, user: { role: "ROLE_PATIENT" } });
}

describe("axiosInstance", () => {
  it("attaches the stored access token to requests", async () => {
    makeSession();
    let requestConfig;
    await axiosInstance.get("/test", {
      adapter: async (config) => {
        requestConfig = config;
        return { data: { success: true }, status: 200, statusText: "OK", headers: {}, config };
      },
    });

    expect(requestConfig.headers.Authorization).toMatch(/^Bearer header\./);
    expect(requestConfig.headers.Accept).toBe("application/json");
  });

  it("extracts validation errors from the backend error envelope", async () => {
    await expect(axiosInstance.post("/test", {}, {
      adapter: (config) => Promise.reject({
        config,
        response: { status: 400, data: { message: "Validation failed", validationErrors: { email: "Email must be valid." } } },
      }),
    })).rejects.toMatchObject({ response: { status: 400 } });

    expect(getApiErrorMessage({
      response: { data: { validationErrors: { email: "Email must be valid." } } },
    })).toBe("Email must be valid.");
  });

  it("shows a clear message when the backend cannot be reached", () => {
    expect(getApiErrorMessage({ code: "ERR_NETWORK" }))
      .toBe("Could not reach SmartCare. Check your connection and try again.");
  });

  it("clears the session after an unauthorized protected request", async () => {
    makeSession();
    await expect(axiosInstance.get("/protected", {
      adapter: (config) => Promise.reject({
        config,
        response: { status: 401, data: { message: "Unauthorized" } },
      }),
    })).rejects.toMatchObject({ response: { status: 401 } });

    expect(sessionStorage.getItem("smartcare.session")).toBeNull();
  });

  it("keeps the session after a forbidden request", async () => {
    makeSession();
    const storedSession = sessionStorage.getItem("smartcare.session");

    await expect(axiosInstance.get("/admin-only", {
      adapter: (config) => Promise.reject({
        config,
        response: { status: 403, data: { message: "Forbidden" } },
      }),
    })).rejects.toMatchObject({ response: { status: 403 } });

    expect(sessionStorage.getItem("smartcare.session")).toBe(storedSession);
  });
});
