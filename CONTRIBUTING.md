# 기여 가이드 (moadok-android)

모아독 팀의 협업 규칙입니다. 이 저장소는 **프론트엔드(FE, Android) 파트** 저장소입니다.

## 1. 브랜치 전략

```
main ← develop ← feature/FN-xx-설명
               ← fix/FN-xx-설명
```

| 브랜치 | 설명 | 규칙 |
| --- | --- | --- |
| `main` | 시연용 안정 버전 | 직접 push 금지. **주차 마감 때 `develop → main` PR로만 반영** (PM 진행) |
| `develop` | 개발 통합 브랜치 | 직접 push 금지. 모든 작업 PR의 대상 |
| `feature/FN-xx-설명` | 기능 개발 | `develop`에서 분기, 작업 후 `develop`으로 PR |
| `fix/FN-xx-설명` | 버그 수정 | `develop`에서 분기, 작업 후 `develop`으로 PR |

### 브랜치 이름

- 형식: `feature/FN-xx-설명`, `fix/FN-xx-설명`
- `FN-xx`는 기능명세서의 기능 ID, 설명은 **영문 소문자 + 하이픈(kebab-case)** 으로 짧게 씁니다.
- 예시: `feature/FN-08-manual-subscription`, `fix/FN-11-calendar-icon`
- 특정 기능과 무관한 작업(초기 세팅, 공통 설정 등)은 `feature/setup-설명`처럼 FN 번호 없이 만듭니다.

### 작업 흐름

**작업을 시작하기 전에 항상 `develop`을 최신으로 받는 습관**을 들여 주세요. 충돌의 대부분은 오래된 `develop`에서 브랜치를 따서 생깁니다.

```powershell
# 1. develop 최신화 후 브랜치 생성
git checkout develop
git pull origin develop
git checkout -b feature/FN-08-manual-subscription

# 2. 작업 후 커밋
git add .
git commit -m "feat: 구독 추가 화면 구현 (FN-08)"

# 3. PR 올리기 전에 develop 변경 반영 (충돌은 내 브랜치에서 해결)
git pull origin develop

# 4. 원격에 올리고 develop으로 PR 생성
git push origin feature/FN-08-manual-subscription
```

- 머지된 브랜치는 삭제합니다.
- 다음 작업은 다시 1번(`develop` 최신화)부터 시작합니다.

## 2. 커밋 메시지

### 형식

```
<type>: <한국어 설명> (FN-xx)
```

- 설명은 **한국어**로, 무엇을 했는지 간결하게 씁니다. 마침표는 붙이지 않습니다.
- 관련 기능이 있으면 끝에 `(FN-xx)`를 붙입니다.

### type

| type | 용도 | 예시 |
| --- | --- | --- |
| `feat` | 새 기능 | `feat: 구독 추가 화면 구현 (FN-08)` |
| `fix` | 버그 수정 | `fix: 캘린더 월 전환 시 결제일 아이콘 누락 수정 (FN-11)` |
| `docs` | 문서 수정 | `docs: README 실행 방법 보완` |
| `refactor` | 동작 변화 없는 코드 개선 | `refactor: 구독 관련 공통 로직 분리` |
| `test` | 테스트 추가·수정 | `test: 파티 분담금 계산 테스트 추가 (FN-17)` |
| `chore` | 빌드·설정·의존성 등 기타 | `chore: 의존성 버전 업데이트` |

## 3. 이슈

- 작업 시작 전 이슈를 만들고 담당자를 지정합니다.
- 템플릿: **기능 요청**(FN 단위 작업), **버그 리포트**
- **제목에 FN 번호를 표기합니다.** 예) `[FEAT] FN-08 구독 수동 등록`, `[BUG] FN-11 월 전환 시 아이콘 누락`

## 4. Pull Request

- **대상 브랜치는 항상 `develop`** 입니다. (`main`으로의 PR은 주차 마감 때 `develop → main`만)
- **제목에 FN 번호를 표기합니다.** 커밋 메시지 형식을 따릅니다. 예) `feat: 구독 추가 화면 구현 (FN-08)`
- PR 템플릿의 항목(관련 FN 번호, `closes #이슈번호`, 작업 내용, 테스트 방법 등)을 채웁니다.
- **같은 파트(프론트엔드(FE, Android)) 팀원 1명 승인** 후 merge 합니다. 승인 없이 merge 하지 않습니다.
- PR 하나에는 기능 하나(FN 하나)를 담는 것을 원칙으로 합니다.
- 리뷰 코멘트는 반영하거나 답글로 이유를 남긴 뒤 해결 처리합니다.
- `closes #이슈번호`는 PR이 **저장소 기본 브랜치**에 merge 될 때 이슈를 자동으로 닫습니다. 기본 브랜치가 `main`이면 `develop` PR merge 후에도 이슈가 열려 있으니 직접 닫아 주세요.

## 5. 기타

- 키·비밀번호·토큰 등 비밀 값과 개인정보(실제 메일 원문 포함)는 절대 커밋하지 않습니다. (`local.properties`, 서명 키 `*.jks`·`*.keystore`는 git 제외 대상)
- 명세와 다르게 구현해야 하면 PM에게 먼저 공유하고, 기능명세서 「변경 이력」에 기록합니다.
- 커밋할 때 나오는 `LF will be replaced by CRLF` 같은 줄바꿈 경고는 무시해도 됩니다. (`.gitattributes`로 관리)
