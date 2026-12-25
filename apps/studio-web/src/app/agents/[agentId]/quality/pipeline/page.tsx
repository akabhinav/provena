"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Trash2 } from "lucide-react";
import { Part } from "@/features/quality/part";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/form";
import { Card, Code, Loading, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange, useRead } from "@/lib/use-api";
import { ago } from "@/lib/words";

interface Key {
  keyId: string;
  name: string;
  createdBy: string;
  createdAt: string;
  lastUsed: string | null;
}

const STEP = `- name: Test the agent
  run: python3 provena_test.py --note "$GITHUB_SHA" --junit results.xml
  env:
    PROVENA_URL: https://the address of your studio service
    PROVENA_KEY: \${{ secrets.PROVENA_KEY }}`;

/** Lets a team test the agent each time that something around it changes. */
export default function PipelinePage() {
  const { agentId } = useParams<{ agentId: string }>();
  const path = `agents/${agentId}/pipeline-keys`;
  const keys = useRead<Key[]>("studio", path);
  const [name, setName] = useState("");
  const [secret, setSecret] = useState<string>();
  const add = useChange(() => api.post<{ secret: string }>("studio", path, { name }), {
    refresh: ["studio"],
    then: (made) => {
      setSecret(made.secret);
      setName("");
    },
  });
  const remove = useChange((keyId: string) => api.delete("studio", `${path}/${keyId}`), {
    done: "The key does not work any more",
    refresh: ["studio"],
  });
  return (
    <div className="space-y-8">
      <Part
        title="Test it from your build pipeline"
        text="When you change an app or a prompt in your own repository, the pipeline tests the agent and stops if it got worse. Publishing stays with people."
      >
        <Card className="p-4">
          <form
            className="flex items-end gap-3"
            onSubmit={(event) => {
              event.preventDefault();
              add.mutate(undefined);
            }}
          >
            <div className="flex-1">
              <Field label="Where will you use the key?">
                <Input
                  required
                  maxLength={80}
                  placeholder="GitHub of the finance team"
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                />
              </Field>
            </div>
            <Button look="main" type="submit" isBusy={add.isPending}>
              Make a key
            </Button>
          </form>
          {secret && (
            <div className="mt-4">
              <Note tone="warn">
                Copy this key now. It is not shown again. It can only test this agent.
                <div className="mt-2">
                  <Code>{secret}</Code>
                </div>
              </Note>
            </div>
          )}
        </Card>
      </Part>
      {!keys.data && <Loading error={keys.error} />}
      {!!keys.data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {keys.data.map((key) => (
              <li key={key.keyId} className="flex items-center gap-3 px-4 py-3">
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{key.name}</span>
                  <span className="text-xs text-muted">
                    Made by {key.createdBy}, {key.lastUsed ? `last used ${ago(key.lastUsed)}` : "never used"}
                  </span>
                </span>
                <Button
                  small
                  look="quiet"
                  aria-label={`Remove ${key.name}`}
                  onClick={() => remove.mutate(key.keyId)}
                >
                  <Trash2 className="size-4" />
                </Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      <Part
        title="The step for GitHub Actions"
        text="Copy tools/provena_test.py from the Provena repository into yours. It needs only Python. Other pipelines work in the same way."
      >
        <Code>{STEP}</Code>
      </Part>
    </div>
  );
}
