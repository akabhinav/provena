import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

export interface Connection {
  connectionId: string;
  name: string;
  kind: "REST" | "MCP" | "A2A" | "SANDBOX";
  address: string;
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
