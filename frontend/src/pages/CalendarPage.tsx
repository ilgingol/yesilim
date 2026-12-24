import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays, ChevronLeft, ChevronRight, Droplet, Sprout } from 'lucide-react';
import { api } from '../api';
import { ErrorState } from '../components/ErrorState';
import { Spinner } from '../components/Spinner';
import { careLabel, formatLongDate, monthGrid, monthTitle, monthsBetween, shiftMonth } from '../lib/format';
import type { CalendarEntry, CalendarStatus, CareType } from '../types';
import { useAsync } from '../hooks/useAsync';

/** Sunucunun izin verdiği en uzak ay (CalendarService.MAX_MONTHS_AWAY). */
const MAX_MONTHS_AWAY = 12;
const WEEKDAYS = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];

const statusLabel: Record<CalendarStatus, string> = {
  DONE: 'yapıldı',
  PLANNED: 'planlandı',
  OVERDUE: 'gecikti',
};

const typeIcon: Record<CareType, typeof Droplet> = { WATERED: Droplet, FERTILIZED: Sprout };

/** Bir günün kayıtları tür ve duruma göre gruplanır: "2 sulama planlandı". */
function groups(entries: CalendarEntry[]) {
  const map = new Map<string, { type: CareType; status: CalendarStatus; count: number }>();
  for (const e of entries) {
    const key = `${e.type}-${e.status}`;
    const group = map.get(key) ?? { type: e.type, status: e.status, count: 0 };
    group.count++;
    map.set(key, group);
  }
  return [...map.values()];
}

function describe(entries: CalendarEntry[]): string {
  if (entries.length === 0) return 'bakım yok';
  return groups(entries)
    .map((g) => `${g.count} ${careLabel[g.type].toLocaleLowerCase('tr-TR')} ${statusLabel[g.status]}`)
    .join(', ');
}

