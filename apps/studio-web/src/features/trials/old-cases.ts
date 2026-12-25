export interface OldCase {
  input: string;
  peopleDid: string;
}

/** The server takes this many cases in one trial. */
export const MOST_CASES = 100;

/** Reads a table that was saved as CSV or copied from a spreadsheet. The first row has the titles. */
export function readTable(text: string): string[][] {
  const clean = text.replace(/^\uFEFF/, "").replace(/\r\n?/g, "\n");
  const separator = separatorOf(clean.split("\n", 1)[0] ?? "");
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = "";
  let isQuoted = false;
  for (let index = 0; index < clean.length; index++) {
    const letter = clean[index];
    if (isQuoted) {
      if (letter !== '"') cell += letter;
      else if (clean[index + 1] === '"') cell += clean[++index];
      else isQuoted = false;
    } else if (letter === '"' && cell === "") {
      isQuoted = true;
    } else if (letter === separator || letter === "\n") {
      row.push(cell.trim());
      cell = "";
      if (letter === "\n") {
        rows.push(row);
        row = [];
      }
    } else {
      cell += letter;
    }
  }
  rows.push([...row, cell.trim()]);
  return rows.filter((cells) => cells.some(Boolean));
}

/** Rows that miss one of the two texts are left out, and the page says how many. */
export function casesIn(table: string[][], inputColumn: number, peopleColumn: number): OldCase[] {
  return table
    .slice(1)
    .map((row) => ({ input: row[inputColumn] ?? "", peopleDid: row[peopleColumn] ?? "" }))
    .filter((one) => one.input && one.peopleDid);
}

function separatorOf(titles: string): string {
  const count = (letter: string) => titles.split(letter).length;
  return ["\t", ";", ","].reduce((best, letter) => (count(letter) > count(best) ? letter : best), ",");
}
