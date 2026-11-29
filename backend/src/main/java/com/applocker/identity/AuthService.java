package com.applocker.identity;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private static final Duration SESSION_TTL = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository users;
    private final TenantRepository tenants;
    private final TenantMembershipRepository memberships;
    private final UserSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final TenantWorkspaceProvisioner workspace;

    public AuthService(
            UserAccountRepository users,
            TenantRepository tenants,
            TenantMembershipRepository memberships,
            UserSessionRepository sessions,
            PasswordEncoder passwordEncoder,
            Clock clock,
            TenantWorkspaceProvisioner workspace) {
        this.users = users;
        this.tenants = tenants;
        this.memberships = memberships;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.workspace = workspace;
    }

    @Transactional
    public AuthSession register(String email, String password) {
        String normalized = normalizeEmail(email);
        validatePassword(password);
        if (users.existsByEmailIgnoreCase(normalized)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists");
        }
        Instant now = clock.instant();
        UUID userId = UUID.randomUUID();
        UserAccountEntity user = new UserAccountEntity();
        user.setId(userId);
        user.setEmail(normalized);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setCreatedAt(now);
        users.save(user);

        UUID tenantId = UUID.randomUUID();
        TenantEntity tenant = new TenantEntity();
        tenant.setId(tenantId);
        tenant.setType("PERSONAL");
        tenant.setName(workspaceName(normalized));
        tenant.setCreatedAt(now);
        tenants.save(tenant);

        TenantMembershipEntity membership = new TenantMembershipEntity();
        membership.setTenantId(tenantId);
        membership.setUserId(userId);
        membership.setRole("OWNER");
        memberships.save(membership);
        workspace.provisionDefaultDeviceGroup(tenantId);

        return openSession(user, tenant);
    }

    @Transactional
    public AuthSession login(String email, String password) {
        String normalized = normalizeEmail(email);
        UserAccountEntity user = users.findByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        TenantMembershipEntity membership = memberships.findFirstByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No workspace for this account"));
        TenantEntity tenant = tenants.findById(membership.getTenantId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Workspace missing"));
        return openSession(user, tenant);
    }

    @Transactional
    public void logout(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return;
        }
        sessions.deleteByTokenHash(hashToken(sessionToken));
    }

    @Transactional(readOnly = true)
    public SessionPrincipal resolveSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return null;
        }
        UserSessionEntity session = sessions.findByTokenHash(hashToken(sessionToken)).orElse(null);
        if (session == null || session.getExpiresAt().isBefore(clock.instant())) {
            return null;
        }
        UserAccountEntity user = users.findById(session.getUserId()).orElse(null);
        TenantEntity tenant = tenants.findById(session.getTenantId()).orElse(null);
        if (user == null || tenant == null) {
            return null;
        }
        return new SessionPrincipal(user.getId(), tenant.getId(), user.getEmail(), tenant.getName());
    }

    private AuthSession openSession(UserAccountEntity user, TenantEntity tenant) {
        String rawToken = randomToken();
        Instant now = clock.instant();
        UserSessionEntity session = new UserSessionEntity();
        session.setId(UUID.randomUUID());
        session.setUserId(user.getId());
        session.setTenantId(tenant.getId());
        session.setTokenHash(hashToken(rawToken));
        session.setCreatedAt(now);
        session.setExpiresAt(now.plus(SESSION_TTL));
        sessions.save(session);
        return new AuthSession(
                rawToken,
                new SessionPrincipal(user.getId(), tenant.getId(), user.getEmail(), tenant.getName()));
    }

    private static String normalizeEmail(String email) {
        if (email == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        String trimmed = email.trim().toLowerCase(Locale.ROOT);
        if (!trimmed.matches(".+@.+\\..+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email format is invalid");
        }
        return trimmed;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 10 characters");
        }
    }

    private static String workspaceName(String email) {
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) + " workspace" : "My workspace";
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return java.util.HexFormat.of().formatHex(bytes);
    }

    static String hashToken(String token) {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    public record AuthSession(String sessionToken, SessionPrincipal principal) {
    }

    public record SessionPrincipal(UUID userId, UUID tenantId, String email, String tenantName) {
    }
}