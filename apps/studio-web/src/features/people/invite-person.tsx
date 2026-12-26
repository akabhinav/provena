"use client";

import { useState } from "react";
import { RolesField } from "./roles-field";
import type { Colleague } from "./types";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

export function InvitePerson({ onClose }: { onClose: () => void }) {
  const [person, setPerson] = useState({ firstName: "", lastName: "", email: "" });
  const [roles, setRoles] = useState(["builder"]);
  const invite = useChange(() => api.post<Colleague>("studio", "company/people", { ...person, roles }), {
    done: "The invitation is on its way",
    refresh: ["studio"],
    then: onClose,
  });
  const field = (name: keyof typeof person, label: string, type = "text") => (
    <Field label={label}>
      <Input
        required
        type={type}
        value={person[name]}
        onChange={(event) => setPerson({ ...person, [name]: event.target.value })}
      />
    </Field>
  );
  return (
    <Dialog
      isOpen
      title="Invite a colleague"
      text="They get an email with a link to choose a password. It works for three days."
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          invite.mutate(undefined);
        }}
      >
        <div className="grid gap-4 sm:grid-cols-2">
          {field("firstName", "First name")}
          {field("lastName", "Last name")}
        </div>
        {field("email", "Email", "email")}
        <RolesField roles={roles} onChange={setRoles} />
        <div className="flex justify-end">
          <Button look="main" type="submit" isBusy={invite.isPending}>
            Invite
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
