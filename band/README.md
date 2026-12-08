# @polihealth/capacitor-band

경찰 밴드(오송밴드) BLE 연동

## Install

To use npm

```bash
npm install @polihealth/capacitor-band
````

To use yarn

```bash
yarn add @polihealth/capacitor-band
```

Sync native files

```bash
npx cap sync
```

## API

<docgen-index>

* [`initialize(...)`](#initialize)
* [`setUser(...)`](#setuser)
* [`checkPermissions()`](#checkpermissions)
* [`requestPermissions()`](#requestpermissions)
* [`startScan(...)`](#startscan)
* [`stopScan()`](#stopscan)
* [`connect(...)`](#connect)
* [`disconnect(...)`](#disconnect)
* [`disconnectAll()`](#disconnectall)
* [`getBondedDevices()`](#getbondeddevices)
* [`stopSleep(...)`](#stopsleep)
* [`addListener('deviceFound', ...)`](#addlistenerdevicefound-)
* [`addListener('connectionStateChange', ...)`](#addlistenerconnectionstatechange-)
* [`addListener('protocol', ...)`](#addlistenerprotocol-)
* [`removeAllListeners()`](#removealllisteners)
* [Interfaces](#interfaces)
* [Type Aliases](#type-aliases)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

### initialize(...)

```typescript
initialize(options: InitializeOptions) => Promise<void>
```

서버 정보 등록. 앱 시작 시 1회 호출

| Param         | Type                                                            |
| ------------- | --------------------------------------------------------------- |
| **`options`** | <code><a href="#initializeoptions">InitializeOptions</a></code> |

--------------------


### setUser(...)

```typescript
setUser(options: SetUserOptions) => Promise<void>
```

측정 데이터와 함께 보낼 사용자 정보

| Param         | Type                                                      |
| ------------- | --------------------------------------------------------- |
| **`options`** | <code><a href="#setuseroptions">SetUserOptions</a></code> |

--------------------


### checkPermissions()

```typescript
checkPermissions() => Promise<BandPermissionStatus>
```

**Returns:** <code>Promise&lt;<a href="#bandpermissionstatus">BandPermissionStatus</a>&gt;</code>

--------------------


### requestPermissions()

```typescript
requestPermissions() => Promise<BandPermissionStatus>
```

**Returns:** <code>Promise&lt;<a href="#bandpermissionstatus">BandPermissionStatus</a>&gt;</code>

--------------------


### startScan(...)

```typescript
startScan(options?: StartScanOptions | undefined) => Promise<void>
```

기기 검색. 결과는 'deviceFound' 이벤트로 전달

| Param         | Type                                                          |
| ------------- | ------------------------------------------------------------- |
| **`options`** | <code><a href="#startscanoptions">StartScanOptions</a></code> |

--------------------


### stopScan()

```typescript
stopScan() => Promise<void>
```

--------------------


### connect(...)

```typescript
connect(options: ConnectOptions) => Promise<ConnectResult>
```

연결. 이후 측정 데이터는 'protocol' 이벤트로 전달

| Param         | Type                                                      |
| ------------- | --------------------------------------------------------- |
| **`options`** | <code><a href="#connectoptions">ConnectOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#connectresult">ConnectResult</a>&gt;</code>

--------------------


### disconnect(...)

```typescript
disconnect(options: DeviceOptions) => Promise<void>
```

| Param         | Type                                                    |
| ------------- | ------------------------------------------------------- |
| **`options`** | <code><a href="#deviceoptions">DeviceOptions</a></code> |

--------------------


### disconnectAll()

```typescript
disconnectAll() => Promise<void>
```

--------------------


### getBondedDevices()

```typescript
getBondedDevices() => Promise<{ devices: BandDevice[]; }>
```

**Returns:** <code>Promise&lt;{ devices: BandDevice[]; }&gt;</code>

--------------------


### stopSleep(...)

```typescript
stopSleep(options: DeviceOptions) => Promise<StopSleepResult>
```

수면 측정 종료. 밴드에 종료 명령(POLICE_STOP)을 보내고, 밴드가 3초 안에 응답하지 않으면 서버 세션만 종료합니다.
수면점수는 'protocol' 이벤트의 PROTOCOL_5_SLEEP_END 로 전달됩니다.

| Param         | Type                                                    |
| ------------- | ------------------------------------------------------- |
| **`options`** | <code><a href="#deviceoptions">DeviceOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#stopsleepresult">StopSleepResult</a>&gt;</code>

--------------------


### addListener('deviceFound', ...)

```typescript
addListener(eventName: 'deviceFound', listener: (device: BandDevice) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                   |
| --------------- | ---------------------------------------------------------------------- |
| **`eventName`** | <code>'deviceFound'</code>                                             |
| **`listener`**  | <code>(device: <a href="#banddevice">BandDevice</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('connectionStateChange', ...)

```typescript
addListener(eventName: 'connectionStateChange', listener: (event: BandConnectionStateEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                              |
| --------------- | ------------------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'connectionStateChange'</code>                                                              |
| **`listener`**  | <code>(event: <a href="#bandconnectionstateevent">BandConnectionStateEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('protocol', ...)

```typescript
addListener(eventName: 'protocol', listener: (event: BandProtocolEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                |
| --------------- | ----------------------------------------------------------------------------------- |
| **`eventName`** | <code>'protocol'</code>                                                             |
| **`listener`**  | <code>(event: <a href="#bandprotocolevent">BandProtocolEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### removeAllListeners()

```typescript
removeAllListeners() => Promise<void>
```

--------------------


### Interfaces


#### InitializeOptions

| Prop               | Type                                                          | Description                                        |
| ------------------ | ------------------------------------------------------------- | -------------------------------------------------- |
| **`server`**       | <code><a href="#polihealthserver">PolihealthServer</a></code> | 연결할 Polihealth 서버 (운영·스테이지·개발). 서버 주소는 플러그인이 정합니다. |
| **`baseUrl`**      | <code>string</code>                                           | 서버 주소를 직접 지정할 때만 사용 (server 보다 우선). 보통은 쓰지 않습니다.   |
| **`clientId`**     | <code>string</code>                                           | 인증 값 — 서버별로 메일로 전달드립니다.                            |
| **`clientSecret`** | <code>string</code>                                           |                                                    |


#### SetUserOptions

사용자 정보. connect() 전에 반드시 설정합니다.

| Prop             | Type                | Description                                                                                                                     |
| ---------------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| **`userSno`**    | <code>number</code> | 서버 사용자 등록(POST /poli/users)으로 발급받은 userSno                                                                                      |
| **`userAge`**    | <code>number</code> | 만 나이                                                                                                                            |
| **`userWeight`** | <code>number</code> | 몸무게(kg, 정수) — 필수. 서버가 일상측정 P1 의 활동량(METs) 칼로리를 계산할 때 씁니다. 없으면 P1 이 서버에서 실패하므로, setUser 없이 connect() 하면 'USER_NOT_SET' 으로 거부됩니다. |


#### BandPermissionStatus

| Prop                | Type                                                        | Description                                                                                           |
| ------------------- | ----------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| **`bluetooth`**     | <code><a href="#permissionstate">PermissionState</a></code> | Android 12+: BLUETOOTH_SCAN·CONNECT, 11 이하: 위치 / iOS: 블루투스                                            |
| **`notifications`** | <code><a href="#permissionstate">PermissionState</a></code> | Android 13+: 알림. 연결 유지 알림을 표시하는 데 필요합니다(없어도 연결 유지는 동작하지만 알림이 보이지 않음). Android 12 이하·iOS 는 항상 granted. |


#### StartScanOptions

| Prop                 | Type                 | Description                                                                                     |
| -------------------- | -------------------- | ----------------------------------------------------------------------------------------------- |
| **`timeoutMs`**      | <code>number</code>  | 자동 종료까지 시간(ms). 기본 10000                                                                        |
| **`namePrefix`**     | <code>string</code>  | 이 문자로 시작하는 이름의 기기만 전달합니다. 경찰 밴드는 'HB-' 로 시작합니다 (예: HB-250526-46). 지정하지 않으면 이름이 있는 모든 기기를 전달합니다. |
| **`includeUnnamed`** | <code>boolean</code> | 이름이 없는 기기도 전달할지 (기본 false)                                                                      |


#### ConnectResult

| Prop            | Type                 | Description                                                            |
| --------------- | -------------------- | ---------------------------------------------------------------------- |
| **`keepAlive`** | <code>boolean</code> | 연결 유지 서비스가 켜졌는지 (iOS는 항상 false — Info.plist 의 bluetooth-central 로 대신함) |


#### ConnectOptions

| Prop                    | Type                 | Description                                                                                       |
| ----------------------- | -------------------- | ------------------------------------------------------------------------------------------------- |
| **`deviceId`**          | <code>string</code>  |                                                                                                   |
| **`autoConnect`**       | <code>boolean</code> | 연결이 끊기면 자동 재연결 (기본 true, Android만). disconnect() 전까지 밴드가 다시 보이는 즉시(보통 0.1초 안) 다시 연결합니다.           |
| **`keepAlive`**         | <code>boolean</code> | Android: 연결 유지용 포그라운드 서비스(알림 표시)를 켤지 (기본 true). 끄면 절전 시 약 30초마다 연결이 끊겨 일상 측정 데이터가 완성되지 못할 수 있습니다. |
| **`notificationTitle`** | <code>string</code>  | Android: 연결 유지 알림 제목 (기본 '밴드 연결 유지 중')                                                            |
| **`notificationText`**  | <code>string</code>  | Android: 연결 유지 알림 내용                                                                              |


#### DeviceOptions

| Prop           | Type                |
| -------------- | ------------------- |
| **`deviceId`** | <code>string</code> |


#### BandDevice

| Prop           | Type                        | Description                   |
| -------------- | --------------------------- | ----------------------------- |
| **`deviceId`** | <code>string</code>         | Android: MAC 주소, iOS: 기기 UUID |
| **`name`**     | <code>string \| null</code> |                               |
| **`rssi`**     | <code>number</code>         |                               |


#### StopSleepResult

| Prop            | Type                            | Description                                                                                 |
| --------------- | ------------------------------- | ------------------------------------------------------------------------------------------- |
| **`stoppedBy`** | <code>'band' \| 'server'</code> | 'band': 밴드가 종료 명령에 응답(P5)해 서버 종료까지 처리됨. 'server': 측정 중이 아니었거나 밴드가 3초 안에 응답하지 않아 서버 세션만 종료함. |


#### PluginListenerHandle

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`remove`** | <code>() =&gt; Promise&lt;void&gt;</code> |


#### BandConnectionStateEvent

| Prop           | Type                                                                |
| -------------- | ------------------------------------------------------------------- |
| **`deviceId`** | <code>string</code>                                                 |
| **`state`**    | <code><a href="#bandconnectionstate">BandConnectionState</a></code> |


#### BandProtocolEvent

| Prop             | Type                                                            | Description                                                                      |
| ---------------- | --------------------------------------------------------------- | -------------------------------------------------------------------------------- |
| **`type`**       | <code><a href="#bandprotocoltype">BandProtocolType</a></code>   |                                                                                  |
| **`deviceId`**   | <code>string</code>                                             | 이벤트를 보낸 밴드 (connect 에 넘긴 deviceId). Android 만                                    |
| **`receivedAt`** | <code>string</code>                                             | 앱이 이벤트를 받은 시각 (ISO 8601, 휴대폰 시간대. 예: 2026-10-16T11:02:03.120+09:00). Android 만   |
| **`units`**      | <code><a href="#record">Record</a>&lt;string, string&gt;</code> | data 항목별 단위 (예: { systolic: 'mmHg', heartRate: 'bpm' }). data 가 있을 때만. Android 만 |
| **`header`**     | <code>number</code>                                             | 밴드 프로토콜 번호 (패킷 첫 바이트, 1~9)                                                       |
| **`isError`**    | <code>boolean</code>                                            | type 이 *_ERROR 이거나, 서버 응답 retCd 가 "0"(성공)이 아니면 true                              |
| **`data`**       | <code><a href="#bandprotocoldata">BandProtocolData</a></code>   | 결과값. type에 따라 구조가 다르며, 없는 경우 생략                                                  |
| **`retCd`**      | <code>string \| null</code>                                     | 서버 응답 코드 (있는 경우)                                                                 |
| **`retMsg`**     | <code>string \| null</code>                                     |                                                                                  |


#### BandDaily1Data

PROTOCOL_1: 피부온도·조도·활동량

| Prop           | Type                      |
| -------------- | ------------------------- |
| **`skinTemp`** | <code>TimedValue[]</code> |
| **`lux`**      | <code>TimedValue[]</code> |
| **`mets`**     | <code>TimedValue[]</code> |


#### TimedValue

| Prop        | Type                        | Description              |
| ----------- | --------------------------- | ------------------------ |
| **`value`** | <code>number</code>         |                          |
| **`time`**  | <code>string \| null</code> | 밴드가 기록한 시각 문자열 (없을 수 있음) |


#### BandDaily2Data

PROTOCOL_2: 서버가 ECG·PPG raw로 계산한 결과

| Prop                        | Type                        |
| --------------------------- | --------------------------- |
| **`systolic`**              | <code>number \| null</code> |
| **`diastolic`**             | <code>number \| null</code> |
| **`stress`**                | <code>number \| null</code> |
| **`bloodSugarVariability`** | <code>number \| null</code> |


#### BandHrSpO2Data

PROTOCOL_3_HR_SpO2

| Prop            | Type                        |
| --------------- | --------------------------- |
| **`heartRate`** | <code>number \| null</code> |
| **`spo2`**      | <code>number \| null</code> |


#### BandSleepStartData

PROTOCOL_4_SLEEP_START

| Prop            | Type                        |
| --------------- | --------------------------- |
| **`sessionId`** | <code>string \| null</code> |


#### BandSleepEndData

PROTOCOL_5_SLEEP_END: 서버가 계산한 수면점수

| Prop               | Type                        |
| ------------------ | --------------------------- |
| **`sleepQuality`** | <code>number \| null</code> |


### Type Aliases


#### PolihealthServer

Polihealth 서버.
- production: 운영 / staging: 스테이지

<code>'production' | 'staging'</code>


#### PermissionState

<code>'prompt' | 'prompt-with-rationale' | 'granted' | 'denied'</code>


#### BandConnectionState

<code>'connecting' | 'connected' | 'disconnecting' | 'disconnected'</code>


#### BandProtocolType

밴드가 보내는 프로토콜 이벤트 종류 (Android·iOS 공통 이름).

<code>'PROTOCOL_1' | 'PROTOCOL_1_ERROR' | 'PROTOCOL_2_START' | 'PROTOCOL_2' | 'PROTOCOL_2_ERROR' | 'PROTOCOL_2_ERROR_LACK_OF_DATA' | 'PROTOCOL_2_ERROR_PACKET_TRUNCATED' | 'PROTOCOL_3_HR_SpO2' | 'PROTOCOL_3_HR_SpO2_ERROR' | 'PROTOCOL_4_SLEEP_START' | 'PROTOCOL_4_SLEEP_START_ERROR' | 'PROTOCOL_5_SLEEP_END' | 'PROTOCOL_5_SLEEP_END_ERROR' | 'PROTOCOL_6' | 'PROTOCOL_6_ERROR' | 'PROTOCOL_7' | 'PROTOCOL_7_ERROR' | 'PROTOCOL_8' | 'PROTOCOL_8_ERROR' | 'PROTOCOL_9_HR_SpO2' | 'PROTOCOL_9_ERROR'</code>


#### Record

Construct a type with a set of properties K of type T

<code>{ [P in K]: T; }</code>


#### BandProtocolData

<code><a href="#banddaily1data">BandDaily1Data</a> | <a href="#banddaily2data">BandDaily2Data</a> | <a href="#bandhrspo2data">BandHrSpO2Data</a> | <a href="#bandsleepstartdata">BandSleepStartData</a> | <a href="#bandsleependdata">BandSleepEndData</a></code>

</docgen-api>
