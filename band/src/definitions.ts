import type { PermissionState, PluginListenerHandle } from '@capacitor/core';

/** 밴드가 보내는 프로토콜 이벤트 종류 (Android·iOS 공통 이름). */
export type BandProtocolType =
  | 'PROTOCOL_1'
  | 'PROTOCOL_1_ERROR'
  | 'PROTOCOL_2_START'
  | 'PROTOCOL_2'
  | 'PROTOCOL_2_ERROR'
  | 'PROTOCOL_2_ERROR_LACK_OF_DATA'
  | 'PROTOCOL_2_ERROR_PACKET_TRUNCATED'
  | 'PROTOCOL_3_HR_SpO2'
  | 'PROTOCOL_3_HR_SpO2_ERROR'
  | 'PROTOCOL_4_SLEEP_START'
  | 'PROTOCOL_4_SLEEP_START_ERROR'
  | 'PROTOCOL_5_SLEEP_END'
  | 'PROTOCOL_5_SLEEP_END_ERROR'
  | 'PROTOCOL_6'
  | 'PROTOCOL_6_ERROR'
  | 'PROTOCOL_7'
  | 'PROTOCOL_7_ERROR'
  | 'PROTOCOL_8'
  | 'PROTOCOL_8_ERROR'
  | 'PROTOCOL_9_HR_SpO2'
  | 'PROTOCOL_9_ERROR';

export interface TimedValue {
  value: number;
  /** 밴드가 기록한 시각 문자열 (없을 수 있음) */
  time?: string | null;
}

/** PROTOCOL_1: 피부온도·조도·활동량 */
export interface BandDaily1Data {
  skinTemp: TimedValue[];
  lux: TimedValue[];
  mets: TimedValue[];
}

/** PROTOCOL_2: 서버가 ECG·PPG raw로 계산한 결과 */
export interface BandDaily2Data {
  systolic: number | null;
  diastolic: number | null;
  stress: number | null;
  bloodSugarVariability: number | null;
}

/** PROTOCOL_3_HR_SpO2 */
export interface BandHrSpO2Data {
  heartRate: number | null;
  spo2: number | null;
}

/** PROTOCOL_4_SLEEP_START */
export interface BandSleepStartData {
  sessionId: string | null;
}

/** PROTOCOL_5_SLEEP_END: 서버가 계산한 수면점수 */
export interface BandSleepEndData {
  sleepQuality: number | null;
}

export type BandProtocolData =
  | BandDaily1Data
  | BandDaily2Data
  | BandHrSpO2Data
  | BandSleepStartData
  | BandSleepEndData;

export interface BandProtocolEvent {
  type: BandProtocolType;
  /** 밴드 프로토콜 번호 (패킷 첫 바이트, 1~9) */
  header: number;
  isError: boolean;
  /** 결과값. type에 따라 구조가 다르며, 없는 경우 생략 */
  data?: BandProtocolData;
  /** 서버 응답 코드 (있는 경우) */
  retCd?: string | null;
  retMsg?: string | null;
}

export interface BandDevice {
  /** Android: MAC 주소, iOS: 기기 UUID */
  deviceId: string;
  name: string | null;
  rssi?: number;
}

export type BandConnectionState = 'connecting' | 'connected' | 'disconnecting' | 'disconnected';

export interface BandConnectionStateEvent {
  deviceId: string;
  state: BandConnectionState;
}

export interface BandPermissionStatus {
  /** Android 12+: BLUETOOTH_SCAN·CONNECT, 11 이하: 위치 / iOS: 블루투스 */
  bluetooth: PermissionState;
}

export interface InitializeOptions {
  /** 측정 데이터를 받을 서버 주소 (예: https://api.example.com/) */
  baseUrl: string;
  clientId: string;
  clientSecret: string;
}

export interface SetUserOptions {
  userSno: number;
  userAge: number;
}

export interface StartScanOptions {
  /** 자동 종료까지 시간(ms). 기본 10000 */
  timeoutMs?: number;
}

export interface ConnectOptions {
  deviceId: string;
  /** 연결이 끊기면 자동 재연결 (기본 true) */
  autoConnect?: boolean;
}

export interface DeviceOptions {
  deviceId: string;
}

export interface PoliBandPlugin {
  /** 서버 정보 등록. 앱 시작 시 1회 호출 */
  initialize(options: InitializeOptions): Promise<void>;
  /** 측정 데이터와 함께 보낼 사용자 정보 */
  setUser(options: SetUserOptions): Promise<void>;

  checkPermissions(): Promise<BandPermissionStatus>;
  requestPermissions(): Promise<BandPermissionStatus>;

  /** 기기 검색. 결과는 'deviceFound' 이벤트로 전달 */
  startScan(options?: StartScanOptions): Promise<void>;
  stopScan(): Promise<void>;

  /** 연결. 이후 측정 데이터는 'protocol' 이벤트로 전달 */
  connect(options: ConnectOptions): Promise<void>;
  disconnect(options: DeviceOptions): Promise<void>;
  disconnectAll(): Promise<void>;
  getBondedDevices(): Promise<{ devices: BandDevice[] }>;

  /** 진행 중인 수면 측정 강제 종료 */
  stopSleep(options: DeviceOptions): Promise<void>;

  addListener(eventName: 'deviceFound', listener: (device: BandDevice) => void): Promise<PluginListenerHandle>;
  addListener(
    eventName: 'connectionStateChange',
    listener: (event: BandConnectionStateEvent) => void,
  ): Promise<PluginListenerHandle>;
  addListener(eventName: 'protocol', listener: (event: BandProtocolEvent) => void): Promise<PluginListenerHandle>;
  removeAllListeners(): Promise<void>;
}
