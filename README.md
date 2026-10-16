# Polihealth Capacitor 플러그인

Ionic(Capacitor) 앱에서 TypeScript로 Polihealth SDK를 쓰기 위한 플러그인 모음입니다.

> **이 플러그인은 여러분의 Ionic 앱에 경찰밴드·갤럭시워치·삼성헬스 연동 기능을 직접 넣기 위한 것입니다.**
> 폴리헬스 앱과 연동하는 방식이 아니며, 폴리헬스 앱이 설치되어 있을 필요도 없습니다.
> 플러그인 안에 SDK가 들어 있어, 여러분의 앱이 밴드·워치와 직접 BLE로 연결하고 측정 데이터를 서버로 보냅니다.

| 문서 | 내용 |
|---|---|
| [`docs/GUIDE.md`](docs/GUIDE.md) | **연동 가이드** — 설치, 기기별 흐름, 측정 주기, 밴드 명령, 연결 유지, 자주 막히는 지점 |
| [`docs/API_DESIGN.md`](docs/API_DESIGN.md) | 함수·이벤트·데이터 형식 |
| [`docs/ERROR_HANDLING.md`](docs/ERROR_HANDLING.md) | **예외 처리** — 오류 코드, 오류 이벤트, 연결 끊김, `null` 값, 밴드 동시 연결 주의 |

| 폴더 | npm 패키지 | Android | iOS |
|---|---|:---:|:---:|
| `band/` | `@polihealth/capacitor-band` | ✅ 구현 | ✅ 구현 |
| `galaxy-watch/` | `@polihealth/capacitor-galaxy-watch` | ✅ 구현 | — |
| `samsung-health/` | `@polihealth/capacitor-samsung-health` | ✅ 구현 | — |
| `integration-app/` | 세 플러그인을 한 앱에 설치하는 통합 테스트 앱 | | |

## 빌드·배포 파일 만들기

```bash
cd band && npm install && npm run build && npm pack --pack-destination ../packages
```

`packages/*.tgz` 를 전달하면, 받는 쪽은 아래만 하면 됩니다.

```bash
npm install ./polihealth-capacitor-band-0.0.1.tgz
npx cap sync android
```

- SDK(AAR+POM)는 각 플러그인 `android/libs-repo/` 에 들어 있어 GitHub 계정·토큰이 필요 없습니다.
- 앱의 `minSdkVersion`: 밴드·갤럭시워치는 **24 이상**, 삼성헬스 플러그인까지 쓰면 **29 이상** (삼성 Health Data SDK 요구사항).

## 확인 상태

- Android: 플러그인별 예제 앱, 통합 앱(.tgz 설치) 모두 `assembleDebug` 성공
- Android 실기기(Galaxy Z Fold6): 세 플러그인 등록, 권한 확인·요청, 밴드 검색 확인. 밴드 연결·연결 유지 서비스·워치 수신·삼성헬스 조회는 기기 필요
- iOS: 예제 앱(SPM) 시뮬레이터 빌드·실행, 플러그인 등록 확인. 실기기(블루투스)는 미확인

## iOS 앱 설정

`Info.plist`에 아래를 추가해야 합니다.

| 키 | 값 |
|---|---|
| `NSBluetoothAlwaysUsageDescription` | 블루투스 사용 목적 문구 |
| `UIBackgroundModes` | `bluetooth-central` (앱이 백그라운드일 때도 밴드 데이터를 받으려면) |
