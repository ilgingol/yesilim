import { useState } from 'react';
import { LocateFixed } from 'lucide-react';
import { canLocate, locateCity } from '../lib/locate';
import type { City } from '../types';

/**
 * "Konumumu bul": tarayıcı izin ister, izin verilirse en yakın il bulunur ve `onFound` ile bildirilir.
 * Konum yalnızca bu düğmeye basılınca istenir. Tarayıcı konum bulamıyorsa düğme hiç gösterilmez.
 */
export function LocateButton({ onFound, className = 'button button-ghost' }: {
  onFound: (city: City) => Promise<void> | void; className?: string;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!canLocate()) return null;

  async function locate() {
    setBusy(true);
    setError(null);
    try {
      await onFound(await locateCity());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Konum bulunamadı');
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <button type="button" className={className} onClick={locate} disabled={busy} data-testid="locate-button">
        <LocateFixed size={18} aria-hidden="true" /> {busy ? 'Konum bulunuyor…' : 'Konumumu bul'}
      </button>
      {error && <p className="field-error locate-error" role="alert" data-testid="locate-error">{error}</p>}
    </>
  );
}
