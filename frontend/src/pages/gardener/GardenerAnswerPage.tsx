import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, CloudSun, Droplet, History, MapPin, Send, Sprout } from 'lucide-react';
import { api, ApiError } from '../../api';
import { ErrorState } from '../../components/ErrorState';
import { HealthBadge } from '../../components/HealthBadge';
import { categoryClass } from '../../components/PlantArt';
import { Spinner } from '../../components/Spinner';
import { useToast } from '../../components/Toast';
import { WeatherIcon } from '../../components/Weather';
import { careDoneLabel, formatDateTime, formatLongDate, formatWeekday, relativeDay, todayIso } from '../../lib/format';
import type { GardenerQuestionDetail, Species } from '../../types';
import { useAsync } from '../../hooks/useAsync';
import { useCatalog } from '../../hooks/useCatalog';
import { QuestionPlantVisual } from './QuestionPlantVisual';

const commonDiagnoses = ['Fazla sulama', 'Az sulama', 'Işık yetersiz', 'Güneş yanığı', 'Zararlı böcek', 'Besin eksikliği', 'Soğuk zararı'];

/** Tek soru: solda bitkinin dosyası (fotoğraf, bakım, hava), sağda soru ve yanıt formu. */
export function GardenerAnswerPage() {
  const id = Number(useParams().id);
  const catalog = useCatalog();
  const { data, error, loading, reload } = useAsync(() => api.gardenerQuestion(id), [id]);

  if (loading && !data) return <Spinner label="Soru yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const { question: q, plant, askerName, cityName } = data.summary;
  const species = plant.speciesId === null ? null : catalog.byId.get(plant.speciesId) ?? null;

  return (
    <div className="page">
      <Link to="/bahcivan" className="back-link"><ArrowLeft size={16} /> Gelen sorular</Link>
      <div className="answer-grid">
        <PlantFileCard detail={data} species={species} />

        <div className="page">
          <section className="card">
            <p className="muted small">{askerName} · <MapPin size={13} aria-hidden="true" /> {cityName} · {formatDateTime(q.createdAt)}</p>
            <h1 className="answer-title" data-testid="question-plant">{q.plantName}</h1>
            <p className="question-body question-quote" data-testid="question-body">{q.body}</p>
          </section>

          {q.answeredAt ? (
            <section className="card answer" data-testid="given-answer">
              <p className="answer-by">{q.gardenerName ?? 'Bahçıvan'} · {formatDateTime(q.answeredAt)}</p>
              <p className="answer-diagnosis">{q.diagnosis}</p>
              <p className="answer-text">{q.answer}</p>
              {q.suggestedIntervalDays !== null && (
                <p className="small muted">Önerilen sulama: {q.suggestedIntervalDays} günde bir · {q.appliedAt ? 'kullanıcı uyguladı' : 'kullanıcı henüz uygulamadı'}</p>
              )}
            </section>
          ) : (
            <AnswerForm questionId={q.id} currentInterval={plant.wateringIntervalDays} catalogInterval={species?.wateringIntervalDays ?? null} />
          )}
        </div>
      </div>
    </div>
  );
}

function PlantFileCard({ detail, species }: { detail: GardenerQuestionDetail; species: Species | null }) {
  const { question: q, plant, cityName } = detail.summary;
  const today = todayIso();
  return (
    <aside className="card plant-file" data-testid="plant-file">
      <span className={`plant-file-art ${categoryClass(species?.category ?? null)}`}>
        <QuestionPlantVisual questionId={q.id} plantName={q.plantName} photoVersion={plant.photoUpdatedAt} category={species?.category ?? null} slug={species?.slug} size={150} />
      </span>
      {!plant.photoUpdatedAt && <p className="small muted">Kullanıcı fotoğraf eklememiş; görsel temsilîdir.</p>}
      <div>
        <b>{species?.commonName ?? plant.species ?? 'Tür belirtilmedi'}</b>
        {species && <em className="muted small"> {species.scientificName}</em>}
        <HealthBadge health={plant.health} />
      </div>
      <dl className="file-facts">
        <div><dt>Yer</dt><dd>{plant.outdoor ? 'Dış mekân' : 'İç mekân'}</dd></div>
        <div><dt>Sulama planı</dt><dd>{plant.wateringIntervalDays} günde bir</dd></div>
        {species && <div><dt>Katalog önerisi</dt><dd>{species.wateringIntervalDays} günde bir</dd></div>}
        <div><dt>Son sulama</dt><dd>{relativeDay(today, plant.lastWatered)}</dd></div>
        <div><dt>Son gübreleme</dt><dd>{plant.lastFertilized ? relativeDay(today, plant.lastFertilized) : 'Kayıt yok'}</dd></div>
      </dl>

      <h2 className="file-heading"><History size={16} /> Son bakımlar</h2>
      {detail.recentCare.length === 0 ? <p className="small muted">Kayıtlı bakım yok.</p> : (
        <ul className="file-care" data-testid="recent-care">
          {detail.recentCare.map((c) => (
            <li key={`${c.type}-${c.date}`}>
              {c.type === 'WATERED' ? <Droplet size={14} className="care-water" /> : <Sprout size={14} className="care-fertilize" />}
              {careDoneLabel[c.type]} <span className="muted">{formatLongDate(c.date)}</span>
            </li>
          ))}
        </ul>
      )}

      <h2 className="file-heading"><CloudSun size={16} /> {cityName} hava tahmini</h2>
      {detail.forecast.length === 0 ? <p className="small muted">Hava tahmini alınamadı.</p> : (
        <ul className="file-weather" data-testid="file-weather">
          {detail.forecast.slice(0, 5).map((day) => (
            <li key={day.date}><span className="small">{formatWeekday(day.date)}</span><WeatherIcon day={day} size={22} /><b>{Math.round(day.maxTemperature)}°</b></li>
          ))}
        </ul>
      )}
    </aside>
  );
}

