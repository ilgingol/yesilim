import { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, BarChart3, Droplet, NotebookPen, Sprout, Table2, Timer } from 'lucide-react';
import { api } from '../api';
import { ErrorState } from '../components/ErrorState';
import { HealthBadge } from '../components/HealthBadge';
import { Spinner } from '../components/Spinner';
import { addDays, formatShortDate, formatShortMonth, healthInfo, monthTitle } from '../lib/format';
import type { ActivityBucket, ActivityUnit, HealthStatus, Statistics } from '../types';
import { useAsync } from '../hooks/useAsync';

const PERIODS = [
  { days: 7, label: '1 hafta' },
  { days: 30, label: '1 ay' },
  { days: 90, label: '3 ay' },
  { days: 365, label: '1 yıl' },
];

const HEALTH_ORDER: HealthStatus[] = ['HEALTHY', 'NEEDS_ATTENTION', 'SICK'];

/** Bakım istatistikleri: seçilen dönemin özeti ve grafiği, sağlık dağılımı ve bitki bazında tablo. */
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

      <ActivityChart key={data.periodDays} unit={data.activityUnit} buckets={data.activity} />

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

/** Grafiğin üst sınırı: en büyük sütun toplamının üstündeki çift sayı (en az 2), ızgara çizgileri yarıda. */
export function chartMax(buckets: ActivityBucket[]): number {
  const max = Math.max(0, ...buckets.map((b) => b.watered + b.fertilized));
  return Math.max(2, Math.ceil(max / 2) * 2);
}

const UNIT_TEXT: Record<ActivityUnit, { title: string; column: string }> = {
  DAY: { title: 'Günlük bakım', column: 'Gün' },
  WEEK: { title: 'Haftalık bakım', column: 'Hafta' },
  MONTH: { title: 'Aylık bakım', column: 'Ay' },
};

/** Sütunun tam adı (araç ipucu, tablo, ekran okuyucu): "14 Ara", "7 Ara – 13 Ara", "Aralık 2026". */
export function bucketLabel(unit: ActivityUnit, b: ActivityBucket): string {
  if (unit === 'DAY') return formatShortDate(b.start);
  // Dönemin başında/sonunda kırpılmış ay, tarih aralığıyla yazılır.
  const wholeMonth = unit === 'MONTH' && b.start.endsWith('-01') && addDays(b.end, 1).endsWith('-01');
  if (wholeMonth) return monthTitle(b.start.slice(0, 7));
  return b.start === b.end ? formatShortDate(b.start) : `${formatShortDate(b.start)} – ${formatShortDate(b.end)}`;
}

/**
 * Eksendeki kısa ad; sütun çoksa yalnızca bazıları yazılır (bkz. labelStep). Aylık grafikte geçen yılın ayı yılıyla
 * yazılır; yoksa 1 yıllık dönemin ilk ve son sütunu ("Ara" ve "Ara") ayırt edilemez.
 */
export function axisLabel(unit: ActivityUnit, b: ActivityBucket, to: string): string {
  if (unit !== 'MONTH') return formatShortDate(b.start);
  const year = b.start.slice(0, 4);
  return year === to.slice(0, 4) ? formatShortMonth(b.start) : `${formatShortMonth(b.start)} ${year}`;
}

/** Eksen yazıları üst üste binmesin diye en fazla 6 etiket; son sütun (bugün) her zaman etiketlidir. */
const labelStep = (count: number) => Math.max(1, Math.ceil(count / 6));

/**
 * Seçilen dönemin yığılmış sütun grafiği (sulama + gübreleme). Sütun birimi sunucudan gelir ve döneme göre değişir;
 * tablo görünümüne geçilebilir.
 */
function ActivityChart({ unit, buckets }: { unit: ActivityUnit; buckets: ActivityBucket[] }) {
  const [asTable, setAsTable] = useState(false);
  const [active, setActive] = useState<number | null>(null);
  const max = chartMax(buckets);
  const empty = buckets.every((b) => b.watered + b.fertilized === 0);
  const step = labelStep(buckets.length);
  const last = buckets.length - 1;
  // Kenardaki sütunların ipucu kartın dışına taşmasın diye içeri doğru açılır.
  const tipSide = (i: number) => (i < buckets.length / 4 ? ' tip-start' : i > (buckets.length * 3) / 4 ? ' tip-end' : '');

  return (
    <section className="card" data-testid="activity-chart">
      <div className="chart-head">
        <h2 className="card-title"><BarChart3 size={18} /> {UNIT_TEXT[unit].title}</h2>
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
        <table className="data-table" data-testid="activity-table">
          <thead><tr><th scope="col">{UNIT_TEXT[unit].column}</th><th scope="col">Sulama</th><th scope="col">Gübreleme</th></tr></thead>
          <tbody>
            {buckets.map((b) => (
              <tr key={b.start}><th scope="row">{bucketLabel(unit, b)}</th><td>{b.watered}</td><td>{b.fertilized}</td></tr>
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
          <ol className={`bars${buckets.length > 20 ? ' bars-dense' : ''}`} style={{ gridTemplateColumns: `repeat(${buckets.length}, minmax(0, 1fr))` }}>
            {buckets.map((b, i) => {
              const total = b.watered + b.fertilized;
              return (
                <li key={b.start} className={`bar-column${active === i ? ' is-active' : ''}${tipSide(i)}`}
                  tabIndex={0} onMouseEnter={() => setActive(i)} onFocus={() => setActive(i)} onBlur={() => setActive(null)}
                  aria-label={`${bucketLabel(unit, b)}: ${b.watered} sulama, ${b.fertilized} gübreleme`} data-testid="activity-bar">
                  <span className="bar-stack" style={{ height: `${(total / max) * 100}%` }}>
                    {b.fertilized > 0 && <span className="bar-segment series-fertilize" style={{ flexGrow: b.fertilized }} />}
                    {b.watered > 0 && <span className="bar-segment series-water" style={{ flexGrow: b.watered }} />}
                  </span>
                  <span className="bar-label" aria-hidden="true">{(last - i) % step === 0 ? axisLabel(unit, b, buckets[last].end) : ''}</span>
                  {active === i && (
                    <span className="chart-tooltip" role="tooltip">
                      <strong>{bucketLabel(unit, b)}</strong>
                      <span><i className="legend-swatch series-water" /> Sulama <b>{b.watered}</b></span>
                      <span><i className="legend-swatch series-fertilize" /> Gübreleme <b>{b.fertilized}</b></span>
                    </span>
                  )}
                </li>
              );
            })}
          </ol>
          {empty && <p className="chart-empty muted">Bu dönemde bakım kaydı yok.</p>}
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
