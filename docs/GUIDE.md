# Polihealth Capacitor 플러그인 연동 가이드

플러그인을 앱에 붙여 실제로 측정 데이터를 받기까지 알아야 할 내용입니다.
함수·이벤트 목록은 [`API_DESIGN.md`](API_DESIGN.md), 오류 코드와 예외 처리는 [`ERROR_HANDLING.md`](ERROR_HANDLING.md)를 참고하세요.

> 이 플러그인은 여러분의 Ionic 앱에 설치해서 경찰밴드·갤럭시워치·삼성헬스 연동 기능을 넣는 용도입니다.
> 예제 앱으로 동작을 확인하려면 먼저 필요한 앱과 설정이 있습니다. 아래 0장을 확인해 주세요.

---

## 0. 예제 실행(테스트)을 위한 사전 준비

예제 앱(`band/example-app`, `galaxy-watch/example-app`, `samsung-health/example-app`, `integration-app`)이나
플러그인을 붙인 여러분의 앱으로 실제 기기에서 동작을 확인하려면 아래 앱과 설정이 먼저 필요합니다.

> **갤럭시워치 예제를 실행하려면 워치에 폴리헬스 워치 앱이 꼭 설치되어 있어야 합니다.**
> 워치의 센서 측정은 이 앱이 하고, 플러그인은 휴대폰에서 그 결과를 받습니다. 앱이 없으면 워치 연결·측정 이벤트가 오지 않습니다.

