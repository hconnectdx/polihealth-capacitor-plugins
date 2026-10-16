import type { PermissionState, PluginListenerHandle } from '@capacitor/core';

/**
 * Polihealth 서버.
 * - production: 운영 / staging: 스테이지 / development: 개발
 */
export type PolihealthServer = 'production' | 'staging' | 'development';

export interface InitializeOptions {
  /** 연결할 Polihealth 서버 (운영·스테이지·개발). 서버 주소는 플러그인이 정합니다. */
  server: PolihealthServer;
  /** 서버 주소를 직접 지정할 때만 사용 (server 보다 우선). 보통은 쓰지 않습니다. */
  baseUrl?: string;
  /** 인증 값 — 서버별로 메일로 전달드립니다. */
  clientId: string;
  clientSecret: string;
  /** 측정 데이터를 SDK가 서버로 자동 업로드할지 (기본 true). false 면 sensorData 로 직접 처리 */
  autoUpload?: boolean;
  /** 원시 센서 샘플을 'sensorData' 이벤트로 넘길지 (기본 false, 데이터량이 큼) */
  forwardSensorData?: boolean;
}

/** 로그인한 사용자 정보에서 가져와 넣습니다 (서버 회원 번호·나이). */
export interface SetUserOptions {
  /** 서버 회원 번호 (로그인 정보) */
  userSno: number;
  /** 나이 (로그인 정보) */
  userAge: number;
}

export interface WatchPermissionStatus {
  /** Android 12+: BLUETOOTH_SCAN·CONNECT, 11 이하: 위치 */
  bluetooth: PermissionState;
  /** Android 13+: 알림(포그라운드 서비스 표시용). 12 이하는 항상 granted */
  notifications: PermissionState;
}

export type WatchMeasurementType = 'ECG' | 'SLEEP' | 'STOP';

/** 서버가 일상 측정(ECG·PPG)으로 계산한 결과 */
export interface WatchDailyData {
  systolic: number | null;
  diastolic: number | null;
  stress: number | null;
  bloodSugarVariability: number | null;
}

/** 모든 워치 이벤트에 공통으로 붙는 값 */
export interface WatchEventCommon {
  /** 앱이 이벤트를 받은 시각 (ISO 8601, 휴대폰 시간대) */
  receivedAt: string;
  /** 연결된 워치 이름 (연결된 적이 있을 때) */
  deviceName?: string;
}

export interface WatchDailyResultEvent extends WatchEventCommon {
  sessionId: string;
  /** data 항목별 단위 (systolic·diastolic: mmHg, stress·bloodSugarVariability: %) */
  units?: Record<string, string>;
  success: boolean;
  httpCode: number;
  /** 서버 응답에서 꺼낸 계산 결과 (응답에 없으면 생략) */
  data?: WatchDailyData;
  /** 서버 응답 원문 */
  body: string;
}

export interface WatchSleepChunkResultEvent extends WatchEventCommon {
  sessionId: string;
  success: boolean;
  httpCode: number;
  body: string;
}

export interface WatchSleepFinishedEvent extends WatchEventCommon {
  sessionId: string;
  /** { sleepQuality: '점' } */
  units?: Record<string, string>;
  /** 서버가 계산한 수면점수 (없으면 null) */
  sleepQuality: number | null;
  /** 서버가 정상 응답(2xx)했는지. true 인데 sleepQuality 가 null 이면 서버가 점수를 내지 못한 것 */
  serverResponded: boolean;
}

export type WatchSensorType =
  | 'ACC'
  | 'ECG'
  | 'PPG_GREEN_25'
  | 'PPG_GREEN_100'
  | 'UNKNOWN'
  | 'PPG_IR_25'
  | 'PPG_RED_25'
  | 'PPG_100_IR'
  | 'PPG_100_RED';

export interface WatchSensorSample {
  timestamp: number;
  /** ACC */
  x?: number;
  y?: number;
  z?: number;
  /** PPG */
  green?: number;
  ir?: number;
  red?: number;
  /** ECG */
  value?: number;
  leadOff?: number;
}

export interface WatchSensorDataEvent {
  sessionId: string;
  sensorType: WatchSensorType;
  samples: WatchSensorSample[];
}

export interface GalaxyWatchPlugin {
  /** 서버 정보 등록. 설정은 저장되어 앱 재시작 시 자동 복원됩니다 */
  initialize(options: InitializeOptions): Promise<void>;
  setUser(options: SetUserOptions): Promise<void>;

  checkPermissions(): Promise<WatchPermissionStatus>;
  requestPermissions(): Promise<WatchPermissionStatus>;

  /** 워치 수신 서비스(포그라운드 서비스) 시작. 워치 탐색·연결·수신을 계속합니다 */
  start(): Promise<void>;
  /** 서비스 종료 (연결 해제) */
  stop(): Promise<void>;
  isRunning(): Promise<{ running: boolean }>;
  /** 워치의 수면 측정만 종료 (서비스는 유지) */
  stopSleepMeasurement(): Promise<void>;

  addListener(eventName: 'connected', listener: (e: { deviceName: string }) => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'disconnected', listener: () => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'trackingStarted', listener: (e: { sessionId: string }) => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'trackingFinished', listener: (e: { sessionId: string }) => void): Promise<PluginListenerHandle>;
  addListener(
    eventName: 'measurementStarted',
    listener: (e: { sessionId: string; type: WatchMeasurementType }) => void,
  ): Promise<PluginListenerHandle>;
  addListener(eventName: 'dailyResult', listener: (e: WatchDailyResultEvent) => void): Promise<PluginListenerHandle>;
  addListener(
    eventName: 'sleepChunkResult',
    listener: (e: WatchSleepChunkResultEvent) => void,
  ): Promise<PluginListenerHandle>;
  addListener(eventName: 'sleepFinished', listener: (e: WatchSleepFinishedEvent) => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'sensorData', listener: (e: WatchSensorDataEvent) => void): Promise<PluginListenerHandle>;
  addListener(eventName: 'error', listener: (e: { message: string }) => void): Promise<PluginListenerHandle>;
  removeAllListeners(): Promise<void>;
}
