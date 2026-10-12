import { registerPlugin } from '@capacitor/core';

import type { GalaxyWatchPlugin } from './definitions';

const GalaxyWatch = registerPlugin<GalaxyWatchPlugin>('GalaxyWatch', {
  web: () => import('./web').then((m) => new m.GalaxyWatchWeb()),
});

export * from './definitions';
export { GalaxyWatch };
