import { Empty } from "@/components/ui/parts";

interface Props {
  title: string;
  text: string;
  /** The first row has the titles. */
  rows: string[][];
}

/** One part of the report. It repeats its titles on every printed page. */
export function FactTable({ title, text, rows }: Props) {
  const [titles = [], ...facts] = rows;
  return (
    <section>
      <h2 className="text-base font-semibold">
        {title} ({facts.length.toLocaleString("en-IN")})
      </h2>
      <p className="mb-2 max-w-prose text-muted">{text}</p>
      {facts.length === 0 ? (
        <Empty title="Nothing on these days" />
      ) : (
        <div className="max-h-[28rem] overflow-auto rounded-lg border border-line bg-surface print:max-h-none print:overflow-visible">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-surface text-muted print:static">
              <tr>
                {titles.map((name) => (
                  <th key={name} className="px-3 py-2 font-medium">
                    {name}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-line border-t border-line">
              {facts.map((cells, index) => (
                <tr key={index} className="break-inside-avoid align-top">
                  {cells.map((cell, column) => (
                    <td key={column} className="px-3 py-1.5 break-words tabular-nums">
                      {cell}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
