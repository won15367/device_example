# 3일 차: 운영 장애 분석, 스케줄러, 배포

2일 차 버전(`v1.1.0`)에서 운영 이슈를 재현하고 수정해 `v1.1.1`로 긴급 배포한 뒤, 스케줄러와 운영 로그를 추가해 `v1.2.0`으로 배포했다.

## 1. 운영 이슈 분석

이슈 재현에 사용한 요청은 `requests_day3.http`에 있다.

### 이슈 1. 시리얼 번호를 유지해도 중복 오류 발생

**재현 방법**

현재 코드는 2일 차에 자신을 제외하고 중복을 검사하도록 구현해 문제가 없었다.
원인을 확인하기 위해 중복 검사를 `existsBySerialNumber(serial)`로 잠시 바꾸고, 시리얼 번호를 유지한 채 수정했다.

**API 응답과 로그**

```
WARN  GlobalExceptionHandler : 시리얼 번호 중복: 이미 등록된 시리얼 번호입니다: SN-D3-A
INFO  RequestLoggingFilter   : PUT /api/devices/577 -> 409
```

**디버거로 확인한 값**

`DeviceService.update()`의 중복 검사에 중단점을 걸고 조사식으로 두 조건을 비교했다.

| 조사식 | 값 | 의미 |
|---|---|---|
| `device.getSerialNumber()` | `"SN-D3-A"` | DB에 저장된 번호 |
| `serial` | `"SN-D3-A"` | 요청한 번호 |
| `repository.existsBySerialNumber(serial)` | `true` | 자기 자신도 중복으로 판단 |
| `repository.existsBySerialNumberAndIdNot(serial, id)` | `false` | 자신을 제외하면 중복 없음 |

**원인과 조치**

- 원인: 중복을 검사할 때 수정하려는 기기 자신도 포함했다.
- 조치: 자신을 제외한 다른 기기만 검사하는 `existsBySerialNumberAndIdNot`을 사용한다. 확인 후 코드를 되돌렸고, 같은 문제가 다시 생기지 않도록 JUnit 테스트를 추가했다.
- 결과: 자기 번호를 유지하면 200, 다른 기기의 번호로 수정하면 409를 반환한다.
- DB 확인: 중복 오류로 거부된 뒤에도 기기명과 시리얼 번호가 기존 값 그대로였다.

### 이슈 2. 잘못된 상태값 전달

**재현 방법**

수정 API에 허용되지 않은 상태값을 보냈다.

| 요청한 상태값 | 수정 전 | 수정 후 |
|---|---|---|
| `"BROKEN"` | 400 | 400 |
| `1` | **200, `INACTIVE`로 변경됨** | 400 |
| `"1"` | 확인하지 않음 | 400 |

**로그 (수정 전)**

```
INFO  DeviceService        : 기기 수정: id=641, serial=SN-D3-A -> SN-D3-A, status=ACTIVE -> INACTIVE
INFO  RequestLoggingFilter : PUT /api/devices/641 -> 200
```

**디버거로 확인한 값**

- 수정 전: `DeviceController.update()`에서 멈췄을 때 `request.status()`가 이미 `INACTIVE`였고, `ordinal`은 `1`이었다.
- 수정 후: Controller에 도달하지 않고 `GlobalExceptionHandler.handleUnreadable()`에서 멈췄다.

**원인과 조치**

- 원인: JSON을 Java 객체로 변환하는 Jackson이 숫자를 enum의 순서로 해석했다. `DeviceStatus`에서 `1`은 `INACTIVE`이다.
- 조치: `spring.jackson.deserialization.fail-on-numbers-for-enums=true`를 추가했다.
- 결과: 변환 단계에서 거부되어 Service가 실행되지 않고, DB의 상태도 바뀌지 않는다.
- DB 확인: 수정 후 숫자 상태값을 보내도 상태가 `ACTIVE`로 유지됐다.

### 이슈 3. 기기 삭제 후 화면과 DB의 데이터 불일치

**재현 방법**

목록을 탭 두 개에 열고, 한 탭에서 기기를 삭제했다. 다른 탭에는 삭제한 기기가 그대로 보였다.

**원인과 조치**

- 원인: 삭제한 탭은 목록 페이지로 이동하며 다시 조회하지만, 다른 탭은 이전 조회 결과를 계속 표시한다. API와 DB의 삭제 처리는 정상이었다.
- 조치: 탭이 다시 보일 때(`visibilitychange`) 목록을 다시 조회하도록 했다. 검색 조건과 페이지는 유지된다.

**조치 후 로그**

