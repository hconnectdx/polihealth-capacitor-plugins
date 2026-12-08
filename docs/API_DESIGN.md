# Polihealth Capacitor 플러그인 API 설계 (초안)

Ionic(Capacitor) 앱에서 TypeScript로 Polihealth SDK를 사용하기 위한 플러그인 설계입니다.
웹뷰의 JavaScript는 BLE에 직접 접근할 수 없으므로, 네이티브 SDK를 Capacitor 플러그인으로 감싸
**npm 설치 → TypeScript 호출**만으로 쓸 수 있게 합니다.

> 상태: 초안. 1세부 회신(런타임·대상 플랫폼·필요 기능·백그라운드 요구)에 따라 범위를 확정합니다.

## 1. 플러그인 구성

필요한 기능만 골라 설치할 수 있도록 세 개로 나눕니다.

| npm 패키지 | 기능 | Android | iOS |
|---|---|:---:|:---:|
| `@polihealth/capacitor-band` | 경찰 밴드(오송밴드) 검색·연결·측정 데이터 수신 | ✅ | ✅ |
| `@polihealth/capacitor-galaxy-watch` | 갤럭시워치 앱 연결·측정 데이터 수신 | ✅ | — |
| `@polihealth/capacitor-samsung-health` | 삼성헬스 저장 데이터 조회 | ✅ | — |

공통 원칙

- **원시 데이터 업로드는 SDK가 자동으로 합니다.** 앱(JS)은 결과 이벤트만 받습니다.
- **계산 결과(혈압·스트레스·혈당변이도·수면점수 등)는 이벤트로만 전달**됩니다. 저장이 필요하면 앱에서 처리합니다.
- 이벤트 이름과 값은 Android·iOS에서 같습니다.
- 모든 함수는 `Promise`를 반환하고, 실패 시 `code`가 있는 오류로 reject됩니다.

## 2. `@polihealth/capacitor-band`

```ts
import { PoliBand } from '@polihealth/capacitor-band';

await PoliBand.initialize({ server: 'staging', clientId, clientSecret });
await PoliBand.setUser({ userSno: 1234, userAge: 30, userWeight: 72 }); // userWeight: kg, 정수, 필수
await PoliBand.requestPermissions();

PoliBand.addListener('deviceFound', (device) => { /* 목록 표시 */ });
await PoliBand.startScan();

PoliBand.addListener('protocol', (event) => {
  if (event.type === 'PROTOCOL_2') console.log(event.data); // 혈압·스트레스·혈당변이도
});
await PoliBand.connect({ deviceId: device.deviceId });
```

### 함수

| 함수 | 설명 |
|---|---|
| `initialize({ server, clientId, clientSecret })` | 서버 선택(`production`·`staging`)과 인증 값 등록. 앱 시작 시 1회 |
| `setUser({ userSno, userAge, userWeight })` | 측정 데이터에 실을 사용자 정보. `userWeight`(kg) 필수, `connect()` 전에 호출 |
| `checkPermissions()` / `requestPermissions()` | 블루투스 권한 (Android 12+ SCAN·CONNECT, 11 이하 위치) + 알림(Android 13+, 연결 유지 알림용) |
| `startScan({ timeoutMs?, namePrefix?, includeUnnamed? })` / `stopScan()` | 기기 검색. 결과는 `deviceFound` 이벤트. 이름 없는 기기는 기본 제외, 경찰 밴드만 받으려면 `namePrefix: 'HB-'` |
| `connect({ deviceId, autoConnect?, keepAlive?, notificationTitle?, notificationText? })` | 연결. 이후 측정 데이터는 `protocol` 이벤트. Android는 연결 유지 알림(포그라운드 서비스)이 함께 켜짐 → `{ keepAlive }` |
| `disconnect({ deviceId })` / `disconnectAll()` | 연결 해제 (연결 유지 알림도 꺼짐) |
| `getBondedDevices()` | 페어링된 기기 목록 |
| `stopSleep({ deviceId })` | 수면 측정 종료. 밴드에 `POLICE_STOP` → 3초 내 응답 없으면 서버 세션만 종료 → `{ stoppedBy: 'band' \| 'server' }` |

