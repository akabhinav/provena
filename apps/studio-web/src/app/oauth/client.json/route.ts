const STUDIO = process.env.STUDIO_URL ?? "http://localhost:3000";

export const dynamic = "force-dynamic";

/** Tells an app who Provena is. The address of this file is our client ID there, so anybody may read it. */
export function GET() {
  return Response.json({
    client_id: `${STUDIO}/oauth/client.json`,
    client_name: "Provena",
    client_uri: STUDIO,
    redirect_uris: [`${STUDIO}/tools/signed-in`],
    grant_types: ["authorization_code", "refresh_token"],
    response_types: ["code"],
    token_endpoint_auth_method: "none",
  });
}
