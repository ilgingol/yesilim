import { Droplet } from 'lucide-react';
import { waterLevel } from '../lib/format';

/**
 * Sonraki sulamaya kalan süreyi dolu bir su çubuğu olarak gösterir: yeni sulanan bitkide dolu, sulama günü boş.
 * Toprak nemi ölçümü değildir; yalnızca sulama planından hesaplanır.
 */
export function WaterBar({ today, lastWatered, nextWatering }: { today: string; lastWatered: string; nextWatering: string }) {
  const level = waterLevel(today, lastWatered, nextWatering);
  return (
    <div className={level === 0 ? 'water-bar water-bar-empty' : 'water-bar'}>
      <Droplet size={14} aria-hidden="true" />
      <div className="water-track" role="meter" aria-label="Sonraki sulamaya kalan süre"
           aria-valuemin={0} aria-valuemax={100} aria-valuenow={level} data-testid="water-bar">
        <span style={{ width: `${level}%` }} />
      </div>
    </div>
  );
}
