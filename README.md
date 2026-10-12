# Polihealth Capacitor 플러그인

Ionic(Capacitor) 앱에서 TypeScript로 Polihealth SDK를 쓰기 위한 플러그인 모음입니다.
API 설계는 [`docs/API_DESIGN.md`](docs/API_DESIGN.md)를 참고하세요.

| 폴더 | npm 패키지 | Android | iOS |
|---|---|:---:|:---:|
| `band/` | `@polihealth/capacitor-band` | ✅ 구현 | 예정 |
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
- 앱의 `android/variables.gradle` 에서 `minSdkVersion` 을 29 이상으로 맞춰야 합니다.

## 확인 상태

- Android: 플러그인별 예제 앱, 통합 앱(.tgz 설치) 모두 `assembleDebug` 성공
- 실기기 동작 확인: 미완
