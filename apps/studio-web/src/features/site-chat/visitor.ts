export interface VisitorAnswer {
  runId: string;
  state: "WORKING" | "ASKING_A_PERSON" | "ANSWERED" | "NO_ANSWER";
  text: string | null;
}
export interface Line {
  id: string;
  question: string;
  answer?: VisitorAnswer;
}
export interface Talk {
  key: string;
  talkId: string;
  lines: Line[];
}

const nameOf = (channelId: string) => `provena-chat-${channelId}`;

/** The browser keeps the key and the talk, so a visitor who opens the next page goes on talking. */
export function readTalk(channelId: string): Talk {
  try {
    const saved = window.localStorage.getItem(nameOf(channelId));
    if (saved) return JSON.parse(saved) as Talk;
  } catch {
    // Some browsers keep nothing for a window inside another website. Then each page starts anew.
  }
  return newTalk();
}

export function newTalk(key = newKey()): Talk {
  return { key, talkId: crypto.randomUUID(), lines: [] };
}

export function saveTalk(channelId: string, talk: Talk): void {
  try {
    window.localStorage.setItem(nameOf(channelId), JSON.stringify(talk));
  } catch {
    // The talk still works, it is only not remembered.
  }
}

export async function askChat<T>(path: string, key?: string, body?: unknown): Promise<T> {
  const answer = await fetch(`/api/site-chat/${path}`, {
    method: body ? "POST" : "GET",
    headers: { "content-type": "application/json", ...(key && { "x-visitor-key": key }) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const read = (await answer.json()) as T & { message?: string };
  if (!answer.ok) throw new Error(read.message ?? "The chat does not answer right now");
  return read;
}

function newKey(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}
