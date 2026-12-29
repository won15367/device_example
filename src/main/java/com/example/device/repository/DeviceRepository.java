package com.example.device.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.device.entity.Device;
import com.example.device.entity.DeviceStatus;


public interface DeviceRepository extends JpaRepository<Device, Long> {

    boolean existsBySerialNumber(String serialNumber);

    boolean existsBySerialNumberAndIdNot(String serialNumber, Long id);

    // 기기명 또는 시리얼 번호에 검색어가 포함되고, 상태가 있으면 상태도 일치하는 기기
    @Query("""
        select d from Device d
        where (lower(d.deviceName) like lower(concat('%', :keyword, '%')) 
            or lower(d.serialNumber) like lower(concat('%', :keyword, '%'))) 
        and (:status is null or d.status = :status)
        """)
    Page<Device> search(@Param("keyword") String keyword,
                        @Param("status") DeviceStatus status,
                        Pageable pageable);

}

