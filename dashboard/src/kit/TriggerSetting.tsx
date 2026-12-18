import { useEffect, useState } from 'react';
import { Segmented } from '@/design';
import { api, errorMessage } from '../api/client';
import type { Trigger, TriggerSetting as TriggerBody } from '../api/types';
import { toast } from '../state/ui';

export const TRIGGER_OPTIONS: { value: Trigger; label: string }[] = [
  { value: 'shake', label: 'Shake' },
  { value: 'bubble', label: 'Bubble' },
];

export async function loadTrigger(): Promise<Trigger> {
  return (await api.get<TriggerBody>('settings/trigger')).trigger;
}

export async function saveTrigger(trigger: Trigger): Promise<Trigger> {
  return (await api.put<TriggerBody>('settings/trigger', { trigger })).trigger;
}

/** How the tester opens Killcam on the phone: shake (the default) or the floating bubble. Stored on the device. */
export function TriggerSegmented() {
  const [value, setValue] = useState<Trigger | null>(null);
  useEffect(() => {
    let live = true;
    loadTrigger().then(
      (t) => live && setValue(t),
      () => undefined,
    );
    return () => {
      live = false;
    };
  }, []);
  if (value === null) return null;
  return (
    <Segmented
      label="Open Killcam by"
      value={value}
      options={TRIGGER_OPTIONS}
      onChange={(next) => {
        const before = value;
        setValue(next);
        saveTrigger(next).catch((e: unknown) => {
          setValue(before);
          toast(`Could not change the trigger: ${errorMessage(e)}`, 'error');
        });
      }}
    />
  );
}
