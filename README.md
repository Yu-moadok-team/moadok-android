# 모아독 Android

> Gmail 연동 자동 등록과 파티 정산을 지원하는 스마트 구독 지출 관리 앱 「모아독」의 Android 클라이언트

## 프로젝트 소개

모아독은 여러 서비스·결제 수단에 흩어진 구독을 한곳에 모아 결제일과 총지출을 한눈에 보여주는 Android 앱입니다.
Gmail 결제 영수증 메일을 **기기 안에서** 파싱해 구독을 자동 등록하고(1차 지원: Netflix, YouTube Premium, Disney+, Claude, Google AI), 미지원 서비스는 직접 추가할 수 있습니다.
결제 전 알림과 해지 페이지 바로가기로 불필요한 결제를 줄이고, 공유 계정(파티)의 분담금·납부 상태를 기록해 정산을 반영한 순수 지출을 계산합니다.
메일 원문은 서버로 보내거나 저장하지 않고, 추출한 구독 정보(서비스명·금액·결제일 등)만 서버에 저장합니다.

### 주요 기능

- **자동 등록**: Gmail 연동(읽기 전용) → 결제 메일 조회 → 기기 내 파싱 → 사용자 확인 후 일괄 등록 (FN-04~07)
- **수동 등록·수정·삭제**: 미지원 서비스나 Gmail 미연동 사용자를 위한 직접 입력 (FN-08, 09, 23)
- **결제 캘린더·지출 통계**: 주간/월간 캘린더, 월 총지출, 전월 대비 증감률, 카테고리 비율 (FN-10~12)
- **결제 알림**: 결제 3일 전·당일 오전 9시 푸시 알림(WorkManager), 알림 설정·내역 (FN-13, 14, 22)
- **해지 페이지 바로가기**: 서비스 공식 해지 페이지 또는 Google Play 구독 관리로 이동 (FN-15)
- **파티 정산**: 1인당 분담금 계산, 파티원 납부 상태 체크, 순수 지출 계산 (FN-16~19)

## 팀 구성

| 역할 | 인원 | 주요 담당 |
| --- | --- | --- |
| PM | 1 | 일정·명세 관리, 결정 사항 정리, 결제 메일 샘플 수집, Google Cloud Console(OAuth) 관리 |
| FE1 (Android) | 1 | 회원가입·로그인, 구독 등록·목록·상세, 캘린더·통계, 해지 이동, 마이페이지 |
| FE2 (Android) | 1 | Gmail 연동·메일 조회·파싱, 자동 등록 결과 확인, 알림, 파티 정산 |
| BE1 (Server) | 1 | 회원·인증, 해지 URL, 파티, 프로필·회원 탈퇴 API |
| BE2 (Server) | 1 | 구독 CRUD·일괄 저장, 통계, 결제 내역, 이미지 업로드 API |

기간: 6주 (2026년 10월 ~ 11월). 기능별 담당과 목표 주차는 기능명세서 「기능 목록」 탭을 기준으로 합니다.

## 기술 스택

