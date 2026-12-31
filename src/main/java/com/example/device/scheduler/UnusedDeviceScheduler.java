package com.example.device.scheduler;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.device.service.DeviceService;

@Component
public class UnusedDeviceScheduler {
    private static final Logger log = LoggerFactory.getLogger(UnusedDeviceScheduler.class);
    private final DeviceService service;
    private final int unusedDays;

    public UnusedDeviceScheduler(DeviceService service,
                                @Value("${device.scheduler.unused-days}") int unusedDays) {
        this.service = service;
        this.unusedDays = unusedDays;
    }

    @Scheduled(cron = "${device.scheduler.cron}", zone = "Asia/Seoul")
    public void deactivateUnusedDevices() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(unusedDays);
        log.info("미사용 기기 비활성화 시작: 기준 시각={}", cutoff);

        List<Long> ids;
        try {
            ids = service.findUnusedIds(cutoff);
        } catch (RuntimeException e) {
            log.error("미사용 기기 조회 실패: 다음 실행 때 다시 시도", e);
            return;
        }

        int success = 0, skipped = 0, failed = 0;
        for (Long id : ids) {
            try {
                if (service.deactivateIfUnused(id, cutoff)) success++;
                else skipped++;
            } catch (RuntimeException e) {
                failed++;
                log.error("미사용 기기 비활성화 실패: deviceId={}", id, e);
            }
        }
        log.info("미사용 기기 비활성화 완료: 대상={}건, 성공={}건, 건너뜀={}건, 실패={}건",
            ids.size(), success, skipped, failed);
    }
}