> 측정 **시작** 명령은 없습니다. 측정은 밴드 버튼으로 시작하고, 앱은 수면 종료만 보낼 수 있습니다.

### 이벤트

| 이벤트 | 값 |
|---|---|
| `deviceFound` | `{ deviceId, name, rssi }` |
| `connectionStateChange` | `{ deviceId, state: 'connecting' \| 'connected' \| 'disconnecting' \| 'disconnected' }` |
| `protocol` | `BandProtocolEvent` (아래) |

```ts
interface BandProtocolEvent {
  type: BandProtocolType;   // 'PROTOCOL_1' … 'PROTOCOL_9_HR_SpO2', 오류는 '_ERROR' 접미사
  header: number;           // 밴드 프로토콜 번호 (0x01~0x09)
  deviceId: string;         // 이벤트를 보낸 밴드 (connect 에 넘긴 deviceId)
  receivedAt: string;       // 앱이 받은 시각, ISO 8601 (예: 2026-10-16T10:43:53.784+09:00)
  units?: Record<string, string>; // data 항목별 단위 (data 가 있을 때)
  /** type 이 *_ERROR 이거나, 서버 응답 retCd 가 "0"(성공)이 아니면 true */
  isError: boolean;
  data?: BandProtocolData;  // type별 결과 (아래 표)
  retCd?: string; retMsg?: string;
}
```

| type | header | data |
|---|---|---|
| `PROTOCOL_1` | 1 | `{ skinTemp: {value,time}[], lux: {value,time}[], mets: {value,time}[] }` |
| `PROTOCOL_2_START` | 2 | 없음 (측정 시작 알림) |
| `PROTOCOL_2` | 2 | `{ systolic, diastolic, stress, bloodSugarVariability }` (서버 계산) |
| `PROTOCOL_3_HR_SpO2` | 3 | `{ heartRate, spo2 }` |
| `PROTOCOL_4_SLEEP_START` | 4 | `{ sessionId }` |
| `PROTOCOL_5_SLEEP_END` | 5 | `{ sleepQuality }` (서버 계산, 없으면 null) |
| `PROTOCOL_6`·`7`·`8`·`9_HR_SpO2` | 6~9 | 없음 (수면 데이터 전송 완료 알림) |
| `PROTOCOL_2_ERROR_LACK_OF_DATA` | 2 | 데이터 부족 |
| `PROTOCOL_2_ERROR_PACKET_TRUNCATED` | 2 | 패킷 잘림 (Android만) |

- 일상 측정은 P1 → P2 → P3 순서로 1시간마다 옵니다. 세 결과를 모아 함께 처리하세요.

| 항목 | 단위 | 비고 |
|---|---|---|
| `skinTemp` | °C | P1 |
| `lux` | lx | P1 |
| `mets` | METs | P1 |
| `systolic` · `diastolic` | mmHg | P2 (서버 계산) |
| `stress` · `bloodSugarVariability` | % (0~100) | P2 (서버 계산) |
| `heartRate` | bpm | P3 |
| `spo2` | % (0~100) | P3 |
| `sleepQuality` | 점 (0~100) | P5 (서버 계산) |

- 측정 시각: P1 의 각 값에는 밴드 측정 시각 `time`(`yyyyMMddHHmmss`, 휴대폰 시간대)이 붙습니다.
  P2·P3·P5 는 측정 직후 바로 오므로 `receivedAt` 을 측정 시각으로 쓰면 됩니다.

#### 이벤트 JSON 예시 (Android 실기기 값)

