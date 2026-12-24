import { useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Check, Droplet, Lock, MessageCircleQuestion, Send, Sprout } from 'lucide-react';
import { api, ApiError } from '../api';
import { ErrorState } from '../components/ErrorState';
import { PhotoControls } from '../components/PhotoControls';
import { categoryClass } from '../components/PlantArt';
import { PlantVisual } from '../components/PlantVisual';
import { Spinner } from '../components/Spinner';
import { useToast } from '../components/Toast';
import { formatDateTime } from '../lib/format';
import { questionStatus, questionStatusLabel } from '../lib/questions';
import type { Plant, Question, Species } from '../types';
import { useAsync } from '../hooks/useAsync';
import { useCatalog } from '../hooks/useCatalog';

const MAX_BODY = 1000;

/** "Bahçıvana Sor": bitki seçip soru sorma, gelen yanıtlar ve önerinin sulama planına uygulanması. */
export function QuestionsPage() {
  const catalog = useCatalog();
  const { data, error, loading, reload } = useAsync(async () => {
    const [plants, questions] = await Promise.all([api.plants(), api.questions()]);
    return { plants: plants.map((p) => p.plant), questions };
  });
  const hasUnread = data?.questions.some((q) => q.answeredAt && !q.seenAt) ?? false;

  // Yanıtlar bu sayfada göründüğü için okundu sayılır; başarısız olursa bildirim bir sonraki açılışta yine çıkar.
  useEffect(() => {
    if (hasUnread) api.markQuestionsSeen().catch(() => undefined);
  }, [hasUnread]);

  if (loading && !data) return <Spinner label="Sorular yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const speciesOf = (plant?: Plant): Species | undefined =>
    plant?.speciesId == null ? undefined : catalog.byId.get(plant.speciesId);

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Bahçıvana sor</h1>
          <p className="muted">Bitkinizde bir sorun mu var? Fotoğrafıyla birlikte sorun; bahçıvan teşhisini ve önerisini yazsın.</p>
        </div>
      </div>

      {data.plants.length === 0 ? (
        <section className="empty-state" data-testid="ask-no-plants">
          <Sprout size={40} />
          <h2>Önce bir bitki ekleyin</h2>
          <p>Sorular bir bitki hakkında sorulur; bahçıvan bitkinin türüne ve bakım geçmişine bakarak yanıt verir.</p>
          <Link to="/bitkiler/yeni" className="button button-primary">Bitki ekle</Link>
        </section>
      ) : (
        <AskForm plants={data.plants} questions={data.questions} speciesOf={speciesOf} onChange={reload} />
      )}

      {data.questions.length > 0 && (
        <section aria-labelledby="my-questions" className="page">
          <h2 id="my-questions" className="card-title section-title">Sorularım</h2>
          {data.questions.map((q) => {
            const plant = data.plants.find((p) => p.id === q.plantId);
            return <QuestionCard key={q.id} question={q} plant={plant} species={speciesOf(plant)} onChange={reload} />;
          })}
        </section>
      )}
    </div>
  );
}

