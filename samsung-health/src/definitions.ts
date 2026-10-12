/** 삼성헬스 데이터 읽기 권한 상태 (항목별) */
export interface SamsungHealthPermissions {
  steps: boolean;
  heartRate: boolean;
  oxygenSaturation: boolean;
  skinTemperature: boolean;
}

export interface ReadOptions {
  /** 오늘부터 며칠 전까지 조회할지 (기본 7) */
  days?: number;
}

export interface StepRecord {
  /** 날짜 (로컬 시각, 타임존 없음) */
  date: string;
  step: number;
}

export interface HeartRateRecord {
  date: string;
  bpm: number;
  minBpm: number;
  maxBpm: number;
}

/** 산소포화도(%)·피부온도(°C) 공통 형식 */
export interface RangeRecord {
  date: string;
  value: number;
  minValue: number;
  maxValue: number;
}

/**
 * 실패 시 reject 되는 오류의 code.
 * NOT_SAMSUNG_DEVICE · SHEALTH_NOT_INSTALLED · SHEALTH_OUTDATED · SHEALTH_DISABLED ·
 * SHEALTH_NOT_INITIALIZED · ACCESS_CONTROL_DENIED · UNKNOWN
 */
export type SamsungHealthErrorCode =
  | 'NOT_SAMSUNG_DEVICE'
  | 'SHEALTH_NOT_INSTALLED'
  | 'SHEALTH_OUTDATED'
  | 'SHEALTH_DISABLED'
  | 'SHEALTH_NOT_INITIALIZED'
  | 'ACCESS_CONTROL_DENIED'
  | 'UNKNOWN';

export interface SamsungHealthPlugin {
  /** 현재 권한 상태 확인 */
  checkPermissions(): Promise<SamsungHealthPermissions>;
  /** 삼성헬스 권한 요청 화면 표시 */
  requestPermissions(): Promise<SamsungHealthPermissions>;

  /** 걸음수 (걸음이 있는 날만) */
  readSteps(options?: ReadOptions): Promise<{ records: StepRecord[] }>;
  /** 심박수 */
  readHeartRate(options?: ReadOptions): Promise<{ records: HeartRateRecord[] }>;
  /** 산소포화도 */
  readBloodOxygen(options?: ReadOptions): Promise<{ records: RangeRecord[] }>;
  /** 피부온도 */
  readSkinTemperature(options?: ReadOptions): Promise<{ records: RangeRecord[] }>;
}
