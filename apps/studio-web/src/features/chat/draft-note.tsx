import { Note } from "@/components/ui/parts";

/** Says what is real while a draft is tried, or what stops it. */
export function DraftNote({ problem }: { problem?: string }) {
  if (problem) return <Note tone="warn">Fix this first, then you can try it: {problem}</Note>;
  return (
    <Note>
      Give the draft a task, as a colleague would. An AI plays your apps, and every approval counts as given.
      Nothing real is read or changed there. Your documents are the real ones.
    </Note>
  );
}
