/**
 * Only a page of this app is allowed after the sign-in. Browsers read some odd texts, such as "/\\t/evil.example",
 * as another site. So we let the same rules read it, and look at where it leads.
 */
export function safeBack(wanted: string | null, studioUrl: string): string {
  if (!wanted?.startsWith("/")) return "/";
  try {
    const address = new URL(wanted, studioUrl);
    const isHere = address.origin === new URL(studioUrl).origin;
    // "//" at the start would leave this app when it is read a second time.
    return isHere && !address.pathname.startsWith("//") ? address.pathname + address.search : "/";
  } catch {
    return "/";
  }
}
