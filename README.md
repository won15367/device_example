# 기기 정보 관리 시스템

기기 정보를 등록하고 조회·검색·수정·삭제하는 웹 애플리케이션입니다.

## 개발 환경

| 구분 | 사용 기술 |
|---|---|
| IDE | Visual Studio Code |
| Language | Java 17 |
| Framework | Spring Boot 3.5.16 |
| Build Tool | Gradle 8.14.3 |
| Database | H2 (파일 저장 방식) |
| ORM | Spring Data JPA |
| Frontend | HTML / CSS / JavaScript |

## 실행 방법

JDK 17이 필요합니다.

```bash
git clone https://github.com/won15367/device_example
cd device_example
```

```bash
# Windows
.\gradlew.bat bootRun

# Mac / Linux
sh gradlew bootRun
```

JAR 파일로 실행 (프로젝트 폴더에서 실행)

```bash
.\gradlew.bat clean bootJar
java -jar build/libs/device-1.2.0.jar
```

스케줄러를 1분마다 실행하는 테스트 환경

```bash
.\gradlew.bat bootRun --args="--spring.profiles.active=dev"
```

| 화면 | 주소 |
|---|---|
| 기기 목록 | http://localhost:8080 |
| 기기 등록 | http://localhost:8080/create.html |
| H2 콘솔 | http://localhost:8080/h2-console |

H2 콘솔 접속 정보

- JDBC URL: `jdbc:h2:file:./data/devicedb`
- 사용자명: `sa`
- 비밀번호: 없음

## 주요 기능

- 기기 등록, 목록 조회(10개씩 페이징), 상세 조회, 수정, 삭제
- 기기명 또는 시리얼 번호 검색, 상태별 필터링
- 기기 상태 변경
- 필수 입력값과 요청 형식 검증
- 등록·수정 시 중복 시리얼 번호 방지
- 존재하지 않는 기기 접근 시 오류 응답
- API 요청 결과와 오류 원인 로그
- 30일 이상 수정되지 않은 기기를 매일 오전 2시에 자동 비활성화
- 목록, 등록, 상세·수정으로 나눈 웹 화면

## API 목록

| 기능 | Method | URL | 성공 | 실패 |
|---|---|---|---|---|
| 기기 등록 | POST | `/api/devices` | 201 | 400, 409 |
| 목록·검색 | GET | `/api/devices?keyword=&status=&page=0` | 200 | 400 |
| 상세 조회 | GET | `/api/devices/{id}` | 200 | 400, 404 |
| 기기 수정 | PUT | `/api/devices/{id}` | 200 | 400, 404, 409 |
| 기기 삭제 | DELETE | `/api/devices/{id}` | 204 | 400, 404 |

- `keyword`: 기기명 또는 시리얼 번호에 포함된 검색어 (대소문자 구분 없음)
- `status`: `ACTIVE`, `INACTIVE`, `REPAIR`
- 검색 조건이 없으면 전체 목록을 조회하고, 둘 다 있으면 모두 만족하는 기기를 조회합니다.

등록·수정 요청 예시

```json
{
  "deviceName": "테스트폰",
  "serialNumber": "SN-001",
  "modelName": "M-100",
  "status": "ACTIVE"
}
```

오류 응답 예시

```json
{ "message": "이미 등록된 시리얼 번호입니다: SN-001" }
```

기기 상태

| 값 | 의미 |
|---|---|
| `ACTIVE` | 정상 |
| `INACTIVE` | 비활성 |
| `REPAIR` | 수리 중 |

API 호출 예시는 `requests.http`에 있으며, VS Code의 REST Client 확장으로 실행할 수 있습니다. Postman에서는 `postman/device-api.postman_collection.json`을 가져와 실행합니다.

## 프로젝트 구조

```
src/main/java/com/example/device
├─ DeviceApplication.java
├─ config       API 요청 로그 필터
├─ controller   요청 접수와 응답
├─ dto          등록·수정 요청 데이터와 검증 규칙
├─ entity       DB 테이블과 연결되는 클래스
├─ exception    예외와 공통 오류 응답
├─ repository   DB 접근
├─ scheduler    미사용 기기 자동 비활성화
└─ service      중복 검사 등 업무 규칙

src/main/resources
├─ application.properties        기본(운영) 설정
├─ application-dev.properties    테스트 환경 설정
└─ static
   ├─ index.html    목록, 검색, 상태 변경
   ├─ create.html   등록
   ├─ detail.html   상세 조회, 수정, 삭제
   ├─ common.js     공통 코드
   └─ style.css     공통 스타일

docs/issue-report.md    2일 차 운영 이슈 분석
docs/day3-report.md     3일 차 장애 분석, 스케줄러, 배포
requests_day3.http      3일 차 이슈 재현 요청
postman/                Postman 테스트 모음
```

## 브랜치 전략 (Git Flow)

