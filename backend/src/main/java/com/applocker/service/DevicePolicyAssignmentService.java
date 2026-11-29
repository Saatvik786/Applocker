package com.applocker.service;

import com.applocker.device.EnrolledDevice;
import com.applocker.identity.PlatformTenants;
import com.applocker.identity.TenantWorkspaceProvisioner;
import com.applocker.mdm.MdmCatalog;
import com.applocker.model.DeviceGroupMembership;
import com.applocker.repository.DeviceGroupMembershipRepository;
import com.applocker.repository.DeviceRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DevicePolicyAssignmentService {

    private final DeviceRecordRepository devices;
    private final DeviceGroupMembershipRepository memberships;
    private final TenantWorkspaceProvisioner tenants;

    public DevicePolicyAssignmentService(
            DeviceRecordRepository devices,
            DeviceGroupMembershipRepository memberships,
            TenantWorkspaceProvisioner tenants) {
        this.devices = devices;
        this.memberships = memberships;
        this.tenants = tenants;
    }

    @Transactional(readOnly = true)
    public List<UUID> deviceGroupIds(String windowsDeviceId) {
        if (windowsDeviceId == null || windowsDeviceId.isBlank()) {
            return List.of(MdmCatalog.ENROLLED_DEVICES);
        }
        return devices.findByWindowsDeviceId(windowsDeviceId)
                .map(record -> groupIdsForDevice(record.getId(), record.getTenantId()))
                .orElse(List.of(MdmCatalog.ENROLLED_DEVICES));
    }

    @Transactional(readOnly = true)
    public List<UUID> groupIdsForEnrolled(EnrolledDevice device) {
        if (device == null) {
            return List.of(MdmCatalog.ENROLLED_DEVICES);
        }
        if (device.deviceId() != null) {
            return groupIdsForDevice(device.deviceId(), device.tenantId());
        }
        return devices.findByWindowsDeviceId(device.windowsDeviceId())
                .map(record -> groupIdsForDevice(record.getId(), record.getTenantId()))
                .orElse(fallbackGroups(device.tenantId()));
    }

    private List<UUID> groupIdsForDevice(UUID deviceId, UUID tenantId) {
        List<DeviceGroupMembership> rows = memberships.findByDeviceId(deviceId);
        if (rows.isEmpty()) {
            return fallbackGroups(tenantId);
        }
        List<UUID> ids = new ArrayList<>();
        for (DeviceGroupMembership row : rows) {
            ids.add(row.getDeviceGroupId());
        }
        return ids;
    }

    private List<UUID> fallbackGroups(UUID tenantId) {
        UUID resolvedTenant = tenantId == null ? PlatformTenants.LEGACY : tenantId;
        if (PlatformTenants.LEGACY.equals(resolvedTenant)) {
            return List.of(MdmCatalog.ENROLLED_DEVICES);
        }
        return List.of(tenants.requireDefaultDeviceGroupId(resolvedTenant));
    }
}