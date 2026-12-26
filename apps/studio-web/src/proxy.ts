import { NextResponse, type NextRequest } from "next/server";
import { addressOf } from "@/lib/server/settings";

/** Runs before each page: sends strangers to the sign-in page, and tells the browser which code to trust. */
export async function proxy(request: NextRequest) {
  const channelId = /^\/site-chat\/([0-9a-f-]{36})$/.exec(request.nextUrl.pathname)?.[1];
  if (!channelId && !request.cookies.has("provena_session.0")) {
    const signIn = new URL("/auth/sign-in", process.env.STUDIO_URL ?? "http://localhost:3000");
    signIn.searchParams.set("back", request.nextUrl.pathname + request.nextUrl.search);
    return NextResponse.redirect(signIn);
  }
  const nonce = btoa(crypto.randomUUID());
  const development = process.env.NODE_ENV === "development" ? " 'unsafe-eval'" : "";
  const policy = [
    "default-src 'self'",
    `script-src 'self' 'nonce-${nonce}' 'strict-dynamic'${development}`,
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob:",
    "font-src 'self' data:",
    "connect-src 'self'",
    "object-src 'none'",
    "base-uri 'none'",
    "form-action 'self'",
    `frame-ancestors ${channelId ? await sitesOf(channelId) : "'none'"}`,
  ].join("; ");
  const headers = new Headers(request.headers);
  headers.set("x-nonce", nonce);
  headers.set("content-security-policy", policy);
  const response = NextResponse.next({ request: { headers } });
  response.headers.set("content-security-policy", policy);
  return response;
}

/** The websites that may show this chat. Without an answer, no website may. */
async function sitesOf(channelId: string): Promise<string> {
  try {
    const answer = await fetch(`${addressOf("runtime")}/v1/hooks/${channelId}/chat`, { cache: "no-store" });
    const window = (await answer.json()) as { sites?: string[] };
    return answer.ok && window.sites?.length ? ["'self'", ...window.sites].join(" ") : "'none'";
  } catch {
    return "'none'";
  }
}

export const config = { matcher: ["/((?!api|auth|oauth/client\\.json|_next|favicon|icon|chat\\.js).*)"] };
