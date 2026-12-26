"use client";

import { useState } from "react";
import { ConnectWithKey } from "./connect-with-key";
import { ConnectWithSignIn } from "./connect-with-sign-in";
import type { KnownApp } from "./known-apps";

interface Props {
  app: KnownApp;
  onBack: () => void;
  onDone: () => void;
}

/** Signing in is easier than finding a key, so it comes first where the app offers both. */
export function ConnectKnownApp({ app, onBack, onDone }: Props) {
  const [wantsKey, setWantsKey] = useState(!app.signIn);
  const hasBoth = app.signIn && app.key;
  return (
    <>
      {wantsKey && app.key && <ConnectWithKey app={app} appKey={app.key} onBack={onBack} onDone={onDone} />}
      {!wantsKey && app.signIn && <ConnectWithSignIn app={app} signIn={app.signIn} onBack={onBack} />}
      {hasBoth && (
        <button
          type="button"
          className="mt-4 cursor-pointer text-sm font-medium underline"
          onClick={() => setWantsKey(!wantsKey)}
        >
          {wantsKey ? "Sign in instead" : "Use a key instead"}
        </button>
      )}
    </>
  );
}
