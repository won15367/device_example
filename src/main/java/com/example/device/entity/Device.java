package com.example.device.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String deviceName;

    @Column(nullable = false, unique = true)
    private String serialNumber;

    @Column(nullable = false)
    private String modelName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeviceStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 이 컬럼이 생기기 전에 등록된 기기는 값이 없으므로 null 허용
    private LocalDateTime updatedAt;

    protected Device() {} // JPA가 객체를 만들 때 필요

    public Device(String deviceName, String serialNumber, String modelName, DeviceStatus status) {
        this.deviceName = deviceName;
        this.serialNumber = serialNumber;
        this.modelName = modelName;
        this.status = status;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void update(String deviceName, String serialNumber, String modelName, DeviceStatus status) {
        this.deviceName = deviceName;
        this.serialNumber = serialNumber;
        this.modelName = modelName;
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    // 기준 시각 이후로 수정된 적이 없고, 아직 비활성이 아닌 기기인지
    public boolean isUnusedSince(LocalDateTime cutoff) {
        return status != DeviceStatus.INACTIVE && updatedAt != null && !updatedAt.isAfter(cutoff);
    }

    public void deactivate() {
        this.status = DeviceStatus.INACTIVE;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getDeviceName() { return deviceName; }
    public String getSerialNumber() { return serialNumber; }
    public String getModelName() { return modelName; }
    public DeviceStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}

