package com.example.device.exception;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 필수값 누락
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        log.warn("입력값 검증 실패: {}", message);
        return Map.of("message", message);
    }

    // JSON 형식 오류, 본문의 잘못된 상태값
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleUnreadable(HttpMessageNotReadableException e) {
        log.warn("요청 본문을 읽을 수 없음: {}", e.getMostSpecificCause().getMessage());
        return Map.of("message", "요청 형식 또는 상태값이 올바르지 않습니다.");
    }

    // 주소의 값이 잘못된 형식 (예: /api/devices/abc, ?status=BROKEN)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("요청값 형식 오류: {}={}", e.getName(), e.getValue());
        return Map.of("message", "요청값의 형식이 올바르지 않습니다: " + e.getName() + "=" + e.getValue());
    }

    @ExceptionHandler(DeviceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleNotFound(DeviceNotFoundException e) {
        log.warn("기기 조회 실패: {}", e.getMessage());
        return Map.of("message", e.getMessage());
    }

    @ExceptionHandler(DuplicateSerialException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleDuplicate(DuplicateSerialException e) {
        log.warn("시리얼 번호 중복: {}", e.getMessage());
        return Map.of("message", e.getMessage());
    }

    // 동시에 같은 번호가 등록되어 DB의 unique 제약에 걸린 경우
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleIntegrity(DataIntegrityViolationException e) {
        log.warn("DB 제약 조건 위반: {}", e.getMostSpecificCause().getMessage());
        return Map.of("message", "데이터 제약 조건에 위배됩니다. 시리얼 번호 중복을 확인해 주세요.");
    }

    // 예상하지 못한 오류: 원인은 로그에만 남기고 사용자에게는 노출하지 않음
    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, String> handleUnexpected(RuntimeException e) {
        log.error("예상하지 못한 서버 오류", e);
        return Map.of("message", "서버 오류가 발생했습니다.");
    }
}

