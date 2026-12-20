import { TriangleAlert } from 'lucide-react';

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="error-state" role="alert">
      <TriangleAlert size={22} />
      <p>{message}</p>
      {onRetry && <button type="button" className="button button-ghost" onClick={onRetry}>Tekrar dene</button>}
    </div>
  );
}
