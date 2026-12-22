"use client";

import { useState, type ReactNode } from "react";
import { MutationCache, QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ThemeProvider } from "next-themes";
import { Toaster } from "sonner";
import { ApiError } from "@/lib/api";

const MOST_TRIES = 2;

export function Providers({ children, nonce }: { children: ReactNode; nonce: string }) {
  const [client] = useState(
    () =>
      new QueryClient({
        mutationCache: new MutationCache(),
        defaultOptions: {
          queries: {
            staleTime: 5_000,
            // A clear "no" from the server stays a "no". Only real trouble is tried again.
            retry: (count, error) => count < MOST_TRIES && !(error instanceof ApiError && error.status < 500),
          },
        },
      }),
  );
  return (
    <ThemeProvider attribute="class" defaultTheme="system" enableSystem nonce={nonce}>
      <QueryClientProvider client={client}>{children}</QueryClientProvider>
      <Toaster position="bottom-right" toastOptions={{ className: "!bg-surface !text-ink !border-line" }} />
    </ThemeProvider>
  );
}
