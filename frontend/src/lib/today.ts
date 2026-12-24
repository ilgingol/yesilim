import type { TodaySummary } from '../types';

type HeadlineInput = Pick<TodaySummary, 'alerts' | 'tasks' | 'needsAttention' | 'plantCount'>;

/** "Domates", "Domates ve Biberiye", "Domates ve 2 bitki daha". */
export function joinNames(names: string[]): string {
  if (names.length <= 2) return names.join(' ve ');
  return `${names[0]} ve ${names.length - 1} bitki daha`;
}

/**
 * Günün tek cümlelik özeti; sayfanın geri kalanıyla çelişmemesi için bütün kaynaklara bakar.
 * Öncelik: tehlikeli hava, bakım işleri, ilgi bekleyen bitkiler, hafif hava uyarısı. "Her şey yolunda" yalnızca hiçbiri yoksa yazılır.
 */
export function todayHeadline({ alerts, tasks, needsAttention, plantCount }: HeadlineInput): string {
  if (plantCount === 0) return 'Bakım takvimini oluşturmak için bir bitki ekleyin.';
  const parts: string[] = [];
  const danger = alerts.find((a) => a.severity === 'DANGER');
  if (danger) parts.push(`${danger.title}: ${joinNames(danger.plantNames)} risk altında.`);
  if (tasks.length > 0) parts.push(`Bugün ${tasks.length} bakım işi var.`);
  if (needsAttention.length > 0 && parts.length < 2) {
    parts.push(`${joinNames(needsAttention.map((p) => p.plantName))} ilgi bekliyor.`);
  }
  if (parts.length === 0 && alerts.length > 0) parts.push(`${alerts[0].title} bekleniyor; uyarıya göz atın.`);
  return parts.length > 0 ? parts.join(' ') : 'Bugün için her şey yolunda.';
}
