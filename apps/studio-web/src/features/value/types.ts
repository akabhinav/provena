export interface WorkByHand {
  minutesPerCase: number;
  minutesPerApproval: number;
  costPerHour: number;
  currency: string;
}
export interface AgentValue {
  work: {
    agentId: string;
    agentName: string;
    cases: number;
    failed: number;
    approvals: number;
    modelCost: number;
    currency: string;
  };
  byHand: WorkByHand | null;
  saved: { hours: number; money: number } | null;
}
