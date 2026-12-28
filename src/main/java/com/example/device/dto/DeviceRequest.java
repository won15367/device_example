package com.example.device.dto;

import com.example.device.entity.DeviceStatus;

import jakarta.validation.constraints.*;

public record DeviceRequest(
    @NotBlank(message = "기기명은 필수입니다.") String deviceName,
    @NotBlank(message = "시리얼 번호는 필수입니다.") String serialNumber,
    @NotBlank(message = "모델명은 필수입니다.") String modelName,
    @NotNull(message = "상태는 필수입니다.") DeviceStatus status
) {}