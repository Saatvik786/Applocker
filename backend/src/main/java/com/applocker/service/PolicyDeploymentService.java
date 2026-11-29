package com.applocker.service;

import com.applocker.model.PolicyDeployment;
import com.applocker.repository.PolicyDeploymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class PolicyDeploymentService {

    private final PolicyDeploymentRepository deployments;
    private final Clock clock;

    public PolicyDeploymentService(PolicyDeploymentRepository deployments, Clock clock) {
        this.deployments = deployments;
        this.clock = clock;
    }

    @Transactional
    public void markInProgress(UUID deviceId, UUID policyId) {
        upsert(deviceId, policyId, "IN_PROGRESS", null);
    }

    @Transactional
    public void markResult(UUID deviceId, UUID policyId, boolean success, String detail) {
        upsert(deviceId, policyId, success ? "SUCCEEDED" : "FAILED", detail);
    }

    private void upsert(UUID deviceId, UUID policyId, String status, String detail) {
        Instant now = clock.instant();
        PolicyDeployment row = deployments.findByDeviceIdAndPolicyId(deviceId, policyId).orElseGet(() -> {
            PolicyDeployment created = new PolicyDeployment();
            created.setId(UUID.randomUUID());
            created.setDeviceId(deviceId);
            created.setPolicyId(policyId);
            return created;
        });
        row.setStatus(status);
        row.setDetail(trimDetail(detail));
        row.setUpdatedAt(now);
        deployments.save(row);
    }

    private static String trimDetail(String detail) {
        if (detail == null || detail.isBlank()) {
            return null;
        }
        return detail.length() <= 400 ? detail : detail.substring(0, 400);
    }
}