| 대상 | 준비할 앱·설정 |
|---|---|
| 경찰밴드 | 밴드 기기 (이름이 `HB-` 로 시작). 같은 휴대폰에 폴리헬스 앱 등 같은 밴드를 쓰는 앱이 있다면 테스트 중에는 **종료** |
| 갤럭시워치 | 갤럭시워치4 이후 모델 + 워치에 **폴리헬스 워치 앱 (필수)** 설치 + 워치 **헬스 플랫폼 개발자 모드** 켜기 (아래 방법) |
| 삼성헬스 | 삼성 휴대폰 + 삼성헬스 앱 + 삼성헬스 **개발자 모드** 켜기 (4장 참고) |
| 서버·계정 | `initialize()` 의 서버 선택, 메일로 받은 `clientId`·`clientSecret`, 테스트용 `userSno`·나이 — 아래 [초기화에 넣는 값](#초기화에-넣는-값) 참고 |

> 폴리헬스 워치 앱은 워치에서 센서 측정을 하는 앱이라, 테스트뿐 아니라 실제 사용자 워치에도 필요합니다. 실제 사용자 배포 방식은 별도로 협의합니다.

### 폴리헬스 워치 앱 설치

Google Play **내부 테스트**로 설치합니다. 테스터 등록과 설치 방법은 별도로 드리는 설치 가이드를 참고해 주세요.
테스터로 등록한 구글 계정과 워치에 로그인된 구글 계정이 같아야 합니다.

### 헬스 플랫폼 개발자 모드 켜기

워치 앱이 센서로 측정하려면 워치의 **헬스 플랫폼 개발자 모드(Dev mode)** 가 켜져 있어야 합니다.
삼성 Sensor SDK 파트너 승인 전(개발·테스트 단계)에는 필수입니다. 워치 앱을 설치하기 전에 켜 두세요.

1. 워치 앱 목록에서 **설정** → **애플리케이션** → **헬스 플랫폼**
2. 헬스 플랫폼 화면 맨 위의 **'헬스 플랫폼' 글자를 10~20회 연속으로 누르기**
3. 제목 아래에 **[Dev mode]** 가 표시되면 완료 (워치를 초기화했거나 헬스 플랫폼이 업데이트되면 다시 확인)

---

## 1. 설치

```bash
npm install ./polihealth-capacitor-band-0.0.1.tgz          # 필요한 것만
npm install ./polihealth-capacitor-galaxy-watch-0.0.1.tgz
npm install ./polihealth-capacitor-samsung-health-0.0.1.tgz
npx cap sync
```

| 플랫폼 | 앱 프로젝트 설정 |
|---|---|
| Android | 밴드·갤럭시워치 플러그인은 `minSdkVersion` **24 이상**이면 그대로 사용 가능. 권한·서비스 선언은 자동으로 합쳐짐 |
| iOS | `Info.plist` 에 `NSBluetoothAlwaysUsageDescription`(사용 목적 문구), 백그라운드에서도 받으려면 `UIBackgroundModes` 에 `bluetooth-central` |

SDK는 플러그인 안에 들어 있어 GitHub 계정·토큰·비공개 저장소가 필요 없습니다.

> **삼성헬스 데이터(걸음수·심박수 등)를 가져와야 한다면** 앱의 `minSdkVersion` 을 **29 이상으로 올려야** 합니다.
> 삼성헬스 플러그인이 쓰는 삼성 Health Data SDK 가 Android 10(API 29) 이상만 지원하기 때문입니다.
> 24 그대로 두고 삼성헬스 플러그인을 설치하면 빌드(매니페스트 병합)가 실패합니다.
> 밴드·갤럭시워치만 쓴다면 24 그대로 두면 됩니다.

### 초기화에 넣는 값

| 값 | 내용 | 어디서 받나 |
|---|---|---|
| `server` | `'production'`(운영) · `'staging'`(스테이지) 중 하나 | 직접 선택. 서버 주소는 플러그인이 정합니다 (아래 표) |
| `clientId` · `clientSecret` | 서버별 인증 값 | **메일로 전달**드립니다 |
| `userSno` | Polihealth 서버의 사용자 일련번호 | 사용자 등록 API(`POST /poli/users`)로 발급받은 값을 **로그인 정보**로 갖고 있다가 `setUser` 에 넣습니다 |
| `userAge` | 사용자 만 나이 | **로그인 정보**. 혈압 계산(P2)에 쓰입니다 |
| `userWeight` | 몸무게(kg, 정수) — **필수** | 앱에서 사용자에게 입력받아 넣습니다. 활동량 칼로리 계산(P1)에 쓰입니다 |

| `server` | 서버 주소 (밴드·갤럭시워치 공통) |
|---|---|
| `production` (운영) | `https://polihealth-api.hconnect.co.kr/` |
| `staging` (스테이지) | `https://polihealth-api-stg.hconnect.co.kr/` |

> 서버 주소를 직접 지정해야 하는 특수한 경우에만 `baseUrl` 을 함께 넘기면 `server` 대신 그 주소를 씁니다.

---

## 2. 경찰 밴드 (오송밴드)

> ⚠️ **밴드는 한 번에 앱 하나에만 연결됩니다.**
> 같은 휴대폰에 폴리헬스 본앱 등 같은 밴드를 쓰는 앱이 있으면 서로 밴드를 가져가 검색·연결·데이터 수신이 불안정해집니다.
> 테스트할 때는 다른 앱을 **강제 종료**하세요(화면만 닫으면 연결 유지 서비스가 계속 붙어 있음).
> 자세한 증상과 대응은 [`ERROR_HANDLING.md` 2-1](ERROR_HANDLING.md#2-1-️-밴드-동시-연결-주의)을 참고하세요.

### 기본 흐름

```ts
import { PoliBand } from '@polihealth/capacitor-band';

// 1) 앱 시작 시
await PoliBand.initialize({ server: 'staging', clientId, clientSecret }); // 메일로 받은 인증 값
await PoliBand.setUser({ userSno, userAge, userWeight });                // 로그인 정보 + 몸무게(kg)

// 2) 이벤트 구독 (connect 전에)
PoliBand.addListener('protocol', (e) => handleBandEvent(e));
PoliBand.addListener('connectionStateChange', (e) => console.log(e.state));
PoliBand.addListener('deviceFound', (d) => showDevice(d));

// 3) 권한 → 검색 → 연결
const { bluetooth } = await PoliBand.requestPermissions();
if (bluetooth !== 'granted') return;
await PoliBand.startScan({ namePrefix: 'HB-' }); // 경찰 밴드만, 10초 후 자동 종료
await PoliBand.connect({ deviceId });       // Android: 연결 유지 알림이 함께 켜짐
```

> **`setUser` 에 몸무게(`userWeight`, kg 정수)를 반드시 넣으세요.**
> 서버는 앱이 보낸 몸무게로 일상 측정 P1(활동량·체온·조도)의 활동량(METs) 칼로리를 계산합니다.
> 몸무게가 없으면 `setUser` 가 `INVALID_ARGUMENT` 로 거부되고, `setUser` 없이 `connect()` 하면
> `USER_NOT_SET` 으로 거부됩니다 — 측정이 끝난 뒤 서버 500 으로 알게 되는 것을 막기 위해서입니다.
> 회원 몸무게가 바뀌면 `setUser` 를 다시 호출하세요.

> **처음 연결할 때 밴드 등록(페어링) 비밀번호를 입력해야 합니다.**
> `connect()` 후 밴드가 아직 휴대폰에 등록되지 않았다면, 휴대폰에 Android 블루투스 등록 창이 뜹니다.
> 이때 **밴드 화면에 표시되는 비밀번호**를 입력해야 등록이 끝납니다(창에 보이는 예시 숫자가 아님).
> 이 창은 Android 시스템이 띄우므로 앱에서 따로 만들 필요는 없지만, 사용자에게 "밴드 화면의 비밀번호를 입력하세요" 같은 안내를 해 주세요.
> 한 번 등록된 밴드는 다음 연결부터 창이 뜨지 않습니다.

### 측정은 밴드에서 시작합니다

앱에는 측정 **시작** 명령이 없습니다. 일상·수면 측정은 모두 **밴드 버튼**으로 시작합니다(갤럭시워치도 워치에서 시작).
밴드를 착용하고 연결해 두면, 측정이 끝날 때마다 결과가 이벤트로 옵니다.
앱이 밴드에 보낼 수 있는 명령은 수면 종료 하나뿐입니다.

| 함수 | 밴드 명령 | 용도 |
|---|---|---|
| `stopSleep({ deviceId })` | `POLICE_STOP` | 수면 측정 종료 |

측정 중 데이터가 부족해(`PROTOCOL_2_ERROR_LACK_OF_DATA`) 결과가 나오지 않으면, 사용자에게 밴드에서 다시 측정하도록 안내해 주세요.

수면 측정은 밴드에서 시작하면 `PROTOCOL_4_SLEEP_START` 이벤트가 옵니다.

### 측정 시작·종료 알아내기

| 구분 | 시작 | 종료 |
|---|---|---|
| 일상 | `PROTOCOL_2_START` | 별도 종료 이벤트 없음. `PROTOCOL_2`(혈압 결과)가 오면 측정이 끝난 것. 실패하면 `PROTOCOL_2_ERROR*` |
| 수면 | `PROTOCOL_4_SLEEP_START` (`sessionId` 포함) | `PROTOCOL_5_SLEEP_END` (수면점수). 실패하면 `PROTOCOL_5_SLEEP_END_ERROR` |

모두 `protocol` 이벤트로 옵니다. 예제 앱은 이 이벤트들을 로그에 "▶ 일상 측정 시작", "■ 수면 측정 종료"처럼 표시합니다.

### 측정 주기와 이벤트 순서

| 구분 | 주기 | 이벤트 순서 |
|---|---|---|
| 일상 | 착용·연결 상태에서 **1시간마다** | `PROTOCOL_1`(피부온도·조도·활동량) → `PROTOCOL_2_START` → `PROTOCOL_2`(혈압·스트레스·혈당변이도) → `PROTOCOL_3_HR_SpO2`(심박·SpO₂) |
| 수면 | 시작 ~ 종료 사이 **약 6분 루틴** 반복 | `PROTOCOL_4_SLEEP_START` → `PROTOCOL_6`(측정 중 **1초마다**) · `PROTOCOL_7`·`PROTOCOL_8`·`PROTOCOL_9_HR_SpO2`(6분마다) → `PROTOCOL_5_SLEEP_END`(수면점수) |

- **일상 결과는 P1·P2·P3를 모아서 함께 처리**하세요. 한 회차의 세 결과가 모두 와야 완전한 데이터입니다.
- `PROTOCOL_2`와 `PROTOCOL_3_HR_SpO2`는 서버에 동시에 올라가므로 **결과 이벤트 순서가 바뀔 수 있습니다**(P3가 먼저 올 수 있음).
- `PROTOCOL_2`의 값은 서버가 ECG·PPG 원시 데이터로 계산한 결과입니다.
- 수면점수(`sleepQuality`)는 종료 시 서버가 계산합니다. 서버가 점수를 내지 못하면 `null`입니다.
- `PROTOCOL_6`은 밴드가 가속도 패킷을 보낼 때마다(측정 중 초당 1건) 옵니다. 진행 표시용이며 매번 처리할 필요는 없습니다. 서버 업로드는 SDK가 묶음 단위로 합니다.
- 수면 시작·종료는 **밴드 버튼**으로 합니다. 이미 수면 중일 때 버튼을 누르면 종료(`PROTOCOL_5_SLEEP_END`)로 처리됩니다.
- 수면이 끝나면 밴드가 잠시 뒤 스스로 연결을 끊을 수 있습니다(실측 약 40초 후). `autoConnect`(기본 true, Android)로 다시 연결됩니다.
- `_ERROR` 이벤트의 `retCd`·`retMsg`는 서버 응답입니다. 서버 주소·인증값이 맞지 않으면 시작·종료가 `_ERROR`로 옵니다.

### 수면 종료

```ts
const { stoppedBy } = await PoliBand.stopSleep({ deviceId });
// 'band'  : 밴드가 응답해 정상 종료. 수면점수는 PROTOCOL_5_SLEEP_END 이벤트로 옵니다
// 'server': 측정 중이 아니었거나 밴드가 3초 안에 응답하지 않아 서버 세션만 닫음
```

### 연결 유지 (Android)

Android는 앱이 절전 대상이 되면 약 30초마다 밴드 연결이 끊깁니다. 일상 P1·P2는 마지막 패킷까지 모아야 서버로 가기 때문에,
중간에 끊기면 그 회차 데이터가 사라집니다. 그래서 `connect()`가 **연결 유지 알림(포그라운드 서비스)**을 함께 켭니다.

- 알림 문구는 `connect({ notificationTitle, notificationText })`로 바꿀 수 있습니다.
- `disconnect()`/`disconnectAll()` 하면 꺼집니다.
- `keepAlive: false`로 끌 수 있지만 권장하지 않습니다.
- Android 13 이상은 알림 권한이 없으면 알림이 보이지 않습니다(연결 유지 자체는 동작). `requestPermissions()`가 알림 권한도 함께 요청합니다.

### 서버로 가는 데이터

원시 데이터 업로드는 플러그인(SDK)이 `initialize()`에서 고른 서버로 자동으로 합니다. 앱이 직접 올릴 필요가 없습니다.
계산 결과(혈압·스트레스·혈당변이도·수면점수 등)는 `protocol` 이벤트로만 오므로, **결과를 저장하려면 앱에서 처리**해야 합니다.

---

## 3. 갤럭시워치 (Android)

### 워치 연동 조건

- 워치에 **폴리헬스 워치 앱** 설치, **헬스 플랫폼 개발자 모드** 켜기 → [0장](#0-예제-실행테스트을-위한-사전-준비) 참고
- 워치: **갤럭시워치4 이후 모델**(Wear OS 3 이상)
- 휴대폰: **Android 8.0 이상**. 그 아래에서 `start()` 를 부르면 `UNSUPPORTED_OS` 로 실패합니다.
- 휴대폰과 워치의 블루투스가 켜져 있어야 합니다. 플러그인이 워치를 찾아 자동으로 연결합니다.

### 기본 흐름

```ts
import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';

await GalaxyWatch.initialize({ server: 'staging', clientId, clientSecret }); // 설정은 저장되어 재시작 시 자동 복원
await GalaxyWatch.setUser({ userSno, userAge });
GalaxyWatch.addListener('dailyResult', (r) => save(r.data));       // 혈압·스트레스·혈당변이도
GalaxyWatch.addListener('sleepFinished', (r) => save(r.sleepQuality));
await GalaxyWatch.requestPermissions();
await GalaxyWatch.start();   // 수신 서비스 시작 (알림 표시)
```

| 측정 | 센서 | 주기 | 결과 이벤트 |
|---|---|---|---|
| 일상 | ECG 500Hz + PPG 25Hz, 약 60초 | 기본 1시간마다 | `dailyResult` |
| 수면 | 가속도·PPG 25Hz, 1분 | 5분마다(1분 측정 + 4분 대기), 최대 8시간 | `sleepChunkResult`(청크마다), `sleepFinished`(종료) |

- 측정은 워치 앱에서 시작합니다. 앱은 `stopSleepMeasurement()`로 수면 측정만 끝낼 수 있습니다.
- 시작은 `measurementStarted`(`type`: `ECG`=일상, `SLEEP`=수면), 끝은 일상 `dailyResult`, 수면 `sleepFinished`로 알 수 있습니다.
- `sleepFinished`의 `serverResponded`가 `true`인데 `sleepQuality`가 `null`이면 서버가 점수를 내지 못한 것입니다.
- 수신 서비스는 앱 화면을 닫아도 계속 동작합니다. 화면이 없던 동안 온 이벤트는 보관했다가 앱이 다시 열리면 전달합니다.

---

## 4. 삼성헬스 (Android)

- **삼성 기기 + 삼성헬스 앱**이 있어야 합니다.
- 개발·테스트 중에는 삼성헬스 **개발자 모드**를 켜야 합니다.
  (삼성헬스 → 설정 → 삼성 헬스 정보 → 버전을 10번 누름 → Developer mode ON)
- 출시하려면 **삼성 파트너십(Data SDK) 승인**이 필요합니다. 승인은 패키지명·서명키 기준입니다.
- 플러그인은 **조회만** 합니다. 서버 저장은 앱에서 처리합니다.
- 현재 조회 항목은 걸음수·심박수·산소포화도·피부온도 4종입니다. 삼성헬스 Data SDK는 수면·운동·혈압·혈당 등 25종을 제공하므로, 필요하면 항목을 추가할 수 있습니다.

갤럭시워치 센서 측정도 출시 시 **삼성 파트너십(Sensor SDK) 승인**이 필요합니다(워치 앱 기준).

---

## 5. 자주 막히는 지점

오류 코드별 처리 방법은 [`ERROR_HANDLING.md`](ERROR_HANDLING.md)에 정리되어 있습니다.

| 증상 | 원인 / 해결 |
|---|---|
| 검색 결과가 0개 | 블루투스 권한 미허용 또는 블루투스 꺼짐. `requestPermissions()` 후 `granted`인지 확인 |
| 주변 기기가 너무 많이 잡힘 | `startScan({ namePrefix: 'HB-' })`로 경찰 밴드만 받으세요(밴드 이름 예: `HB-250526-46`). 다른 기기에 연결하면 페어링 요청 창이 뜰 수 있습니다 |
| 연결은 되는데 이벤트가 안 옴 | 측정은 밴드에서 시작합니다. 밴드 착용 상태와 측정 주기(일상 1시간)를 확인하세요 |
| 검색·연결이 불안정하거나 이벤트가 일부만 옴 | 같은 휴대폰의 다른 앱(본앱 등)이 같은 밴드에 붙어 있음. 그 앱을 **강제 종료**하세요 |
| 일상 데이터가 자주 빠짐 (Android) | 연결 유지(`keepAlive`)를 껐거나, 배터리 최적화로 앱이 제한됨 |
| `PROTOCOL_2_ERROR_LACK_OF_DATA` | 통신 오류가 아니라 **데이터 부족**. 착용 상태·측정 시간을 확인 |
| `PROTOCOL_2_ERROR_PACKET_TRUNCATED` (Android) | 패킷이 잘려 그 회차 데이터를 쓸 수 없음. 연결을 끊었다 다시 연결 |
| 수면점수가 `null` | 서버가 점수를 계산하지 못한 경우. 측정 시간이 충분했는지 확인 |
| 삼성헬스 오류 `SHEALTH_*` / `NOT_SAMSUNG_DEVICE` | 삼성헬스 미설치·구버전·비활성, 또는 삼성 기기가 아님 |
| iOS에서 갤럭시워치·삼성헬스 | 지원하지 않습니다(Android 전용) |

---

## 6. SDK 업데이트

플러그인에 들어 있는 SDK를 새 버전으로 바꿀 때는 저희가 플러그인 버전을 올려 새 `.tgz`를 전달합니다.
앱에서는 새 파일로 `npm install` 후 `npx cap sync` 하면 됩니다.

---

## 7. 상황별 지원 범위 (Android)

| 상황 | 경찰밴드 | 갤럭시워치 |
|---|---|---|
| 화면 꺼짐 · 다른 앱 사용 (백그라운드) | 연결 유지 알림이 켜진 채로 **연결·측정·서버 전송 계속**. 이벤트도 앱으로 전달됩니다 | 수신 서비스(알림)가 켜진 채로 **측정·서버 전송 계속**. 앱 화면이 없으면 이벤트를 보관(최대 200개)했다가 전달합니다 |
| 측정 직후 연결이 잠깐 끊김 (밴드 동작) | SDK 가 **자동으로 다시 연결** (실측 0.06~0.2초) | 해당 없음 (워치 SDK 가 자체 재연결) |
| 밴드·워치가 범위를 벗어남 | 돌아오면 자동으로 다시 연결 | 서비스가 다시 찾아 연결 |
| 앱 종료 (최근 앱에서 지움) | 연결 유지 서비스가 남아 연결·서버 전송이 이어질 수 있으나 **보장되지 않습니다**. 앱이 꺼진 동안 이벤트는 받을 수 없습니다. 다시 열면 `connect()` 를 다시 호출하세요 (이전 연결을 정리하고 새로 연결) | 수신 서비스는 앱을 지워도 계속 동작하도록 되어 있습니다. 앱이 꺼진 동안 이벤트는 보관했다가 다시 열면 전달합니다. 단 OS 가 서비스를 종료하면 멈춥니다 |
| 휴대폰 재부팅 | 자동으로 연결하지 않습니다. 앱을 열고 `connect()` | 자동으로 시작하지 않습니다. 앱을 열고 `start()` (서버 설정은 저장돼 있음) |
| 블루투스 끔 | 연결이 끊깁니다. 다시 켠 뒤 `connect()` 를 다시 호출하세요 | 연결이 끊깁니다. 다시 켠 뒤 `stop()` → `start()` 를 권장합니다 |
| 절전(배터리 최적화) | 연결 유지 알림이 있어 대부분 유지됩니다. 기기 설정에서 앱 배터리 사용을 **제한 없음**으로 두는 것을 권장합니다 | 같음 |

- 실기기(Galaxy Z Fold6)로 확인한 항목: 밴드 연결 유지 알림 동작, 측정 직후 자동 재연결. 나머지는 코드 동작 기준이며 기기·제조사 절전 정책에 따라 다를 수 있습니다.
- 앱이 꺼진 동안의 측정 **원시 데이터 서버 전송**은 SDK 가 하지만, 계산 결과(혈압 등)를 앱 서버에 저장하는 일은 앱이 다시 열려야 가능합니다. 결과는 Polihealth 서버 조회 API(API 정의서의 사용자 기간별·일자별 조회)로도 받을 수 있습니다.
