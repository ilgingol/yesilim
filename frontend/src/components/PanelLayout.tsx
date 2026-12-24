import { NavLink, Link, Outlet } from 'react-router-dom';
import { BookOpen, Inbox, LayoutDashboard, LogOut, ShieldCheck, UserRound, Users, type LucideIcon } from 'lucide-react';
import { useAuth } from '../auth';
import { roleLabel } from '../lib/format';
import { Logo } from './Logo';
import { ThemeToggle } from './ThemeToggle';
import { homeFor } from '../lib/questions';

interface PanelInfo {
  role: 'GARDENER' | 'ADMIN';
  title: string;
  className: string;
  forbidden: string;
  items: { to: string; label: string; icon: LucideIcon; testId: string; end?: boolean }[];
}

export const gardenerPanel: PanelInfo = {
  role: 'GARDENER',
  title: 'Bahçıvan paneli',
  className: 'panel-gardener',
  forbidden: 'Bu sayfa bahçıvanlar içindir',
  items: [
    { to: '/bahcivan', label: 'Sorular', icon: Inbox, testId: 'questions', end: true },
    { to: '/bahcivan/katalog', label: 'Bitki kataloğu', icon: BookOpen, testId: 'catalog' },
    { to: '/bahcivan/hesap', label: 'Hesabım', icon: UserRound, testId: 'account' },
  ],
};

export const adminPanel: PanelInfo = {
  role: 'ADMIN',
  title: 'Yönetim paneli',
  className: 'panel-admin',
  forbidden: 'Bu sayfa yöneticiler içindir',
  items: [
    { to: '/yonetim', label: 'Genel bakış', icon: LayoutDashboard, testId: 'overview', end: true },
    { to: '/yonetim/kullanicilar', label: 'Kullanıcılar', icon: Users, testId: 'users' },
    { to: '/yonetim/hesap', label: 'Hesabım', icon: UserRound, testId: 'account' },
  ],
};

/**
 * Bahçıvan ve yönetici panellerinin iskeleti: yan menü ve role özel renkler. Roller ayrıdır; panelden kullanıcı
 * sayfalarına geçiş yoktur. Asıl yetki denetimi sunucudadır (başka rol 403 alır); burada yetkisiz
 * kullanıcıya anlaşılır bir mesaj gösterilir ve panel sayfası hiç yüklenmez.
 */
export function PanelLayout({ panel }: { panel: PanelInfo }) {
  const { user, logout } = useAuth();

  if (user?.role !== panel.role) {
    return (
      <main className="content">
        <section className="empty-state" data-testid="panel-forbidden">
          <ShieldCheck size={40} />
          <h1>{panel.forbidden}</h1>
          <p className="muted">Hesabınızın bu sayfayı görme yetkisi yok. Rolleri yönetici verir.</p>
          {user && <Link to={homeFor(user.role)} className="button button-primary">Kendi sayfama dön</Link>}
        </section>
      </main>
    );
  }

  return (
    <div className={`panel ${panel.className}`} data-testid={panel.className}>
      <aside className="panel-side">
        <Link to={panel.items[0].to} className="panel-brand">
          <Logo />
          <span>Yeşilim<small>{panel.title}</small></span>
        </Link>
        <nav className="panel-nav" aria-label={panel.title}>
          {panel.items.map(({ to, label, icon: Icon, testId, end }) => (
            <NavLink key={to} to={to} end={end} className="panel-link" data-testid={`panel-${testId}`}>
              <Icon size={18} /> <span>{label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="panel-user">
          <span className="panel-user-name"><b data-testid="current-user">{user.displayName}</b><small>{roleLabel[user.role]}</small></span>
          <ThemeToggle />
          <button type="button" className="icon-button" onClick={logout} aria-label="Çıkış yap" title="Çıkış yap" data-testid="logout">
            <LogOut size={18} />
          </button>
        </div>
      </aside>
      <main className="panel-content"><Outlet /></main>
    </div>
  );
}
