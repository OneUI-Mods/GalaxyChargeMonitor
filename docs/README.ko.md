# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

Galaxy의 충전 상태와 충전 속도를 제한하는 제어 항목을 확인할 수 있는 읽기 전용 앱입니다. 충전 설정이나 발열 보호를 변경하는 기능은 없습니다.

## 지원 환경 및 설치

Android 15(API 35) 이상이 필요합니다(`minSdk = 35`, `targetSdk = 37`).

1. [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) 또는 [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases)에서 서명된 릴리스 APK를 설치합니다.
2. 앱을 열면 root 없이도 Android가 제공하는 기본 배터리 정보를 확인할 수 있습니다.
3. 상세 온도·충전 제어·설정 표를 확인하려면 **root로 연결**을 탭하고 root 관리 앱에서 권한을 허용하세요. Xposed·Vector 등록이나 재부팅은 필요하지 않습니다.

조회 가능한 항목과 해석 범위는 Galaxy 기기 모델과 펌웨어에 따라 다르며, 읽을 수 없는 값을 다른 기기의 값으로 채우지 않습니다.

## 표시 항목

- **충전 속도 제한 사유**: 드라이버의 발열 제어 채택 보고, 단계 충전 설정과 일치하는 배터리 전류 상한, 직접 충전 정전압(CV) 모드를 구분하며 추정 항목은 추정으로 표기합니다.
- **배터리 및 온도**: 배터리 측 순전력·전압·전류·잔량과 배터리·LRP·충전 IC·USB 등의 온도를 표시합니다.
- **충전 제어**: 직접 충전 상태 및 단계, 입력 전류 상한(ICL), 배터리 전류 상한(FCC), 활성 제어 투표 및 드라이버 채택 결과를 보여 줍니다.
- **온도 설정**: 실기기의 제어 시작·복귀 온도를 확인하고 45W·60W 등의 LRP 표에서 화면 켜짐/꺼짐 설정을 비교합니다.
- **충전 설정**: 실기기에서 읽은 항목을 이름·설명·단위·값으로 검색하고 원본 바이트열도 확인할 수 있습니다.
- **기록**: 현재 세션의 배터리 측 순전력과 온도를 최대 360개 포인트 그래프로 표시하며 **JSON 내보내기**로 저장할 수 있습니다.

## 외관 및 라이선스

Material 3 라이트/다크 테마와 **정보** 탭의 **Material You** 다이나믹 컬러 전환을 지원합니다. **오픈소스 라이선스**에서 앱과 의존 라이브러리 라이선스를 전체 화면으로 검색·복사할 수 있습니다.

## 지원 언어

앱은 아래 10개 언어를 모두 지원합니다. Android 13 이상에서는 OS 기본 **앱 언어** 설정(설정 → 애플리케이션 → Galaxy Charge Monitor → 언어)으로 앱 언어를 별도 지정할 수 있습니다.

- 영어 (`en`)
- 일본어 (`ja`)
- 한국어 (`ko`)
- 중국어 간체 (`zh-CN`)
- 중국어 번체 (`zh-TW`)
- 러시아어 (`ru`)
- 포르투갈어(브라질) (`pt-BR`)
- 인도네시아어 (`id`)
- 튀르키예어 (`tr`)
- 스페인어 (`es`)

## 값의 의미, 전력 및 데이터

- 배터리 전압 × 전류는 배터리 측 순전력이며 USB 입력 전력이나 충전기 실측치와 다릅니다. ICL·FCC는 실측 전류가 아닌 상한 설정값입니다.
- 모니터링은 앱이 포그라운드에 표시된 동안에만 동작하며 상주 서비스나 WakeLock을 사용하지 않습니다. 미충전 시에는 10초 이상의 간격으로 샘플링합니다.
- 네트워크 권한이 없으며, JSON 내보내기 시 임시 파일은 전송 완료 또는 취소 시 즉시 삭제됩니다. 시스템 설정이나 충전 제어에는 일절 기록하지 않습니다.

## 릴리스 APK 및 개발 자료

릴리스 APK는 R8 코드·리소스 축소, DEX 압축, 불필요한 메타데이터 제외, 지원 10개 로케일 필터링, V2/V3 서명을 적용해 경량화했습니다.

빌드·검증·서명 방법은 [개발자 가이드](DEVELOPMENT.md)와 [빌드 환경](build-environment.md)을 참고하세요. 문제 제보는 [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues)를 이용해 주세요.

본 앱은 [MIT 라이선스](../LICENSE)로 공개되며 삼성 공식 앱이 아닙니다.

[OneUI Mods 앱 목록](https://github.com/OneUI-Mods)

## 개발 후원하기

이 프로젝트가 도움이 되었다면 [GitHub Sponsors](https://github.com/sponsors/ryuya0124)를 통해 개발을 후원해 주세요.

[![개발 후원하기](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
