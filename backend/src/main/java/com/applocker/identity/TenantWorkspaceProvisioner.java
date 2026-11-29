package com.applocker.identity;

import com.applocker.model.DeviceGroup;
import com.applocker.repository.DeviceGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TenantWorkspaceProvisioner {

    private final TenantRepository tenants;
    private final DeviceGroupRepository deviceGroups;

    public TenantWorkspaceProvisioner(TenantRepository tenants, DeviceGroupRepository deviceGroups) {
        this.tenants = tenants;
        this.deviceGroups = deviceGroups;
    }

    @Transactional
    public void provisionDefaultDeviceGroup(UUID tenantId) {
        TenantEntity tenant = tenants.findById(tenantId).orElseThrow();
        if (tenant.getDefaultDeviceGroupId() != null) {
            return;
        }
        UUID groupId = UUID.randomUUID();
        DeviceGroup group = new DeviceGroup();
        group.setId(groupId);
        group.setTenantId(tenantId);
        group.setName("Default-" + tenantId.toString().substring(0, 8));
        deviceGroups.save(group);
        tenant.setDefaultDeviceGroupId(groupId);
        tenants.save(tenant);
    }

    @Transactional(readOnly = true)
    public UUID requireDefaultDeviceGroupId(UUID tenantId) {
        return tenants.findById(tenantId)
                .map(TenantEntity::getDefaultDeviceGroupId)
                .orElseThrow(() -> new IllegalStateException("Workspace device group missing for tenant " + tenantId));
    }
}