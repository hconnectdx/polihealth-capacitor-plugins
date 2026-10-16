# @polihealth/capacitor-galaxy-watch

갤럭시워치 앱 데이터 수신 연동

## Install

To use npm

```bash
npm install @polihealth/capacitor-galaxy-watch
````

To use yarn

```bash
yarn add @polihealth/capacitor-galaxy-watch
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
* [`start()`](#start)
* [`stop()`](#stop)
* [`isRunning()`](#isrunning)
* [`stopSleepMeasurement()`](#stopsleepmeasurement)
* [`addListener('connected', ...)`](#addlistenerconnected-)
* [`addListener('disconnected', ...)`](#addlistenerdisconnected-)
* [`addListener('trackingStarted', ...)`](#addlistenertrackingstarted-)
* [`addListener('trackingFinished', ...)`](#addlistenertrackingfinished-)
* [`addListener('measurementStarted', ...)`](#addlistenermeasurementstarted-)
* [`addListener('dailyResult', ...)`](#addlistenerdailyresult-)
* [`addListener('sleepChunkResult', ...)`](#addlistenersleepchunkresult-)
* [`addListener('sleepFinished', ...)`](#addlistenersleepfinished-)
* [`addListener('sensorData', ...)`](#addlistenersensordata-)
* [`addListener('error', ...)`](#addlistenererror-)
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

서버 정보 등록. 설정은 저장되어 앱 재시작 시 자동 복원됩니다

| Param         | Type                                                            |
| ------------- | --------------------------------------------------------------- |
| **`options`** | <code><a href="#initializeoptions">InitializeOptions</a></code> |

--------------------


### setUser(...)

```typescript
setUser(options: SetUserOptions) => Promise<void>
```

| Param         | Type                                                      |
| ------------- | --------------------------------------------------------- |
| **`options`** | <code><a href="#setuseroptions">SetUserOptions</a></code> |

--------------------


### checkPermissions()

```typescript
checkPermissions() => Promise<WatchPermissionStatus>
```

**Returns:** <code>Promise&lt;<a href="#watchpermissionstatus">WatchPermissionStatus</a>&gt;</code>

--------------------


### requestPermissions()

```typescript
requestPermissions() => Promise<WatchPermissionStatus>
```

**Returns:** <code>Promise&lt;<a href="#watchpermissionstatus">WatchPermissionStatus</a>&gt;</code>

--------------------


### start()

```typescript
start() => Promise<void>
```

워치 수신 서비스(포그라운드 서비스) 시작. 워치 탐색·연결·수신을 계속합니다

--------------------


### stop()

```typescript
stop() => Promise<void>
```

서비스 종료 (연결 해제)

--------------------


### isRunning()

```typescript
isRunning() => Promise<{ running: boolean; }>
```

**Returns:** <code>Promise&lt;{ running: boolean; }&gt;</code>

--------------------


### stopSleepMeasurement()

```typescript
stopSleepMeasurement() => Promise<void>
```

워치의 수면 측정만 종료 (서비스는 유지)

--------------------


### addListener('connected', ...)

```typescript
addListener(eventName: 'connected', listener: (e: { deviceName: string; }) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                 |
| --------------- | ---------------------------------------------------- |
| **`eventName`** | <code>'connected'</code>                             |
| **`listener`**  | <code>(e: { deviceName: string; }) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('disconnected', ...)

```typescript
addListener(eventName: 'disconnected', listener: () => void) => Promise<PluginListenerHandle>
```

| Param           | Type                        |
| --------------- | --------------------------- |
| **`eventName`** | <code>'disconnected'</code> |
| **`listener`**  | <code>() =&gt; void</code>  |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('trackingStarted', ...)

```typescript
addListener(eventName: 'trackingStarted', listener: (e: { sessionId: string; }) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                |
| --------------- | --------------------------------------------------- |
| **`eventName`** | <code>'trackingStarted'</code>                      |
| **`listener`**  | <code>(e: { sessionId: string; }) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('trackingFinished', ...)

```typescript
addListener(eventName: 'trackingFinished', listener: (e: { sessionId: string; }) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                |
| --------------- | --------------------------------------------------- |
| **`eventName`** | <code>'trackingFinished'</code>                     |
| **`listener`**  | <code>(e: { sessionId: string; }) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('measurementStarted', ...)

```typescript
addListener(eventName: 'measurementStarted', listener: (e: { sessionId: string; type: WatchMeasurementType; }) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                                                |
| --------------- | ------------------------------------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'measurementStarted'</code>                                                                                   |
| **`listener`**  | <code>(e: { sessionId: string; type: <a href="#watchmeasurementtype">WatchMeasurementType</a>; }) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('dailyResult', ...)

```typescript
addListener(eventName: 'dailyResult', listener: (e: WatchDailyResultEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                    |
| --------------- | --------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'dailyResult'</code>                                                              |
| **`listener`**  | <code>(e: <a href="#watchdailyresultevent">WatchDailyResultEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('sleepChunkResult', ...)

```typescript
addListener(eventName: 'sleepChunkResult', listener: (e: WatchSleepChunkResultEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                              |
| --------------- | ------------------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'sleepChunkResult'</code>                                                                   |
| **`listener`**  | <code>(e: <a href="#watchsleepchunkresultevent">WatchSleepChunkResultEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('sleepFinished', ...)

```typescript
addListener(eventName: 'sleepFinished', listener: (e: WatchSleepFinishedEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                        |
| --------------- | ------------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'sleepFinished'</code>                                                                |
| **`listener`**  | <code>(e: <a href="#watchsleepfinishedevent">WatchSleepFinishedEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('sensorData', ...)

```typescript
addListener(eventName: 'sensorData', listener: (e: WatchSensorDataEvent) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                                                                  |
| --------------- | ------------------------------------------------------------------------------------- |
| **`eventName`** | <code>'sensorData'</code>                                                             |
| **`listener`**  | <code>(e: <a href="#watchsensordataevent">WatchSensorDataEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### addListener('error', ...)

```typescript
addListener(eventName: 'error', listener: (e: { message: string; }) => void) => Promise<PluginListenerHandle>
```

| Param           | Type                                              |
| --------------- | ------------------------------------------------- |
| **`eventName`** | <code>'error'</code>                              |
| **`listener`**  | <code>(e: { message: string; }) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### removeAllListeners()

```typescript
removeAllListeners() => Promise<void>
```

--------------------


### Interfaces


#### InitializeOptions

| Prop                    | Type                                                          | Description                                                     |
| ----------------------- | ------------------------------------------------------------- | --------------------------------------------------------------- |
| **`server`**            | <code><a href="#polihealthserver">PolihealthServer</a></code> | 연결할 Polihealth 서버 (운영·스테이지·개발). 서버 주소는 플러그인이 정합니다.              |
| **`baseUrl`**           | <code>string</code>                                           | 서버 주소를 직접 지정할 때만 사용 (server 보다 우선). 보통은 쓰지 않습니다.                |
| **`clientId`**          | <code>string</code>                                           | 인증 값 — 서버별로 메일로 전달드립니다.                                         |
| **`clientSecret`**      | <code>string</code>                                           |                                                                 |
| **`autoUpload`**        | <code>boolean</code>                                          | 측정 데이터를 SDK가 서버로 자동 업로드할지 (기본 true). false 면 sensorData 로 직접 처리 |
| **`forwardSensorData`** | <code>boolean</code>                                          | 원시 센서 샘플을 'sensorData' 이벤트로 넘길지 (기본 false, 데이터량이 큼)             |


#### SetUserOptions

로그인한 사용자 정보에서 가져와 넣습니다 (서버 회원 번호·나이).

| Prop          | Type                | Description       |
| ------------- | ------------------- | ----------------- |
| **`userSno`** | <code>number</code> | 서버 회원 번호 (로그인 정보) |
| **`userAge`** | <code>number</code> | 나이 (로그인 정보)       |


#### WatchPermissionStatus

| Prop                | Type                                                        | Description                                       |
| ------------------- | ----------------------------------------------------------- | ------------------------------------------------- |
| **`bluetooth`**     | <code><a href="#permissionstate">PermissionState</a></code> | Android 12+: BLUETOOTH_SCAN·CONNECT, 11 이하: 위치    |
| **`notifications`** | <code><a href="#permissionstate">PermissionState</a></code> | Android 13+: 알림(포그라운드 서비스 표시용). 12 이하는 항상 granted |


#### PluginListenerHandle

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`remove`** | <code>() =&gt; Promise&lt;void&gt;</code> |


#### WatchDailyResultEvent

| Prop            | Type                                                            | Description                                                             |
| --------------- | --------------------------------------------------------------- | ----------------------------------------------------------------------- |
| **`sessionId`** | <code>string</code>                                             |                                                                         |
| **`units`**     | <code><a href="#record">Record</a>&lt;string, string&gt;</code> | data 항목별 단위 (systolic·diastolic: mmHg, stress·bloodSugarVariability: %) |
| **`success`**   | <code>boolean</code>                                            |                                                                         |
| **`httpCode`**  | <code>number</code>                                             |                                                                         |
| **`data`**      | <code><a href="#watchdailydata">WatchDailyData</a></code>       | 서버 응답에서 꺼낸 계산 결과 (응답에 없으면 생략)                                           |
| **`body`**      | <code>string</code>                                             | 서버 응답 원문                                                                |


#### WatchDailyData

서버가 일상 측정(ECG·PPG)으로 계산한 결과

| Prop                        | Type                        |
| --------------------------- | --------------------------- |
| **`systolic`**              | <code>number \| null</code> |
| **`diastolic`**             | <code>number \| null</code> |
| **`stress`**                | <code>number \| null</code> |
| **`bloodSugarVariability`** | <code>number \| null</code> |


#### WatchSleepChunkResultEvent

| Prop            | Type                 |
| --------------- | -------------------- |
| **`sessionId`** | <code>string</code>  |
| **`success`**   | <code>boolean</code> |
| **`httpCode`**  | <code>number</code>  |
| **`body`**      | <code>string</code>  |


#### WatchSleepFinishedEvent

| Prop                  | Type                                                            | Description                                                       |
| --------------------- | --------------------------------------------------------------- | ----------------------------------------------------------------- |
| **`sessionId`**       | <code>string</code>                                             |                                                                   |
| **`units`**           | <code><a href="#record">Record</a>&lt;string, string&gt;</code> | { sleepQuality: '점' }                                             |
| **`sleepQuality`**    | <code>number \| null</code>                                     | 서버가 계산한 수면점수 (없으면 null)                                           |
| **`serverResponded`** | <code>boolean</code>                                            | 서버가 정상 응답(2xx)했는지. true 인데 sleepQuality 가 null 이면 서버가 점수를 내지 못한 것 |


#### WatchSensorDataEvent

| Prop             | Type                                                        |
| ---------------- | ----------------------------------------------------------- |
| **`sessionId`**  | <code>string</code>                                         |
| **`sensorType`** | <code><a href="#watchsensortype">WatchSensorType</a></code> |
| **`samples`**    | <code>WatchSensorSample[]</code>                            |


#### WatchSensorSample

| Prop            | Type                | Description |
| --------------- | ------------------- | ----------- |
| **`timestamp`** | <code>number</code> |             |
| **`x`**         | <code>number</code> | ACC         |
| **`y`**         | <code>number</code> |             |
| **`z`**         | <code>number</code> |             |
| **`green`**     | <code>number</code> | PPG         |
| **`ir`**        | <code>number</code> |             |
| **`red`**       | <code>number</code> |             |
| **`value`**     | <code>number</code> | ECG         |
| **`leadOff`**   | <code>number</code> |             |


### Type Aliases


#### PolihealthServer

Polihealth 서버.
- production: 운영 / staging: 스테이지 / development: 개발

<code>'production' | 'staging' | 'development'</code>


#### PermissionState

<code>'prompt' | 'prompt-with-rationale' | 'granted' | 'denied'</code>


#### WatchMeasurementType

<code>'ECG' | 'SLEEP' | 'STOP'</code>


#### Record

Construct a type with a set of properties K of type T

<code>{ [P in K]: T; }</code>


#### WatchSensorType

<code>'ACC' | 'ECG' | 'PPG_GREEN_25' | 'PPG_GREEN_100' | 'UNKNOWN' | 'PPG_IR_25' | 'PPG_RED_25' | 'PPG_100_IR' | 'PPG_100_RED'</code>

</docgen-api>
