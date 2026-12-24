import type { ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth';
import { Layout } from './components/Layout';
import { adminPanel, gardenerPanel, PanelLayout } from './components/PanelLayout';
import { Spinner } from './components/Spinner';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { TodayPage } from './pages/TodayPage';
import { PlantsPage } from './pages/PlantsPage';
import { PlantDetailPage } from './pages/PlantDetailPage';
import { PlantFormPage } from './pages/PlantFormPage';
import { SettingsPage } from './pages/SettingsPage';
import { CalendarPage } from './pages/CalendarPage';
import { StatisticsPage } from './pages/StatisticsPage';
import { QuestionsPage } from './pages/QuestionsPage';
import { AdminOverviewTab } from './pages/admin/AdminOverviewTab';
import { AdminUsersTab } from './pages/admin/AdminUsersTab';
import { GardenerAnswerPage } from './pages/gardener/GardenerAnswerPage';
import { GardenerQuestionsPage } from './pages/gardener/GardenerQuestionsPage';
import { AccountPage } from './pages/AccountPage';
import { CatalogEditorPage } from './pages/CatalogEditorPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { homeFor, landingFor } from './lib/questions';

/** Giriş yapılmamışsa giriş sayfasına yönlendirir; girişten sonra kullanıcı istediği sayfaya döner. */
function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading, signedOut } = useAuth();
  const location = useLocation();
  if (loading) return <Spinner fullPage label="Oturum kontrol ediliyor" />;
  if (!user) return <Navigate to="/giris" replace state={signedOut ? null : { from: location.pathname + location.search }} />;
  return <>{children}</>;
}

/**
 * Kullanıcı sayfaları (bitkiler, bugün, takvim…) yalnızca Kullanıcı rolü içindir. Roller ayrı olduğundan
 * yönetici ve bahçıvan buraya gelirse kendi paneline yönlendirilir. Asıl denetim sunucudadır (403).
 */
function RequireUserRole({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  if (user && user.role !== 'USER') return <Navigate to={homeFor(user.role)} replace />;
  return <>{children}</>;
}

/** Giriş yapmış kullanıcı giriş/kayıt sayfalarını görmez; gitmek istediği sayfaya veya rolünün başlangıç sayfasına gider. */
function GuestOnly({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const from = (useLocation().state as { from?: string } | null)?.from;
  if (loading) return <Spinner fullPage label="Oturum kontrol ediliyor" />;
  if (user) return <Navigate to={landingFor(user.role, from)} replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <Routes>
      <Route path="/giris" element={<GuestOnly><LoginPage /></GuestOnly>} />
      <Route path="/kayit" element={<GuestOnly><RegisterPage /></GuestOnly>} />
      <Route element={<RequireAuth><RequireUserRole><Layout /></RequireUserRole></RequireAuth>}>
        <Route index element={<TodayPage />} />
        <Route path="bitkiler" element={<PlantsPage />} />
        <Route path="bitkiler/yeni" element={<PlantFormPage />} />
        <Route path="bitkiler/:id" element={<PlantDetailPage />} />
        <Route path="bitkiler/:id/duzenle" element={<PlantFormPage />} />
        <Route path="takvim" element={<CalendarPage />} />
        <Route path="istatistik" element={<StatisticsPage />} />
        <Route path="sorular" element={<QuestionsPage />} />
        <Route path="ayarlar" element={<SettingsPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
      <Route path="bahcivan" element={<RequireAuth><PanelLayout panel={gardenerPanel} /></RequireAuth>}>
        <Route index element={<GardenerQuestionsPage />} />
        <Route path="soru/:id" element={<GardenerAnswerPage />} />
        <Route path="katalog" element={<CatalogEditorPage />} />
        <Route path="hesap" element={<AccountPage />} />
        <Route path="*" element={<Navigate to="/bahcivan" replace />} />
      </Route>
      <Route path="yonetim" element={<RequireAuth><PanelLayout panel={adminPanel} /></RequireAuth>}>
        <Route index element={<AdminOverviewTab />} />
        <Route path="kullanicilar" element={<AdminUsersTab />} />
        <Route path="hesap" element={<AccountPage />} />
        <Route path="*" element={<Navigate to="/yonetim" replace />} />
      </Route>
    </Routes>
  );
}
