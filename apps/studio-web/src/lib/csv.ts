/** Makes a CSV text that spreadsheets open well. */
export function toCsv(rows: string[][]): string {
  return rows.map((row) => row.map(toCell).join(",")).join("\r\n");
}

/** A cell that starts like a formula gets a quote in front, so a spreadsheet does not run it. */
function toCell(text: string): string {
  const isFormula = /^[=+\-@\t\r]/.test(text) && Number.isNaN(Number(text));
  const safe = isFormula ? `'${text}` : text;
  return /[",\n\r]/.test(safe) ? `"${safe.replaceAll('"', '""')}"` : safe;
}

/** Saves a text as a file on the computer of the person. The mark in front keeps every letter right. */
export function saveCsv(name: string, rows: string[][]) {
  const address = URL.createObjectURL(new Blob(["\uFEFF", toCsv(rows)], { type: "text/csv" }));
  const link = document.createElement("a");
  link.href = address;
  link.download = name;
  link.click();
  URL.revokeObjectURL(address);
}
