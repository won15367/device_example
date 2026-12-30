package com.example.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.example.device.entity.Device;
import com.example.device.entity.DeviceStatus;
import com.example.device.repository.DeviceRepository;

@SpringBootTest
@ActiveProfiles("test")
class TransactionRollbackTest {
    @Autowired DeviceRepository repository;
    @Autowired FailingService service;

    Long id;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        id = repository.save(new Device("원래 이름", "SN-A", "M-1", DeviceStatus.ACTIVE)).getId();
    }

    @Test
    @DisplayName("트랜잭션이 있으면 예외 발생 시 변경이 롤백된다")
    void rollback() {
        assertThrows(IllegalStateException.class, () -> service.withTransaction(id));

        assertEquals("원래 이름", repository.findById(id).orElseThrow().getDeviceName());
    }

    @Test
    @DisplayName("트랜잭션이 없으면 예외가 발생해도 변경이 남는다")
    void noRollback() {
        assertThrows(IllegalStateException.class, () -> service.withoutTransaction(id));

        assertEquals("변경됨", repository.findById(id).orElseThrow().getDeviceName());
    }

    // DB를 수정한 직후 일부러 실패하는 테스트용 서비스
    static class FailingService {
        private final DeviceRepository repository;

        FailingService(DeviceRepository repository) {
            this.repository = repository;
        }

        @Transactional
        public void withTransaction(Long id) {
            changeAndFail(id);
        }

        public void withoutTransaction(Long id) {
            changeAndFail(id);
        }

        private void changeAndFail(Long id) {
            Device device = repository.findById(id).orElseThrow();
            device.update("변경됨", "SN-A", "M-1", DeviceStatus.ACTIVE);
            repository.saveAndFlush(device); // UPDATE를 바로 실행
            throw new IllegalStateException("롤백 확인용 오류");
        }
    }

    @TestConfiguration
    static class Config {
        @Bean
        FailingService failingService(DeviceRepository repository) {
            return new FailingService(repository);
        }
    }
}

