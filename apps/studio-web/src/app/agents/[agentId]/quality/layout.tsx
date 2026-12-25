import type { ReactNode } from "react";
import { QualityNav } from "@/features/quality/quality-nav";

interface Props {
  children: ReactNode;
  params: Promise<{ agentId: string }>;
}

export default async function QualityLayout({ children, params }: Props) {
  const { agentId } = await params;
  return (
    <div className="mx-auto max-w-4xl p-6 lg:p-8">
      <QualityNav agentId={agentId} />
      {children}
    </div>
  );
}
