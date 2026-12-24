import { useState } from 'react';
import { BookOpen, Search, ShieldCheck } from 'lucide-react';
import { ApiError, api } from '../../api';
import { useAuth } from '../../auth';
import { ErrorState } from '../../components/ErrorState';
import { Spinner } from '../../components/Spinner';
import { useToast } from '../../components/Toast';
import { formatShortDate, roleLabel } from '../../lib/format';
import type { AdminUser, Role } from '../../types';
import { useAsync } from '../../hooks/useAsync';

export function AdminUsersTab() {
  const { user: me } = useAuth();
  const toast = useToast();
  const { data, error, loading, reload } = useAsync(api.adminUsers);
  const [query, setQuery] = useState('');
  const [busy, setBusy] = useState<number | null>(null);

  if (loading && !data) return <Spinner label="Kullanıcılar yükleniyor" />;
  if (error && !data) return <ErrorState message={error} onRetry={reload} />;
  if (!data) return null;

  const q = query.trim().toLocaleLowerCase('tr-TR');
  const visible = q ? data.filter((u) => `${u.displayName} ${u.email}`.toLocaleLowerCase('tr-TR').includes(q)) : data;

  const changeRole = async (target: AdminUser, role: Role) => {
    // Roller ayrıdır: bahçıvan ve yönetici bitki tutmaz. Bitkileri silinmez, ama hesap tekrar Kullanıcı olana kadar görünmez.
    if (role !== 'USER' && target.plantCount > 0 && !window.confirm(
      `${target.displayName} adlı kullanıcının ${target.plantCount} bitkisi var. ${roleLabel[role]} olunca bitkilerini göremez `
      + '(silinmez; tekrar Kullanıcı yapılırsa geri gelir). Devam edilsin mi?')) {
      return;
    }
    setBusy(target.id);
    try {
      await api.changeRole(target.id, role);
      toast.success(`${target.displayName} artık ${roleLabel[role].toLocaleLowerCase('tr-TR')}`);
      reload();
    } catch (e) {
      toast.error(e instanceof ApiError ? Object.values(e.fieldErrors)[0] ?? e.message : 'Rol değiştirilemedi');
    } finally {
      setBusy(null);
    }
  };

  return (
    <div className="page">
    <div className="page-header">
      <div>
        <h1>Kullanıcılar</h1>
        <p className="muted">Hesaplar ve roller</p>
      </div>
    </div>
    <section className="card" data-testid="admin-users">
      <div className="chart-head">
        <h2 className="card-title">{data.length} kullanıcı</h2>
        <label className="search">
          <Search size={16} aria-hidden="true" />
          <input type="search" placeholder="Ad veya e-posta ara" aria-label="Kullanıcı ara" value={query}
            onChange={(e) => setQuery(e.target.value)} data-testid="user-search" />
        </label>
      </div>
      <div className="table-scroll">
        <table className="data-table">
          <thead>
            <tr>
              <th scope="col">Kullanıcı</th>
              <th scope="col">Şehir</th>
              <th scope="col" className="num">Bitki</th>
              <th scope="col">Son bakım</th>
              <th scope="col">Kayıt</th>
              <th scope="col">Rol</th>
            </tr>
          </thead>
          <tbody>
            {visible.map((u) => {
              const self = u.id === me?.id;
              return (
                <tr key={u.id} data-testid="user-row">
                  <th scope="row">
                    <span className="user-cell">{u.displayName}{self && <span className="muted small"> (siz)</span>}</span>
                    <span className="muted small">{u.email}</span>
                  </th>
                  {/* Konum yalnızca bitki bakımında kullanılır; bahçıvan ve yöneticinin şehri anlamsızdır. */}
                  <td>{u.role === 'USER' ? u.cityName : <span className="muted" title="Konum yalnızca Kullanıcı rolünde kullanılır">—</span>}</td>
                  <td className="num">{u.plantCount}</td>
                  <td>{u.lastCareOn ? formatShortDate(u.lastCareOn) : <span className="muted">—</span>}</td>
                  <td>{formatShortDate(u.createdAt.slice(0, 10))}</td>
                  <td>
                    {self ? (
                      <span className="badge role-admin"><ShieldCheck size={13} /> {roleLabel[u.role]}</span>
                    ) : (
                      <label className="role-select">
                        {u.role === 'ADMIN' && <ShieldCheck size={14} aria-hidden="true" />}
                        {u.role === 'GARDENER' && <BookOpen size={14} aria-hidden="true" />}
                        <select value={u.role} disabled={busy === u.id} aria-label={`${u.displayName} rolü`}
                          onChange={(e) => changeRole(u, e.target.value as Role)} data-testid={`role-select-${u.id}`}>
                          {(Object.keys(roleLabel) as Role[]).map((r) => <option key={r} value={r}>{roleLabel[r]}</option>)}
                        </select>
                      </label>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {visible.length === 0 && <p className="muted">"{query}" ile eşleşen kullanıcı yok.</p>}
      <p className="hint">
        Bahçıvan soruları yanıtlar ve bitki kataloğunu düzenler; yönetici kullanıcıları ve rolleri yönetir. Roller birbirinden ayrıdır: bitki yalnızca
        Kullanıcı hesaplarında tutulur. Yönetici kendi rolünü değiştiremez, böylece sistem yöneticisiz kalmaz. Kullanıcıların bitki ayrıntıları burada gösterilmez.
      </p>
    </section>
    </div>
  );
}
