"use client";

import { useState } from "react";
import { ScrollText } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Code, Loading, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CompanyRules } from "@/lib/company";
import type { AgentSpec, Tool } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";

interface PromptView {
  text: string;
  tools: { name: string; description: string; tokens: number }[];
  tokens: number;
}

const MANY_TOOLS = 15;

/** Shows word for word what the model reads. Nothing is hidden from the person who builds the agent. */
export function PromptButton({ spec }: { spec: AgentSpec }) {
  const [isOpen, setOpen] = useState(false);
  const tools = useRead<Tool[]>("tools", "tools").data;
  const rules = useRead<CompanyRules>("studio", "company/rules").data;
  const read = useChange(() =>
    api.post<PromptView>("runtime", "prompt", {
      spec,
      tools: tools?.filter((tool) => spec.tools?.some((grant) => grant.name === tool.name)),
      companyRules: rules?.text || null,
    }),
  );
  const prompt = read.data;
  return (
    <>
      <Button
        small
        disabled={!tools || !rules}
        onClick={() => {
          setOpen(true);
          read.mutate(undefined);
        }}
      >
        <ScrollText className="size-3.5" aria-hidden /> See the whole prompt
      </Button>
      <Dialog
        title="What the model reads"
        text="Word for word, before the task. Your text, the rules of the company, and what Provena adds."
        isOpen={isOpen}
        onClose={() => setOpen(false)}
      >
        {!prompt && <Loading error={read.error} />}
        {prompt && (
          <div className="space-y-4">
            <Code>{prompt.text}</Code>
            <PromptTools prompt={prompt} />
            <p className="text-xs text-muted">
              About {prompt.tokens.toLocaleString("en-IN")} tokens in each step, before the task. Shorter is
              cheaper and often better.
            </p>
          </div>
        )}
      </Dialog>
    </>
  );
}

function PromptTools({ prompt }: { prompt: PromptView }) {
  if (prompt.tools.length === 0) return null;
  return (
    <section>
      <h3 className="mb-1 font-medium">The tools that it hears about</h3>
      <ul className="divide-y divide-line rounded-md border border-line">
        {prompt.tools.map((tool) => (
          <li key={tool.name} className="flex items-baseline gap-3 px-3 py-1.5">
            <span className="font-mono text-xs">{tool.name}</span>
            <span className="min-w-0 flex-1 truncate text-xs text-muted">{tool.description}</span>
            <span className="text-xs whitespace-nowrap text-muted tabular-nums">{tool.tokens} tokens</span>
          </li>
        ))}
      </ul>
      {prompt.tools.length > MANY_TOOLS && (
        <div className="mt-2">
          <Note tone="warn">
            With this many tools, a model picks the wrong one more often. Keep only what the agent needs.
          </Note>
        </div>
      )}
    </section>
  );
}
