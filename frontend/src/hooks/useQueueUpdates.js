import { Client } from "@stomp/stompjs";
import { useEffect, useRef, useState } from "react";
import { API_BASE_URL } from "../api/axiosInstance";
import { useAuth } from "../context/AuthContext";

export function getWebSocketUrl() {
  const configuredUrl = import.meta.env.VITE_WS_URL;
  if (configuredUrl) return configuredUrl;

  const url = new URL(API_BASE_URL);
  url.protocol = url.protocol === "https:" ? "wss:" : "ws:";
  url.pathname = "/ws";
  url.search = "";
  url.hash = "";
  return url.toString();
}

export function useQueueUpdates(destination, onUpdate, enabled = true) {
  const { accessToken } = useAuth();
  const [connectionState, setConnectionState] = useState("disconnected");
  const callbackRef = useRef(onUpdate);

  useEffect(() => {
    callbackRef.current = onUpdate;
  }, [onUpdate]);

  useEffect(() => {
    if (!enabled || !destination || !accessToken) {
      setConnectionState("disconnected");
      return undefined;
    }

    const client = new Client({
      brokerURL: getWebSocketUrl(),
      connectHeaders: { Authorization: `Bearer ${accessToken}` },
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    });

    client.onConnect = () => {
      setConnectionState("connected");
      client.subscribe(destination, (message) => {
        try {
          callbackRef.current(JSON.parse(message.body));
        } catch {
          setConnectionState("error");
        }
      });
    };
    client.onWebSocketClose = () => setConnectionState("reconnecting");
    client.onWebSocketError = () => setConnectionState("reconnecting");
    client.onStompError = () => setConnectionState("error");
    setConnectionState("connecting");
    client.activate();

    return () => {
      setConnectionState("disconnected");
      void client.deactivate();
    };
  }, [accessToken, destination, enabled]);

  return connectionState;
}