```
DELETE /api/devices/514 -> 204
GET /api/devices -> 200    (삭제한 탭이 목록으로 이동)
GET /api/devices -> 200    (다른 탭으로 돌아옴)
```

- 다른 탭으로 돌아가면 새로고침하지 않아도 삭제한 기기가 사라졌고, DBeaver에서도 삭제된 것을 확인했다.
- 한계: 실시간 반영은 아니다. 창 두 개를 나란히 띄우면 탭이 가려지지 않아 다시 조회하지 않는다.

## 2. 트랜잭션

### `@Transactional`의 역할과 적용 위치

여러 DB 작업을 하나로 묶어, 모두 성공하면 확정(commit)하고 실패하면 모두 취소(rollback)한다.
중복 검사와 저장처럼 함께 처리할 작업이 모여 있는 Service에 적용했다.

| 위치 | 설정 | 이유 |
|---|---|---|
| `DeviceService` 클래스 | `@Transactional(readOnly = true)` | 조회를 기본값으로 사용 |
| 등록·수정·삭제·비활성화 메서드 | `@Transactional` | 데이터를 변경하므로 쓰기 허용 |

### 예외 발생 시 처리

기본적으로 `RuntimeException`과 `Error`가 메서드 밖으로 나가면 롤백하고, 그 외의 예외(checked exception)는 롤백하지 않는다.
`DeviceNotFoundException`과 `DuplicateSerialException`은 `RuntimeException`이므로 롤백 대상이다.

### 롤백 확인

`TransactionRollbackTest`에서 DB를 수정한 직후 예외를 발생시키는 테스트용 서비스로 비교했다.

| 구분 | UPDATE 실행 | 예외 발생 후 DB |
|---|---|---|
| `@Transactional` 있음 | 실행됨 | 원래 값으로 롤백 |
| `@Transactional` 없음 | 실행됨 | 변경된 값이 남음 |

실제 `DeviceService`에서 롤백을 재현한 것은 아니며, 같은 `@Transactional`이 적용되어 있다.

## 3. JUnit 테스트

실제 데이터에 영향을 주지 않도록 테스트는 메모리 DB를 사용한다(`application-test.properties`).

| 테스트 클래스 | 확인 내용 | 실행 수 |
|---|---|---|
| `DeviceApiTest` | 정상 수정, 시리얼 번호 유지, 중복 번호, 잘못된 상태값, 없는 ID, 삭제 후 DB | 12 |
| `TransactionRollbackTest` | 트랜잭션 적용 여부에 따른 롤백 | 2 |
| `UnusedDeviceSchedulerTest` | 정상 처리와 예외 상황 | 5 |
| `ServerErrorTest` | 500 응답에 내부 정보가 노출되지 않는지 | 1 |
| `DeviceApplicationTests` | 애플리케이션 설정이 정상적으로 로드되는지 | 1 |

이슈 1의 잘못된 중복 검사로 바꾸고 실행하면 테스트가 실패하고, 되돌리면 통과하는 것을 확인했다.
수정 후에는 전체 JUnit 테스트와 2일 차 Postman 테스트를 다시 실행해 기존 기능을 확인했다.

## 4. 스케줄러

30일 이상 수정되지 않은 기기를 `INACTIVE`로 바꾼다.

### 구현

1. 기준 시각(현재 - 30일) 이전에 수정된 기기의 ID를 조회한다.
2. 한 대씩 별도의 트랜잭션으로 비활성화한다. 바꾸기 직전에 조건을 다시 확인한다.
3. 대상, 성공, 건너뜀, 실패 건수를 로그에 남긴다.

마지막 수정일을 저장하기 위해 `updated_at` 컬럼을 추가하고, 기존 기기는 등록일로 채웠다.
과제에 상태 조건이 없어 수리 중(`REPAIR`)인 기기도 대상에 포함했다.

| 설정 | 실행 주기 |
|---|---|
| 운영 (`application.properties`) | `0 0 2 * * *`, 매일 오전 2시 |
| 테스트 환경 (`application-dev.properties`) | `0 * * * * *`, 1분마다 |
| JUnit (`application-test.properties`) | `-`, 자동 실행 안 함 |

### 실행 결과

DBeaver에서 A의 수정일은 30일 이전, B의 수정일은 30일 이내로 바꾸고 1분 간격으로 실행했다.

