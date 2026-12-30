package com.example.device.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.device.dto.DeviceRequest;
import com.example.device.entity.Device;
import com.example.device.entity.DeviceStatus;
import com.example.device.exception.DeviceNotFoundException;
import com.example.device.exception.DuplicateSerialException;
import com.example.device.repository.DeviceRepository;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


@Service
@Transactional(readOnly = true)
public class DeviceService {
    private static final Logger log = LoggerFactory.getLogger(DeviceService.class);
    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Device create(DeviceRequest request) {
        String serial = request.serialNumber().trim();
        log.info("기기 등록 요청: serialNumber={}", serial);
        if (repository.existsBySerialNumber(serial)) {
            throw new DuplicateSerialException(serial);
        }
        Device device = repository.save(new Device(
            request.deviceName().trim(), serial, request.modelName().trim(), request.status()));
        log.info("기기 등록 완료: deviceId={}", device.getId());
        return device;
    }
    public Page<Device> search(String keyword, DeviceStatus status, int page) {
        return repository.search(keyword.trim(), status,
            PageRequest.of(Math.max(page, 0), 10, Sort.by(Sort.Direction.DESC, "id")));
    }

    public Device findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }

    @Transactional
    public Device update(Long id, DeviceRequest request) {
        Device device = findById(id);
        String serial = request.serialNumber().trim();
        log.info("기기 수정 요청: deviceId={}, serialNumber={} -> {}, status={} -> {}", id,
            device.getSerialNumber(), serial, device.getStatus(), request.status());

        // 자신을 제외한 기기 중 시리얼 번호 중복 여부 확인
        if (repository.existsBySerialNumberAndIdNot(serial, id)) {
            throw new DuplicateSerialException(serial);
        }

        device.update(request.deviceName().trim(), serial, request.modelName().trim(), request.status());
        repository.flush(); // UPDATE가 성공한 뒤에 완료 로그를 남김
        log.info("기기 수정 완료: deviceId={}", id);
        return device;
    }

    @Transactional
    public void delete(Long id) {
        log.info("기기 삭제 요청: deviceId={}", id);
        repository.delete(findById(id));
        repository.flush();
        log.info("기기 삭제 완료: deviceId={}", id);
    }

    // 기준 시각 이후로 수정된 적이 없고, 비활성 상태가 아닌 기기의 ID들의 리스트
    public List<Long> findUnusedIds(LocalDateTime cutoff) {
        return repository.findUnusedIds(DeviceStatus.INACTIVE, cutoff);
    }

    // 조회한 뒤 사용자가 수정했을 수 있으므로, 바꾸기 직전에 조건을 다시 확인
    @Transactional
    public boolean deactivateIfUnused(Long id, LocalDateTime cutoff) {
        Device device = findById(id);
        if (!device.isUnusedSince(cutoff)) return false;
        device.deactivate();
        return true;
    }
}

