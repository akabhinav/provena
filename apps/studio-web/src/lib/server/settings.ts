import "server-only";

function read(name: string, usual?: string): string {
  const value = process.env[name] ?? usual;
  if (value === undefined) throw new Error(`The setting ${name} is missing`);
  return value;
}

/** Settings are read when they are used, so that a build needs none of them. */
export const settings = {
  studioUrl: () => read("STUDIO_URL", "http://localhost:3000"),
  // The address that browsers use, and the one that this server uses. In a cluster they differ.
  issuer: () => read("AUTH_ISSUER", "http://localhost:8180/realms/provena"),
  issuerInside: () => read("AUTH_ISSUER_INSIDE", settings.issuer()),
  clientId: () => read("AUTH_CLIENT_ID", "studio-web"),
  clientSecret: () => read("AUTH_CLIENT_SECRET"),
  cookieSecret: () => {
    const secret = read("AUTH_SECRET");
    if (secret.length < 32) throw new Error("AUTH_SECRET needs at least 32 characters");
    return secret;
  },
};

const SERVICES: Record<string, () => string> = {
  studio: () => read("STUDIO_API_URL", "http://localhost:8080"),
  runtime: () => read("RUNTIME_URL", "http://localhost:8081"),
  tools: () => read("TOOL_GATEWAY_URL", "http://localhost:8082"),
  models: () => read("MODEL_GATEWAY_URL", "http://localhost:8083"),
  knowledge: () => read("KNOWLEDGE_URL", "http://localhost:8084"),
};

/** The browser may only name these services. It can never choose an address. */
export function addressOf(service: string): string | undefined {
  return Object.hasOwn(SERVICES, service) ? SERVICES[service]?.() : undefined;
}
