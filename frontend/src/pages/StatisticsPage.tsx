import { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, BarChart3, Droplet, NotebookPen, Sprout, Table2, Timer } from 'lucide-react';
import { api } from '../api';
import { ErrorState } from '../components/ErrorState';
import { HealthBadge } from '../components/HealthBadge';
import { Spinner } from '../components/Spinner';
import { formatShortDate, healthInfo } from '../format';
import type { HealthStatus, Statistics, WeeklyActivity } from '../types';
import { useAsync } from '../useAsync';

const PERIODS = [
  { days: 7, label: '1 hafta' },
  { days: 30, label: '1 ay' },
  { days: 90, label: '3 ay' },
  { days: 365, label: '1 yıl' },
];

const HEALTH_ORDER: HealthStatus[] = ['HEALTHY', 'NEEDS_ATTENTION', 'SICK'];

/** Bakım istatistikleri: seçilen dönemin özeti, son 12 haftanın etkinliği, sağlık dağılımı ve bitki bazında tablo. */
export function StatisticsPage() {
  const [days, setDays] = useState(30);
  const { data, error, loading, reload } = useAsync(() => api.statistics(days), [days]);

  if (loading && !data) return <Spinner label="İstatistikler hesaplanıyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>İstatistikler</h1>
          <p className="muted" data-testid="stats-period">
            {formatShortDate(data.from)} – {formatShortDate(data.to)} · {data.plantCount} bitki
          </p>
        </div>
        <fieldset className="segmented" aria-label="Dönem">
          {PERIODS.map((p) => (
            <label key={p.days} className={p.days === days ? 'active' : undefined}>
              <input type="radio" name="period" value={p.days} checked={p.days === days}
                onChange={() => setDays(p.days)} data-testid={`period-${p.days}`} />
              {p.label}
            </label>
          ))}
        </fieldset>
      </div>

      {data.overdueNow > 0 && (
        <p className="stats-warning" role="status" data-testid="stats-overdue">
          <AlertTriangle size={18} aria-hidden="true" />
          Şu an {data.overdueNow} bitkinin sulaması gecikmiş.
        </p>
      )}

      <ul className="stat-tiles" aria-busy={loading}>
        <StatTile icon={<Droplet size={18} />} label="Sulama" value={String(data.wateredCount)} testId="stat-watered" />
        <StatTile icon={<Sprout size={18} />} label="Gübreleme" value={String(data.fertilizedCount)} testId="stat-fertilized" />
        <StatTile icon={<Timer size={18} />} label="Zamanında sulama"
          value={data.onTimePercent == null ? '—' : `%${data.onTimePercent}`}
          hint={data.onTimePercent == null ? 'Henüz yeterli kayıt yok' : 'Aralık + 1 gün içinde yapılanlar'}
          testId="stat-on-time" />
        <StatTile icon={<NotebookPen size={18} />} label="Not" value={String(data.noteCount)} testId="stat-notes" />
      </ul>

      <WeeklyChart weeks={data.weekly} />

      <div className="stats-grid">
        <HealthCard health={data.health} total={data.plantCount} />
        <PlantTable stats={data} />
      </div>
    </div>
  );
}

function StatTile({ icon, label, value, hint, testId }: {
  icon: React.ReactNode; label: string; value: string; hint?: string; testId: string;
}) {
  return (
    <li className="stat-tile" data-testid={testId}>
      <span className="stat-label">{icon}{label}</span>
      <span className="stat-value">{value}</span>
      {hint && <span className="stat-hint">{hint}</span>}
    </li>
  );
}

/** Grafiğin üst sınırı: en büyük haftalık toplamın üstündeki çift sayı (en az 2), ızgara çizgileri yarıda. */
export function chartMax(weeks: WeeklyActivity[]): number {
  const max = Math.max(0, ...weeks.map((w) => w.watered + w.fertilized));
  return Math.max(2, Math.ceil(max / 2) * 2);
}

