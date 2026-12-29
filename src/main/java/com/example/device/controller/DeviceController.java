package com.example.device.controller;

import jakarta.validation.Valid;

import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.example.device.dto.DeviceRequest;
import com.example.device.entity.Device;
import com.example.device.service.DeviceService;
import com.example.device.entity.DeviceStatus;


@RestController
@RequestMapping("/api/devices")
public class DeviceController {
    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Device create(@Valid @RequestBody DeviceRequest request) {
        return service.create(request);
    }

    @GetMapping
    public PagedModel<Device> search(
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            @RequestParam(name = "status", required = false) DeviceStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return new PagedModel<>(service.search(keyword, status, page));
    }
    
    @GetMapping("/{id}")
    public Device findById(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public Device update(@PathVariable("id") Long id, @Valid @RequestBody DeviceRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}