```
21:52:00 미사용 기기 비활성화 시작: 기준 시각=2026-11-30T21:52:00
21:52:00 미사용 기기 비활성화 완료: 대상=1건, 성공=1건, 건너뜀=0건, 실패=0건
21:53:00 미사용 기기 비활성화 시작: 기준 시각=2026-11-30T21:53:00
21:53:00 미사용 기기 비활성화 완료: 대상=0건, 성공=0건, 건너뜀=0건, 실패=0건
```

DB에서 A만 `INACTIVE`로 바뀐 것을 확인했다. 두 번째 실행은 대상이 없어도 정상 종료됐다.

### 예외 상황

DB 조회 오류와 일부 처리 오류는 가짜 객체(Mock)로 발생시켜 확인했다.

| 상황 | 처리 방식 | 개선 방향 |
|---|---|---|
| 처리 대상 없음 | 0건으로 기록하고 정상 종료 | - |
| DB 조회 오류 | ERROR 로그를 남기고 종료, 다음 실행 때 다시 시도 | 재시도, 관리자 알림 |
| 일부 처리 오류 | 실패한 기기만 롤백하고 나머지는 계속 처리 | 실패 건수에 따른 알림 |
| 중복 실행 | 바꾸기 직전에 조건을 다시 확인해 이미 처리된 기기는 건너뜀 | 서버가 여러 대면 ShedLock 적용 |

### 추가 학습

**fixedRate, fixedDelay, cron**

| 방식 | 기준 | 적합한 작업 |
|---|---|---|
| `fixedRate` | 이전 실행의 **시작**부터 일정 간격 | 일정한 주기로 상태 확인 |
| `fixedDelay` | 이전 실행이 **끝난 후** 일정 간격 | 앞 작업이 끝난 뒤 쉬었다 실행할 작업 |
| `cron` | 지정한 날짜와 시각 | 매일 오전 2시 같은 정기 작업 |

**스케줄러와 일반 API 호출**

| 구분 | API | 스케줄러 |
|---|---|---|
| 실행 시작 | 사용자의 요청 | 정해진 시각 |
| 결과 확인 | HTTP 응답 | 응답받을 사용자가 없어 로그로 확인 |
| 실패 시 | 사용자가 다시 요청 | 다음 실행이나 재시도 필요 |

**스케줄러에 트랜잭션을 적용하는 이유**

처리 중 오류가 나도 데이터가 일부만 변경된 상태로 남지 않게 하기 위해서다.
전체를 한 트랜잭션으로 묶으면 한 대의 오류로 모두 롤백될 수 있어, 기기마다 트랜잭션을 나눴다.

**서버가 여러 대인 경우**

서버마다 스케줄러가 있어 같은 작업이 동시에 실행된다. 불필요한 DB 작업이 늘고, 알림 발송처럼 반복하면 안 되는 작업은 여러 번 처리될 수 있다.

- **분산 락:** 서버가 작업을 실행하기 전에 여러 서버가 공유하는 DB나 Redis에 잠금을 요청하고, 잠금을 얻은 서버만 작업하는 방법이다. 잠금 확인과 기록을 한 번에 처리해 두 서버가 동시에 잠금을 얻지 못하게 한다.
- **ShedLock:** Spring 스케줄러에 분산 락을 적용하는 라이브러리다. 잠금을 얻지 못한 서버는 기다리지 않고 그 실행을 건너뛴다. 서버가 멈춰도 잠금이 계속 남지 않도록 최대 유지 시간을 정한다.

## 5. 운영 로그

| 레벨 | 사용 기준 | 예시 |
|---|---|---|
| INFO | 정상적인 요청과 완료 | `기기 등록 완료: deviceId=737` |
| WARN | 잘못된 요청, 서버는 정상 | 중복 시리얼 번호, 없는 ID, 잘못된 입력값 |
| ERROR | 확인이 필요한 서버 문제 | 예상하지 못한 오류, 스케줄러 처리 실패 |

과제 예시는 없는 기기의 수정 실패를 ERROR로 기록하지만, 요청이 잘못된 것이고 서버는 정상이므로 WARN을 사용했다. ERROR를 실제 장애에만 사용하면 문제를 빨리 찾을 수 있다.

```
INFO  [io-8080-exec-10] DeviceService          : 기기 등록 요청: serialNumber=log_test01
WARN  [io-8080-exec-10] GlobalExceptionHandler : 시리얼 번호 중복: 이미 등록된 시리얼 번호입니다: log_test01
INFO  [io-8080-exec-10] RequestLoggingFilter   : POST /api/devices -> 409 (6ms)
```

