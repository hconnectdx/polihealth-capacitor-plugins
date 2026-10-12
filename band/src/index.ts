import { registerPlugin } from '@capacitor/core';

import type { PoliBandPlugin } from './definitions';

const PoliBand = registerPlugin<PoliBandPlugin>('PoliBand', {
  web: () => import('./web').then((m) => new m.PoliBandWeb()),
});

export * from './definitions';
export { PoliBand };
