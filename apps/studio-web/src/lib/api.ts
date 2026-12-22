/** A problem that the person can read. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

type Service = "studio" | "runtime" | "tools" | "models" | "knowledge";
type Method = "GET" | "POST" | "PUT" | "DELETE";

async function send<T>(service: Service, method: Method, path: string, body?: unknown): Promise<T> {
  const isForm = body instanceof FormData;
  const headers: Record<string, string> = { accept: "application/json" };
  if (body !== undefined && !isForm) headers["content-type"] = "application/json";
  // A click that is sent twice must still start only one run.
  if (method === "POST") headers["idempotency-key"] = crypto.randomUUID();
  const response = await fetch(`/api/${service}/${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
  });
  if (response.status === 401) {
    // The sign-in is a route of this server that sends the browser on to Keycloak, not a page of the app.
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.assign(`/auth/sign-in?back=${encodeURIComponent(window.location.pathname)}`);
  }
  const text = await response.text();
  if (!response.ok) throw readError(response.status, text);
  return (text ? JSON.parse(text) : undefined) as T;
}

function readError(status: number, text: string): ApiError {
  try {
    const error = JSON.parse(text) as { code: string; message: string };
    return new ApiError(status, error.code, error.message);
  } catch {
    return new ApiError(status, "unexpected", "Something went wrong. Please try again");
  }
}

export const api = {
  get: <T>(service: Service, path: string) => send<T>(service, "GET", path),
  post: <T = void>(service: Service, path: string, body?: unknown) => send<T>(service, "POST", path, body),
  put: <T = void>(service: Service, path: string, body: unknown) => send<T>(service, "PUT", path, body),
  delete: (service: Service, path: string) => send<void>(service, "DELETE", path),
};