```jsonc
// deviceFound
{ "deviceId": "C7:AE:E4:BF:B3:A7", "name": "HB-250526-46", "rssi": -65 }

// connectionStateChange
{ "deviceId": "C7:AE:E4:BF:B3:A7", "state": "connected" }

// protocol — PROTOCOL_1 (활동량·체온·조도, 5분 간격 값 여러 개)
{ "type": "PROTOCOL_1", "header": 1, "isError": false,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T10:41:44.603+09:00",
  "retCd": "0", "retMsg": "success",
  "data": { "skinTemp": [{ "value": 34.39, "time": "20261016104144" }],
            "lux":      [{ "value": 12, "time": "20261016104144" }],
            "mets":     [{ "value": 1, "time": "20261016104144" }] },
  "units": { "skinTemp": "°C", "lux": "lx", "mets": "METs" } }

// protocol — PROTOCOL_2 (서버가 계산한 혈압·스트레스·혈당변이도)
{ "type": "PROTOCOL_2", "header": 2, "isError": false,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T10:43:53.784+09:00",
  "retCd": "0", "retMsg": "success",
  "data": { "systolic": 122, "diastolic": 77, "stress": 10, "bloodSugarVariability": 1 },
  "units": { "systolic": "mmHg", "diastolic": "mmHg", "stress": "%", "bloodSugarVariability": "%" } }

// protocol — PROTOCOL_3_HR_SpO2
{ "type": "PROTOCOL_3_HR_SpO2", "header": 3, "isError": false,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T10:43:50.070+09:00",
  "retCd": "0", "retMsg": "success",
  "data": { "heartRate": 77, "spo2": 94 }, "units": { "heartRate": "bpm", "spo2": "%" } }

// protocol — PROTOCOL_5_SLEEP_END
{ "type": "PROTOCOL_5_SLEEP_END", "header": 5, "isError": false,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T07:02:10.512+09:00",
  "retCd": "0", "retMsg": "success",
  "data": { "sleepQuality": 81 }, "units": { "sleepQuality": "점" } }

// protocol — 오류 (서버 계산 실패: 몸무게 누락. 지금은 setUser 에서 userWeight 를 필수로 받아 나오지 않음)
{ "type": "PROTOCOL_1", "header": 1, "isError": true,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T10:40:22.126+09:00",
  "retCd": "1", "retMsg": "Cannot invoke \"java.lang.Integer.intValue()\" because the return value of \"...Mets.getUserWeight()\" is null" }

// protocol — 오류 (서버 응답 실패)
{ "type": "PROTOCOL_2_ERROR", "header": 2, "isError": true,
  "deviceId": "C7:AE:E4:BF:B3:A7", "receivedAt": "2026-10-16T10:40:29.584+09:00" }
```

- 위 값 중 `sleepQuality`·`lux`·`mets` 는 형식을 보여주기 위한 예시 값이고, 나머지는 실제 측정·서버 응답 값입니다.
- `deviceId`·`receivedAt`·`units` 는 Android 에서 제공합니다.

#### iOS 차이

| 항목 | iOS 동작 |
|---|---|
| `deviceId` | MAC 주소 대신 기기 UUID (같은 휴대폰에서 유지) |
| `connect` 전 검색 | `startScan()`으로 찾은 기기만 연결 가능 |
| `autoConnect` | 지원하지 않음 (무시) |
| `getBondedDevices()` | 페어링 목록이 없어 현재 연결된 밴드만 반환 |
| `PROTOCOL_2_ERROR_PACKET_TRUNCATED` | 발생하지 않음 (Android 전용) |
| SDK 설치 | SDK 소스를 플러그인에 포함 — CocoaPods·SPM 비공개 저장소 불필요 |
- 앱이 백그라운드일 때 발생한 이벤트는 보관했다가, 앱이 다시 열리면 전달합니다.

## 3. `@polihealth/capacitor-galaxy-watch` (Android)

```ts
import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';

await GalaxyWatch.initialize({ server: 'staging', clientId, clientSecret });
await GalaxyWatch.setUser({ userSno: 1234, userAge: 30 });
await GalaxyWatch.requestPermissions();
GalaxyWatch.addListener('dailyResult', (r) => console.log(r.data));
await GalaxyWatch.start();
```

| 함수 | 설명 |
|---|---|
| `initialize({ server, clientId, clientSecret, autoUpload?, forwardSensorData? })` | 서버 선택과 인증 값 등록. 설정은 저장되어 앱 재시작 시 자동 복원 |
| `setUser({ userSno, userAge })` | 사용자 정보 |
| `checkPermissions()` / `requestPermissions()` | 블루투스 + 알림(Android 13+) |
| `start()` / `stop()` / `isRunning()` | 워치 수신 서비스(포그라운드 서비스) 시작·종료 |
| `stopSleepMeasurement()` | 워치의 수면 측정만 종료 (서비스 유지) |

모든 워치 이벤트에는 `receivedAt`(앱이 받은 시각, ISO 8601)과 연결된 적이 있으면 `deviceName`(워치 이름)이 붙습니다.

