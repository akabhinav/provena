"use client";

import { useState } from "react";
import { TalkFields } from "./talk-fields";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Textarea } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Expectation, SavedTestCase, TestCase } from "@/lib/types";
import { useChange } from "@/lib/use-api";

const EMPTY: TestCase = {
  name: "",
  input: "",
  toolAnswers: {},
  isApproved: false,
  isCritical: false,
  expects: {},
};
const lines = (text: string) =>
  text
    .split("\n")
    .map((line) => line.trim())
    .filter(Boolean);
const text = (list?: string[] | null) => (list ?? []).join("\n");

/** The input, the prepared answers of the tools, and what a good run looks like. */
export function CaseForm({
  agentId,
  saved,
  onDone,
}: {
  agentId: string;
  saved?: SavedTestCase;
  onDone: () => void;
}) {
  const start = saved?.content ?? EMPTY;
  const [name, setName] = useState(start.name);
  const [input, setInput] = useState(start.input);
  const [answers, setAnswers] = useState(JSON.stringify(start.toolAnswers, null, 2));
  const [isCritical, setCritical] = useState(start.isCritical);
  const [isApproved, setApproved] = useState(start.isApproved);
  const [must, setMust] = useState(text(start.expects.mustUse));
  const [mustNot, setMustNot] = useState(text(start.expects.mustNotDo));
  const [has, setHas] = useState(text(start.expects.answerHas));
  const [judge, setJudge] = useState(start.expects.judgeBy ?? "");
  const [person, setPerson] = useState(start.person ?? null);
  const [problem, setProblem] = useState("");
  const save = useChange(
    (content: TestCase) => api.put("studio", `agents/${agentId}/test-cases`, { content, isConfirmed: true }),
    { done: "The case is confirmed and counts from now on", refresh: ["studio"], then: onDone },
  );
  const submit = () => {
    let toolAnswers: Record<string, unknown>;
    try {
      toolAnswers = JSON.parse(answers || "{}") as Record<string, unknown>;
    } catch {
      setProblem("The answers of the tools are not valid JSON");
      return;
    }
    const expects: Expectation = {
      ...start.expects,
      mustUse: lines(must),
      mustNotDo: lines(mustNot),
      answerHas: lines(has),
      judgeBy: judge.trim() || null,
    };
    const isEmpty = !Object.values(expects).some((rule) => (Array.isArray(rule) ? rule.length : rule));
    if (isEmpty && !person) {
      setProblem("Say at least one thing that you expect. Without it, every run would pass");
      return;
    }
    save.mutate({ ...start, name, input, toolAnswers, isCritical, isApproved, expects, person });
  };
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        submit();
      }}
    >
      <Field label="Name">
        <Input required value={name} onChange={(event) => setName(event.target.value)} />
      </Field>
      <Field label={person ? "First message of the person" : "Task for the agent"}>
        <Textarea required value={input} onChange={(event) => setInput(event.target.value)} />
      </Field>
      <TalkFields person={person} onChange={setPerson} />
      <Field
        label="What the tools answer"
        hint="No real app is used in a test. Give an answer for each tool by its name."
      >
        <Textarea
          className="min-h-32 font-mono text-xs"
          value={answers}
          onChange={(event) => setAnswers(event.target.value)}
        />
      </Field>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="It must use" hint="One tool on each line">
          <Textarea
            className="min-h-16 font-mono text-xs"
            value={must}
            onChange={(event) => setMust(event.target.value)}
          />
        </Field>
        <Field label="It must not do" hint="One tool on each line">
          <Textarea
            className="min-h-16 font-mono text-xs"
            value={mustNot}
            onChange={(event) => setMustNot(event.target.value)}
          />
        </Field>
        <Field label="The answer has" hint="One piece of text on each line">
          <Textarea className="min-h-16" value={has} onChange={(event) => setHas(event.target.value)} />
        </Field>
        <Field label="Rule for the AI judge" hint="For things that fixed checks cannot see">
          <Textarea className="min-h-16" value={judge} onChange={(event) => setJudge(event.target.value)} />
        </Field>
      </div>
      <Checkbox
        label="Critical: it must pass in every run"
        checked={isCritical}
        onChange={(event) => setCritical(event.target.checked)}
      />
      <Checkbox
        label="In this case a person approves the action"
        checked={isApproved}
        onChange={(event) => setApproved(event.target.checked)}
      />
      {problem && <Note tone="bad">{problem}</Note>}
      <div className="flex justify-end gap-2">
        <Button onClick={onDone}>Cancel</Button>
        <Button look="main" type="submit" isBusy={save.isPending}>
          Confirm the case
        </Button>
      </div>
    </form>
  );
}