/** Son 12 haftanın yığılmış sütun grafiği (sulama + gübreleme); tablo görünümüne geçilebilir. */
function WeeklyChart({ weeks }: { weeks: WeeklyActivity[] }) {
  const [asTable, setAsTable] = useState(false);
  const [active, setActive] = useState<number | null>(null);
  const max = chartMax(weeks);
  const empty = weeks.every((w) => w.watered + w.fertilized === 0);
  const weekLabel = (w: WeeklyActivity) => `${formatShortDate(w.weekStart)} haftası`;

  return (
    <section className="card" data-testid="weekly-chart">
      <div className="chart-head">
        <h2 className="card-title"><BarChart3 size={18} /> Son 12 hafta</h2>
        <button type="button" className="button button-small" onClick={() => setAsTable(!asTable)}
          aria-pressed={asTable} data-testid="chart-table-toggle">
          {asTable ? <><BarChart3 size={15} /> Grafik</> : <><Table2 size={15} /> Tablo</>}
        </button>
      </div>
      <ul className="chart-legend">
        <li><span className="legend-swatch series-water" /> Sulama</li>
        <li><span className="legend-swatch series-fertilize" /> Gübreleme</li>
      </ul>

      {asTable ? (
        <table className="data-table" data-testid="weekly-table">
          <thead><tr><th scope="col">Hafta</th><th scope="col">Sulama</th><th scope="col">Gübreleme</th></tr></thead>
          <tbody>
            {weeks.map((w) => (
              <tr key={w.weekStart}><th scope="row">{weekLabel(w)}</th><td>{w.watered}</td><td>{w.fertilized}</td></tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="bar-chart" onMouseLeave={() => setActive(null)}>
          <div className="bar-grid" aria-hidden="true">
            <span style={{ bottom: '100%' }}><em>{max}</em></span>
            <span style={{ bottom: '50%' }}><em>{max / 2}</em></span>
            <span style={{ bottom: 0 }}><em>0</em></span>
          </div>
          <ol className="bars">
            {weeks.map((w, i) => {
              const total = w.watered + w.fertilized;
              return (
                <li key={w.weekStart} className={`bar-column${active === i ? ' is-active' : ''}`}
                  tabIndex={0} onMouseEnter={() => setActive(i)} onFocus={() => setActive(i)} onBlur={() => setActive(null)}
                  aria-label={`${weekLabel(w)}: ${w.watered} sulama, ${w.fertilized} gübreleme`} data-testid="week-bar">
                  <span className="bar-stack" style={{ height: `${(total / max) * 100}%` }}>
                    {w.fertilized > 0 && <span className="bar-segment series-fertilize" style={{ flexGrow: w.fertilized }} />}
                    {w.watered > 0 && <span className="bar-segment series-water" style={{ flexGrow: w.watered }} />}
                  </span>
                  <span className="bar-label" aria-hidden="true">{i % 2 === (weeks.length - 1) % 2 ? formatShortDate(w.weekStart) : ''}</span>
                  {active === i && (
                    <span className="chart-tooltip" role="tooltip">
                      <strong>{weekLabel(w)}</strong>
                      <span><i className="legend-swatch series-water" /> Sulama <b>{w.watered}</b></span>
                      <span><i className="legend-swatch series-fertilize" /> Gübreleme <b>{w.fertilized}</b></span>
                    </span>
                  )}
                </li>
              );
            })}
          </ol>
          {empty && <p className="chart-empty muted">Son 12 haftada bakım kaydı yok.</p>}
        </div>
      )}
    </section>
  );
}

function HealthCard({ health, total }: { health: Record<HealthStatus, number>; total: number }) {
  return (
    <section className="card" data-testid="health-summary">
      <h2 className="card-title">Sağlık durumu</h2>
      {total > 0 && (
        <div className="health-bar" aria-hidden="true">
          {HEALTH_ORDER.filter((s) => health[s] > 0).map((s) => (
            <span key={s} className={healthInfo[s].className} style={{ flexGrow: health[s] }} />
          ))}
        </div>
      )}
      <ul className="health-counts">
        {HEALTH_ORDER.map((s) => (
          <li key={s} data-testid={`health-count-${s.toLowerCase()}`}>
            <span className={`health-dot ${healthInfo[s].className}`} aria-hidden="true" />
            {healthInfo[s].label}<b>{health[s]}</b>
          </li>
        ))}
      </ul>
    </section>
  );
}

function PlantTable({ stats }: { stats: Statistics }) {
  return (
    <section className="card" data-testid="plant-stats">
      <h2 className="card-title">Bitki bazında</h2>
      {stats.plants.length === 0 ? (
        <p className="muted">Henüz bitkiniz yok.</p>
      ) : (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Bitki</th>
                <th scope="col" className="num">Sulama</th>
                <th scope="col" className="num">Gübreleme</th>
                <th scope="col">Zamanında</th>
              </tr>
            </thead>
            <tbody>
              {stats.plants.map((p) => (
                <tr key={p.plantId} data-testid="plant-stats-row">
                  <th scope="row">
                    <Link to={`/bitkiler/${p.plantId}`}>{p.plantName}</Link>
                    {p.health !== 'HEALTHY' && <HealthBadge health={p.health} />}
                  </th>
                  <td className="num">{p.watered}</td>
                  <td className="num">{p.fertilized}</td>
                  <td>
                    {p.onTimePercent == null ? <span className="muted">—</span> : (
                      <span className="meter-cell">
                        <span className="meter" aria-hidden="true"><span style={{ width: `${p.onTimePercent}%` }} /></span>
                        %{p.onTimePercent}
                      </span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
