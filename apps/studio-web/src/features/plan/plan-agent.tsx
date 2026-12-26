"use client";

import { useEffect, useRef, useState } from "react";
import { nextWish } from "./next-wish";
import { PlanView } from "./plan-view";
import { Questions } from "./questions";
import type { AgentPlan, Reply } from "./types";
import { WishForm } from "./wish-form";
import { api } from "@/lib/api";
import type { AgentSpec } from "@/lib/types";
import { useChange } from "@/lib/use-api";

interface Asked {
  wish: string;
  replies: Reply[];
  before?: AgentSpec;
}

/** From one wish to an agent: the wish, at most one round of questions, and a plan to agree to. */
export function PlanAgent() {
  const [asked, setAsked] = useState<Asked>({ wish: "", replies: [] });
  const [plan, setPlan] = useState<AgentPlan>();
  const [round, setRound] = useState(0);
  const ask = useChange((next: Asked) => api.post<AgentPlan>("studio", "agent-plans", next), {
    then: (answer) => {
      setPlan(answer);
      setRound((before) => before + 1);
      window.scrollTo({ top: 0 });
    },
  });
  const send = (next: Asked) => {
    setAsked(next);
    ask.mutate(next);
  };
  const start = useRef(send);
  useEffect(() => {
    const wish = nextWish.take();
    if (wish) start.current({ wish, replies: [] });
  }, []);
  if (plan?.design) {
    const { spec } = plan.design;
    return (
      <PlanView
        key={round}
        design={plan.design}
        isBusy={ask.isPending}
        onChange={(answer) => {
          const change = { question: "What should be different in the plan?", answer };
          send({ ...asked, replies: [...asked.replies, change], before: spec });
        }}
        onStartAgain={() => setPlan(undefined)}
      />
    );
  }
  if (plan) {
    return (
      <Questions
        wish={asked.wish}
        questions={plan.questions}
        isBusy={ask.isPending}
        onAnswer={(replies) => send({ ...asked, replies })}
        onBack={() => setPlan(undefined)}
      />
    );
  }
  return (
    <WishForm
      key={asked.wish}
      first={asked.wish}
      isBusy={ask.isPending}
      onSend={(wish) => send({ wish, replies: [] })}
    />
  );
}
