import type { ReactNode } from 'react';
import { CloudRain, Droplets, Sprout } from 'lucide-react';
import { Logo } from '../components/Logo';

/** Giriş ve kayıt sayfalarının ortak düzeni: solda tanıtım, sağda form. */
export function AuthLayout({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <div className="auth-page">
      <aside className="auth-hero">
        <div className="auth-brand">
          <Logo size={44} />
          <span>Yeşilim</span>
        </div>
        <h2>Bitkileriniz havayı sizden önce bilsin.</h2>
        <ul className="auth-features">
          <li><CloudRain size={20} /> Yağmur yağacaksa sulama otomatik ertelenir</li>
          <li><Droplets size={20} /> Sıcak günlerde sulama öne alınır</li>
          <li><Sprout size={20} /> Gübreleme takvimi ve bakım geçmişi tek yerde</li>
        </ul>
      </aside>
      <main className="auth-main">
        <div className="auth-card">
          <h1>{title}</h1>
          <p className="muted">{subtitle}</p>
          {children}
        </div>
      </main>
    </div>
  );
}
