"use client";

import { Button } from "@/components/ui/button";
import { Empty } from "@/components/ui/parts";

export default function ErrorPage({ reset }: { error: Error; reset: () => void }) {
  return (
    <div className="p-8">
      <Empty title="This page could not be shown">
        <p className="mb-4">Your work is saved up to the last change that said &quot;Saved&quot;.</p>
        <Button onClick={reset}>Try again</Button>
      </Empty>
    </div>
  );
}
