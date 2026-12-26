import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

export interface Connection {
  connectionId: string;
  name: string;
  kind: "REST" | "MCP" | "A2A" | "SANDBOX";
  address: string;
  /** An admin signed in at the page of the app, instead of entering a key. */
  isSignedIn: boolean;
  needsSignIn: boolean;
}

export interface NewConnection {
  name: string;
  kind: Connection["kind"];
  address: string;
  login: { method: string; header?: string; tokenUrl?: string; clientId?: string };
  secret: string | null;
  openApi: string | null;
}

/** A connection without tools is of no use, so connecting and finding the tools are one step. */
export function useConnect(then: () => void) {
  return useChange(
    async ({ openApi, ...wanted }: NewConnection) => {
      const made = await api.post<Connection>("tools", "connections", wanted);
      const address = `connections/${made.connectionId}`;
      try {
        await api.post("tools", `${address}/import`, { openApi });
      } catch (failure) {
        // With a wrong key, nothing stays behind, and the admin can simply try again.
        await api.delete("tools", address);
        throw failure;
      }
    },
    { done: "The app is connected. Check how dangerous each tool is", refresh: ["tools"], then },
  );
}

export interface NewSignIn {
  name: string;
  kind: Connection["kind"];
  address: string;
  openApi: string | null;
  registration: Registration | null;
}

/** What a company gets when it registers Provena at an app. */
export interface Registration {
  clientId: string;
  clientSecret: string | null;
  signInUrl: string | null;
  tokenUrl: string | null;
  scope: string | null;
}

/** Leaves for the page of the app. The app sends the person back to /tools/signed-in. */
export function useSignIn() {
  return useChange(
    (path: { connectionId: string } | NewSignIn) =>
      "connectionId" in path
        ? api.post<{ address: string }>("tools", `connections/${path.connectionId}/sign-in`)
        : api.post<{ address: string }>("tools", "connections/sign-in", path),
    { then: ({ address }) => window.location.assign(address) },
  );
}

/** The admin is back. What the app added to the address is good for one sign-in only. */
export function useFinishSignIn(then: () => void) {
  return useChange(
    (answer: Record<string, string>) => api.post<Connection>("tools", "connections/sign-in/finish", answer),
    { done: "You are signed in, and the app is connected", refresh: ["tools"], then },
  );
}
