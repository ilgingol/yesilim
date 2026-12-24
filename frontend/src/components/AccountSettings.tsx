import { useState, type FormEvent } from 'react';
import { KeyRound, UserRound } from 'lucide-react';
import { api, ApiError } from '../api';
import { useAuth } from '../auth';
import { roleLabel } from '../lib/format';
import { useToast } from './Toast';

/**
 * Hesap ayarları: görünen ad ve şifre. Her rol (kullanıcı, bahçıvan, yönetici) kendi hesabı için kullanır;
 * bu yüzden hem kullanıcının Ayarlar sayfasında hem de panellerin "Hesabım" sayfasında yer alır.
 */
export function AccountSettings() {
  const { user } = useAuth();
  if (!user) return null;
  return (
    <>
      <section className="card" data-testid="account-card">
        <h2 className="card-title"><UserRound size={18} aria-hidden="true" /> Hesap</h2>
        <dl className="info-list">
          <div><dt>E-posta</dt><dd data-testid="account-email">{user.email}</dd></div>
          <div><dt>Rol</dt><dd>{roleLabel[user.role]}</dd></div>
        </dl>
        <NameForm current={user.displayName} />
      </section>
      <PasswordForm />
    </>
  );
}

function NameForm({ current }: { current: string }) {
  const { refreshUser } = useAuth();
  const toast = useToast();
  const [name, setName] = useState(current);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const unchanged = name.trim() === current || name.trim() === '';

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.changeName(name);
      await refreshUser();
      toast.success('Adınız güncellendi');
    } catch (e) {
      setError(e instanceof ApiError ? e.fieldErrors.displayName ?? e.message : 'Ad kaydedilemedi');
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="form account-form" onSubmit={submit} data-testid="name-form">
      <label className="field">
        <span>Görünen ad</span>
        <input autoComplete="name" required maxLength={100} value={name} onChange={(e) => setName(e.target.value)}
          aria-invalid={error ? true : undefined} data-testid="name-input" />
        {error && <small className="field-error" role="alert">{error}</small>}
      </label>
      <button type="submit" className="button button-primary" disabled={busy || unchanged} data-testid="name-save">
        {busy ? 'Kaydediliyor…' : 'Adı kaydet'}
      </button>
    </form>
  );
}

const EMPTY = { currentPassword: '', newPassword: '', confirm: '' };

function PasswordForm() {
  const toast = useToast();
  const [form, setForm] = useState(EMPTY);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const update = (field: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm((f) => ({ ...f, [field]: e.target.value }));

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    // Sunucu da denetler; burada yalnızca gönderilmeden yakalanabilen yazım hatası kontrol edilir.
    if (form.newPassword !== form.confirm) {
      setErrors({ confirm: 'Yeni şifreler eşleşmiyor' });
      return;
    }
    setErrors({});
    setBusy(true);
    try {
      await api.changePassword(form.currentPassword, form.newPassword);
      setForm(EMPTY);
      toast.success('Şifreniz değiştirildi; bir sonraki girişte yeni şifrenizi kullanın');
    } catch (e) {
      if (e instanceof ApiError && Object.keys(e.fieldErrors).length > 0) setErrors(e.fieldErrors);
      else setError(e instanceof ApiError ? e.message : 'Şifre değiştirilemedi');
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card" data-testid="password-card">
      <h2 className="card-title"><KeyRound size={18} aria-hidden="true" /> Şifre değiştir</h2>
      {error && <div className="alert alert-error" role="alert" data-testid="password-error">{error}</div>}
      <form className="form" onSubmit={submit} data-testid="password-form">
        <label className="field">
          <span>Mevcut şifre</span>
          <input type="password" autoComplete="current-password" required value={form.currentPassword}
            onChange={update('currentPassword')} aria-invalid={errors.currentPassword ? true : undefined} data-testid="current-password" />
          {errors.currentPassword && <small className="field-error">{errors.currentPassword}</small>}
        </label>
        <div className="field-row">
          <label className="field">
            <span>Yeni şifre</span>
            <input type="password" autoComplete="new-password" required minLength={8} maxLength={72} value={form.newPassword}
              onChange={update('newPassword')} aria-invalid={errors.newPassword ? true : undefined} data-testid="new-password" />
            <small className="hint">En az 8 karakter</small>
            {errors.newPassword && <small className="field-error">{errors.newPassword}</small>}
          </label>
          <label className="field">
            <span>Yeni şifre (tekrar)</span>
            <input type="password" autoComplete="new-password" required minLength={8} maxLength={72} value={form.confirm}
              onChange={update('confirm')} aria-invalid={errors.confirm ? true : undefined} data-testid="confirm-password" />
            {errors.confirm && <small className="field-error">{errors.confirm}</small>}
          </label>
        </div>
        <button type="submit" className="button button-primary" disabled={busy} data-testid="password-save">
          {busy ? 'Değiştiriliyor…' : 'Şifreyi değiştir'}
        </button>
      </form>
    </section>
  );
}