| 구분 | 내용 |
| --- | --- |
| 언어 | Kotlin |
| UI | Jetpack Compose, Material 3 |
| 아키텍처 | MVVM (예정) |
| 백그라운드 작업 | WorkManager (결제 알림) |
| 외부 연동 | Google 로그인(OAuth 2.0), Gmail API(읽기 전용) |
| 빌드 | Gradle (Kotlin DSL), Version Catalog(`gradle/libs.versions.toml`) |
| 서버 | [Yu-moadok-team/moadok-server](https://github.com/Yu-moadok-team/moadok-server) (Java 21, Spring Boot, MySQL) |

## 개발 환경

아래 값은 빌드 파일(`app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/gradle-daemon-jvm.properties`) 기준입니다.

| 항목 | 버전 |
| --- | --- |
| Android Studio | **2026.1.1 이상** 권장 (프로젝트 생성에 사용한 버전) |
| JDK | Android Studio **내장 JDK(JBR)** 사용. 따로 설치하지 않아도 됩니다 (Gradle 데몬 JVM: 21) |
| Android Gradle Plugin | 9.2.1 |
| Gradle (Wrapper) | 9.4.1 |
| Kotlin | 2.2.10 |
| Compose BOM | 2026.02.01 |
| compileSdk | **37** |
| targetSdk | 36 |
| minSdk | 26 (Android 8.0) |
| Java 소스/타깃 호환 | 11 |
| 패키지명(applicationId) | `com.moadok.app` |

## 로컬 실행 방법 (Windows)

1. **Android Studio → Clone Repository** (시작 화면의 *Clone Repository*, 또는 *File → New → Project from Version Control*)
   URL에 `https://github.com/Yu-moadok-team/moadok-android`을 넣고 Clone 합니다.
2. **develop 브랜치 확인**: 오른쪽 아래(또는 상단)의 브랜치 이름을 눌러 `develop`인지 확인합니다.
   `main`이면 *Remote Branches → origin/develop → Checkout* 으로 바꿉니다.
3. **Gradle Sync**: 프로젝트를 열면 자동으로 시작됩니다. 안 되면 툴바의 코끼리 아이콘(*Sync Project with Gradle Files*)을 누릅니다.
   `local.properties`는 Sync 때 자동 생성됩니다(git 제외 대상).
4. **에뮬레이터 실행**: *Device Manager*에서 가상 기기를 만들고(시스템 이미지는 **Google Play** 표시가 있는 것 권장 — Google 로그인 테스트에 필요), 실행 구성 `app`을 선택해 ▶ Run 합니다.

> 에뮬레이터에서 PC의 로컬 서버에 접속하는 주소는 **`http://10.0.2.2:8080`** 입니다.
> (에뮬레이터 안에서 `localhost`는 에뮬레이터 자신을 가리킵니다.)

명령줄 빌드 (PowerShell, 프로젝트 폴더에서):

```powershell
.\gradlew.bat assembleDebug    # 디버그 APK 빌드
.\gradlew.bat test             # 단위 테스트
```

Android Studio 밖의 PowerShell에서 `JAVA_HOME` 관련 에러가 나면 내장 JDK를 지정한 뒤 실행합니다. (Android Studio 하단 *Terminal* 탭에서 실행해도 됩니다)

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

### 비밀 값 관리

Google OAuth 클라이언트 ID, 서버 주소 등 키·비밀 값은 **커밋하지 않습니다.**
`local.properties`(git 제외 대상)에 넣고 팀 내부 채널로 공유합니다. 서명 키(`*.jks`, `*.keystore`)도 커밋하지 않습니다.

## 알아두기

- **AAR metadata / compileSdk 관련 빌드 에러**
  (`Dependency ... requires libraries and applications that depend on it to compile against version 37 ...` 등)
  → *Tools → SDK Manager → SDK Platforms* 에서 **Android API 37**을 설치한 뒤 다시 Sync 합니다.
- **Google 로그인·Gmail 연동은 PC마다 SHA-1 등록이 필요합니다.**
  디버그 서명 키(`%USERPROFILE%\.android\debug.keystore`)가 PC마다 달라서, 각자 SHA-1을 Google Cloud Console의 Android OAuth 클라이언트(패키지명 `com.moadok.app`)에 등록해야 합니다. 콘솔 권한이 없으면 SHA-1 값을 PM에게 전달해 주세요.
  ```powershell
  .\gradlew.bat signingReport
  ```
  출력에서 `Variant: debug` 아래의 `SHA1:` 값을 확인합니다.
- **Gmail 연동은 OAuth 테스트 모드입니다.**
  개발 기간에는 Google 검수를 받지 않은 테스트 모드를 쓰므로, **테스트에 쓸 Google 계정을 PM에게 알려 테스트 사용자로 등록**받아야 연동할 수 있습니다. 등록되지 않은 계정은 동의 화면에서 차단됩니다.
  (테스트 모드에서는 권한이 일정 기간 후 만료될 수 있어, 연동이 풀리면 다시 연동하면 됩니다.)
- 로컬 서버에 `http://`로 접속하려면 앱에 평문(HTTP) 통신 허용 설정(network security config)이 필요합니다. 설정할 때 `10.0.2.2` 등 개발용 주소로만 제한해 주세요.
- 실기기로 로컬 서버에 접속할 때는 `10.0.2.2` 대신 PC의 내부 IP(같은 Wi-Fi)를 사용합니다.

## 관련 문서

- **API 공통 규칙**: [API_CONVENTIONS.md](https://github.com/Yu-moadok-team/moadok-server/blob/develop/docs/API_CONVENTIONS.md) — URL·JSON·날짜·금액·null 규칙, 에러 응답 형식
- 기능명세서 `모아독_기능명세서_v0_4.xlsx`, 유스케이스·화면명세서 `모아독_유스케이스_기능_화면명세서_v0_3.docx`
- 기능 ID(`FN-xx`)·화면 ID(`SCR-xx`)·결정 사항(`D-xx`)은 위 명세서 기준입니다.

## 브랜치·커밋 규칙 요약

| 브랜치 | 용도 |
| --- | --- |
| `main` | 시연용. 주차 마감 때 `develop → main` PR로만 반영 |
| `develop` | 개발 통합 브랜치. 모든 작업 PR의 대상 |
| `feature/FN-xx-설명` | 기능 개발 (예: `feature/FN-08-manual-subscription`) |
| `fix/FN-xx-설명` | 버그 수정 (예: `fix/FN-11-calendar-icon`) |

- 작업 전 `develop` 최신화(`git pull`) → `develop`에서 브랜치 생성 → `develop`으로 PR → **같은 파트(FE) 팀원 1명 승인** 후 merge
- 커밋 메시지: `feat` / `fix` / `docs` / `refactor` / `test` / `chore` + 한국어 설명 (예: `feat: 구독 추가 화면 구현 (FN-08)`)
- 이슈·PR 제목에 기능명세서 FN 번호 표기

자세한 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)를 참고하세요.
