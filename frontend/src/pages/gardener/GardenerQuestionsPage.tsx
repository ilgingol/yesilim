import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCheck, Clock, Inbox, MapPin } from 'lucide-react';
import { api } from '../../api';
import { ErrorState } from '../../components/ErrorState';
import { HealthBadge } from '../../components/HealthBadge';
import { categoryClass } from '../../components/PlantArt';
import { Spinner } from '../../components/Spinner';
import { formatDateTime } from '../../lib/format';
import { waitingFor } from '../../lib/questions';
import type { GardenerQuestion } from '../../types';
import { useAsync } from '../../hooks/useAsync';
import { useCatalog } from '../../hooks/useCatalog';
import { QuestionPlantVisual } from './QuestionPlantVisual';

/** Bahçıvanın gelen kutusu: yanıt bekleyenler (en uzun bekleyen önce) ve son yanıtlananlar. */
export function GardenerQuestionsPage() {
  const [answered, setAnswered] = useState(false);
  const { data, error, loading, reload } = useAsync(async () => {
    const [open, done] = await Promise.all([api.gardenerQuestions(false), api.gardenerQuestions(true)]);
    return { open, done };
  });
  const catalog = useCatalog();

  if (loading && !data) return <Spinner label="Sorular yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const list = answered ? data.done : data.open;
  const now = new Date();

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Gelen sorular</h1>
          <p className="muted">{data.open.length === 0 ? 'Yanıt bekleyen soru yok.' : `${data.open.length} soru yanıtınızı bekliyor; en uzun bekleyen en üstte.`}</p>
        </div>
      </div>

      <div className="tabs" role="group" aria-label="Soru durumu">
        <button type="button" className={`tab${answered ? '' : ' active'}`} aria-pressed={!answered} onClick={() => setAnswered(false)} data-testid="tab-open">
          <Inbox size={16} /> Bekleyen ({data.open.length})
        </button>
        <button type="button" className={`tab${answered ? ' active' : ''}`} aria-pressed={answered} onClick={() => setAnswered(true)} data-testid="tab-answered">
          <CheckCheck size={16} /> Yanıtlanan ({data.done.length})
        </button>
      </div>

      {list.length === 0 ? (
        <section className="empty-state" data-testid="inbox-empty">
          <CheckCheck size={40} />
          <h2>{answered ? 'Henüz yanıtlanan soru yok' : 'Bütün sorular yanıtlandı'}</h2>
          <p>{answered ? 'Yanıtladığınız sorular burada listelenir.' : 'Yeni bir soru geldiğinde burada görünür.'}</p>
        </section>
      ) : (
        <ul className="inbox" data-testid="inbox">
          {list.map((item) => {
            const species = item.plant.speciesId === null ? undefined : catalog.byId.get(item.plant.speciesId);
            return <InboxRow key={item.question.id} item={item} now={now} speciesName={species?.commonName} category={species?.category ?? null} slug={species?.slug} />;
          })}
        </ul>
      )}
    </div>
  );
}

function InboxRow({ item, now, speciesName, category, slug }: {
  item: GardenerQuestion; now: Date; speciesName?: string; category: Parameters<typeof categoryClass>[0]; slug?: string;
}) {
  const { question: q, plant } = item;
  return (
    <li>
      <Link to={`/bahcivan/soru/${q.id}`} className="inbox-row" data-testid="inbox-row">
        <span className={`question-art ${categoryClass(category)}`}>
          <QuestionPlantVisual questionId={q.id} plantName={q.plantName} photoVersion={plant.photoUpdatedAt} category={category} slug={slug} size={64} />
        </span>
        <span className="inbox-main">
          <span className="question-head">
            <b>{q.plantName}</b>
            <span className="muted small">{speciesName ?? plant.species ?? 'Tür belirtilmedi'}</span>
            {plant.health !== 'HEALTHY' && <HealthBadge health={plant.health} />}
          </span>
          <span className="inbox-body">{q.body}</span>
          <span className="inbox-meta muted small">{item.askerName} · <MapPin size={13} aria-hidden="true" /> {item.cityName}</span>
        </span>
        <span className="inbox-side">
          {q.answeredAt
            ? <><span className="badge question-answered">{q.diagnosis}</span><span className="muted small">{formatDateTime(q.answeredAt)}</span></>
            : <span className="badge question-waiting"><Clock size={13} aria-hidden="true" /> {waitingFor(q.createdAt, now)}</span>}
        </span>
      </Link>
    </li>
  );
}
