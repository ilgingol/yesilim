import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import { LayoutDashboard, ShieldCheck, Users } from 'lucide-react';
import { useAuth } from '../../auth';
import { Spinner } from '../../components/Spinner';
import { AdminOverviewTab } from './AdminOverviewTab';
import { AdminUsersTab } from './AdminUsersTab';

/** Tam adresler: göreli bağlantılar alt sayfadayken o sayfaya göre çözülür (/yonetim/katalog/kullanicilar). */
const tabs = [
  { to: '/yonetim', label: 'Genel bakış', icon: LayoutDashboard, testId: 'overview' },
  { to: '/yonetim/kullanicilar', label: 'Kullanıcılar', icon: Users, testId: 'users' },
];

/**
 * Yönetim paneli. Asıl yetki denetimi sunucudadır (yönetici olmayan 403 alır); burada yalnızca
 * yönetici olmayan kullanıcıya boş bir sayfa yerine anlaşılır bir mesaj gösterilir.
 */
export function AdminPage() {
  const { user, loading } = useAuth();

  if (loading) return <Spinner label="Oturum kontrol ediliyor" />;
  if (user?.role !== 'ADMIN') {
    return (
      <div className="page">
        <section className="empty-state" data-testid="admin-forbidden">
          <ShieldCheck size={40} />
          <h1>Bu sayfa yöneticiler içindir</h1>
          <p className="muted">Hesabınızın bu sayfayı görme yetkisi yok.</p>
        </section>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Yönetim</h1>
          <p className="muted">Uygulama geneli özet, kullanıcılar ve roller</p>
        </div>
      </div>
      <nav className="tabs" aria-label="Yönetim bölümleri">
        {tabs.map(({ to, label, icon: Icon, testId }) => (
          <NavLink key={to} to={to} end className="tab" data-testid={`admin-tab-${testId}`}>
            <Icon size={16} /> {label}
          </NavLink>
        ))}
      </nav>
      <Routes>
        <Route index element={<AdminOverviewTab />} />
        <Route path="kullanicilar" element={<AdminUsersTab />} />
        <Route path="*" element={<Navigate to="/yonetim" replace />} />
      </Routes>
    </div>
  );
}
