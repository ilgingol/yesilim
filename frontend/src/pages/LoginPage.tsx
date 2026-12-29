import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { BookOpen, UserRound } from 'lucide-react';
import { ApiError } from '../api';
import { useAuth } from '../auth';
import { useToast } from '../components/Toast';
import { roleLabel } from '../lib/format';
import { areaOf, landingFor } from '../lib/questions';
import type { Role } from '../types';
import { AuthLayout } from '../components/AuthLayout';

type TabRole = Exclude<Role, 'ADMIN'>;

const entries: { role: TabRole; icon: typeof UserRound; className: string; subtitle: string }[] = [
  { role: 'USER', icon: UserRound, className: '', subtitle: 'Bitkilerinizin bugünkü bakımını görmek için giriş yapın.' },
  { role: 'GARDENER', icon: BookOpen, className: 'panel-gardener', subtitle: 'Gelen soruları yanıtlamak ve kataloğu düzenlemek için giriş yapın.' },
];

/**
 * Giriş. Üstteki sekme yalnızca hangi sayfanın açılacağını belirler; yetki her zaman hesabın sunucudaki rolünden
 * gelir. Hesapta olmayan bir rol seçilirse kullanıcı kendi sayfasına alınır ve bilgilendirilir.
 *
 * Yönetici sekmesi bilerek yok: yöneticiyi sunucu ayarı (YESILIM_ADMIN_EMAILS) ya da başka bir yönetici belirler,
 * ziyaretçiye gösterilmesi gerekmez. Yönetici herhangi bir sekmeden giriş yapar ve uyarı almadan kendi paneline alınır.
 */
export function LoginPage() {
  const { login } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const state = location.state as { from?: string; registered?: boolean } | null;
  const [role, setRole] = useState<TabRole>(() => (areaOf(state?.from) === 'GARDENER' ? 'GARDENER' : 'USER'));
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const user = await login(email, password);
      if (user.role !== role && user.role !== 'ADMIN') {
        toast.error(`Bu hesap ${roleLabel[role].toLocaleLowerCase('tr-TR')} hesabı değil; ${roleLabel[user.role].toLocaleLowerCase('tr-TR')} sayfanız açıldı`);
      }
      navigate(landingFor(user.role, state?.from), { replace: true });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Giriş yapılamadı');
      setBusy(false);
    }
  }

  const entry = entries.find((e) => e.role === role)!;

  return (
    <AuthLayout title="Giriş yap" subtitle={entry.subtitle} activeRole={role}>
      {state?.registered && (
        <div className="alert alert-success" data-testid="registered-message">Kaydınız oluşturuldu, şimdi giriş yapabilirsiniz.</div>
      )}
      {error && <div className="alert alert-error" role="alert" data-testid="login-error">{error}</div>}
      <form onSubmit={handleSubmit} className={`form ${entry.className}`} data-testid="login-form">
        <fieldset className="role-tabs">
          <legend className="visually-hidden">Hangi rolle giriyorsunuz?</legend>
          {entries.map(({ role: value, icon: Icon }) => (
            <label key={value} className={value === role ? 'active' : ''}>
              <input type="radio" name="role" className="visually-hidden" checked={value === role} onChange={() => setRole(value)}
                data-testid={`login-role-${value.toLowerCase()}`} />
              <Icon size={20} aria-hidden="true" />
              {roleLabel[value]}
            </label>
          ))}
        </fieldset>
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
          {busy ? 'Giriş yapılıyor…' : `${roleLabel[role]} olarak giriş yap`}
        </button>
      </form>
      <p className="auth-switch">Hesabınız yok mu? <Link to="/kayit">Kayıt olun</Link></p>
    </AuthLayout>
  );
}
