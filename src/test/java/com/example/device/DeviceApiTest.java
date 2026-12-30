package com.example.device;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.device.entity.Device;
import com.example.device.entity.DeviceStatus;
import com.example.device.repository.DeviceRepository;


@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeviceApiTest {
    @Autowired MockMvc mockMvc;
    @Autowired DeviceRepository repository;

    Device deviceA;

    // 각 테스트 전에 항상 A, B 두 대만 있는 상태로 만듦
    @BeforeEach
    void setUp() {
        repository.deleteAll();
        deviceA = repository.save(new Device("A", "SN-A", "M-1", DeviceStatus.ACTIVE));
        repository.save(new Device("B", "SN-B", "M-1", DeviceStatus.ACTIVE));
    }

    @Test
    @DisplayName("기기 정보를 정상적으로 수정한다")
    void update() throws Exception {
        updateDevice(deviceA.getId(), "SN-NEW", "INACTIVE").andExpect(status().isOk());

        Device saved = findDevice(deviceA.getId());
        assertEquals("수정", saved.getDeviceName());
        assertEquals("SN-NEW", saved.getSerialNumber());
        assertEquals(DeviceStatus.INACTIVE, saved.getStatus());
    }

    @Test
    @DisplayName("기존 시리얼 번호를 유지한 채 수정할 수 있다")
    void updateWithSameSerial() throws Exception {
        updateDevice(deviceA.getId(), "SN-A", "ACTIVE").andExpect(status().isOk());

        assertEquals("수정", findDevice(deviceA.getId()).getDeviceName());
    }

    @Test
    @DisplayName("다른 기기의 시리얼 번호로 수정하면 409이고 DB는 바뀌지 않는다")
    void updateWithDuplicateSerial() throws Exception {
        updateDevice(deviceA.getId(), "SN-B", "ACTIVE")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value(containsString("SN-B")));

        Device saved = findDevice(deviceA.getId());
        assertEquals("A", saved.getDeviceName());
        assertEquals("SN-A", saved.getSerialNumber());
    }

    private ResultActions updateDevice(Long id, String serial, String status) throws Exception {
        String body = """
            {"deviceName":"수정","serialNumber":"%s","modelName":"M-2","status":"%s"}
            """.formatted(serial, status);
        return mockMvc.perform(put("/api/devices/{id}", id)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private Device findDevice(Long id) {
        return repository.findById(id).orElseThrow();
    }
}

