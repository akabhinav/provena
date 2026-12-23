import type { AgentSpec } from "./types";

/** The parts of a company for which there are examples. */
export type Domain =
  | "hr"
  | "payroll"
  | "it"
  | "finance"
  | "procurement"
  | "support"
  | "sales"
  | "legal"
  | "marketing"
  | "operations";
export interface Template {
  id: string;
  domain: Domain;
  /** Examples that work together name the same project. */
  project: string | null;
  title: string;
  summary: string;
  spec: AgentSpec;
}
