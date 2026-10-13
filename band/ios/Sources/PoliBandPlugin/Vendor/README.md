# 동봉 SDK 소스

비공개 CocoaPods 저장소 없이 설치되도록 Polihealth iOS SDK 소스를 플러그인에 그대로 포함했습니다.

| 폴더 | 원본 | 버전 |
|---|---|---|
| `HCBle/` | ios-bt-sdk (`HCBle/HCBleClasses`) | 1.0.3 |
| `PoliSDK/` | ios-poli-sdk (`PoliSDK/PoliClasses`) | 1.0.15 |

변경 사항 (그 외 원본과 동일):
- 같은 모듈로 컴파일되므로 `import HCBle` 한 줄을 주석 처리
- `import Foundation` 이 없던 파일에 추가 (CocoaPods 빌드에서는 자동 포함되어 드러나지 않던 누락)
SDK를 업데이트하면 이 폴더를 원본으로 다시 덮어쓴 뒤 같은 처리를 하세요.
