/** A decorative barcode drawn from the booking id. Same id, same bars; it encodes nothing scannable. */
export function Barcode({ value }: { value: number }) {
  let seed = (value * 2654435761) >>> 0
  const next = () => (seed = (seed * 1664525 + 1013904223) >>> 0) / 2 ** 32
  const bars: { x: number; w: number }[] = []
  let x = 0
  while (x < 196) {
    const w = 1 + Math.floor(next() * 3)
    bars.push({ x, w })
    x += w + 1 + Math.floor(next() * 3)
  }
  return (
    <div data-testid="barcode" aria-hidden="true" className="barcode">
      <svg viewBox="0 0 200 44" preserveAspectRatio="none" focusable="false">
        {bars.map((bar) => (
          <rect key={bar.x} x={bar.x} y="0" width={bar.w} height="44" />
        ))}
      </svg>
      <span>EB {String(value).padStart(8, '0')}</span>
    </div>
  )
}
