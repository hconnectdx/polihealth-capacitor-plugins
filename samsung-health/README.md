# @polihealth/capacitor-samsung-health

삼성헬스 데이터 조회

## Install

To use npm

```bash
npm install @polihealth/capacitor-samsung-health
````

To use yarn

```bash
yarn add @polihealth/capacitor-samsung-health
```

Sync native files

```bash
npx cap sync
```

## API

<docgen-index>

* [`checkPermissions()`](#checkpermissions)
* [`requestPermissions()`](#requestpermissions)
* [`readSteps(...)`](#readsteps)
* [`readHeartRate(...)`](#readheartrate)
* [`readBloodOxygen(...)`](#readbloodoxygen)
* [`readSkinTemperature(...)`](#readskintemperature)
* [Interfaces](#interfaces)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

### checkPermissions()

```typescript
checkPermissions() => Promise<SamsungHealthPermissions>
```

현재 권한 상태 확인

**Returns:** <code>Promise&lt;<a href="#samsunghealthpermissions">SamsungHealthPermissions</a>&gt;</code>

--------------------


### requestPermissions()

```typescript
requestPermissions() => Promise<SamsungHealthPermissions>
```

삼성헬스 권한 요청 화면 표시

**Returns:** <code>Promise&lt;<a href="#samsunghealthpermissions">SamsungHealthPermissions</a>&gt;</code>

--------------------


### readSteps(...)

```typescript
readSteps(options?: ReadOptions | undefined) => Promise<{ records: StepRecord[]; }>
```

걸음수 (걸음이 있는 날만)

| Param         | Type                                                |
| ------------- | --------------------------------------------------- |
| **`options`** | <code><a href="#readoptions">ReadOptions</a></code> |

**Returns:** <code>Promise&lt;{ records: StepRecord[]; }&gt;</code>

--------------------


### readHeartRate(...)

```typescript
readHeartRate(options?: ReadOptions | undefined) => Promise<{ records: HeartRateRecord[]; }>
```

심박수

| Param         | Type                                                |
| ------------- | --------------------------------------------------- |
| **`options`** | <code><a href="#readoptions">ReadOptions</a></code> |

**Returns:** <code>Promise&lt;{ records: HeartRateRecord[]; }&gt;</code>

--------------------


### readBloodOxygen(...)

```typescript
readBloodOxygen(options?: ReadOptions | undefined) => Promise<{ records: RangeRecord[]; }>
```

산소포화도

| Param         | Type                                                |
| ------------- | --------------------------------------------------- |
| **`options`** | <code><a href="#readoptions">ReadOptions</a></code> |

**Returns:** <code>Promise&lt;{ records: RangeRecord[]; }&gt;</code>

--------------------


### readSkinTemperature(...)

```typescript
readSkinTemperature(options?: ReadOptions | undefined) => Promise<{ records: RangeRecord[]; }>
```

피부온도

| Param         | Type                                                |
| ------------- | --------------------------------------------------- |
| **`options`** | <code><a href="#readoptions">ReadOptions</a></code> |

**Returns:** <code>Promise&lt;{ records: RangeRecord[]; }&gt;</code>

--------------------


### Interfaces


#### SamsungHealthPermissions

삼성헬스 데이터 읽기 권한 상태 (항목별)

| Prop                   | Type                 |
| ---------------------- | -------------------- |
| **`steps`**            | <code>boolean</code> |
| **`heartRate`**        | <code>boolean</code> |
| **`oxygenSaturation`** | <code>boolean</code> |
| **`skinTemperature`**  | <code>boolean</code> |


#### StepRecord

| Prop       | Type                | Description        |
| ---------- | ------------------- | ------------------ |
| **`date`** | <code>string</code> | 날짜 (로컬 시각, 타임존 없음) |
| **`step`** | <code>number</code> |                    |


#### ReadOptions

| Prop       | Type                | Description             |
| ---------- | ------------------- | ----------------------- |
| **`days`** | <code>number</code> | 오늘부터 며칠 전까지 조회할지 (기본 7) |


#### HeartRateRecord

| Prop         | Type                |
| ------------ | ------------------- |
| **`date`**   | <code>string</code> |
| **`bpm`**    | <code>number</code> |
| **`minBpm`** | <code>number</code> |
| **`maxBpm`** | <code>number</code> |


#### RangeRecord

산소포화도(%)·피부온도(°C) 공통 형식

| Prop           | Type                |
| -------------- | ------------------- |
| **`date`**     | <code>string</code> |
| **`value`**    | <code>number</code> |
| **`minValue`** | <code>number</code> |
| **`maxValue`** | <code>number</code> |

</docgen-api>
