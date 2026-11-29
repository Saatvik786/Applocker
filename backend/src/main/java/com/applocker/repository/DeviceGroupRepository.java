package com.applocker.repository;

import com.applocker.model.DeviceGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DeviceGroupRepository extends JpaRepository<DeviceGroup, UUID> {
}