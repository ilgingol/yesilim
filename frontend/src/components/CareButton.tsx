import { useState } from 'react';
import { Droplet, LoaderCircle, Sprout } from 'lucide-react';
import { api, ApiError } from '../api';
import { careDoneLabel } from '../lib/format';
import type { CareType } from '../types';
import { useToast } from './Toast';

interface Props {
  plantId: number;
  plantName: string;
  type: CareType;
  onDone: () => void;
  compact?: boolean;
}

/** "Suladım" / "Gübreledim" düğmesi: işlemi kaydeder, sonucu bildirir ve listeyi yeniler. */
export function CareButton({ plantId, plantName, type, onDone, compact = false }: Props) {
  const [busy, setBusy] = useState(false);
  const toast = useToast();
  const watering = type === 'WATERED';
  const Icon = watering ? Droplet : Sprout;
  const label = watering ? 'Suladım' : 'Gübreledim';

  async function handleClick() {
    setBusy(true);
    try {
      await (watering ? api.water(plantId) : api.fertilize(plantId));
      toast.success(`${plantName}: ${careDoneLabel[type].toLocaleLowerCase('tr-TR')} olarak kaydedildi`);
      onDone();
    } catch (error) {
      toast.error(error instanceof ApiError ? error.message : 'İşlem kaydedilemedi');
    } finally {
      setBusy(false);
    }
  }

  return (
    <button
      type="button"
      className={`button ${watering ? 'button-water' : 'button-fertilize'} ${compact ? 'button-small' : ''}`}
      onClick={handleClick}
      disabled={busy}
      aria-label={`${plantName} için ${label.toLocaleLowerCase('tr-TR')}`}
      data-testid={`${watering ? 'water' : 'fertilize'}-${plantId}`}
    >
      {busy ? <LoaderCircle size={16} className="spin" /> : <Icon size={16} />}
      {label}
    </button>
  );
}