function AnswerForm({ questionId, currentInterval, catalogInterval }: {
  questionId: number; currentInterval: number; catalogInterval: number | null;
}) {
  const toast = useToast();
  const navigate = useNavigate();
  const [diagnosis, setDiagnosis] = useState('');
  const [answer, setAnswer] = useState('');
  const [suggest, setSuggest] = useState(false);
  const [interval, setIntervalDays] = useState(String(catalogInterval ?? currentInterval));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const days = Number(interval);
    const found: Record<string, string> = {};
    if (!diagnosis.trim()) found.diagnosis = 'Teşhis boş olamaz';
    if (!answer.trim()) found.answer = 'Yanıt boş olamaz';
    if (suggest && (!Number.isInteger(days) || days < 1 || days > 60)) found.suggestedIntervalDays = 'Sulama aralığı 1–60 gün olmalı';
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await api.answerQuestion(questionId, { diagnosis, answer, suggestedIntervalDays: suggest ? days : null });
      toast.success('Yanıtınız kullanıcıya iletildi');
      navigate('/bahcivan');
    } catch (e) {
      if (e instanceof ApiError && Object.keys(e.fieldErrors).length > 0) setErrors(e.fieldErrors);
      else toast.error(e instanceof ApiError ? e.message : 'Yanıt gönderilemedi');
      setBusy(false);
    }
  }

  const fieldError = (name: string) => errors[name] && <small className="field-error" data-testid={`error-${name}`}>{errors[name]}</small>;

  return (
    <form className="card form" onSubmit={submit} noValidate data-testid="answer-form">
      <h2 className="card-title">Yanıtınız</h2>
      <div className="field">
        <label htmlFor="diagnosis"><b>Teşhis</b></label>
        <input id="diagnosis" value={diagnosis} maxLength={100} onChange={(e) => setDiagnosis(e.target.value)}
          placeholder="Sorunun kısa adı" data-testid="diagnosis" />
        <div className="chip-row" role="group" aria-label="Sık görülen sorunlar">
          {commonDiagnoses.map((d) => (
            <button key={d} type="button" className={`chip${diagnosis === d ? ' chip-selected' : ''}`} aria-pressed={diagnosis === d} onClick={() => setDiagnosis(d)}>{d}</button>
          ))}
        </div>
        {fieldError('diagnosis')}
      </div>
      <label className="field">
        <span>Ne yapmalı?</span>
        <textarea rows={6} maxLength={2000} value={answer} onChange={(e) => setAnswer(e.target.value)}
          placeholder="Sorunun nedeni ve kullanıcının adım adım yapması gerekenler" data-testid="answer-text" />
        {fieldError('answer')}
      </label>
      <div className="suggest-box">
        <label className="suggest-toggle">
          <input type="checkbox" checked={suggest} onChange={(e) => setSuggest(e.target.checked)} data-testid="suggest-toggle" />
          Yeni bir sulama aralığı öner
        </label>
        {suggest && (
          <label className="suggest-days">
            <input type="number" min={1} max={60} value={interval} onChange={(e) => setIntervalDays(e.target.value)} aria-label="Önerilen sulama aralığı (gün)" data-testid="suggest-days" />
            günde bir <span className="muted small">(şu an {currentInterval} günde bir)</span>
          </label>
        )}
        {fieldError('suggestedIntervalDays')}
        <p className="small muted">Kullanıcı öneriyi tek tuşla sulama planına uygulayabilir; kendisi onaylamadan plan değişmez.</p>
      </div>
      <button type="submit" className="button button-primary" disabled={busy} data-testid="send-answer"><Send size={16} /> {busy ? 'Gönderiliyor…' : 'Yanıtı gönder'}</button>
    </form>
  );
}
