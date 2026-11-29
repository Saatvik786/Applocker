package com.applocker.repository;

import com.applocker.model.PolicyDeployment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PolicyDeploymentRepository extends JpaRepository<PolicyDeployment, UUID> {

    Optional<PolicyDeployment> findByDeviceIdAndPolicyId(UUID deviceId, UUID policyId);
}