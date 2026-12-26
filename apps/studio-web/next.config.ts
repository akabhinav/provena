import type { NextConfig } from "next";

const SAFETY_HEADERS = [
  // Browsers keep to https for a year, and ignore this on a laptop without https.
  { key: "strict-transport-security", value: "max-age=31536000; includeSubDomains" },
  { key: "x-content-type-options", value: "nosniff" },
  { key: "referrer-policy", value: "same-origin" },
  { key: "permissions-policy", value: "camera=(), microphone=(), geolocation=()" },
];

const config: NextConfig = {
  output: "standalone",
  poweredByHeader: false,
  reactStrictMode: true,
  // The address of this folder, so that a lock file higher up is never used by mistake.
  outputFileTracingRoot: import.meta.dirname,
  turbopack: { root: import.meta.dirname },
  // For every answer of this server. src/proxy.ts adds the list of trusted code to each page.
  headers: async () => [
    { source: "/:path*", headers: SAFETY_HEADERS },
    // Other websites may show only the chat for visitors. src/proxy.ts names the websites.
    { source: "/((?!site-chat/).*)", headers: [{ key: "x-frame-options", value: "DENY" }] },
  ],
};

export default config;
