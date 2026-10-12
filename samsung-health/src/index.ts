import { registerPlugin } from '@capacitor/core';

import type { SamsungHealthPlugin } from './definitions';

const SamsungHealth = registerPlugin<SamsungHealthPlugin>('SamsungHealth', {
  web: () => import('./web').then((m) => new m.SamsungHealthWeb()),
});

export * from './definitions';
export { SamsungHealth };
