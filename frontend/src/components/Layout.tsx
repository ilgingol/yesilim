import { NavLink, Outlet, Link, useLocation } from 'react-router-dom';
import { BarChart3, BookOpen, CalendarDays, House, LogOut, MapPin, MessageCircleQuestion, Settings, ShieldCheck, Sprout } from 'lucide-react';
import { api } from '../api';
import { useAuth } from '../auth';
import { unreadAnswers } from '../questions';
import { useAsync } from '../useAsync';
import { Logo } from './Logo';
import { ThemeToggle } from './ThemeToggle';

const navItems = [
  { to: '/', label: 'Bugün', icon: House, end: true },
  { to: '/bitkiler', label: 'Bitkilerim', icon: Sprout, end: false },
  { to: '/takvim', label: 'Takvim', icon: CalendarDays, end: false },
  { to: '/istatistik', label: 'İstatistik', icon: BarChart3, end: false },
  { to: '/sorular', label: 'Sorular', icon: MessageCircleQuestion, end: false },
];

/** Giriş yapılmış sayfaların ortak iskeleti: üst bar, gezinme (mobilde alt bar), yanıt bildirimi ve içerik. */
export function Layout() {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  // Bildirim her sayfa geçişinde yenilenir; yüklenemezse sayfa bildirimsiz çalışmaya devam eder.
  const { data: questions } = useAsync(api.questions, [pathname]);
  const unread = pathname === '/sorular' ? [] : unreadAnswers(questions ?? []);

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
                {to === '/sorular' && unread.length > 0 && (
                  <span className="nav-count" data-testid="unread-count">{unread.length}<span className="visually-hidden"> yeni yanıt</span></span>
                )}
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
              <Link to="/bahcivan" className="icon-button" aria-label="Bahçıvan paneli" title="Bahçıvan paneli" data-testid="nav-gardener">
                <BookOpen size={18} />
              </Link>
            )}
            {user?.role === 'ADMIN' && (
              <Link to="/yonetim" className="icon-button" aria-label="Yönetim paneli" title="Yönetim paneli" data-testid="nav-admin">
                <ShieldCheck size={18} />
              </Link>
            )}
            <NavLink to="/ayarlar" className="icon-button admin-link" aria-label="Ayarlar" title="Ayarlar" data-testid="nav-ayarlar">
              <Settings size={18} />
            </NavLink>
            <ThemeToggle />
            <button type="button" className="icon-button icon-button-danger" onClick={logout} aria-label="Çıkış yap" title="Çıkış yap" data-testid="logout">
              <LogOut size={18} />
            </button>
          </div>
        </div>
      </header>

      <main className="content">
        {unread.length > 0 && (
          <Link to="/sorular" className="answer-notice" data-testid="answer-notice">
            <MessageCircleQuestion size={20} aria-hidden="true" />
            <span>
              {unread.length === 1
                ? <><b>{unread[0].plantName}</b> için bahçıvandan yanıt geldi</>
                : <>Bahçıvandan <b>{unread.length} yeni yanıt</b> geldi</>}
            </span>
            <span className="answer-notice-action">Yanıtı gör</span>
          </Link>
        )}
        <Outlet />
      </main>
    </div>
  );
}
