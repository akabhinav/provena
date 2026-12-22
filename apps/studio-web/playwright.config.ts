import { defineConfig } from "@playwright/test";

/** These tests need the whole platform: "make start demo-data" in the root of the repository. */
export default defineConfig({
  testDir: "browser",
  timeout: 90_000,
  workers: 1,
  reporter: "list",
  use: {
    baseURL: process.env.STUDIO_URL ?? "http://localhost:3000",
    locale: "en-GB",
    screenshot: "only-on-failure",
    // A machine that already has a Chromium can use it instead of a download.
    launchOptions: { executablePath: process.env.CHROMIUM_PATH },
  },
});
