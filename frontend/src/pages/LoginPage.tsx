import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiError } from '../api';
import { useAuth } from '../auth';
import { AuthLayout } from './AuthLayout';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const state = location.state as { from?: string; registered?: boolean } | null;
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(email, password);
      navigate(state?.from ?? '/', { replace: true });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Giriş yapılamadı');
      setBusy(false);
    }
  }

  return (
    <AuthLayout title="Giriş yap" subtitle="Bitkilerinizin bugünkü bakımını görmek için giriş yapın.">
      {state?.registered && (
        <div className="alert alert-success" data-testid="registered-message">Kaydınız oluşturuldu, şimdi giriş yapabilirsiniz.</div>
      )}
      {error && <div className="alert alert-error" role="alert" data-testid="login-error">{error}</div>}
      <form onSubmit={handleSubmit} className="form" data-testid="login-form">
        <label className="field">
          <span>E-posta</span>
          <input id="email" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Şifre</span>
          <input id="password" type="password" autoComplete="current-password" required value={password}
                 onChange={(e) => setPassword(e.target.value)} />
        </label>
        <button type="submit" className="button button-primary button-block" disabled={busy} data-testid="login-submit">
          {busy ? 'Giriş yapılıyor…' : 'Giriş yap'}
        </button>
      </form>
      <p className="auth-switch">Hesabınız yok mu? <Link to="/kayit">Kayıt olun</Link></p>
    </AuthLayout>
  );
}
