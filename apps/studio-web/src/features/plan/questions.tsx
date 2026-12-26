import { useState } from "react";
import type { Question, Reply } from "./types";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Card } from "@/components/ui/parts";
import { cn } from "@/lib/cn";

interface Props {
  wish: string;
  questions: Question[];
  isBusy: boolean;
  onAnswer: (replies: Reply[]) => void;
  onBack: () => void;
}

/** Only what would change the design is asked, and most answers are one click. */
export function Questions({ wish, questions, isBusy, onAnswer, onBack }: Props) {
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const isReady = questions.every(({ question }) => answers[question]?.trim());
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        onAnswer(questions.map(({ question }) => ({ question, answer: answers[question] ?? "" })));
      }}
    >
      <p className="border-l-2 border-accent pl-3 text-muted">{wish}</p>
      <h2 className="text-base font-semibold">
        {questions.length === 1 ? "One question first" : `${questions.length} questions first`}
      </h2>
      {questions.map(({ question, choices }) => (
        <Card key={question} className="p-4">
          <fieldset>
            <legend className="mb-2 font-medium">{question}</legend>
            <div className="mb-3 flex flex-wrap gap-2">
              {choices.map((choice) => (
                <Button
                  key={choice}
                  aria-pressed={answers[question] === choice}
                  className={cn(
                    "h-auto min-h-9 py-1.5 text-left whitespace-normal",
                    answers[question] === choice && "border-accent bg-accent-soft",
                  )}
                  onClick={() => setAnswers({ ...answers, [question]: choice })}
                >
                  {choice}
                </Button>
              ))}
            </div>
            <Input
              aria-label={`Your own answer: ${question}`}
              placeholder="Or say it in your own words"
              maxLength={2000}
              value={choices.includes(answers[question] ?? "") ? "" : (answers[question] ?? "")}
              onChange={(event) => setAnswers({ ...answers, [question]: event.target.value })}
            />
          </fieldset>
        </Card>
      ))}
      <div className="flex justify-between gap-2">
        <Button look="quiet" onClick={onBack}>
          Back
        </Button>
        <Button look="main" type="submit" isBusy={isBusy} disabled={!isReady}>
          Show me the plan
        </Button>
      </div>
    </form>
  );
}
