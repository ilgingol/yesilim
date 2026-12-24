import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../api';

interface AsyncState<T> {
  data: T | null;
  error: string | null;
  loading: boolean;
  reload: () => void;
}

/** Sayfa verisini yükler; hata mesajını ve yeniden yükleme fonksiyonunu döndürür. */
export function useAsync<T>(load: () => Promise<T>, deps: unknown[] = []): AsyncState<T> {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);

  // Yükleme fonksiyonu yalnızca bağımlılıklar değişince yenilenir.
  const run = useCallback(load, deps);

  useEffect(() => {
    let active = true;
    setLoading(true);
    run()
      .then((result) => {
        if (!active) return;
        setData(result);
        setError(null);
      })
      .catch((e: unknown) => {
        if (active) setError(e instanceof ApiError ? e.message : 'Veriler yüklenemedi');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [run, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  return { data, error, loading, reload };
}
