# Polihealth Capacitor 플러그인 예외 처리

플러그인이 실패를 알리는 방법과, 앱에서 처리해야 할 상황을 정리했습니다.
기본 사용법은 [`GUIDE.md`](GUIDE.md), 함수·이벤트 형식은 [`API_DESIGN.md`](API_DESIGN.md)를 참고하세요.

---

## 1. 실패를 알리는 두 가지 방법

| 방법 | 언제 | 앱에서 받는 법 |
|---|---|---|
| **함수 reject** | 함수를 호출한 그 자리에서 실패 (권한 없음, 블루투스 꺼짐, 인자 누락 등) | `try/catch` 로 받고 `error.code` 로 구분 |
| **오류 이벤트** | 측정·서버 전송 중에 실패 (밴드 `*_ERROR`, 워치 `error`·`success:false`) | `addListener` 안에서 구분 |

```ts
try {
  await PoliBand.connect({ deviceId });
} catch (e: any) {
  switch (e.code) {
    case 'PERMISSION_DENIED':  return askPermissionAgain();
    case 'BLUETOOTH_DISABLED': return showToast('블루투스를 켜 주세요');
    default:                   return showToast(e.message);
  }
}
```

`error.message` 는 한국어 설명이라 그대로 화면에 보여도 됩니다. 분기는 반드시 `error.code` 로 하세요.

---

## 2. 경찰 밴드

### 2-1. ⚠️ 밴드 동시 연결 주의

**밴드는 한 번에 앱 하나에만 연결됩니다.** 같은 휴대폰에 폴리헬스 본앱(`kr.co.hconnect.healthon.police`) 등
같은 밴드를 쓰는 다른 앱이 있으면 서로 밴드를 가져가려고 합니다.

| 증상 | 원인 |
|---|---|
| 검색해도 밴드가 안 나옴 | 이미 다른 앱에 연결된 밴드는 검색되지 않을 수 있음 |
| 연결은 되는데 `protocol` 이벤트가 안 옴 / 일부만 옴 | 다른 앱이 먼저 데이터를 받아 감 |
| 연결이 자꾸 끊겼다 붙었다 함 | 두 앱이 모두 자동 재연결(`autoConnect`)을 하며 번갈아 가져감 |
| 수면 기록이 우리 앱에 없음 | 밴드 버튼을 누른 시점에 연결돼 있던 다른 앱이 처리 |

**대응**
- 테스트할 때는 다른 앱을 **강제 종료**하세요(설정 → 애플리케이션 → 강제 중지). 화면만 닫으면 연결 유지 서비스가 계속 붙어 있습니다.
- 사용자 안내 문구에 "다른 건강 앱과 같은 밴드를 함께 쓸 수 없습니다"를 넣는 것을 권장합니다.
- 한 사용자가 두 앱을 모두 쓰는 운영 환경이라면 **어느 앱이 밴드를 담당할지** 미리 정해야 합니다(저희와 협의).

### 2-2. 함수 오류 코드

| code | 나오는 함수 | 원인 | 처리 |
|---|---|---|---|
| `INVALID_ARGUMENT` | 전체 | 필수 값 누락(`server`, `userSno`, `userWeight`, `deviceId` 등), 0 이하 사용자 값, 잘못된 `server` 값 또는 `deviceId` 형식 오류 | 코드 수정 |
| `USER_NOT_SET` | `connect` | `setUser({ userSno, userAge, userWeight })` 를 호출하지 않음 | `connect()` 전에 `setUser` 호출 |
| `INIT_FAILED` | `initialize`, 검색·연결 | SDK 또는 블루투스 초기화 실패 | 앱 재시작 후 재시도, 계속되면 로그 전달 |
| `PERMISSION_DENIED` | `startScan`, `connect`, `getBondedDevices` | 블루투스 권한 없음 | `requestPermissions()` 후 재시도. `denied` 면 설정 화면 안내 |
| `BLUETOOTH_DISABLED` (Android) | 〃 | 블루투스 꺼짐 | 켜 달라고 안내 |
| `BLUETOOTH_UNAVAILABLE` (Android) | 〃 | 블루투스 없는 기기 | 지원 불가 안내 |
| `DEVICE_NOT_FOUND` (iOS) | `connect` | 검색으로 찾은 적 없는 `deviceId` | `startScan()` 으로 다시 검색 후 연결 |

> `connect()` 가 resolve 되었다고 연결이 끝난 것은 아닙니다. **연결 요청이 접수된 것**이고,
> 실제 연결은 `connectionStateChange` 의 `state: 'connected'` 로 확인하세요.

### 2-3. 연결 끊김

