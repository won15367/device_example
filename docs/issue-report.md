# 운영 이슈 분석

기능을 개발하며 발견한 문제의 재현, 원인, 조치 과정을 정리했다.
각 상황의 "추가 확인"은 조치가 끝난 뒤 처리 코드를 임시로 제거해 그 코드의 역할을 확인한 실험이다. 확인 후 코드는 원래대로 되돌렸다.

## 상황 1. 중복 시리얼 번호로 수정

### 오류 재현 방법
1. 기기 A(`SN-A01`)와 기기 B(`SN-B01`, ID는 258)를 등록한다.
2. `PUT /api/devices/258`로 B의 시리얼 번호를 `SN-A01`로 수정한다.

### 확인한 로그 및 디버깅 내용
수정 전 로그: UPDATE를 실행한 뒤 DB가 unique 제약 위반(23505)으로 거부했다.

```
update device set device_name=?,model_name=?,serial_number=?,status=? where id=?
SQL Error: 23505, SQLState: 23505
Unique index or primary key violation: ... VALUES ( /* 257 */ 'SN-A01' )
```

수정 전 응답: 409였지만 어떤 번호가 중복인지 알 수 없었다.

```json
{"message":"데이터 제약 조건에 위배됩니다. 시리얼 번호 중복을 확인해 주세요."}
```

수정 후 디버깅: `DeviceService.update()`에서 요청값 `serial`은 `SN-A01`,
기존 기기의 값은 `SN-B01`임을 확인했다. 중복 검사에서
`DuplicateSerialException`이 발생하고 `GlobalExceptionHandler`가 409로 변환했다.

### 오류 발생 원인
수정 API가 중복 여부를 확인하지 않고 UPDATE를 실행했다.
DB 제약으로 데이터는 보호됐지만, 응답에 중복된 번호가 나오지 않았다.

### 조치 내용 및 결과
- 자신을 제외한 기기의 시리얼 중복을 확인하는 `existsBySerialNumberAndIdNot` 추가
- 응답: 409, `이미 등록된 시리얼 번호입니다: SN-A01`
- UPDATE가 실행되지 않고 DB 오류 로그도 발생하지 않음
- 동시 요청에 대비해 DB의 unique 제약은 유지

### 추가 확인: 중복 검사와 DB 오류 처리가 모두 없는 경우
`DeviceService`의 중복 확인 코드와 `GlobalExceptionHandler`의 DB 제약 오류 처리를 함께 주석 처리하고 같은 요청을 보냈다.

- 로그에는 SQL 오류 23505가 남았지만, 웹 화면에는 "요청에 실패했습니다."라고만 표시됐다.
- Service의 중복 검사는 원인을 정확히 안내하고, DB 제약 오류 처리는 검사를 통과한 동시 요청까지 대비하는 역할임을 확인했다.

## 상황 2. 존재하지 않는 기기 접근

### 오류 재현 방법
1. `GET /api/devices/9999`로 없는 기기를 조회한다.
2. `PUT /api/devices/9999`로 없는 기기를 수정한다.

### 확인한 로그 및 디버깅 내용
수정 전: 404와 메시지는 반환했지만, 실패 원인을 남기는 로그 코드가 없었다.

수정 후 조회 요청의 로그:

```
WARN  GlobalExceptionHandler : 기기 조회 실패: 존재하지 않는 기기입니다. id=9999
INFO  RequestLoggingFilter   : GET /api/devices/9999 -> 404 (82ms)
```

### 오류 발생 원인
존재하지 않는 기기를 조회하면 DB는 오류 없이 빈 결과를 반환한다.
이를 `DeviceService.findById()`가 판단해 `DeviceNotFoundException`을 던진다.
SQL이 정상 실행되므로 별도 로그가 없으면 실패한 요청을 찾기 어렵다.

### 조치 내용 및 결과
- 예외 처리 시 요청한 ID를 WARN 로그로 기록
- `RequestLoggingFilter`를 추가해 API의 요청 주소, 상태 코드, 처리 시간을 기록
- 조회와 수정이 같은 `findById()`를 사용하므로 두 요청 모두 같은 방식으로 처리
- 응답: 404, `존재하지 않는 기기입니다. id=9999`

### 추가 확인: 없는 기기에 대한 예외 처리가 없는 경우
`findById()`에서 `DeviceNotFoundException`을 던지는 부분을 제거하고 없는 기기를 조회했다.

```
Hibernate: select ... from device d1_0 where d1_0.id=?
ERROR ... Request processing failed: java.util.NoSuchElementException: No value present
```

- SQL은 정상 실행됐고, 빈 결과에서 값을 꺼내다가 `NoSuchElementException`이 발생했다.
- 이 예외를 처리하는 핸들러가 없어 서버 오류로 기록됐고, 로그에 요청한 ID가 없어 원인을 찾기 어려웠다.
- 의미가 분명한 예외를 던져야 404와 원인을 함께 전달할 수 있음을 확인했다.

## 상황 3. 잘못된 요청값 전달

### 오류 재현 방법
1. 필수값 누락: `modelName` 없이 `POST /api/devices` 요청
2. 잘못된 ID 형식: `GET /api/devices/abc`
3. 잘못된 상태값: `GET /api/devices?status=BROKEN`

### 확인한 로그 및 디버깅 내용
수정 전 응답: 1번은 `모델명은 필수입니다.`를 반환했지만,
2번과 3번은 Spring 기본 응답이라 `message`가 없었다.

```json
{"timestamp":"2026-12-29T08:34:46.865+00:00","status":400,"error":"Bad Request","path":"/api/devices/abc"}
```

수정 후 로그:

```
WARN  GlobalExceptionHandler : 입력값 검증 실패: 모델명은 필수입니다.
INFO  RequestLoggingFilter   : POST /api/devices -> 400 (64ms)
WARN  GlobalExceptionHandler : 요청값 형식 오류: id=abc
INFO  RequestLoggingFilter   : GET /api/devices/abc -> 400 (3ms)
WARN  GlobalExceptionHandler : 요청값 형식 오류: status=BROKEN
INFO  RequestLoggingFilter   : GET /api/devices -> 400 (6ms)
```

### 오류 발생 원인
- 1번: `@Valid`가 `DeviceRequest`의 `@NotBlank` 조건을 검사해 걸러냈다.
- 2번, 3번: `abc`는 숫자로, `BROKEN`은 `DeviceStatus`로 변환할 수 없어
  `MethodArgumentTypeMismatchException`이 발생했다. 이 예외를 처리하는 코드가
  없어 다른 오류와 응답 형식이 달랐다.

### 조치 내용 및 결과
- `GlobalExceptionHandler`에 `handleTypeMismatch`를 추가해 잘못된 항목과 값을 안내
- 2번 응답: 400, `요청값의 형식이 올바르지 않습니다: id=abc`
- 3번 응답: 400, `요청값의 형식이 올바르지 않습니다: status=BROKEN`
- 재현한 오류 응답이 모두 `{"message": "..."}` 형식으로 통일됨