| 이벤트 | 값 |
|---|---|
| `connected` / `disconnected` | `{ deviceName }` / `{}` |
| `trackingStarted` / `trackingFinished` | `{ sessionId }` |
| `measurementStarted` | `{ sessionId, type: 'ECG' \| 'SLEEP' }` |
| `dailyResult` | `{ sessionId, success, httpCode, body, data?: { systolic, diastolic, stress, bloodSugarVariability }, units? }` |
| `sleepChunkResult` | `{ sessionId, success, httpCode }` |
| `sleepFinished` | `{ sessionId, sleepQuality, serverResponded, units }` |
| `sensorData` | `{ sessionId, sensorType, samples[] }` — `forwardSensorData: true`일 때만 (데이터량 큼) |
| `error` | `{ message }` |

```jsonc
// dailyResult (단위: 혈압 mmHg, 스트레스·혈당변이도 %)
{ "sessionId": "…", "success": true, "httpCode": 200, "body": "{…서버 응답 원문…}",
  "data": { "systolic": 118, "diastolic": 75, "stress": 22, "bloodSugarVariability": 3 },
  "units": { "systolic": "mmHg", "diastolic": "mmHg", "stress": "%", "bloodSugarVariability": "%" },
  "receivedAt": "2026-10-16T11:05:12.301+09:00", "deviceName": "Galaxy Watch6 Classic (2NRE)" }

// sleepFinished
{ "sessionId": "…", "sleepQuality": 78, "serverResponded": true, "units": { "sleepQuality": "점" },
  "receivedAt": "2026-10-16T07:01:44.120+09:00", "deviceName": "Galaxy Watch6 Classic (2NRE)" }
```
- 워치 예시는 형식을 보여주기 위한 값입니다 (워치 실기기 검증 전).

## 4. `@polihealth/capacitor-samsung-health` (Android)

| 함수 | 반환 |
|---|---|
| `checkPermissions()` / `requestPermissions()` | `{ steps, heartRate, oxygenSaturation, skinTemperature }` (각 boolean) |
| `readSteps({ days? })` | `{ records: { date, step }[] }` |
| `readHeartRate({ days? })` | `{ records: { date, bpm, minBpm, maxBpm }[] }` |
| `readBloodOxygen({ days? })` | `{ records: { date, value, minValue, maxValue }[] }` |
| `readSkinTemperature({ days? })` | `{ records: { date, value, minValue, maxValue }[] }` |

- 삼성헬스 데이터는 **조회만** 합니다. 서버 저장은 앱에서 처리합니다.
- 오류 `code`: `NOT_SAMSUNG_DEVICE`, `SHEALTH_NOT_INSTALLED`, `SHEALTH_OUTDATED`, `SHEALTH_DISABLED`, `SHEALTH_NOT_INITIALIZED`, `ACCESS_CONTROL_DENIED`, `UNKNOWN`
- Android 10(API 29) 이상, 삼성 기기 전용.

## 5. 앱 프로젝트에 필요한 설정

| 플랫폼 | 설정 |
|---|---|
| Android | `minSdkVersion` 24 이상 (밴드·갤럭시워치). 삼성헬스 플러그인을 쓰면 29 이상. 권한·서비스 선언은 플러그인 매니페스트에서 자동으로 합쳐짐 |
| iOS | `Info.plist`에 `NSBluetoothAlwaysUsageDescription`, 백그라운드 수신 시 `UIBackgroundModes: bluetooth-central` |

## 6. 1세부 환경 반영 내역

| 항목 | 반영 |
|---|---|
| Capacitor 8.4.2 (+ Cordova 플러그인 혼용) | Capacitor 플러그인으로 제공 |
| Android minSdk 24 · AGP 8.13 · compile/target 36 | 밴드·갤럭시워치 minSdk 24 지원 (삼성헬스만 29) |
| 데이터 포맷 (항목·단위·시각·기기 식별) | 이벤트에 `deviceId`·`receivedAt`·`units` 추가 |
| 화면 꺼짐·백그라운드·앱 종료 지원 범위 | [`GUIDE.md` 7장](GUIDE.md#7-상황별-지원-범위-android) |
| 제공 형태 | npm 패키지 파일(.tgz) |
