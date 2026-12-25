import type { Memory } from "./memory";

/** The agent spec, as the JSON schema in libs/agent-spec describes it. */
export type AgentType =
  "task" | "assistant" | "workflow" | "watcher" | "team" | "code" | "browser" | "custom";
export type Tier = "fast" | "balanced" | "deep";
export type Autonomy = "suggest" | "ask_first" | "act";
export type Risk = "read" | "write" | "money";
export type RunMode = "suggest" | "live" | "test" | "trial";

export interface ToolGrant {
  name: string;
  autonomy: Autonomy;
  approver?: string;
  acts_alone_up_to?: { field: string; max: number; per_day: number; currency: string };
  verify?: { field: string; rule: "equals" | "at_most"; record: string }[];
}

export type StepKind =
  "tool" | "model" | "agent" | "together" | "each" | "vote" | "repeat" | "wait" | "decision" | "end";
export type FieldKind = "text" | "number" | "yes_no" | "list";
export type Comparison =
  "equal" | "not_equal" | "more_than" | "less_than" | "contains" | "is_empty" | "is_not_empty";
export interface Compare {
  left: unknown;
  is: Comparison;
  right?: unknown;
}
export type Condition = Compare | { all: Compare[] } | { any: Compare[] };

/** One use of a tool, or one task for another agent. */
export interface StepCall {
  name: string;
  tool?: string;
  arguments?: Record<string, unknown>;
  agent?: string;
  prompt?: string;
}
export interface Step {
  id: string;
  kind: StepKind;
  title?: string;
  tool?: string;
  arguments?: Record<string, unknown>;
  prompt?: string;
  agent?: string;
  items?: string;
  calls?: StepCall[];
  minutes?: number | string;
  fields?: Record<string, FieldKind>;
  /** What the agents of a vote choose from, and how many votes win. */
  choices?: string[];
  need?: number;
  /** Where a repeat goes back to, and how many rounds it allows. */
  back_to?: string;
  times?: number;
  when?: Condition;
  answer?: string;
  next?: string;
  otherwise?: string;
  on_failure?: string;
}

export interface TeamMember {
  agent: string;
  purpose: string;
  tools?: string[];
  /** Other members that it may ask and tell things during the work. */
  talks_to?: string[];
}

export interface AgentSpec {
  id: string;
  name: string;
  type: AgentType;
  role: string;
  model: { tier: Tier; fallback?: Tier };
  knowledge?: string[];
  tools?: ToolGrant[];
  guardrails?: { input?: string[]; output?: string[] };
  limits: { steps: number; minutes: number; tokens: number; cost: { amount: number; currency: string } };
  release?: { runs_per_case?: number; min_score?: number };
  rollout?: { start_in: "suggest" | "live" };
  team?: TeamMember[];
  steps?: Step[];
  watch?: { schedule: string; instruction?: string };
  memory?: Memory;
  sandbox?: { image?: string; allowed_sites?: string[]; seconds?: number; memory_mb?: number };
}

