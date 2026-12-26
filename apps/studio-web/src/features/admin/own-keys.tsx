"use client";

import { useState } from "react";
import { KeyRound } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { Badge, Card, Loading } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange, useRead } from "@/lib/use-api";

interface Offer {
  provider: string;
  title: string;
  models: Partial<Record<"fast" | "balanced" | "deep", string>>;
  ending?: string | null;
}

/** Where an admin makes a key at each provider. */
const KEY_PAGES: Record<string, string> = {
  anthropic: "https://platform.claude.com/settings/keys",
  openai: "https://platform.openai.com/api-keys",
  gemini: "https://aistudio.google.com/apikey",
  sarvam: "https://indus.sarvam.ai/key-management",
};

/** The company's own accounts at the makers of AI models. */
export function OwnKeys() {
  const offers = useRead<Offer[]>("models", "own-keys");
  const [chosen, setChosen] = useState<Offer>();
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">Your own AI keys</h2>
      <p className="mb-3 max-w-prose text-muted">
        Use your own account at a maker of AI models. New work then goes only there, and they bill you
        directly. Live agents move over when you test and publish their next version.
      </p>
      {offers.data ? (
        <Card className="divide-y divide-line p-0">
          {offers.data.map((offer) => (
            <OfferRow key={offer.provider} offer={offer} onChoose={() => setChosen(offer)} />
          ))}
        </Card>
      ) : (
        <Loading error={offers.error} />
      )}
      {chosen && <KeyDialog offer={chosen} onClose={() => setChosen(undefined)} />}
    </section>
  );
}

function OfferRow({ offer, onChoose }: { offer: Offer; onChoose: () => void }) {
  const remove = useChange(() => api.delete("models", `own-keys/${offer.provider}`), {
    done: `The key for ${offer.title} is gone`,
    refresh: ["models"],
  });
  return (
    <div className="flex flex-wrap items-center gap-3 px-4 py-3">
      <div className="min-w-48 flex-1">
        <p className="flex items-center gap-2 font-medium">
          {offer.title}
          {offer.ending && <Badge tone="good">In use, ends in {offer.ending}</Badge>}
        </p>
        <p className="text-xs text-muted">{[...new Set(Object.values(offer.models))].join(", ")}</p>
      </div>
      <Button small onClick={onChoose}>
        <KeyRound className="size-3.5" aria-hidden />
        {offer.ending ? "Replace" : "Add key"}
      </Button>
      {offer.ending && (
        <Button small look="quiet" isBusy={remove.isPending} onClick={() => remove.mutate(undefined)}>
          Remove
        </Button>
      )}
    </div>
  );
}

function KeyDialog({ offer, onClose }: { offer: Offer; onClose: () => void }) {
  const [key, setKey] = useState("");
  const save = useChange(() => api.put("models", `own-keys/${offer.provider}`, { key }), {
    done: `${offer.title} answers with your key`,
    refresh: ["models"],
    then: onClose,
  });
  const page = KEY_PAGES[offer.provider];
  return (
    <Dialog
      isOpen
      title={`Your key for ${offer.title}`}
      text="We ask one tiny question to see that it works. Then the key is locked away, and nobody can read it again."
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(undefined);
        }}
      >
        <Field label="Key">
          <Input
            required
            type="password"
            autoComplete="off"
            minLength={12}
            value={key}
            onChange={(event) => setKey(event.target.value.trim())}
          />
        </Field>
        {page && (
          <p>
            <a className="text-accent underline" href={page} target="_blank" rel="noreferrer">
              Make a key at {offer.title}
            </a>
          </p>
        )}
        <Button type="submit" look="main" isBusy={save.isPending}>
          Try it and save
        </Button>
      </form>
    </Dialog>
  );
}
