package com.applocker.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "PUBLIC_BASE_URL=https://mdm.example.test",
        "applocker.admin-token=test-admin-token",
        "server.port=0"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registerLoginAndUseSessionCookie() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"owner@example.test\",\"password\":\"password-10\"}"))
                .andExpect(status().isCreated())
                .andExpect(cookie().exists(AuthController.SESSION_COOKIE))
                .andExpect(jsonPath("$.email").value("owner@example.test"))
                .andExpect(jsonPath("$.tenantId").exists());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"owner@example.test\",\"password\":\"password-10\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(AuthController.SESSION_COOKIE))
                .andReturn();

        String cookie = login.getResponse().getCookie(AuthController.SESSION_COOKIE).getValue();
        assertThat(cookie).isNotBlank();

        mockMvc.perform(get("/api/v1/auth/me").cookie(login.getResponse().getCookies()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("owner@example.test"))
                .andExpect(jsonPath("$.tenantId").exists());

        mockMvc.perform(get("/api/v1/enrollment-tokens").cookie(login.getResponse().getCookies()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/enrollment-tokens")
                        .cookie(login.getResponse().getCookies())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"tenant-a\",\"ttlDays\":7}"))
                .andExpect(status().isOk());
    }

    @Test
    void adminBearerStillWorksForTests() throws Exception {
        mockMvc.perform(get("/api/v1/enrollment-tokens")
                        .header("Authorization", "Bearer test-admin-token"))
                .andExpect(status().isOk());
    }
}