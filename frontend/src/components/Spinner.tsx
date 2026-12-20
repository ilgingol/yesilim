import { LoaderCircle } from 'lucide-react';

export function Spinner({ label = 'Yükleniyor', fullPage = false }: { label?: string; fullPage?: boolean }) {
  return (
    <div className={fullPage ? 'spinner spinner-full' : 'spinner'} role="status" aria-label={label}>
      <LoaderCircle className="spin" size={28} />
      <span>{label}…</span>
    </div>
  );
}
