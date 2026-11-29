package com.applocker.security;

import com.applocker.config.ApplockerProperties;
import com.applocker.identity.AuthController;
import com.applocker.identity.AuthService;
import com.applocker.identity.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class ManagementAuthFilter extends OncePerRequestFilter {

    private final ApplockerProperties properties;
    private final AuthService auth;

    public ManagementAuthFilter(ApplockerProperties properties, AuthService auth) {
        this.properties = properties;
        this.auth = auth;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/v1/enrollment-tokens")
                && !path.startsWith("/api/v1/policies")
                && !path.startsWith("/api/v1/applocker")
                && !path.equals("/api/v1/devices")
                && !path.startsWith("/api/v1/devices/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            if (trySession(request)) {
                filterChain.doFilter(request, response);
                return;
            }
            if (tryAdminBearer(request)) {
                filterChain.doFilter(request, response);
                return;
            }
            unauthorized(response);
        } finally {
            TenantContext.clear();
        }
    }

    private boolean trySession(HttpServletRequest request) {
        AuthService.SessionPrincipal principal = auth.resolveSession(AuthController.readSessionCookie(request));
        if (principal == null) {
            return false;
        }
        TenantContext.setSession(
                principal.userId(),
                principal.tenantId(),
                principal.email(),
                principal.tenantName());
        return true;
    }

    private boolean tryAdminBearer(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        String expected = properties.adminToken();
        if (expected == null || expected.isBlank() || header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String presented = header.substring(7).trim();
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                presented.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        TenantContext.setAdminBearer();
        return true;
    }

    private void unauthorized(HttpServletResponse response) throws IOException {
        byte[] body = "{\"error\":\"Unauthorized\"}".getBytes(StandardCharsets.UTF_8);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}