```ts
PoliBand.addListener('connectionStateChange', ({ deviceId, state }) => {
  if (state === 'disconnected') markDisconnected(deviceId); // 화면 표시만 바꾸고, 재연결은 플러그인에 맡김
});
```

- Android 는 `autoConnect`(기본 true)이면 SDK 가 다시 연결합니다. 밴드가 다시 보이는 즉시 붙고(실측 0.06~0.2초, 길어도 수 초), `disconnect()` 전까지 계속 기다립니다. 앱에서 `connect()` 를 반복 호출하지 마세요.
- 밴드는 측정 직후 약 34초 간격으로 연결을 잠깐 놓습니다(밴드 동작). 그때마다 `disconnected` → `connected` 가 짧게 오가므로, 화면에 끊김을 바로 띄우기보다 몇 초 지켜본 뒤 표시하는 것을 권장합니다.
- 끊긴 동안 진행 중이던 일상 회차(P1·P2)는 사라집니다. 다음 주기에 다시 옵니다.
- 수면 종료 후 약 40초 뒤 밴드가 스스로 연결을 끊는 것은 정상입니다.
- iOS 는 자동 재연결이 없으므로 `disconnected` 를 받으면 앱에서 `connect()` 를 다시 호출하세요.
- 사용자가 연결을 해제할 때는 `disconnect()` 를 호출해야 연결 유지 알림도 꺼집니다.

### 2-4. `protocol` 오류 이벤트

이벤트의 `isError` 가 `true` 이면 실패입니다. `retCd`·`retMsg` 는 서버 응답이며, 밴드 쪽 문제면 비어 있을 수 있습니다.

> **type 이름만 보고 판단하지 마세요.** 서버가 오류(HTTP 5xx 등)를 내도 SDK가 `PROTOCOL_1` 처럼 정상 이름으로 보내고
> `retCd` 만 `"500"` 으로 바꾸는 경우가 있습니다. 플러그인은 이때도 `isError: true` 로 표시하므로 **항상 `isError` 로 분기**하세요.
> 서버 성공 코드는 `retCd: "0"` 입니다.

```ts
PoliBand.addListener('protocol', (e) => {
  if (e.isError) return handleBandError(e);
  // 정상 처리 ...
});
```

| type | 의미 | 처리 |
|---|---|---|
| `PROTOCOL_1_ERROR` / `PROTOCOL_2_ERROR` / `PROTOCOL_3_HR_SpO2_ERROR` | 일상 측정 회차의 서버 전송·계산 실패 | 그 회차는 버림. 다음 주기(1시간)에 다시 옴 |
| `PROTOCOL_1` + `isError` (`retCd: "1"`, `retMsg` 에 `getUserWeight() is null`) | **몸무게 누락.** 이전 버전 플러그인처럼 `userWeight` 없이 전송됨 | 플러그인을 최신으로 올리고 `setUser({ userSno, userAge, userWeight })` 로 몸무게(kg)를 넣기. P2·P3 는 정상 저장됨 |
| `PROTOCOL_2_ERROR_LACK_OF_DATA` | **통신 오류가 아니라 데이터 부족**(착용 불량·측정 중 움직임) | 착용 상태 안내 |
| `PROTOCOL_2_ERROR_PACKET_TRUNCATED` (Android) | 패킷이 잘려 그 회차를 쓸 수 없음 | 연결을 끊었다 다시 연결 |
| `PROTOCOL_4_SLEEP_START_ERROR` | 수면 시작을 서버에 등록하지 못함 | `retCd`·`retMsg` 확인. 대부분 `server`·인증값·`userSno` 문제 |
| `PROTOCOL_5_SLEEP_END_ERROR` | 수면 종료를 서버에 알리지 못함 | 수면점수 없음. 사용자에게 실패 안내 |
| `PROTOCOL_6_ERROR` ~ `PROTOCOL_9_ERROR` | 수면 중 묶음 업로드 실패 | 한두 번은 무시해도 됨. 계속되면 네트워크 확인 |

### 2-5. 값이 `null` 인 경우

성공 이벤트여도 일부 값은 `null` 일 수 있습니다. 화면에는 "측정값 없음"으로 표시하고, 0 으로 바꾸지 마세요.

| 값 | `null` 인 이유 |
|---|---|
| `PROTOCOL_2` 의 `systolic`·`diastolic`·`stress`·`bloodSugarVariability` | 서버가 그 항목을 계산하지 못함 |
| `PROTOCOL_5_SLEEP_END` 의 `sleepQuality` | 서버가 수면점수를 계산하지 못함(측정 시간이 짧은 경우 등) |
| `PROTOCOL_4_SLEEP_START` 의 `sessionId` | 서버 세션 발급 실패 |

