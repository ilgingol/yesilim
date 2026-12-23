import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="page empty-state" data-testid="not-found">
      <h1>Sayfa bulunamadı</h1>
      <p>Aradığınız sayfa taşınmış veya hiç var olmamış olabilir.</p>
      <Link to="/" className="button button-primary">Bugün sayfasına dön</Link>
    </div>
  );
}
