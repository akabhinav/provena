/** What an agent keeps from one run to the next, in its spec and as people see it. */
export type MemoryKind = "facts" | "lessons" | "people" | "cases";
export interface Memory {
  kinds: MemoryKind[];
  about?: string;
  shared?: boolean;
  keep_days?: number;
}

export interface MemoryView {
  memoryId: string;
  kind: MemoryKind;
  text: string;
  isPersonal: boolean;
  isShared: boolean;
  isTrusted: boolean;
  runId: string | null;
  confirmedBy: string | null;
  createdAt: string;
}
