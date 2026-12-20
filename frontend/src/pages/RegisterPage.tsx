import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, ApiError } from '../api';
import { AuthLayout } from './AuthLayout';

export function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ displayName: '', email: '', password: '' });
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  const update = (field: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm((current) => ({ ...current, [field]: e.target.value }));

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await api.register(form.email, form.password, form.displayName);
      navigate('/giris', { replace: true, state: { registered: true } });
    } catch (e) {
      if (e instanceof ApiError) {
        setError(e.message);
        setFieldErrors(e.fieldErrors);
      } else {
        setError('Kayıt oluşturulamadı');
      }
      setBusy(false);
    }
  }

  return (
    <AuthLayout title="Hesap oluştur" subtitle="Bir dakikada kaydolun, ilk bitkinizi ekleyin.">
      {error && <div className="alert alert-error" role="alert" data-testid="register-error">{error}</div>}
      <form onSubmit={handleSubmit} className="form" data-testid="register-form">
        <label className="field">
          <span>Adınız</span>
          <input id="displayName" autoComplete="name" required maxLength={100} value={form.displayName} onChange={update('displayName')} />
          {fieldErrors.displayName && <small className="field-error">{fieldErrors.displayName}</small>}
        </label>
        <label className="field">
          <span>E-posta</span>
          <input id="email" type="email" autoComplete="email" required maxLength={254} value={form.email} onChange={update('email')} />
          {fieldErrors.email && <small className="field-error">{fieldErrors.email}</small>}
        </label>
        <label className="field">
          <span>Şifre</span>
          <input id="password" type="password" autoComplete="new-password" required minLength={8} maxLength={72}
                 value={form.password} onChange={update('password')} />
          <small className="hint">En az 8 karakter</small>
          {fieldErrors.password && <small className="field-error">{fieldErrors.password}</small>}
        </label>
        <button type="submit" className="button button-primary button-block" disabled={busy} data-testid="register-submit">
          {busy ? 'Kaydediliyor…' : 'Kayıt ol'}
        </button>
      </form>
      <p className="auth-switch">Zaten hesabınız var mı? <Link to="/giris">Giriş yapın</Link></p>
    </AuthLayout>
  );
}
