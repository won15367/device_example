# 기기 정보 관리 시스템

기기 정보를 등록하고 조회·삭제하는 웹 애플리케이션입니다.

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
cd device
```

```bash
# Windows
.\gradlew.bat bootRun

# Mac / Linux
sh gradlew bootRun
```

| 화면 | 주소 |
|---|---|
| 웹 화면 | http://localhost:8080 |
| H2 콘솔 | http://localhost:8080/h2-console |

H2 콘솔 접속 정보

- JDBC URL: `jdbc:h2:file:./data/devicedb`
- 사용자명: `sa`
- 비밀번호: 없음

## 주요 기능

- 기기 등록, 전체 목록 조회, 상세 조회, 삭제
- 필수 입력값 검증
- 중복 시리얼 번호 등록 방지
- 존재하지 않는 기기 조회·삭제 시 오류 응답
- API와 연동된 웹 화면
- ID로 기기 조회·삭제

## API 목록

| 기능 | Method | URL | 성공 | 실패 |
|---|---|---|---|---|
| 기기 등록 | POST | `/api/devices` | 201 | 400, 409 |
| 목록 조회 | GET | `/api/devices?page=0` | 200 | - |
| 상세 조회 | GET | `/api/devices/{id}` | 200 | 404 |
| 기기 삭제 | DELETE | `/api/devices/{id}` | 204 | 404 |

등록 요청 예시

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

상태값은 과제에 정해져 있지 않아 다음과 같이 정했습니다.

| 값 | 의미 |
|---|---|
| `ACTIVE` | 사용 중 |
| `INACTIVE` | 미사용 |
| `REPAIR` | 수리 중 |

API 호출 예시는 `requests.http`에 있으며, VS Code의 REST Client 확장으로 실행할 수 있습니다.

## 프로젝트 구조

```
src/main/java/com/example/device
├─ DeviceApplication.java
├─ controller   요청 접수와 응답
├─ dto          등록 요청 데이터와 검증 규칙
├─ entity       DB 테이블과 연결되는 클래스
├─ exception    예외와 공통 오류 응답
├─ repository   DB 접근
└─ service      중복 검사 등 업무 규칙

src/main/resources
├─ application.properties
└─ static/index.html
```

## 개발 과정에서 발생한 문제와 해결 방법

### 1. Spring Initializr에서 Spring Boot 3.x를 선택할 수 없음

- **문제:** 과제 조건은 3.x이지만 start.spring.io에서는 4.x만 선택할 수 있었습니다.
- **원인:** 3.x의 무료 지원이 종료되어 선택 목록에서 제외되어 있었습니다.
- **해결:** 4.x로 프로젝트를 생성한 뒤 `build.gradle`의 버전을 3.5.16으로, Gradle Wrapper를 8.14.3으로 변경했습니다.

### 2. 모든 클래스가 한 패키지에 있어 역할을 구분하기 어려움

- **문제:** 파일이 늘어나면서 각 클래스의 역할을 알아보기 어려워졌습니다.
- **원인:** 모든 클래스를 `com.example.device`에 만들었습니다.
- **해결:** 역할에 따라 계층별 패키지로 분리하고, 기능이 이전과 같이 동작하는지 확인했습니다.

### 3. 기기가 많아지면 목록 조회가 느려질 수 있음

- **문제:** 기기 수가 늘어나면 조회가 느려지고 화면에서 보기도 어렵습니다.
- **원인:** `findAll()`이 모든 기기를 한 번에 조회했습니다.
- **해결:** 최신 등록순으로 10개씩 조회하도록 페이징을 적용했습니다.


## AI 도구 활용

- **사용 도구:** Claude
- **활용 내용:** 구현 순서 안내, 백엔드와 웹 화면의 예제 코드, README 초안 작성
- **직접 수행한 내용:** 프로젝트 생성과 설정, 코드 적용, API 호출 테스트, DB 저장 확인, 패키지 구조 개선, Git 형상관리

