package com.applocker.identity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface TenantMembershipRepository extends JpaRepository<TenantMembershipEntity, TenantMembershipEntity.Key> {

    @Query("""
            select m from TenantMembershipEntity m
            where m.userId = :userId
            order by m.role asc
            """)
    List<TenantMembershipEntity> findByUserId(UUID userId);

    Optional<TenantMembershipEntity> findFirstByUserId(UUID userId);
}