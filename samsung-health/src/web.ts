import { WebPlugin } from '@capacitor/core';

import type { SamsungHealthPlugin } from './definitions';

export class SamsungHealthWeb extends WebPlugin implements SamsungHealthPlugin {
  async echo(options: { value: string }): Promise<{ value: string }> {
    console.log('ECHO', options);
    return options;
  }
}