- **완료 시점:** `flush()`로 UPDATE와 DELETE를 실행한 뒤 완료 로그를 남긴다.
- **중복 방지:** API 실패 원인은 `GlobalExceptionHandler`에서만 기록하고, SQL은 `dev`와 JUnit에서만 출력한다.
- **정보 노출 방지:** 요청 전체가 아닌 필요한 값만 기록하고, 예상하지 못한 오류의 상세 내용은 응답에 포함하지 않는다.

## 6. JAR 빌드와 실행

```powershell
.\gradlew.bat clean bootJar
java -jar build/libs/device-1.2.0.jar
```

DB 파일의 위치가 `./data`이므로 프로젝트 폴더에서 실행해야 한다.
앱을 종료하고 다시 실행한 뒤에도 등록한 기기가 남아 있는 것을 확인했다.

### 포트 충돌

**재현:** 앱이 8080 포트를 사용하는 상태에서 앱을 하나 더 실행했다.
같은 DB 파일을 열면 H2 파일 잠금 오류가 먼저 날 수 있어, 두 번째 앱은 메모리 DB를 사용했다.

```powershell
java -jar build/libs/device-1.2.0.jar "--spring.datasource.url=jdbc:h2:mem:porttest"
```

```
Web server failed to start. Port 8080 was already in use.
```

**포트를 사용하는 프로세스 확인**

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object LocalPort, OwningProcess
Get-Process -Id 53864
```

**조치**

| 방법 | 명령 |
|---|---|
| 포트 변경 | 실행 명령에 `"--server.port=8081"` 추가 |
| 프로세스 종료 후 재실행 | `Stop-Process -Id 53864` |

두 방법 모두 정상 실행되는 것을 확인했다. 프로세스를 종료하기 전에는 이름을 확인해 다른 프로그램을 종료하지 않도록 한다.

## 7. Hotfix와 버전 관리

| 버전 | 브랜치 | 내용 |
|---|---|---|
| `v1.1.1` | `main` → `hotfix/1.1.1` → `main`, `develop` | 운영 이슈 수정, 테스트 추가 |
| `v1.2.0` | `develop` → `release/1.2.0` → `main`, `develop` | 스케줄러, 운영 로그 개선 |

변경 내역은 다음 명령으로 확인한다.

```powershell
git log --oneline --graph --all
git diff --stat v1.1.0 v1.1.1
```

**긴급 수정 시 `develop`이 아닌 `main`에서 브랜치를 생성하는 이유**

`develop`에는 마지막 배포 이후 추가된, 아직 배포되지 않은 기능이 있을 수 있다. 현재 배포된 코드인 `main`을 기준으로 해야 필요한 수정만 배포할 수 있다.

**`main`의 수정 사항을 `develop`에도 반영하는 이유**

반영하지 않으면 다음 버전에 hotfix의 수정 사항이 빠져, 이미 해결한 오류가 다시 발생할 수 있다.

**이전 버전으로 복구하기 전에 확인할 사항**

- 돌아갈 버전의 태그와 JAR 파일
- DB 구조가 이전 버전의 코드와 호환되는지
- 데이터 백업 여부와 백업 이후 변경된 데이터
- 버전별 설정의 차이
- 복구 후 주요 기능이 정상 동작하는지

`v1.1.1`은 DB 구조를 바꾸지 않았다. `v1.2.0`은 `updated_at` 컬럼을 추가했지만 null을 허용하므로 `v1.1.1`의 코드로도 저장할 수 있을 것으로 예상한다. 다만 그동안 등록된 기기는 수정일이 비어 있어, 다시 `v1.2.0`으로 올릴 때 값을 채워야 한다.

## 8. 어려웠던 점과 해결 방법

### 수정한 화면이 실행한 앱에 반영되지 않음

- **문제:** `index.html`을 수정했는데 브라우저에는 이전 파일이 표시됐다.
- **원인:** VS Code를 다시 시작하자 해결되어, 이전에 실행한 앱이 계속 응답한 것으로 추정한다. 프로세스를 직접 확인하지는 못했다.
- **해결:** 앱을 다시 실행하기 전에 이전 앱을 종료하고, 8080 포트를 사용하는 프로세스를 확인한다.

### 기존 데이터가 있는 테이블에 컬럼 추가

- **문제:** 기존 기기에는 마지막 수정일이 없었다.
- **원인:** `ddl-auto=update`는 컬럼을 추가하지만 기존 데이터의 값은 채우지 않는다.
- **해결:** null을 허용하는 컬럼으로 추가한 뒤 SQL로 등록일을 넣었다. 작업 전에는 DB 파일을 백업했다.

```sql
UPDATE device SET updated_at = created_at WHERE updated_at IS NULL;
```
