"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { LiveCheckForm } from "@/features/quality/live-check-form";
import { toFixIn } from "@/features/quality/live-reports";
import type { LiveQuality, ReviewBoard, ReviewItem } from "@/features/quality/live-types";
import { Part } from "@/features/quality/part";
import { QualityAlerts } from "@/features/quality/quality-alerts";
import { ReviewCard } from "@/features/quality/review-card";
import { ScoreRow } from "@/features/quality/score-row";
import { SuggestFix } from "@/features/quality/suggest-fix";
import { Trend } from "@/features/quality/trend";
import { trustIn } from "@/features/quality/trust";
import { Button } from "@/components/ui/button";
import { Card, Empty, Loading } from "@/components/ui/parts";
import { Tiles } from "@/components/ui/tiles";
import type { AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function RealRunsPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const live = useRead<LiveQuality>("runtime", `agents/${agentId}/live-quality`, { every: 10_000 });
  const board = useRead<ReviewBoard>("runtime", `agents/${agentId}/reviews`, { every: 10_000 });
  if (!live.data || !board.data) return <Loading error={live.error ?? board.error} />;
  const settings = <Settings agentId={agentId} live={live.data} />;
  const isOff = live.data.check.share === 0;
  return (
    <div className="space-y-8">
      <QualityAlerts agentId={agentId} />
      {isOff && settings}
      <Numbers live={live.data} board={board.data} />
      <Scores live={live.data} />
      <ToLookAt agentId={agentId} items={board.data.waiting} />
      {!isOff && settings}
    </div>
  );
}

/** It stands first until the judge is on, because the rest of the page needs it. */
function Settings({ agentId, live }: { agentId: string; live: LiveQuality }) {
  const { share, alertBelow } = live.check;
  return (
    <Part title="How closely do we look?" text="The judge measures what you chose under What we measure.">
      <LiveCheckForm key={`${share} ${alertBelow}`} agentId={agentId} check={live.check} />
    </Part>
  );
}

const SHOWN_FIRST = 3;

function ToLookAt({ agentId, items }: { agentId: string; items: ReviewItem[] }) {
  const [showsAll, setShowsAll] = useState(false);
  const view = useRead<AgentView>("studio", `agents/${agentId}`).data;
  const shown = showsAll ? items : items.slice(0, SHOWN_FIRST);
  return (
    <Part
      title="Runs to look at"
      text="Say if they were good. This also shows if the judge can be trusted."
      action={view && <SuggestFix view={view} wentWrong={toFixIn(items)} />}
    >
      {items.length === 0 && (
        <Empty title="Nothing to look at">
          Runs with a low score or a thumb down come here. People give thumbs on the page of a run and under
          Try it.
        </Empty>
      )}
      <div className="space-y-3">
        {shown.map((item) => (
          <ReviewCard key={item.runId} agentId={agentId} item={item} />
        ))}
      </div>
      {shown.length < items.length && (
        <Button className="mt-3" onClick={() => setShowsAll(true)}>
          Show {items.length - shown.length} more
        </Button>
      )}
    </Part>
  );
}

function Numbers({ live, board }: { live: LiveQuality; board: ReviewBoard }) {
  const trust = trustIn(board.agreement);
  const measured = Math.max(0, ...live.metrics.map((metric) => metric.runs));
  return (
    <section>
      <Tiles
        tiles={[
          { label: "Runs measured in 30 days", value: String(measured) },
          { label: "Thumbs up", value: String(board.thumbsUp) },
          { label: "Thumbs down", value: String(board.thumbsDown) },
          { label: "Judge and people", value: trust.title },
        ]}
      />
      <p className="mt-2 text-muted">{trust.text}</p>
    </section>
  );
}

function Scores({ live }: { live: LiveQuality }) {
  if (live.metrics.length === 0) {
    return live.check.share > 0 ? (
      <Part title="How good is it in real work?" text="No run was measured yet. The next runs will be." />
    ) : null;
  }
  return (
    <Part
      title="How good is it in real work?"
      text="The average of the last 30 days. The weakest point comes first, with its weakest run."
    >
      <Card className="px-4 py-1">
        <ul className="divide-y divide-line">
          {live.metrics.map((metric) => (
            <ScoreRow
              key={metric.metric}
              score={{ ...metric, score: metric.average }}
              note={
                <Link className="text-accent underline" href={`/runs/${metric.weakestRunId}`}>
                  Weakest run
                </Link>
              }
            />
          ))}
        </ul>
      </Card>
      <Card className="mt-3 p-4">
        <Trend
          days={live.days}
          metrics={live.metrics.map((metric) => metric.metric)}
          limit={live.check.alertBelow}
        />
      </Card>
    </Part>
  );
}
