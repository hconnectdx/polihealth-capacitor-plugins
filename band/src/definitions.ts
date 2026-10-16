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
  /** 이벤트를 보낸 밴드 (connect 에 넘긴 deviceId). Android 만 */
  deviceId?: string;
  /** 앱이 이벤트를 받은 시각 (ISO 8601, 휴대폰 시간대. 예: 2026-10-16T11:02:03.120+09:00). Android 만 */
  receivedAt?: string;
  /** data 항목별 단위 (예: { systolic: 'mmHg', heartRate: 'bpm' }). data 가 있을 때만. Android 만 */
  units?: Record<string, string>;
  /** 밴드 프로토콜 번호 (패킷 첫 바이트, 1~9) */
  header: number;
  /** type 이 *_ERROR 이거나, 서버 응답 retCd 가 "0"(성공)이 아니면 true */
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
  /**
   * Android 13+: 알림. 연결 유지 알림을 표시하는 데 필요합니다(없어도 연결 유지는 동작하지만 알림이 보이지 않음).
   * Android 12 이하·iOS 는 항상 granted.
   */
  notifications: PermissionState;
}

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
}

/** 로그인한 사용자 정보에서 가져와 넣습니다 (서버 회원 번호·나이). */
export interface SetUserOptions {
  /** 서버 회원 번호 (로그인 정보) */
  userSno: number;
  /** 나이 (로그인 정보) */
  userAge: number;
}

export interface StartScanOptions {
  /** 자동 종료까지 시간(ms). 기본 10000 */
  timeoutMs?: number;
  /**
   * 이 문자로 시작하는 이름의 기기만 전달합니다. 경찰 밴드는 'HB-' 로 시작합니다 (예: HB-250526-46).
   * 지정하지 않으면 이름이 있는 모든 기기를 전달합니다.
   */
  namePrefix?: string;
  /** 이름이 없는 기기도 전달할지 (기본 false) */
  includeUnnamed?: boolean;
}

export interface ConnectOptions {
  deviceId: string;
  /**
   * 연결이 끊기면 자동 재연결 (기본 true, Android만). disconnect() 전까지 밴드가 다시 보이는 즉시(보통 0.1초 안) 다시 연결합니다.
   */
  autoConnect?: boolean;
  /**
   * Android: 연결 유지용 포그라운드 서비스(알림 표시)를 켤지 (기본 true).
   * 끄면 절전 시 약 30초마다 연결이 끊겨 일상 측정 데이터가 완성되지 못할 수 있습니다.
   */
  keepAlive?: boolean;
  /** Android: 연결 유지 알림 제목 (기본 '밴드 연결 유지 중') */
  notificationTitle?: string;
  /** Android: 연결 유지 알림 내용 */
  notificationText?: string;
}

export interface ConnectResult {
  /** 연결 유지 서비스가 켜졌는지 (iOS는 항상 false — Info.plist 의 bluetooth-central 로 대신함) */
  keepAlive: boolean;
}

export interface StopSleepResult {
  /**
   * 'band': 밴드가 종료 명령에 응답(P5)해 서버 종료까지 처리됨.
   * 'server': 측정 중이 아니었거나 밴드가 3초 안에 응답하지 않아 서버 세션만 종료함.
   */
  stoppedBy: 'band' | 'server';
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
  connect(options: ConnectOptions): Promise<ConnectResult>;
  disconnect(options: DeviceOptions): Promise<void>;
  disconnectAll(): Promise<void>;
  getBondedDevices(): Promise<{ devices: BandDevice[] }>;

  /**
   * 일상 측정 재시작 (밴드에 ECG_RESTART 전송).
   * 측정 '시작' 명령은 없습니다 — 측정은 밴드에서 시작하고, 앱은 재시작·수면 종료만 보낼 수 있습니다.
   */
  restartDailyMeasurement(options: DeviceOptions): Promise<void>;

  /**
   * 수면 측정 종료. 밴드에 종료 명령(POLICE_STOP)을 보내고, 밴드가 3초 안에 응답하지 않으면 서버 세션만 종료합니다.
   * 수면점수는 'protocol' 이벤트의 PROTOCOL_5_SLEEP_END 로 전달됩니다.
   */
  stopSleep(options: DeviceOptions): Promise<StopSleepResult>;

  addListener(eventName: 'deviceFound', listener: (device: BandDevice) => void): Promise<PluginListenerHandle>;
  addListener(
    eventName: 'connectionStateChange',
    listener: (event: BandConnectionStateEvent) => void,
  ): Promise<PluginListenerHandle>;
  addListener(eventName: 'protocol', listener: (event: BandProtocolEvent) => void): Promise<PluginListenerHandle>;
  removeAllListeners(): Promise<void>;
}
