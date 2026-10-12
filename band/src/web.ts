import { WebPlugin } from '@capacitor/core';

import type { PoliBandPlugin } from './definitions';

export class PoliBandWeb extends WebPlugin implements PoliBandPlugin {
  async echo(options: { value: string }): Promise<{ value: string }> {
    console.log('ECHO', options);
    return options;
  }
}
