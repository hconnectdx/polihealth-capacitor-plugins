import { WebPlugin } from '@capacitor/core';

import type { BandDevice, BandPermissionStatus, ConnectResult, PoliBandPlugin, StopSleepResult } from './definitions';

/** 브라우저에서는 BLE를 쓸 수 없으므로 모든 기능이 unavailable 입니다. */
export class PoliBandWeb extends WebPlugin implements PoliBandPlugin {
  private fail(): never {
    throw this.unavailable('PoliBand는 Android·iOS 앱에서만 동작합니다.');
  }

  async initialize(): Promise<void> {
    this.fail();
  }
  async setUser(): Promise<void> {
    this.fail();
  }
  async checkPermissions(): Promise<BandPermissionStatus> {
    return this.fail();
  }
  async requestPermissions(): Promise<BandPermissionStatus> {
    return this.fail();
  }
  async startScan(): Promise<void> {
    this.fail();
  }
  async stopScan(): Promise<void> {
    this.fail();
  }
  async connect(): Promise<ConnectResult> {
    return this.fail();
  }
  async disconnect(): Promise<void> {
    this.fail();
  }
  async disconnectAll(): Promise<void> {
    this.fail();
  }
  async getBondedDevices(): Promise<{ devices: BandDevice[] }> {
    return this.fail();
  }
  async restartDailyMeasurement(): Promise<void> {
    this.fail();
  }
  async stopSleep(): Promise<StopSleepResult> {
    return this.fail();
  }
}