function AskForm({ plants, questions, speciesOf, onChange }: {
  plants: Plant[]; questions: Question[]; speciesOf: (plant?: Plant) => Species | undefined; onChange: () => void;
}) {
  const toast = useToast();
  const [params] = useSearchParams();
  const waiting = new Set(questions.filter((q) => !q.answeredAt).map((q) => q.plantId));
  const [plantId, setPlantId] = useState<number | null>(Number(params.get('bitki')) || null);
  const [body, setBody] = useState('');
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  // Yanıt bekleyen bitki seçilemez; tek uygun bitki varsa kendiliğinden seçilir.
  const available = plants.filter((p) => !waiting.has(p.id));
  const selected = available.find((p) => p.id === plantId) ?? (available.length === 1 ? available[0] : null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!selected) return setFieldError('Önce hangi bitki için sorduğunuzu seçin');
    if (!body.trim()) return setFieldError('Sorunuzu yazın');
    setBusy(true);
    setFieldError(null);
    try {
      await api.askQuestion(selected.id, body);
      toast.success('Sorunuz bahçıvana iletildi');
      setBody('');
      setPlantId(null);
      onChange();
    } catch (e) {
      setFieldError(e instanceof ApiError ? e.fieldErrors.body ?? e.message : 'Soru gönderilemedi');
    } finally {
      setBusy(false);
    }
  }

  if (available.length === 0) {
    return <section className="card muted" data-testid="ask-all-waiting">Bütün bitkileriniz için yanıt bekleyen bir soru var. Yanıt gelince yeni soru sorabilirsiniz.</section>;
  }

  return (
    <form className="card ask-form" onSubmit={submit} noValidate data-testid="ask-form">
      <fieldset className="ask-plants">
        <legend>Hangi bitki?</legend>
        <div className="ask-plant-list">
          {plants.map((plant) => (
            <label key={plant.id} className={`ask-plant${selected?.id === plant.id ? ' selected' : ''}`}>
              <input type="radio" name="plant" className="visually-hidden" checked={selected?.id === plant.id} disabled={waiting.has(plant.id)}
                onChange={() => setPlantId(plant.id)} data-testid={`ask-plant-${plant.id}`} />
              <span className={`ask-plant-art ${categoryClass(speciesOf(plant)?.category ?? null)}`}>
                <PlantVisual plantId={plant.id} plantName={plant.name} photoVersion={plant.photoUpdatedAt} category={speciesOf(plant)?.category ?? null} slug={speciesOf(plant)?.slug} size={64} />
              </span>
              <span className="ask-plant-name">{plant.name}</span>
              {waiting.has(plant.id) && <small className="muted">Yanıt bekliyor</small>}
            </label>
          ))}
        </div>
      </fieldset>

      {selected && (
        <div className="ask-photo" data-testid="ask-photo">
          <p className="small muted">
            {selected.photoUpdatedAt ? 'Bitkinin bugünkü hâli farklıysa fotoğrafını yenileyin.' : 'Fotoğraf eklerseniz bahçıvan sorunu çok daha kolay anlar.'}
          </p>
          <PhotoControls plant={selected} onChange={onChange} />
        </div>
      )}

      <label className="field">
        <span>Sorunuz</span>
        <textarea rows={4} maxLength={MAX_BODY} value={body} onChange={(e) => setBody(e.target.value)} aria-invalid={fieldError !== null}
          placeholder="ör. Alt yaprakları bir haftadır sararıyor, toprağı hep nemli. Ne yapmalıyım?" data-testid="ask-body" />
        <span className="note-meta">
          {fieldError ? <span className="field-error" role="alert" data-testid="ask-error">{fieldError}</span> : <span />}
          <span className="muted small">{body.length}/{MAX_BODY}</span>
        </span>
      </label>

      <div className="ask-footer">
        <p className="small muted ask-privacy" data-testid="ask-privacy">
          <Lock size={14} aria-hidden="true" />
          Bahçıvan bu bitkinin fotoğrafını ve bakım geçmişini, adınızı ve şehrinizi görür. E-postanız ve notlarınız paylaşılmaz.
        </p>
        <button type="submit" className="button button-primary" disabled={busy} data-testid="ask-submit">
          <Send size={16} /> {busy ? 'Gönderiliyor…' : 'Bahçıvana gönder'}
        </button>
      </div>
    </form>
  );
}

function QuestionCard({ question: q, plant, species, onChange }: {
  question: Question; plant?: Plant; species?: Species; onChange: () => void;
}) {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const status = questionStatus(q);

  async function run(action: () => Promise<unknown>, done: string) {
    setBusy(true);
    try {
      await action();
      toast.success(done);
      onChange();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'İşlem yapılamadı');
    } finally {
      setBusy(false);
    }
  }

  return (
    <article className="card question-card" data-testid="question">
      <span className={`question-art ${categoryClass(species?.category ?? null)}`}>
        <PlantVisual plantId={q.plantId} plantName={q.plantName} photoVersion={plant?.photoUpdatedAt ?? null}
          category={species?.category ?? null} slug={species?.slug} size={64} />
      </span>
      <div className="question-main">
        <div className="question-head">
          <h3><Link to={`/bitkiler/${q.plantId}`}>{q.plantName}</Link></h3>
          <span className={`badge question-${status}`} data-testid="question-status">{questionStatusLabel[status]}</span>
          <time dateTime={q.createdAt} className="muted small">{formatDateTime(q.createdAt)}</time>
        </div>
        <p className="question-body">{q.body}</p>

        {status === 'waiting' ? (
          <button type="button" className="link-button small" disabled={busy} data-testid="withdraw"
            onClick={() => run(() => api.withdrawQuestion(q.id), 'Soru geri çekildi')}>Soruyu geri çek</button>
        ) : (
          <div className="answer" data-testid="answer">
            <p className="answer-by"><MessageCircleQuestion size={16} aria-hidden="true" /> {q.gardenerName ?? 'Bahçıvan'} · {formatDateTime(q.answeredAt!)}</p>
            <p className="answer-diagnosis">{q.diagnosis}</p>
            <p className="answer-text">{q.answer}</p>
            {q.suggestedIntervalDays !== null && (
              <div className="suggestion" data-testid="suggestion">
                <Droplet size={18} aria-hidden="true" />
                <span>
                  <b>{q.suggestedIntervalDays} günde bir sulayın</b>
                  {status === 'answered' && <small className="muted">Şu anki planınız: {q.currentIntervalDays} günde bir</small>}
                </span>
                {status === 'applied' ? (
                  <span className="suggestion-done"><Check size={16} /> Sulama planına uygulandı</span>
                ) : (
                  <button type="button" className="button button-primary button-small" disabled={busy} data-testid="apply-suggestion"
                    onClick={() => run(() => api.applySuggestion(q.id), `${q.plantName} artık ${q.suggestedIntervalDays} günde bir sulanacak`)}>
                    Öneriyi uygula
                  </button>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </article>
  );
}
