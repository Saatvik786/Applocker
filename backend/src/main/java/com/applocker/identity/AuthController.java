package com.applocker.identity;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String SESSION_COOKIE = "applocker_session";

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody AuthRequest request, HttpServletResponse response) {
        AuthService.AuthSession session = auth.register(request.email(), request.password());
        writeSessionCookie(response, session.sessionToken());
        return AuthResponse.from(session.principal());
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request, HttpServletResponse response) {
        AuthService.AuthSession session = auth.login(request.email(), request.password());
        writeSessionCookie(response, session.sessionToken());
        return AuthResponse.from(session.principal());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        auth.logout(readSessionCookie(request));
        clearSessionCookie(response);
    }

    @GetMapping("/me")
    public AuthResponse me(HttpServletRequest request) {
        AuthService.SessionPrincipal principal =
                auth.resolveSession(readSessionCookie(request));
        if (principal == null) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return AuthResponse.from(principal);
    }

    public static String readSessionCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (SESSION_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    static void writeSessionCookie(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie(SESSION_COOKIE, token);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(60 * 60 * 24 * 30);
        cookie.setSecure(false);
        response.addCookie(cookie);
    }

    static void clearSessionCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(SESSION_COOKIE, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    record AuthRequest(String email, String password) {
    }

    record AuthResponse(String email, java.util.UUID tenantId, String tenantName) {
        static AuthResponse from(AuthService.SessionPrincipal principal) {
            return new AuthResponse(principal.email(), principal.tenantId(), principal.tenantName());
        }
    }
}