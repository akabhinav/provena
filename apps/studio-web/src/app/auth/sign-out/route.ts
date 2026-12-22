import { NextResponse } from "next/server";
import { clearSession, readSession } from "@/lib/server/session";
import { settings } from "@/lib/server/settings";

/** A POST, so that a picture on another page cannot sign people out. */
export async function POST() {
  const session = await readSession();
  if (session) {
    await fetch(`${settings.issuerInside()}/protocol/openid-connect/logout`, {
      method: "POST",
      body: new URLSearchParams({
        client_id: settings.clientId(),
        client_secret: settings.clientSecret(),
        refresh_token: session.refreshToken,
      }),
    }).catch(() => undefined);
  }
  await clearSession();
  return NextResponse.redirect(settings.studioUrl(), 303);
}
