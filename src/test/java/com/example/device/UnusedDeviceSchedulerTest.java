package com.example.device;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.device.entity.Device;
import com.example.device.entity.DeviceStatus;
import com.example.device.repository.DeviceRepository;
import com.example.device.scheduler.UnusedDeviceScheduler;
import com.example.device.service.DeviceService;

@SpringBootTest
@ActiveProfiles("test")
class UnusedDeviceSchedulerTest {
    @Autowired UnusedDeviceScheduler scheduler;
    @Autowired DeviceService service;
    @Autowired DeviceRepository repository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("30일이 지난 기기만 비활성화한다")
    void deactivateOnlyUnused() {
        Long oldId = saveDevice("SN-OLD", 31);
        Long recentId = saveDevice("SN-RECENT", 29);

        scheduler.deactivateUnusedDevices();

        assertEquals(DeviceStatus.INACTIVE, findStatus(oldId));
        assertEquals(DeviceStatus.ACTIVE, findStatus(recentId));
    }

    @Test
    @DisplayName("처리 대상이 없어도 정상 종료한다")
    void noTarget() {
        assertDoesNotThrow(() -> scheduler.deactivateUnusedDevices());
    }

    @Test
    @DisplayName("대상 조회 후 수정된 기기는 비활성화하지 않는다")
    void skipDeviceUpdatedAfterQuery() {
        Long id = saveDevice("SN-UPDATED", 0);

        assertFalse(service.deactivateIfUnused(id, LocalDateTime.now().minusDays(30)));
        assertEquals(DeviceStatus.ACTIVE, findStatus(id));
    }

    @Test
    @DisplayName("대상 조회에 실패하면 기기를 처리하지 않고 종료한다")
    void queryFailure() {
        DeviceService fake = mock(DeviceService.class);
        when(fake.findUnusedIds(any())).thenThrow(new IllegalStateException("조회 오류"));

        assertDoesNotThrow(() -> new UnusedDeviceScheduler(fake, 30).deactivateUnusedDevices());

        verify(fake, never()).deactivateIfUnused(any(), any());
    }

    @Test
    @DisplayName("한 대가 실패해도 나머지 기기는 계속 처리한다")
    void partialFailure() {
        DeviceService fake = mock(DeviceService.class);
        when(fake.findUnusedIds(any())).thenReturn(List.of(1L, 2L, 3L));
        when(fake.deactivateIfUnused(any(), any())).thenReturn(true);
        when(fake.deactivateIfUnused(eq(2L), any())).thenThrow(new IllegalStateException("처리 오류"));

        assertDoesNotThrow(() -> new UnusedDeviceScheduler(fake, 30).deactivateUnusedDevices());

        verify(fake).deactivateIfUnused(eq(3L), any());
    }

    // 마지막 수정일이 며칠 전인 기기를 저장
    private Long saveDevice(String serial, int daysAgo) {
        Long id = repository.save(new Device("기기", serial, "M-1", DeviceStatus.ACTIVE)).getId();
        jdbc.update("update device set updated_at = ? where id = ?",
            LocalDateTime.now().minusDays(daysAgo), id);
        return id;
    }

    private DeviceStatus findStatus(Long id) {
        return repository.findById(id).orElseThrow().getStatus();
    }
}

