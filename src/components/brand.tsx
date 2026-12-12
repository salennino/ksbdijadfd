export function BrandMark({ size = 30, className = "" }: { size?: number; className?: string }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" fill="none" className={className} aria-hidden="true">
      <rect x="1" y="1" width="62" height="62" rx="17" fill="currentColor" fillOpacity=".025" stroke="currentColor" strokeOpacity=".15" />
      <path d="M32 12 24 25h8c4 0 6 2 6 5s-2 5-6 5h-10l7 15h8l-5-11c7-1 10-4 10-9 0-4-2-7-5-10l-5-8Z" fill="currentColor" />
      <path d="m13 24 6 26h10l-7-15 5 15h7L22 24l7 12-8 1-8-13Zm38 0-6 26H35l7-15-5 15h-7l12-26-7 12 8 1 8-13Z" fill="currentColor" fillOpacity=".86" />
      <path d="m24 25 8 0h-8l-3 11 7-11h4c4 0 6 2 6 5s-2 5-6 5h-3l-5-10Z" fill="var(--surface-inverse)" fillOpacity=".82" />
      <path d="m29 35 8 15h-7l-7-15h6Zm13 0-7 15h7l7-15h-7Z" fill="currentColor" fillOpacity=".78" />
    </svg>
  );
}

export function Wordmark({ compact = false }: { compact?: boolean }) {
  return (
    <div className="wordmark">
      <BrandMark size={compact ? 27 : 31} />
      {!compact && <><span>REGIEREN AI</span><small>LIQUID / 03</small></>}
    </div>
  );
}
