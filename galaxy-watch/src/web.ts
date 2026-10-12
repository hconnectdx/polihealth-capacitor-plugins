import { WebPlugin } from '@capacitor/core';

import type { GalaxyWatchPlugin, WatchPermissionStatus } from './definitions';

/** 갤럭시워치 연동은 Android 앱에서만 동작합니다. */
export class GalaxyWatchWeb extends WebPlugin implements GalaxyWatchPlugin {
  private fail(): never {
    throw this.unavailable('GalaxyWatch는 Android 앱에서만 동작합니다.');
  }

  async initialize(): Promise<void> {
    this.fail();
  }
  async setUser(): Promise<void> {
    this.fail();
  }
  async checkPermissions(): Promise<WatchPermissionStatus> {
    return this.fail();
  }
  async requestPermissions(): Promise<WatchPermissionStatus> {
    return this.fail();
  }
  async start(): Promise<void> {
    this.fail();
  }
  async stop(): Promise<void> {
    this.fail();
  }
  async isRunning(): Promise<{ running: boolean }> {
    return this.fail();
  }
  async stopSleepMeasurement(): Promise<void> {
    this.fail();
  }
}
