import type { ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth';
import { Layout } from './components/Layout';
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
import { AdminPage } from './pages/admin/AdminPage';
import { CatalogEditorPage } from './pages/CatalogEditorPage';
import { NotFoundPage } from './pages/NotFoundPage';

/** Giriş yapılmamışsa giriş sayfasına yönlendirir; girişten sonra kullanıcı istediği sayfaya döner. */
function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <Spinner fullPage label="Oturum kontrol ediliyor" />;
  if (!user) return <Navigate to="/giris" replace state={{ from: location.pathname }} />;
  return <>{children}</>;
}

/** Giriş yapmış kullanıcı giriş/kayıt sayfalarını görmez. */
function GuestOnly({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  if (loading) return <Spinner fullPage label="Oturum kontrol ediliyor" />;
  if (user) return <Navigate to="/" replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <Routes>
      <Route path="/giris" element={<GuestOnly><LoginPage /></GuestOnly>} />
      <Route path="/kayit" element={<GuestOnly><RegisterPage /></GuestOnly>} />
      <Route element={<RequireAuth><Layout /></RequireAuth>}>
        <Route index element={<TodayPage />} />
        <Route path="bitkiler" element={<PlantsPage />} />
        <Route path="bitkiler/yeni" element={<PlantFormPage />} />
        <Route path="bitkiler/:id" element={<PlantDetailPage />} />
        <Route path="bitkiler/:id/duzenle" element={<PlantFormPage />} />
        <Route path="takvim" element={<CalendarPage />} />
        <Route path="istatistik" element={<StatisticsPage />} />
        <Route path="yonetim/*" element={<AdminPage />} />
        <Route path="katalog" element={<CatalogEditorPage />} />
        <Route path="ayarlar" element={<SettingsPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
