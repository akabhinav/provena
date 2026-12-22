import "server-only";
import { EncryptJWT, jwtDecrypt } from "jose";
import { createHash } from "node:crypto";
import { cookies } from "next/headers";
import { settings } from "./settings";

/** What the encrypted cookie holds. The browser cannot read it, and no script ever sees a token. */
export interface Session {
  accessToken: string;
  refreshToken: string;
  /** Seconds since 1970. */
  endsAt: number;
}

export const SESSION_COOKIE = "provena_session";
const LONGEST_COOKIE = 3800;
const SESSION_SECONDS = 8 * 60 * 60;
const REFRESH_BEFORE_SECONDS = 30;

export const cookieOptions = () => ({
  httpOnly: true,
  sameSite: "lax" as const,
  secure: settings.studioUrl().startsWith("https"),
  path: "/",
});

export async function lock(content: Record<string, unknown>, seconds: number): Promise<string> {
  return new EncryptJWT(content)
    .setProtectedHeader({ alg: "dir", enc: "A256GCM" })
    .setIssuedAt()
    .setExpirationTime(`${seconds}s`)
    .encrypt(key());
}

export async function unlock<T>(text: string): Promise<T | undefined> {
  try {
    const { payload } = await jwtDecrypt(text, key());
    return payload as T;
  } catch {
    return undefined;
  }
}

/** Browsers refuse cookies above 4 KB, and tokens with many roles are larger, so we use several. */
export async function saveSession(session: Session): Promise<void> {
  const jar = await cookies();
  const text = await lock({ ...session }, SESSION_SECONDS);
  const parts = Math.ceil(text.length / LONGEST_COOKIE);
  for (let part = 0; part < parts; part++) {
    const value = text.slice(part * LONGEST_COOKIE, (part + 1) * LONGEST_COOKIE);
    jar.set(`${SESSION_COOKIE}.${part}`, value, { ...cookieOptions(), maxAge: SESSION_SECONDS });
  }
  jar.delete(`${SESSION_COOKIE}.${parts}`);
}

export async function clearSession(): Promise<void> {
  const jar = await cookies();
  for (const cookie of jar.getAll()) {
    if (cookie.name.startsWith(`${SESSION_COOKIE}.`)) jar.delete(cookie.name);
  }
}

export async function readSession(): Promise<Session | undefined> {
  const jar = await cookies();
  let text = "";
  for (let part = 0; ; part++) {
    const piece = jar.get(`${SESSION_COOKIE}.${part}`)?.value;
    if (piece === undefined) break;
    text += piece;
  }
  return text ? unlock<Session>(text) : undefined;
}

/** Gives a token that is still good. It asks the sign-in server for a new one shortly before the end. */
export async function freshToken(): Promise<string | undefined> {
  const session = await readSession();
  if (!session) return undefined;
  if (session.endsAt - REFRESH_BEFORE_SECONDS > Date.now() / 1000) return session.accessToken;
  const renewed = await askForTokens({ grant_type: "refresh_token", refresh_token: session.refreshToken });
  if (!renewed) {
    await clearSession();
    return undefined;
  }
  await saveSession(renewed);
  return renewed.accessToken;
}

export async function askForTokens(form: Record<string, string>): Promise<Session | undefined> {
  const response = await fetch(`${settings.issuerInside()}/protocol/openid-connect/token`, {
    method: "POST",
    body: new URLSearchParams({
      client_id: settings.clientId(),
      client_secret: settings.clientSecret(),
      ...form,
    }),
    cache: "no-store",
  });
  if (!response.ok) return undefined;
  const tokens = (await response.json()) as {
    access_token: string;
    refresh_token: string;
    expires_in: number;
  };
  return {
    accessToken: tokens.access_token,
    refreshToken: tokens.refresh_token,
    endsAt: Math.floor(Date.now() / 1000) + tokens.expires_in,
  };
}

function key(): Uint8Array {
  return createHash("sha256").update(settings.cookieSecret()).digest();
}
