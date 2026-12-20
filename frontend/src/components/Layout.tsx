import { NavLink, Outlet, Link } from 'react-router-dom';
import { BarChart3, BookOpen, CalendarDays, House, LogOut, MapPin, Settings, ShieldCheck, Sprout } from 'lucide-react';
import { useAuth } from '../auth';
import { Logo } from './Logo';
import { ThemeToggle } from './ThemeToggle';

const navItems = [
  { to: '/', label: 'Bugün', icon: House, end: true },
  { to: '/bitkiler', label: 'Bitkilerim', icon: Sprout, end: false },
  { to: '/takvim', label: 'Takvim', icon: CalendarDays, end: false },
  { to: '/istatistik', label: 'İstatistik', icon: BarChart3, end: false },
  { to: '/ayarlar', label: 'Ayarlar', icon: Settings, end: false },
];

/** Giriş yapılmış sayfaların ortak iskeleti: üst bar, gezinme (mobilde alt bar) ve içerik. */
export function Layout() {
  const { user, logout } = useAuth();

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/" className="brand" aria-label="Yeşilim ana sayfa">
            <Logo />
            <span>Yeşilim</span>
          </Link>

          <nav className="nav" aria-label="Ana menü">
            {navItems.map(({ to, label, icon: Icon, end }) => (
              <NavLink key={to} to={to} end={end} className="nav-link" data-testid={`nav-${to.replace('/', '') || 'today'}`}>
                <Icon size={18} />
                <span>{label}</span>
              </NavLink>
            ))}
          </nav>

          <div className="topbar-user">
            <Link to="/ayarlar" className="city-chip" data-testid="current-city" title="Konumu değiştir">
              <MapPin size={15} />
              {user?.location.cityName}
            </Link>
            <span className="user-name" data-testid="current-user">{user?.displayName}</span>
            {user?.role === 'GARDENER' && (
              <NavLink to="/katalog" className="icon-button admin-link" aria-label="Bitki kataloğu" title="Bitki kataloğu" data-testid="nav-catalog">
                <BookOpen size={18} />
              </NavLink>
            )}
            {user?.role === 'ADMIN' && (
              <NavLink to="/yonetim" className="icon-button admin-link" aria-label="Yönetim" title="Yönetim" data-testid="nav-admin">
                <ShieldCheck size={18} />
              </NavLink>
            )}
            <ThemeToggle />
            <button type="button" className="icon-button icon-button-danger" onClick={logout} aria-label="Çıkış yap" title="Çıkış yap" data-testid="logout">
              <LogOut size={18} />
            </button>
          </div>
        </div>
      </header>

      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
