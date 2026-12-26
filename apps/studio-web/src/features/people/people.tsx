"use client";

import { useState } from "react";
import { Plus } from "lucide-react";
import { ChangePerson } from "./change-person";
import { InvitePerson } from "./invite-person";
import { ROLES, type Colleague, type PeopleView } from "./types";
import { Button } from "@/components/ui/button";
import { Badge, Card, Loading, Note } from "@/components/ui/parts";
import { useRead } from "@/lib/use-api";

export function People() {
  const { data, error } = useRead<PeopleView>("studio", "company/people");
  const [open, setOpen] = useState<Colleague | "new">();
  if (!data) return <Loading error={error} />;
  if (!data.isManagedHere)
    return <Note>Your company manages people and their roles in its own sign-in system.</Note>;
  return (
    <section>
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-base font-semibold">People ({data.people.length})</h2>
        <Button look="main" onClick={() => setOpen("new")}>
          <Plus className="size-4" aria-hidden /> Invite
        </Button>
      </div>
      <Card>
        <ul className="divide-y divide-line">
          {data.people.map((person) => (
            <Row key={person.userId} person={person} onOpen={() => setOpen(person)} />
          ))}
        </ul>
      </Card>
      {open === "new" && <InvitePerson onClose={() => setOpen(undefined)} />}
      {open && open !== "new" && <ChangePerson person={open} onClose={() => setOpen(undefined)} />}
    </section>
  );
}

function Row({ person, onOpen }: { person: Colleague; onOpen: () => void }) {
  const titles = person.roles.map((role) => ROLES.find((one) => one.name === role)?.title ?? role);
  return (
    <li className="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-2.5">
      <div className="min-w-0 flex-1 basis-48">
        <p className="truncate font-medium">{person.name}</p>
        <p className="truncate text-xs text-muted">{person.email}</p>
      </div>
      {!person.isActive && <Badge tone="bad">Blocked</Badge>}
      {person.isActive && !person.hasChosenPassword && <Badge tone="warn">Invited</Badge>}
      <span className="text-muted">{titles.join(", ") || "Talks with agents"}</span>
      <Button small aria-label={`Change ${person.name}`} onClick={onOpen}>
        Change
      </Button>
    </li>
  );
}
