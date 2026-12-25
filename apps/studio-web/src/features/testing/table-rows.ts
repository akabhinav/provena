export interface CaseRow {
  input: string;
  answer: string;
}

/** The server takes no more than this. */
const LONGEST_INPUT = 10_000;
const LONGEST_ANSWER = 1_500;
const MOST_ROWS = 200;

/** The rows that can become test cases, and how many cannot. */
export function rowsWith(
  table: string[][],
  inputColumn: number,
  answerColumn: number,
): { rows: CaseRow[]; left: number } {
  const all = table.slice(1);
  const rows = all
    .map((row) => ({ input: row[inputColumn] ?? "", answer: row[answerColumn] ?? "" }))
    .filter(({ input, answer }) => input && answer)
    .filter(({ input, answer }) => input.length <= LONGEST_INPUT && answer.length <= LONGEST_ANSWER)
    .slice(0, inputColumn === answerColumn ? 0 : MOST_ROWS);
  return { rows, left: all.length - rows.length };
}
