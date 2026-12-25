/** A row of numbers, each with its label. */
export function Tiles({ tiles }: { tiles: { label: string; value: string }[] }) {
  return (
    <dl className="grid grid-cols-2 gap-px overflow-hidden rounded-lg border border-line bg-line lg:grid-cols-4">
      {tiles.map((tile) => (
        <div key={tile.label} className="bg-surface px-4 py-3">
          <dt className="text-xs text-muted">{tile.label}</dt>
          <dd className="mt-0.5 text-xl font-semibold">{tile.value}</dd>
        </div>
      ))}
    </dl>
  );
}
