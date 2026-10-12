import { WebPlugin } from '@capacitor/core';

import type { SamsungHealthPermissions, SamsungHealthPlugin } from './definitions';

/** 삼성헬스 연동은 Android(삼성 기기) 앱에서만 동작합니다. */
export class SamsungHealthWeb extends WebPlugin implements SamsungHealthPlugin {
  private fail(): never {
    throw this.unavailable('SamsungHealth는 Android 앱에서만 동작합니다.');
  }

  async checkPermissions(): Promise<SamsungHealthPermissions> {
    return this.fail();
  }
  async requestPermissions(): Promise<SamsungHealthPermissions> {
    return this.fail();
  }
  async readSteps(): Promise<{ records: never[] }> {
    return this.fail();
  }
  async readHeartRate(): Promise<{ records: never[] }> {
    return this.fail();
  }
  async readBloodOxygen(): Promise<{ records: never[] }> {
    return this.fail();
  }
  async readSkinTemperature(): Promise<{ records: never[] }> {
    return this.fail();
  }
}
