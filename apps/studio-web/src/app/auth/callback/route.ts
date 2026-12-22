import { cookies } from "next/headers";
import { NextResponse, type NextRequest } from "next/server";
import { askForTokens, saveSession, unlock } from "@/lib/server/session";
import { settings } from "@/lib/server/settings";

interface Started {
  state: string;
  verifier: string;
  back: string;
}

export async function GET(request: NextRequest) {
  const jar = await cookies();
  const started = await unlock<Started>(jar.get("provena_sign_in")?.value ?? "");
  jar.delete("provena_sign_in");
  const code = request.nextUrl.searchParams.get("code");
  if (!started || !code || request.nextUrl.searchParams.get("state") !== started.state) {
    return NextResponse.redirect(`${settings.studioUrl()}/auth/sign-in`);
  }
  const session = await askForTokens({
    grant_type: "authorization_code",
    code,
    redirect_uri: `${settings.studioUrl()}/auth/callback`,
    code_verifier: started.verifier,
  });
  if (!session) return new NextResponse("Sign-in did not work. Please try again.", { status: 502 });
  await saveSession(session);
  return NextResponse.redirect(new URL(started.back, settings.studioUrl()));
}
