import type { Question, Role } from './types';

export type QuestionStatus = 'waiting' | 'answered' | 'applied';

export function questionStatus(q: Question): QuestionStatus {
  if (!q.answeredAt) return 'waiting';
  return q.appliedAt ? 'applied' : 'answered';
}

export const questionStatusLabel: Record<QuestionStatus, string> = {
  waiting: 'Yanıt bekliyor',
  answered: 'Yanıtlandı',
  applied: 'Öneri uygulandı',
};

/** Yanıtlanmış ama kullanıcının henüz görmediği sorular. */
export const unreadAnswers = (questions: Question[]) => questions.filter((q) => q.answeredAt && !q.seenAt);

/** Sorunun ne kadardır beklediği: "az önce", "25 dk", "3 saat", "2 gün". */
export function waitingFor(createdAt: string, now: Date): string {
  const minutes = Math.floor((now.getTime() - new Date(createdAt).getTime()) / 60_000);
  if (minutes < 1) return 'az önce';
  if (minutes < 60) return `${minutes} dk`;
  if (minutes < 48 * 60) return `${Math.floor(minutes / 60)} saat`;
  return `${Math.floor(minutes / 1440)} gün`;
}

/** Ortalama yanıt süresi: "—", "12 dk", "3,5 saat", "2,1 gün". */
export function formatHours(hours: number | null): string {
  if (hours === null) return '—';
  const minutes = Math.round(hours * 60);
  if (minutes < 60) return `${minutes} dk`;
  const number = (n: number) => n.toLocaleString('tr-TR', { maximumFractionDigits: 1 });
  return hours < 48 ? `${number(hours)} saat` : `${number(hours / 24)} gün`;
}

const panels: Partial<Record<Role, string>> = { GARDENER: '/bahcivan', ADMIN: '/yonetim' };

/** Rolün giriş sonrası ilk sayfası: bahçıvan ve yönetici kendi panelinde başlar. */
export const homeFor = (role: Role) => panels[role] ?? '/';

/** Adres bir panelin içindeyse o panelin rolü, değilse Kullanıcı. Giriş formunda ilk seçili rol de budur. */
export const areaOf = (path?: string): Role =>
  (Object.keys(panels) as Role[]).find((role) => path?.startsWith(panels[role]!)) ?? 'USER';

/**
 * Girişten sonra gidilecek adres. Kullanıcı bir sayfaya gitmek isterken girişe düştüyse (`from`) oraya döner.
 * Giriş formunda seçilen rol (`chosen`) önceliklidir: istenen sayfa o rolün alanında değilse rolün ilk sayfası açılır;
 * bahçıvan veya yönetici "Kullanıcı"yı seçerse kendi bitkilerinden başlar. Hesapta olmayan bir rolü seçmek yetki
 * vermez, hesabın kendi alanı açılır.
 */
export function landingFor(role: Role, from?: string, chosen?: Role | null): string {
  const home = homeFor(role);
  if (chosen) {
    const area = chosen === 'USER' ? 'USER' : role;
    return from && areaOf(from) === area ? from : homeFor(area);
  }
  if (!from || from === '/') return home;
  return ['USER', role].includes(areaOf(from)) ? from : home;
}
