import type { AgentSpec, DesignProblem, TestCase } from "@/lib/types";

export interface Question {
  question: string;
  choices: string[];
}
export interface Reply {
  question: string;
  answer: string;
}
export interface PlanWords {
  name: string;
  summary: string;
  does: string[];
  never: string[];
  doneWhen: string;
  missing: string[];
}
export interface Design {
  words: PlanWords;
  spec: AgentSpec;
  tests: TestCase[];
  problems: DesignProblem[];
}
/** Either questions, or a design. */
export interface AgentPlan {
  questions: Question[];
  design: Design | null;
}
