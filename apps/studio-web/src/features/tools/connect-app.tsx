"use client";

import { useState } from "react";
import { ConnectKnownApp } from "./connect-known-app";
import { ConnectOtherApp } from "./connect-other-app";
import { KNOWN_APPS, type KnownApp } from "./known-apps";
import { Input } from "@/components/ui/form";
import { Dialog } from "@/components/ui/dialog";

/** First the admin says which app it is. For a known one, only its key is missing then. */
export function ConnectApp({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const [app, setApp] = useState<KnownApp | "other">();
  const back = () => setApp(undefined);
  const close = () => {
    back();
    onClose();
  };
  return (
    <Dialog
      title={app && app !== "other" ? `Connect ${app.title}` : "Connect an app"}
      text={
        app ? "The secret is locked at once. No agent and no person can read it again." : "Which app is it?"
      }
      isOpen={isOpen}
      onClose={close}
    >
      {!app && <Choose onChoose={setApp} />}
      {app === "other" && <ConnectOtherApp onBack={back} onDone={close} />}
      {app && app !== "other" && <ConnectKnownApp app={app} onBack={back} onDone={close} />}
    </Dialog>
  );
}

function Choose({ onChoose }: { onChoose: (app: KnownApp | "other") => void }) {
  const [search, setSearch] = useState("");
  const words = search.trim().toLowerCase();
  const found = KNOWN_APPS.filter((app) => `${app.title} ${app.text}`.toLowerCase().includes(words));
  return (
    <div className="space-y-3">
      <Input
        type="search"
        aria-label="Find an app"
        placeholder="Find an app, such as mail or tickets"
        value={search}
        onChange={(event) => setSearch(event.target.value)}
      />
      <div className="grid gap-2 sm:grid-cols-2">
        {found.map((app) => (
          <Choice key={app.name} title={app.title} text={app.text} onClick={() => onChoose(app)} />
        ))}
        <Choice
          title="Another app"
          text="Any web API with an OpenAPI file, an MCP server, or an agent of another platform"
          onClick={() => onChoose("other")}
          isWide
        />
      </div>
    </div>
  );
}

interface ChoiceProps {
  title: string;
  text: string;
  onClick: () => void;
  isWide?: boolean;
}

function Choice({ title, text, onClick, isWide }: ChoiceProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`cursor-pointer rounded-lg border border-line px-4 py-3 text-left hover:border-accent hover:bg-accent-soft ${isWide ? "sm:col-span-2" : ""}`}
    >
      <span className="block font-medium">{title}</span>
      <span className="block text-xs text-muted">{text}</span>
    </button>
  );
}
