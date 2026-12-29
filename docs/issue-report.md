# 운영 이슈 분석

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

