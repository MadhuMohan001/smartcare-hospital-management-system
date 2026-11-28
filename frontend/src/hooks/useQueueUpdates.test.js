import { act, renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({ clients: [] }));

vi.mock("@stomp/stompjs", () => ({
  Client: vi.fn(function (options) {
    const client = {
      options,
      activate: vi.fn(),
      deactivate: vi.fn().mockResolvedValue(undefined),
      subscribe: vi.fn(),
    };
    mocks.clients.push(client);
    return client;
  }),
}));

vi.mock("../context/AuthContext", () => ({ useAuth: vi.fn() }));

import { useAuth } from "../context/AuthContext";
import { useQueueUpdates } from "./useQueueUpdates";

describe("useQueueUpdates", () => {
  beforeEach(() => {
    mocks.clients.length = 0;
    useAuth.mockReturnValue({ accessToken: "signed-token" });
  });

  it("connects with the JWT, forwards queue updates, and disconnects on unmount", () => {
    const onUpdate = vi.fn();
    const { unmount } = renderHook(() => useQueueUpdates("/user/queue/my", onUpdate));
    const [client] = mocks.clients;

    expect(client.options.brokerURL).toBe("ws://localhost:8080/ws");
    expect(client.options.connectHeaders.Authorization).toBe("Bearer signed-token");
    expect(client.options.reconnectDelay).toBe(5000);
    expect(client.activate).toHaveBeenCalledOnce();

    act(() => client.onConnect());
    const [destination, receiveMessage] = client.subscribe.mock.calls[0];
    expect(destination).toBe("/user/queue/my");

    const update = { id: 17, status: "CALLED" };
    act(() => receiveMessage({ body: JSON.stringify(update) }));
    expect(onUpdate).toHaveBeenCalledWith(update);

    unmount();
    expect(client.deactivate).toHaveBeenCalledOnce();
  });

  it("reports reconnecting and broker-error states", () => {
    const { result } = renderHook(() => useQueueUpdates("/user/queue/my", vi.fn()));
    const [client] = mocks.clients;

    act(() => client.onWebSocketClose());
    expect(result.current).toBe("reconnecting");

    act(() => client.onStompError());
    expect(result.current).toBe("error");
  });

  it("stays disconnected and does not create a client without a token", () => {
    useAuth.mockReturnValue({ accessToken: null });

    const { result } = renderHook(() => useQueueUpdates("/user/queue/my", vi.fn()));

    expect(result.current).toBe("disconnected");
    expect(mocks.clients).toHaveLength(0);
  });
});
