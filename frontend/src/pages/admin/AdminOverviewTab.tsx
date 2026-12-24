import { Activity, Droplet, Inbox, Leaf, MessageCircleReply, Sprout, Timer, UserPlus, Users } from 'lucide-react';
import { api } from '../../api';
import { ErrorState } from '../../components/ErrorState';
import { Spinner } from '../../components/Spinner';
import { healthInfo } from '../../lib/format';
import { formatHours } from '../../lib/questions';
import type { HealthStatus } from '../../types';
import { useAsync } from '../../hooks/useAsync';

const HEALTH_ORDER: HealthStatus[] = ['HEALTHY', 'NEEDS_ATTENTION', 'SICK'];

export function AdminOverviewTab() {
  const { data, error, loading, reload } = useAsync(api.adminOverview);

  if (loading && !data) return <Spinner label="Özet hazırlanıyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const topMax = Math.max(1, ...data.topSpecies.map((s) => s.plantCount));
  const days = `son ${data.periodDays} gün`;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Genel bakış</h1>
          <p className="muted">Uygulama geneli sayılar; kullanıcıların bitki ayrıntıları gösterilmez.</p>
        </div>
      </div>
      <ul className="stat-tiles" data-testid="admin-overview">
        <Tile icon={<Users size={18} />} label="Kullanıcı" value={data.userCount} hint={`${data.adminCount} yönetici · ${data.gardenerCount} bahçıvan`} testId="admin-users-count" />
        <Tile icon={<Activity size={18} />} label="Aktif kullanıcı" value={data.activeUsers} hint={`${days} içinde bakım kaydı giren`} testId="admin-active" />
        <Tile icon={<UserPlus size={18} />} label="Yeni kayıt" value={data.newUsers} hint={days} testId="admin-new" />
        <Tile icon={<Leaf size={18} />} label="Bitki" value={data.plantCount} hint={`katalogda ${data.speciesCount} tür`} testId="admin-plants" />
        <Tile icon={<Droplet size={18} />} label="Sulama" value={data.wateredCount} hint={days} testId="admin-watered" />
        <Tile icon={<Sprout size={18} />} label="Gübreleme" value={data.fertilizedCount} hint={days} testId="admin-fertilized" />
      </ul>

      <section aria-labelledby="advice-heading">
        <h2 id="advice-heading" className="card-title section-title">Bahçıvana sorulanlar</h2>
        <ul className="stat-tiles" data-testid="admin-advice">
          <Tile icon={<Inbox size={18} />} label="Yanıt bekleyen" value={data.openQuestions}
            hint={data.openQuestions > 0 && data.gardenerCount === 0 ? 'yanıtlayacak bahçıvan yok' : 'şu anda'} testId="admin-open-questions" />
          <Tile icon={<MessageCircleReply size={18} />} label="Yanıtlanan" value={data.answeredQuestions} hint={days} testId="admin-answered-questions" />
          <Tile icon={<Timer size={18} />} label="Ortalama yanıt süresi" value={formatHours(data.averageAnswerHours)} hint={days} testId="admin-answer-time" />
        </ul>
      </section>

      <div className="stats-grid">
        <section className="card" data-testid="admin-health">
          <h2 className="card-title">Tüm bitkilerin sağlığı</h2>
          <ul className="health-counts">
            {HEALTH_ORDER.map((s) => (
              <li key={s}>
                <span className={`health-dot ${healthInfo[s].className}`} aria-hidden="true" />
                {healthInfo[s].label}<b>{data.health[s]}</b>
              </li>
            ))}
          </ul>
        </section>

        <section className="card" data-testid="admin-top-species">
          <h2 className="card-title">En çok yetiştirilen türler</h2>
          {data.topSpecies.length === 0 ? (
            <p className="muted">Henüz katalogdan tür seçilmiş bitki yok.</p>
          ) : (
            <ol className="rank-list">
              {data.topSpecies.map((s) => (
                <li key={s.speciesId}>
                  <span className="rank-name">{s.commonName}</span>
                  <span className="meter" aria-hidden="true"><span style={{ width: `${(s.plantCount / topMax) * 100}%` }} /></span>
                  <b>{s.plantCount}</b>
                </li>
              ))}
            </ol>
          )}
        </section>
      </div>
    </div>
  );
}

function Tile({ icon, label, value, hint, testId }: { icon: React.ReactNode; label: string; value: number | string; hint: string; testId: string }) {
  return (
    <li className="stat-tile" data-testid={testId}>
      <span className="stat-label">{icon}{label}</span>
      <span className="stat-value">{value}</span>
      <span className="stat-hint">{hint}</span>
    </li>
  );
}
