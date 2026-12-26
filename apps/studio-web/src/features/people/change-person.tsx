"use client";

import { useState } from "react";
import { ErasePerson } from "./erase-person";
import { RolesField } from "./roles-field";
import { ROLES, type Colleague } from "./types";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

interface Props {
  person: Colleague;
  onClose: () => void;
}

export function ChangePerson({ person, onClose }: Props) {
  const { userId, name, isActive } = person;
  // Roles from the sign-in system of the company are shown in the list, but not changed here.
  const [roles, setRoles] = useState(person.roles.filter((role) => ROLES.some((one) => one.name === role)));
  const save = useChange(
    (isActive: boolean) => api.put<Colleague>("studio", `company/people/${userId}`, { roles, isActive }),
    { done: "Saved", refresh: ["studio"], then: onClose },
  );
  const inviteAgain = useChange(() => api.post("studio", `company/people/${userId}/invitation`), {
    done: "The invitation is on its way",
  });
  return (
    <Dialog isOpen title={name} text={person.email} onClose={onClose}>
      <RolesField roles={roles} onChange={setRoles} />
      <p className="mt-3 text-xs text-muted">Changes reach open pages within five minutes.</p>
      <div className="mt-6 flex flex-wrap justify-end gap-2">
        <Button
          look={isActive ? "danger" : "plain"}
          className="mr-auto"
          isBusy={save.isPending}
          onClick={() => save.mutate(!isActive)}
        >
          {isActive ? "Block sign-in" : "Allow sign-in again"}
        </Button>
        {!person.hasChosenPassword && (
          <Button isBusy={inviteAgain.isPending} onClick={() => inviteAgain.mutate(undefined)}>
            Send the invitation again
          </Button>
        )}
        <Button look="main" isBusy={save.isPending} onClick={() => save.mutate(isActive)}>
          Save
        </Button>
      </div>
      {!isActive && (
        <div className="mt-6 border-t border-line pt-4">
          <ErasePerson person={person} onDone={onClose} />
        </div>
      )}
    </Dialog>
  );
}
