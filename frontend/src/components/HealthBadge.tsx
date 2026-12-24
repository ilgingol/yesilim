import { HeartPulse } from 'lucide-react';
import { healthInfo } from '../lib/format';
import type { HealthStatus } from '../types';

export function HealthBadge({ health }: { health: HealthStatus }) {
  const info = healthInfo[health];
  return (
    <span className={`badge health-badge ${info.className}`} data-testid="health-badge">
      <HeartPulse size={14} /> {info.label}
    </span>
  );
}