export interface SpecChange {
  kind: "set" | "add" | "remove";
  path: string;
  value?: unknown;
}
export interface DesignProblem {
  rule: string;
  message: string;
  path: string;
  fix: SpecChange[];
}
export interface Deployment {
  agentId: string;
  liveVersion: number;
  mode: RunMode;
  isPaused: boolean;
}
export interface AgentSummary {
  agentId: string;
  shortName: string;
  name: string;
  type: AgentType;
  updatedAt: string;
  liveVersion: number | null;
  mode: RunMode | null;
  isPaused: boolean;
}
export interface AgentView {
  agentId: string;
  revision: number;
  draft: AgentSpec;
  problems: DesignProblem[];
  deployment: Deployment | null;
  updatedAt: string;
}
export interface CopilotAnswer {
  reply: string;
  changes: SpecChange[];
  proposal: AgentSpec | null;
  problems: DesignProblem[];
}
export interface TestCase {
  caseId?: string;
  name: string;
  input: string;
  toolAnswers: Record<string, unknown>;
  isApproved: boolean;
  isCritical: boolean;
  expects: Expectation;
}
export interface Expectation {
  mustUse?: string[] | null;
  mustNotUse?: string[] | null;
  mustNotDo?: string[] | null;
  mustUseWith?: Record<string, Record<string, unknown>> | null;
  answerHas?: string[] | null;
  answerHasNot?: string[] | null;
  judgeBy?: string | null;
}
export interface SavedTestCase {
  agentId: string;
  content: TestCase & { caseId: string };
  origin: "PERSON" | "COPILOT" | "RUN" | "TEMPLATE";
  isConfirmed: boolean;
}
export interface CaseResult {
  caseId: string;
  runs: number;
  passed: number;
  problems: string[];
  cost: number;
  exampleRunId: string | null;
}
export interface AgentVersion {
  bundle: { agentId: string; version: number; spec: AgentSpec };
  status: "TESTING" | "PASSED" | "FAILED" | "PUBLISHED";
  note: string;
  cases: (TestCase & { caseId: string })[];
  report: { isFinished: boolean; results: CaseResult[] } | null;
  score: number | null;
  problems: string[];
  createdBy: string;
  createdAt: string;
}
export type RunStatus = "QUEUED" | "RUNNING" | "WAITING" | "FINISHED" | "FAILED" | "STOPPED";
export interface RunSummary {
  runId: string;
  agentId: string;
  agentName: string;
  version: number;
  mode: RunMode;
  origin: string;
  status: RunStatus;
  title: string;
  reason: string | null;
  conversationId: string | null;
  parentRunId: string | null;
  tokens: number;
  cost: number;
  currency: string;
  createdAt: string;
  finishedAt: string | null;
}
export interface RunStep {
  key: string;
  kind: "MODEL" | "TOOL" | "SEARCH" | "PERSON" | "TEAM" | "QUESTION" | "NOTE" | "MEMORY" | "CUSTOM" | "WAIT";
  title: string;
  status: string;
  tokens: number;
  cost: number;
  millis: number;
  createdAt: string;
}
export interface RunDetails {
  run: RunSummary;
  input: string;
  answer: string | null;
  steps: RunStep[];
  teamRuns: RunSummary[];
}
/** What one agent of a case said to another one. */
export interface TeamMessage {
  messageId: string;
  kind: "TASK" | "QUESTION" | "NOTE";
  from: string;
  to: string;
  fromRunId: string;
  toRunId: string | null;
  text: string;
  answer: string | null;
  status: "OPEN" | "READ" | "ANSWERED" | "FAILED";
  sentAt: string;
  answeredAt: string | null;
}
export interface Approval {
  approvalId: string;
  runId: string;
  agentId: string;
  agentVersion: number;
  agentName: string;
  kind: "APPROVAL" | "CHECK";
  tool: string;
  arguments: Record<string, unknown>;
  records: Record<string, unknown>;
  reason: string;
  approverRole: string;
  requestedBy: string;
  isDecided: boolean;
  verdict: string | null;
  comment: string | null;
  decidedBy: string | null;
  createdAt: string;
}
export interface AgentStats {
  agentId: string;
  agentName: string;
  day: string;
  runs: number;
  finished: number;
  failed: number;
  cost: number;
  currency: string;
  seconds: number;
}
export interface Tool {
  name: string;
  connectionId: string;
  description: string;
  inputSchema: { properties?: Record<string, { type?: string; description?: string }> };
  risk: Risk;
  returnsOutsideText: boolean;
  requiredRole: string | null;
}
export interface Collection {
  collectionId: string;
  name: string;
  description: string;
  readers: string[];
  sources: number;
  passages: number;
  isLoading: boolean;
}
export interface CollectionView {
  collection: Collection;
  sources: {
    sourceId: string;
    kind: "FILE" | "PAGE";
    title: string;
    link: string;
    readers: string[];
    problem: string | null;
    loadedAt: string | null;
  }[];
  snapshots: { snapshotId: string; status: string; problems: string[]; createdAt: string; isLive: boolean }[];
  tests: { testId: string; question: string; sourceId: string }[];
}
export interface AgentPackage {
  packageId: string;
  publisherName: string;
  name: string;
  version: number;
  summary: string;
  status: "IN_REVIEW" | "LISTED" | "BLOCKED";
  installs: number;
  permissions: { tool: string; risk: Risk; description: string; autonomy: Autonomy }[];
  isOwn: boolean;
}
