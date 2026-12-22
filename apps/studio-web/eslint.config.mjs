import nextVitals from "eslint-config-next/core-web-vitals";
import nextTypescript from "eslint-config-next/typescript";

const config = [
  ...nextVitals,
  ...nextTypescript,
  {
    rules: {
      "max-lines": ["error", 300],
      "max-params": ["error", 4],
      complexity: ["error", 14],
      "@typescript-eslint/no-explicit-any": "error",
      // A component is mostly markup. The complexity rule catches logic that should move out.
      "max-lines-per-function": ["error", { max: 160, skipComments: true }],
    },
  },
  { ignores: [".next/**", "next-env.d.ts", "test-results/**"] },
];

export default config;
