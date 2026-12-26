import { NextResponse, type NextRequest } from "next/server";
import { addressOf, settings } from "@/lib/server/settings";

type Context = { params: Promise<{ channelId: string; runId?: string[] }> };
const ID = /^[0-9a-f-]{36}$/;
const LONGEST_BODY = 20_000;

/** Visitors have no account, so no token goes along. The runtime decides what a stranger may do. */
async function pass(request: NextRequest, context: Context): Promise<Response> {
  const { channelId, runId = [] } = await context.params;
  if (!ID.test(channelId) || runId.length > 1 || runId.some((id) => !ID.test(id)))
    return refuse(404, "This chat does not exist");
  const isSending = request.method === "POST";
  if (isSending && request.headers.get("origin") !== new URL(settings.studioUrl()).origin)
    return refuse(403, "This request came from another site");
  const body = isSending ? await request.text() : undefined;
  if (body && body.length > LONGEST_BODY) return refuse(413, "This message is too long");
  try {
    const answer = await fetch([`${addressOf("runtime")}/v1/hooks/${channelId}/chat`, ...runId].join("/"), {
      method: request.method,
      headers: {
        "content-type": "application/json",
        "x-visitor-key": request.headers.get("x-visitor-key") ?? "",
      },
      body,
      cache: "no-store",
      signal: request.signal,
    });
    return new Response(answer.body, {
      status: answer.status,
      headers: { "content-type": "application/json", "cache-control": "no-store" },
    });
  } catch {
    return refuse(503, "The chat does not answer right now. Please try again");
  }
}

const refuse = (status: number, message: string) => NextResponse.json({ message }, { status });

export { pass as GET, pass as POST };
