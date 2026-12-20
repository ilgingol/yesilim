import { useState, type FormEvent } from 'react';
import { NotebookPen, Trash2 } from 'lucide-react';
import { api, ApiError } from '../api';
import { formatDateTime, healthInfo } from '../format';
import type { HealthStatus, Plant, PlantNote } from '../types';
import { useAsync } from '../useAsync';
import { HealthBadge } from './HealthBadge';
import { useToast } from './Toast';

const MAX_NOTE = 500;
const statuses: HealthStatus[] = ['HEALTHY', 'NEEDS_ATTENTION', 'SICK'];

/**
 * Bitkinin sağlık durumu ve bakım günlüğü. Durum tek tıkla değiştirilebilir veya bir notla birlikte bildirilebilir
 * (ör. "Yapraklarda sararma var" + "İlgi istiyor"); not bırakılmadan durum değişmez.
 */
export function PlantJournal({ plant, onPlantChange }: { plant: Plant; onPlantChange: () => void }) {
  const toast = useToast();
  const notes = useAsync(() => api.notes(plant.id), [plant.id]);
  const [body, setBody] = useState('');
  const [noteHealth, setNoteHealth] = useState<HealthStatus | null>(null);
  const [saving, setSaving] = useState(false);
  const [fieldError, setFieldError] = useState<string | null>(null);

  async function changeHealth(health: HealthStatus) {
    if (health === plant.health) return;
    try {
      await api.setHealth(plant.id, health);
      toast.success(`${plant.name}: ${healthInfo[health].label}`);
      onPlantChange();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Durum kaydedilemedi');
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!body.trim()) {
      setFieldError('Not boş olamaz');
      return;
    }
    setSaving(true);
    setFieldError(null);
    try {
      await api.addNote(plant.id, body, noteHealth);
      setBody('');
      setNoteHealth(null);
      toast.success('Not kaydedildi');
      notes.reload();
      if (noteHealth && noteHealth !== plant.health) onPlantChange();
    } catch (e) {
      if (e instanceof ApiError && e.fieldErrors.body) setFieldError(e.fieldErrors.body);
      else toast.error(e instanceof ApiError ? e.message : 'Not kaydedilemedi');
    } finally {
      setSaving(false);
    }
  }

  async function remove(note: PlantNote) {
    try {
      await api.deleteNote(plant.id, note.id);
      notes.reload();
    } catch (e) {
      toast.error(e instanceof ApiError ? e.message : 'Not silinemedi');
    }
  }

  return (
    <section className="card journal" data-testid="journal">
      <h2 className="card-title"><NotebookPen size={18} /> Sağlık ve notlar</h2>

      <div className="health-picker" role="radiogroup" aria-label="Sağlık durumu" data-testid="health-picker">
        {statuses.map((status) => (
          <button
            key={status}
            type="button"
            role="radio"
            aria-checked={plant.health === status}
            className={`health-option ${healthInfo[status].className}${plant.health === status ? ' selected' : ''}`}
            onClick={() => changeHealth(status)}
            data-testid={`health-${status.toLowerCase()}`}
          >
            {healthInfo[status].label}
          </button>
        ))}
      </div>

      <form className="note-form" onSubmit={submit} noValidate>
        <label className="field">
          <span>Yeni not</span>
          <textarea
            value={body}
            maxLength={MAX_NOTE}
            rows={3}
            placeholder="ör. Yeni yaprak çıkardı, saksısını değiştirdim…"
            onChange={(e) => setBody(e.target.value)}
            aria-invalid={fieldError !== null}
            data-testid="note-body"
          />
          <span className="note-meta">
            {fieldError ? <span className="field-error">{fieldError}</span> : <span />}
            <span className="muted small">{body.length}/{MAX_NOTE}</span>
          </span>
        </label>
        <div className="note-actions">
          <span className="muted small">Durum bildir (isteğe bağlı):</span>
          {statuses.map((status) => (
            <button
              key={status}
              type="button"
              className={`chip ${noteHealth === status ? 'chip-selected' : ''}`}
              aria-pressed={noteHealth === status}
              onClick={() => setNoteHealth(noteHealth === status ? null : status)}
              data-testid={`note-health-${status.toLowerCase()}`}
            >
              {healthInfo[status].label}
            </button>
          ))}
          <button type="submit" className="button button-primary button-small" disabled={saving} data-testid="add-note">
            {saving ? 'Kaydediliyor…' : 'Notu kaydet'}
          </button>
        </div>
      </form>

      {notes.data && notes.data.length === 0 && (
        <p className="muted" data-testid="notes-empty">Henüz not yok. Bitkinizdeki değişiklikleri buraya yazın; zamanla bir bakım günlüğü oluşur.</p>
      )}
      {notes.data && notes.data.length > 0 && (
        <ol className="notes" data-testid="notes">
          {notes.data.map((note) => (
            <li key={note.id} className="note" data-testid="note">
              <div className="note-head">
                <time dateTime={note.createdAt} className="muted small">{formatDateTime(note.createdAt)}</time>
                {note.health && <HealthBadge health={note.health} />}
                <button type="button" className="icon-button icon-button-danger" aria-label="Notu sil" onClick={() => remove(note)}>
                  <Trash2 size={15} />
                </button>
              </div>
              <p>{note.body}</p>
            </li>
          ))}
        </ol>
      )}
      {notes.error && <p className="field-error">{notes.error}</p>}
    </section>
  );
}
