package com.example.device.exception;

public class DeviceNotFoundException extends RuntimeException {
    public DeviceNotFoundException(Long id) {
        super("존재하지 않는 기기입니다. id=" + id);
    }
}