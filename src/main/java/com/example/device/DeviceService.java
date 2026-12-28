package com.example.device;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DeviceService {
    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Device create(DeviceRequest request) {
        String serial = request.serialNumber().trim();
        if (repository.existsBySerialNumber(serial)) {
            throw new DuplicateSerialException(serial);
        }
        return repository.save(new Device(
            request.deviceName().trim(), serial, request.modelName().trim(), request.status()));
    }

    public List<Device> findAll() {
        return repository.findAll();
    }

    public Device findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(findById(id));
    }
}