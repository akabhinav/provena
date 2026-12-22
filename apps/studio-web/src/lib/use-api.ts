"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { api } from "./api";

type Service = Parameters<typeof api.get>[0];

/**
 * Reads something and keeps it. "every" looks again after that many milliseconds.
 * With "until", it stops looking once the answer is good.
 */
export function useRead<T>(
  service: Service,
  path: string,
  options: { every?: number; until?: (answer: T) => boolean; when?: boolean } = {},
) {
  return useQuery({
    queryKey: [service, path],
    queryFn: () => api.get<T>(service, path),
    refetchInterval: ({ state }) =>
      state.data !== undefined && options.until?.(state.data) ? false : (options.every ?? false),
    enabled: options.when ?? true,
  });
}

/** Changes something, says so, and reads again everything that the same service showed. */
export function useChange<Input, Output = void>(
  change: (input: Input) => Promise<Output>,
  options: { done?: string; refresh?: Service[]; then?: (output: Output) => void } = {},
) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: change,
    onSuccess: async (output) => {
      if (options.done) toast.success(options.done);
      await Promise.all(
        (options.refresh ?? []).map((service) => client.invalidateQueries({ queryKey: [service] })),
      );
      options.then?.(output);
    },
    onError: (error) => toast.error(error.message),
  });
}
