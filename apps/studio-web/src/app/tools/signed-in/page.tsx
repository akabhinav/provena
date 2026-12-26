"use client";

import { useEffect, useRef } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useFinishSignIn } from "@/features/tools/use-connect";
import { Empty, PageHead } from "@/components/ui/parts";

/** Apps send an admin back to this page after signing in. */
export default function SignedInPage() {
  const router = useRouter();
  const { mutate: finish, error } = useFinishSignIn(() => router.replace("/tools"));
  const hasBegun = useRef(false);
  useEffect(() => {
    // The answer of the app works only once, also when React runs this twice.
    if (hasBegun.current) return;
    hasBegun.current = true;
    const answer = Object.fromEntries(new URLSearchParams(window.location.search));
    // It must not stay in the history of the browser.
    window.history.replaceState(null, "", window.location.pathname);
    finish(answer);
  }, [finish]);
  return (
    <div className="mx-auto max-w-4xl space-y-4 p-6 lg:p-8">
      <PageHead title="Connect an app" />
      {error ? (
        <Empty title={error.message}>
          <Link href="/tools" className="font-medium underline">
            Back to the tools
          </Link>
        </Empty>
      ) : (
        <Empty title="One moment">Provena reads which tools the app has.</Empty>
      )}
    </div>
  );
}
