import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { askChat, newTalk, readTalk, saveTalk, type Talk, type VisitorAnswer } from "./visitor";

const LOOK_AGAIN = 1_000;
const isOpen = (answer?: VisitorAnswer) => answer?.state === "WORKING" || answer?.state === "ASKING_A_PERSON";

/** Sends what the visitor writes, and looks for the answer until it is there. */
export function useSiteChat(channelId: string) {
  const window = useQuery({
    queryKey: ["chat", channelId],
    queryFn: () => askChat<{ title: string }>(channelId),
    retry: 1,
  });
  const [talk, setTalk] = useState(() => readTalk(channelId));
  const [problem, setProblem] = useState<string>();
  const [isSending, setSending] = useState(false);
  useEffect(() => saveTalk(channelId, talk), [channelId, talk]);

  const waiting = talk.lines.find((line) => isOpen(line.answer))?.answer;
  useQuery({
    queryKey: ["chat", channelId, waiting?.runId],
    queryFn: async () => {
      const news = await askChat<VisitorAnswer>(`${channelId}/${waiting!.runId}`, talk.key);
      setTalk((before) => withAnswer(before, news));
      return news;
    },
    enabled: !!waiting,
    refetchInterval: LOOK_AGAIN,
  });

  const send = async (text: string) => {
    const id = crypto.randomUUID();
    setSending(true);
    setProblem(undefined);
    try {
      const answer = await askChat<VisitorAnswer>(channelId, talk.key, {
        messageId: id,
        talkId: talk.talkId,
        text,
      });
      setTalk((before) => ({ ...before, lines: [...before.lines, { id, question: text, answer }] }));
      return true;
    } catch (failure) {
      setProblem((failure as Error).message);
      return false;
    } finally {
      setSending(false);
    }
  };
  return {
    title: window.data?.title,
    isMissing: window.isError,
    lines: talk.lines,
    problem,
    isBusy: isSending || !!waiting,
    send,
    startAgain: () => setTalk((before) => newTalk(before.key)),
  };
}

const withAnswer = (talk: Talk, answer: VisitorAnswer): Talk => ({
  ...talk,
  lines: talk.lines.map((line) => (line.answer?.runId === answer.runId ? { ...line, answer } : line)),
});
