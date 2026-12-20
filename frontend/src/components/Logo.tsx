export function Logo({ size = 32 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" aria-hidden="true" className="logo">
      <rect width="64" height="64" rx="16" fill="currentColor" />
      <path d="M32 50V28" stroke="#fff" strokeWidth="4" strokeLinecap="round" />
      <path d="M32 34c0-10 7-17 18-17 0 11-7 17-18 17Z" fill="#a8d5a2" />
      <path d="M32 40c0-9-6-15-16-15 0 10 6 15 16 15Z" fill="#fff" />
    </svg>
  );
}