### 2-6. 수면 종료가 `server` 로 끝난 경우

`stopSleep()` 결과가 `stoppedBy: 'server'` 이면 밴드가 연결되어 있지 않았거나 응답하지 않아 서버 세션만 닫은 것입니다.
이때는 `PROTOCOL_5_SLEEP_END` 가 오지 않아 **수면점수가 없습니다.** 밴드 연결 상태를 확인하고, 사용자에게 점수가 없음을 안내하세요.

---

## 3. 갤럭시워치 (Android)

### 함수 오류 코드

| code | 나오는 함수 | 원인 | 처리 |
|---|---|---|---|
| `INVALID_ARGUMENT` | `initialize`, `setUser` | 필수 값 누락 | 코드 수정 |
| `INIT_FAILED` | `initialize` | SDK 초기화 실패 | 재시도, 계속되면 로그 전달 |
| `NOT_INITIALIZED` | `start` | `initialize()` 전에 `start()` 호출 | 순서 수정 |
| `UNSUPPORTED_OS` | `start` | Android 8.0 미만 휴대폰 (갤럭시워치 미지원) | 지원 불가 안내 |
| `PERMISSION_DENIED` | `start` | 블루투스 권한 없음 | `requestPermissions()` 후 재시도 |
| `START_FAILED` | `start` | 수신 서비스 시작 실패 | 앱 화면이 켜진 상태에서 다시 호출. 계속되면 `message` 전달 |

### 이벤트로 오는 실패

| 이벤트 | 실패 표시 | 처리 |
|---|---|---|
| `error` | `message` | SDK 내부 오류. 로그로 남기고 필요하면 사용자에게 안내 |
| `dailyResult` / `sleepChunkResult` | `success: false`, `httpCode`, `body`(서버 응답 원문) | 그 회차는 버림. `httpCode` 가 401·403 이면 인증값 확인 |
| `sleepFinished` | `serverResponded: false` | 서버가 응답하지 않음 → 수면점수 없음 |
| `sleepFinished` | `serverResponded: true` 인데 `sleepQuality: null` | 서버가 점수를 내지 못함 |
| `disconnected` | — | 워치와 연결 끊김. 서비스가 자동으로 다시 찾으므로 표시만 바꾸면 됨 |

- 워치에 폴리헬스 워치 앱이 없으면 `connected` 가 오지 않습니다. 일정 시간 안에 `connected` 가 없으면 워치 앱 설치를 안내하세요.

---

## 4. 삼성헬스 (Android)

모든 조회 함수는 실패하면 아래 `code` 로 reject 됩니다.

| code | 원인 | 처리 |
|---|---|---|
| `NOT_SAMSUNG_DEVICE` | 삼성 기기가 아님 | 지원 불가 안내 |
| `SHEALTH_NOT_INSTALLED` | 삼성헬스 미설치 | 스토어 설치 안내 |
| `SHEALTH_OUTDATED` | 삼성헬스 구버전 | 업데이트 안내 |
| `SHEALTH_DISABLED` | 삼성헬스 비활성화 | 설정에서 사용 설정 안내 |
| `SHEALTH_NOT_INITIALIZED` | 삼성헬스 초기 설정이 끝나지 않음 | 삼성헬스를 한 번 실행해 설정을 마치도록 안내 |
| `ACCESS_CONTROL_DENIED` | 개발자 모드 꺼짐(개발 중) 또는 파트너 승인 없음(출시 후) | [`GUIDE.md` 4장](GUIDE.md#4-삼성헬스-android) 참고 |
| `NO_ACTIVITY` | `requestPermissions()` 를 화면 없이 호출 | 화면이 켜진 상태에서 호출 |
| `UNKNOWN` | 그 외 | `message` 를 로그로 남겨 전달 |

- 조회 전에 `checkPermissions()` 로 권한을 확인하고, 없으면 `requestPermissions()` 를 먼저 호출하세요.

---

## 5. 공통 권장 사항

- **이벤트 구독은 `connect()`·`start()` 전에** 하세요. 측정 결과 이벤트는 앱이 백그라운드일 때도 보관했다가 전달하지만, 구독 전 상태 변경 이벤트는 놓칠 수 있습니다.
- **결과 저장은 앱 책임입니다.** 플러그인은 원시 데이터만 서버로 올리고, 계산 결과는 이벤트로만 줍니다. 이벤트 처리 중 앱 서버 저장이 실패하면 앱에서 재시도하세요.
- 문의할 때는 `type`(또는 `code`), `retCd`, `retMsg`, 발생 시각, 휴대폰 기종·OS 버전을 함께 보내 주시면 빠르게 확인할 수 있습니다.
