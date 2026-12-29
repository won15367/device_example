package com.example.device.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.device.entity.Device;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    boolean existsBySerialNumber(String serialNumber);

    boolean existsBySerialNumberAndIdNot(String serialNumber, Long id);
}