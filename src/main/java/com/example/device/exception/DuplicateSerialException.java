package com.example.device.exception;

public class DuplicateSerialException extends RuntimeException {
    public DuplicateSerialException(String serialNumber) {
        super("이미 등록된 시리얼 번호입니다: " + serialNumber);
    }
}