| 브랜치 | 용도 |
|---|---|
| `main` | 배포 기준. 검증이 끝난 버전만 병합하고 태그를 붙임 |
| `develop` | 완성된 기능을 모으는 통합 브랜치 |
| `feature/*` | 기능 단위 개발. 완료하면 `develop`에 병합 |
| `release/*` | 배포 전 최종 검증과 문서 정리. 완료하면 `main`과 `develop`에 병합 |
| `hotfix/*` | 배포된 버전의 긴급 수정. `main`에서 만들고 `main`과 `develop`에 병합 |

| feature 브랜치 | 작업 내용 |
|---|---|
| `feature/device-update` | 수정 API, 시리얼 번호 중복 검사 |
| `feature/device-search` | 검색과 상태 필터 API |
| `feature/device-ui` | 페이지별 웹 화면 |
| `feature/logging` | 로그, 잘못된 요청값 오류 응답 |
| `feature/device-scheduler` | 수정일 컬럼, 미사용 기기 비활성화 스케줄러 |
| `feature/operation-logging` | 주요 API 처리 결과와 서버 오류 로그 |

병합할 때 `--no-ff`를 사용해 어떤 커밋이 어느 기능의 작업인지 이력에 남겼습니다.

## 사용한 개발 도구

| 도구 | 활용 방법 |
|---|---|
| Postman | 정상·비정상 요청의 상태 코드와 응답을 자동 검사로 확인 |
| DBeaver | SQL로 기기를 조회하고 수정 API 호출 후 DB 변경 확인 |
| VS Code 디버거 | 중단점에서 변수값과 예외 처리 흐름 확인 |
| 로그 | 요청 주소, 상태 코드, 처리 시간과 오류 원인 확인 |
| JUnit | 이슈 수정, 롤백, 스케줄러 예외 상황을 자동으로 확인 |

H2 파일 DB는 한 번에 한 프로그램만 열 수 있습니다. DBeaver로 연결할 때는 앱을 종료하고, 앱을 실행할 때는 DBeaver 연결을 해제합니다.

운영 이슈 분석은 [2일 차 문서](docs/issue-report.md)와 [3일 차 문서](docs/day3-report.md)에 정리했습니다.

## 개발 과정에서 발생한 문제와 해결 방법

### 1. Spring Initializr에서 Spring Boot 3.x를 선택할 수 없음

- **문제:** 과제 조건은 3.x이지만 start.spring.io에서는 4.x만 선택할 수 있었습니다.
- **원인:** 3.x의 무료 지원이 종료되어 선택 목록에서 제외되어 있었습니다.
- **해결:** 4.x로 프로젝트를 생성한 뒤 `build.gradle`의 버전을 3.5.16으로, Gradle Wrapper를 8.14.3으로 변경했습니다. 실제 운영 서비스라면 보안 패치를 받을 수 있도록 4.x 업그레이드를 검토해야 합니다.

### 2. 모든 클래스가 한 패키지에 있어 역할을 구분하기 어려움

- **문제:** 파일이 늘어나면서 각 클래스의 역할을 알아보기 어려워졌습니다.
- **원인:** 모든 클래스를 `com.example.device`에 만들었습니다.
- **해결:** 역할에 따라 계층별 패키지로 분리하고, 기능이 이전과 같이 동작하는지 확인했습니다.

### 3. 기기가 많아지면 목록 조회가 느려질 수 있음

- **문제:** 기기 수가 늘어나면 조회가 느려지고 화면에서 보기도 어렵습니다.
- **원인:** `findAll()`이 모든 기기를 한 번에 조회했습니다.
- **해결:** 최신 등록순으로 10개씩 조회하도록 페이징을 적용했습니다.

### 4. 한 페이지에 기능이 많아 화면과 코드를 보기 어려움

- **문제:** 수정과 검색을 추가하자 `index.html` 하나에 모든 기능이 섞였습니다.
- **원인:** 새 기능을 계속 같은 페이지에 추가했습니다.
- **해결:** 목록, 등록, 상세·수정 페이지로 나누고 공통 코드는 `common.js`로 분리했습니다.

### 5. DBeaver에서 H2 파일을 열 수 없음

- **문제:** `The write format 3 is larger than the supported format 2` 오류가 발생했습니다.
- **원인:** 앱은 H2 2.3.232를, DBeaver 드라이버는 2.1.210을 사용해 DB 파일 형식을 읽지 못했습니다.
- **해결:** DBeaver의 드라이버를 프로젝트와 같은 2.3.232로 교체했습니다.

## AI 도구 활용

- **사용 도구:** Claude
- **활용 내용:** 구현 순서 안내, 백엔드와 웹 화면 코드 작성, Postman 테스트 모음과 JUnit 테스트 작성, 오류 원인 분석 보조, 문서 초안 작성
- **직접 수행한 내용:** 프로젝트 생성과 설정, 코드 적용, 오류 재현과 로그 확인, VS Code 디버깅, Postman·DBeaver 실행과 결과 확인, 패키지 구조·페이징·화면 분리 제안, Git Flow에 따른 브랜치 관리, 스케줄러 실행과 DB 변경 확인, JAR 실행과 포트 충돌 해결

