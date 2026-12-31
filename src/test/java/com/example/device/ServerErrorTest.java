package com.example.device;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.example.device.controller.DeviceController;
import com.example.device.exception.GlobalExceptionHandler;
import com.example.device.service.DeviceService;

class ServerErrorTest {

    @Test
    @DisplayName("예상하지 못한 오류는 500이고 내부 정보를 응답에 노출하지 않는다")
    void unexpectedError() throws Exception {
        DeviceService fake = mock(DeviceService.class);
        when(fake.findById(1L)).thenThrow(new IllegalStateException("internal-detail"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new DeviceController(fake))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

        mockMvc.perform(get("/api/devices/1"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().string(not(containsString("internal-detail"))));
    }
}

