import { NextResponse, type NextRequest } from "next/server";
import { freshToken } from "@/lib/server/session";
import { addressOf, settings } from "@/lib/server/settings";

const PASSED_ON = ["content-type", "accept", "idempotency-key"];
const PASSED_BACK = ["content-type", "content-disposition", "retry-after"];

type Context = { params: Promise<{ service: string; path: string[] }> };

/** The only way from the browser to the services. It adds the token that the browser never sees. */
async function pass(request: NextRequest, context: Context): Promise<Response> {
  const { service, path } = await context.params;
  const address = addressOf(service);
  // Only the public paths. The doors between services stay out of reach.
  if (!address || path.some((part) => part === ".." || part === "."))
    return refuse(404, "not_found", "This address does not exist");
  if (request.method !== "GET" && !isFromUs(request))
    return refuse(403, "not_allowed", "This request came from another site");
  const token = await freshToken();
  if (!token) return refuse(401, "sign_in", "Sign in first");

  const headers = new Headers({ authorization: `Bearer ${token}` });
  for (const name of PASSED_ON) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  const target = `${address}/v1/${path.map(encodeURIComponent).join("/")}${request.nextUrl.search}`;
  try {
    const answer = await fetch(target, {
      method: request.method,
      headers,
      body: request.body,
      // Node needs this to send a body while it still arrives, such as a large file.
      duplex: "half",
      redirect: "manual",
      cache: "no-store",
      signal: request.signal,
    } as RequestInit);
    const answerHeaders = new Headers({
      "cache-control": "no-store",
      "x-accel-buffering": "no",
      // If somebody opens an answer as a page, nothing in it may run.
      "content-security-policy": "default-src 'none'; frame-ancestors 'none'; sandbox",
    });
    for (const name of PASSED_BACK) {
      const value = answer.headers.get(name);
      if (value) answerHeaders.set(name, value);
    }
    return new Response(answer.body, { status: answer.status, headers: answerHeaders });
  } catch {
    return refuse(503, "try_again_later", "This part of Provena does not answer right now. Please try again");
  }
}

function isFromUs(request: NextRequest): boolean {
  return request.headers.get("origin") === new URL(settings.studioUrl()).origin;
}

function refuse(status: number, code: string, message: string) {
  return NextResponse.json({ code, message, traceId: "" }, { status });
}

export { pass as GET, pass as POST, pass as PUT, pass as DELETE };
