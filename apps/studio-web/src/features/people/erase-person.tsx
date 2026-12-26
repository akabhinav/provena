"use client";

import { useState } from "react";
import type { Colleague } from "./types";
import { Button } from "@/components/ui/button";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

interface Props {
  person: Colleague;
  onDone: () => void;
}

/** Forgets a person who may no longer sign in. The first click only explains, the second one does it. */
export function ErasePerson({ person, onDone }: Props) {
  const [isAsked, setAsked] = useState(false);
  const erase = useChange(
    async () => {
      await api.post("runtime", "privacy/erasures", { userId: person.userId });
      await api.delete("studio", `company/people/${person.userId}`);
    },
    { done: "Everything of this person is being deleted", refresh: ["studio", "runtime"], then: onDone },
  );
  if (!isAsked)
    return (
      <Button look="quiet" onClick={() => setAsked(true)}>
        Erase this person
      </Button>
    );
  return (
    <div className="w-full space-y-3">
      <Note tone="bad">
        This deletes the account, all runs that {person.name} started, and what agents remember about them. It
        cannot be undone.
      </Note>
      <Button look="danger" isBusy={erase.isPending} onClick={() => erase.mutate(undefined)}>
        Erase for good
      </Button>
    </div>
  );
}
