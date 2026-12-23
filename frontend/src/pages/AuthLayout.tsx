import type { ReactNode } from 'react';
import { BookOpen, CloudRain, Droplets, ShieldCheck, Sprout, UserRound } from 'lucide-react';
import { Logo } from '../components/Logo';
import { PlantShelf } from '../components/PlantShelf';
import type { Role } from '../types';

const roles: { role: Role; icon: typeof UserRound; name: string; text: string }[] = [
  { role: 'USER', icon: UserRound, name: 'Kullanıcı', text: 'Bitkilerini ekler, sulama planını izler; sorun olunca bahçıvana sorar.' },
  { role: 'GARDENER', icon: BookOpen, name: 'Bahçıvan', text: 'Soruları yanıtlar, sulama önerir ve bitki kataloğunu düzenler.' },
  { role: 'ADMIN', icon: ShieldCheck, name: 'Yönetici', text: 'Kullanıcıları ve rollerini yönetir, uygulama geneli özeti görür.' },
];

/**
 * Giriş ve kayıt sayfalarının ortak düzeni, üç sütun: solda tanıtım, ortada form, sağda roller.
 * Hangi sayfaların görüleceğini hesabın rolü belirler; giriş formunda seçilen rol sağda vurgulanır. Dar ekranda sütunlar alt alta dizilir.
 */
export function AuthLayout({ title, subtitle, activeRole, children }: {
  title: string; subtitle: string; activeRole?: Role; children: ReactNode;
}) {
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
        <PlantShelf plants={[{ category: 'FOLIAGE', slug: 'monstera' }, { category: 'FLOWERING', slug: 'orkide' }, { category: 'CACTUS', slug: 'kaktus' }]} size={130} />
      </aside>
      <main className="auth-main">
        <div className="auth-card">
          <h1>{title}</h1>
          <p className="muted">{subtitle}</p>
          {children}
        </div>
      </main>
      <aside className="auth-roles" aria-labelledby="auth-roles-title" data-testid="auth-roles">
        <h2 id="auth-roles-title">Kim ne yapar?</h2>
        <ul>
          {roles.map(({ role, icon: Icon, name, text }) => (
            <li key={role} className={role === activeRole ? 'active' : undefined}>
              <span className="auth-role-icon"><Icon size={18} aria-hidden="true" /></span>
              <span><strong>{name}</strong><span className="muted small">{text}</span></span>
            </li>
          ))}
        </ul>
        <p className="muted small">Yeni hesaplar Kullanıcı olarak açılır; Bahçıvan ve Yönetici rollerini yönetici verir.</p>
      </aside>
    </div>
  );
}