/** Bakım takvimi: ayın yapılmış ve planlanmış sulama/gübreleme işleri; bir güne tıklayınca ayrıntısı. */
export function CalendarPage() {
  const [month, setMonth] = useState<string | null>(null);
  const [selected, setSelected] = useState<string | null>(null);
  const { data, error, loading, reload } = useAsync(() => api.calendar(month ?? undefined), [month]);

  if (loading && !data) return <Spinner label="Takvim hazırlanıyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const currentMonth = data.today.slice(0, 7);
  const offset = monthsBetween(currentMonth, data.month);
  const byDate = new Map<string, CalendarEntry[]>();
  for (const entry of data.entries) {
    byDate.set(entry.date, [...(byDate.get(entry.date) ?? []), entry]);
  }
  const selectedDay = selected && selected.startsWith(data.month) ? selected
    : data.month === currentMonth ? data.today : null;
  const selectedEntries = selectedDay ? byDate.get(selectedDay) ?? [] : [];
  const count = (type: CareType, done: boolean) =>
    data.entries.filter((e) => e.type === type && (e.status === 'DONE') === done).length;

  const go = (delta: number) => {
    setMonth(shiftMonth(data.month, delta));
    setSelected(null);
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Bakım takvimi</h1>
          <p className="muted" data-testid="calendar-summary">
            Bu ay {count('WATERED', true)} sulama ve {count('FERTILIZED', true)} gübreleme yapıldı;
            {' '}{count('WATERED', false)} sulama ve {count('FERTILIZED', false)} gübreleme planlı.
          </p>
        </div>
      </div>

      <section className="card calendar" aria-busy={loading}>
        <div className="calendar-toolbar">
          <button type="button" className="icon-button" onClick={() => go(-1)} disabled={offset <= -MAX_MONTHS_AWAY}
            aria-label="Önceki ay" data-testid="calendar-prev"><ChevronLeft size={20} /></button>
          <h2 className="calendar-title" aria-live="polite" data-testid="calendar-month">{monthTitle(data.month)}</h2>
          <button type="button" className="icon-button" onClick={() => go(1)} disabled={offset >= MAX_MONTHS_AWAY}
            aria-label="Sonraki ay" data-testid="calendar-next"><ChevronRight size={20} /></button>
          {offset !== 0 && (
            <button type="button" className="button button-small" onClick={() => { setMonth(currentMonth); setSelected(null); }}
              data-testid="calendar-today">Bugüne dön</button>
          )}
        </div>

        <ul className="calendar-legend" aria-label="Gösterim">
          <li><span className="cal-chip cal-water cal-done"><Droplet size={12} /></span> Sulama</li>
          <li><span className="cal-chip cal-fertilize cal-done"><Sprout size={12} /></span> Gübreleme</li>
          <li><span className="cal-chip cal-neutral cal-done" /> Yapıldı</li>
          <li><span className="cal-chip cal-neutral cal-planned" /> Planlı</li>
          <li><span className="cal-chip cal-neutral cal-overdue" /> Gecikti</li>
        </ul>

        <div className="calendar-grid" role="grid" aria-label={monthTitle(data.month)} data-testid="calendar-grid">
          <div role="row" className="calendar-row">
            {WEEKDAYS.map((d) => <span key={d} role="columnheader" className="calendar-weekday">{d}</span>)}
          </div>
          {chunk(monthGrid(data.month), 7).map((week, i) => (
            <div role="row" className="calendar-row" key={i}>
              {week.map((day, j) => {
                if (!day) return <span key={j} role="gridcell" className="calendar-day calendar-empty" />;
                const entries = byDate.get(day) ?? [];
                const classes = ['calendar-day'];
                if (day === data.today) classes.push('is-today');
                if (day === selectedDay) classes.push('is-selected');
                if (day < data.today) classes.push('is-past');
                return (
                  <button key={day} type="button" role="gridcell" className={classes.join(' ')}
                    aria-selected={day === selectedDay}
                    aria-label={`${formatLongDate(day)}: ${describe(entries)}`}
                    onClick={() => setSelected(day)} data-testid={`calendar-day-${day}`}>
                    <span className="calendar-date">{Number(day.slice(8))}</span>
                    <span className="calendar-marks">
                      {groups(entries).map((g) => {
                        const Icon = typeIcon[g.type];
                        return (
                          <span key={`${g.type}-${g.status}`}
                            className={`cal-chip ${g.type === 'WATERED' ? 'cal-water' : 'cal-fertilize'} cal-${g.status.toLowerCase()}`}>
                            <Icon size={11} aria-hidden="true" />{g.count > 1 && g.count}
                          </span>
                        );
                      })}
                    </span>
                  </button>
                );
              })}
            </div>
          ))}
        </div>
      </section>

      {selectedDay && (
        <section className="card" data-testid="day-details">
          <h2 className="card-title"><CalendarDays size={18} /> {formatLongDate(selectedDay)}</h2>
          {selectedEntries.length === 0 ? (
            <p className="muted">Bu gün için bakım yok.</p>
          ) : (
            <ul className="task-list">
              {selectedEntries.map((e) => {
                const Icon = typeIcon[e.type];
                return (
                  <li key={`${e.plantId}-${e.type}-${e.status}`} className="day-entry" data-testid="day-entry">
                    <span className={`cal-chip cal-chip-large ${e.type === 'WATERED' ? 'cal-water' : 'cal-fertilize'} cal-${e.status.toLowerCase()}`}>
                      <Icon size={16} aria-hidden="true" />
                    </span>
                    <span className="day-entry-text">
                      <Link to={`/bitkiler/${e.plantId}`} className="plant-name">{e.plantName}</Link>
                      <span className="muted">{careLabel[e.type]}</span>
                    </span>
                    <span className={`status-pill status-${e.status.toLowerCase()}`}>{statusLabel[e.status]}</span>
                  </li>
                );
              })}
            </ul>
          )}
          {selectedDay > data.today && selectedEntries.length > 0 && (
            <p className="muted small">İlk tarih hava tahminine göre hesaplanır; sonrakiler sulama aralığına ve mevsime göre tahmindir.</p>
          )}
        </section>
      )}
    </div>
  );
}

function chunk<T>(items: T[], size: number): T[][] {
  const result: T[][] = [];
  for (let i = 0; i < items.length; i += size) result.push(items.slice(i, i + size));
  return result;
}
