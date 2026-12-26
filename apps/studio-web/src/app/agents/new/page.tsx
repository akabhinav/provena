"use client";

import { useState } from "react";
import { LayoutGrid } from "lucide-react";
import { NewAgent } from "@/features/agents/new-agent";
import { PlanAgent } from "@/features/plan/plan-agent";
import { Button } from "@/components/ui/button";
import { PageHead } from "@/components/ui/parts";

export default function NewAgentPage() {
  const [picks, setPicks] = useState(false);
  return (
    <div className="mx-auto max-w-3xl p-6 lg:p-8">
      <PageHead title="What should your agent do?">
        <Button onClick={() => setPicks(true)}>
          <LayoutGrid className="size-4" aria-hidden /> Start from an example
        </Button>
      </PageHead>
      <PlanAgent />
      <NewAgent isOpen={picks} onClose={() => setPicks(false)} />
    </div>
  );
}
