import { createHash, randomBytes } from "node:crypto";
import { NextResponse, type NextRequest } from "next/server";
import { cookieOptions, lock } from "@/lib/server/session";
import { settings } from "@/lib/server/settings";

const MINUTES_TO_SIGN_IN = 10;

/** Sends the person to the sign-in page. The cookie proves later that the answer belongs to this browser. */
export async function GET(request: NextRequest) {
  const state = randomBytes(24).toString("base64url");
  const verifier = randomBytes(48).toString("base64url");
  const wanted = request.nextUrl.searchParams.get("back") ?? "/";
  // Only a path in this app is allowed. "//evil.example" would leave it.
  const back = /^\/(?![/\\])/.test(wanted) ? wanted : "/";
  const address = new URL(`${settings.issuer()}/protocol/openid-connect/auth`);
  address.search = new URLSearchParams({
    client_id: settings.clientId(),
    response_type: "code",
    scope: "openid profile",
    redirect_uri: `${settings.studioUrl()}/auth/callback`,
    state,
    code_challenge: createHash("sha256").update(verifier).digest("base64url"),
    code_challenge_method: "S256",
  }).toString();
  const response = NextResponse.redirect(address);
  const seconds = MINUTES_TO_SIGN_IN * 60;
  response.cookies.set("provena_sign_in", await lock({ state, verifier, back }, seconds), {
    ...cookieOptions(),
    maxAge: seconds,
  });
  return response;
}
