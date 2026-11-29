package com.applocker.policy;

import com.applocker.device.DeviceRegistry;
import com.applocker.device.EnrolledDevice;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "PUBLIC_BASE_URL=https://mdm.example.test",
        "applocker.admin-token=test-admin-token",
        "server.port=0"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TenantPolicyIsolationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceRegistry devices;

    @Test
    void mdmDeliversOnlyTheCallingTenantsPackagedAppRules() throws Exception {
        String deviceA = "11111111-1111-4111-8111-111111111101";
        String deviceB = "22222222-2222-4222-8222-222222222222";

        Cookie cookieA = register("tenant-a@example.test", "password-10-aa");
        Cookie cookieB = register("tenant-b@example.test", "password-10-bb");

        UUID tenantA = tenantId(cookieA);
        UUID tenantB = tenantId(cookieB);

        mockMvc.perform(put("/api/v1/applocker/store-apps")
                        .cookie(cookieA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"packageName":"TenantA.Only.App","publisher":"*","action":"Deny"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/applocker/store-apps")
                        .cookie(cookieB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"packageName":"TenantB.Only.App","publisher":"*","action":"Deny"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/applocker/collections/Appx")
                        .cookie(cookieA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enforcementMode":"Enabled","defaultAllow":true}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/applocker/collections/Appx")
                        .cookie(cookieB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enforcementMode":"Enabled","defaultAllow":true}
                                """))
                .andExpect(status().isOk());

        Instant now = Instant.now();
        devices.save(new EnrolledDevice(null, tenantA, deviceA, "Tenant A VM", null, null, "lab-a", now, null, null));
        devices.save(new EnrolledDevice(null, tenantB, deviceB, "Tenant B VM", null, null, "lab-b", now, null, null));

        mockMvc.perform(post("/api/v1/mdm/windows/management")
                        .contentType("application/vnd.syncml.dm+xml")
                        .content(initialSync("21", "1", deviceA)));
        mockMvc.perform(post("/api/v1/mdm/windows/management")
                        .contentType("application/vnd.syncml.dm+xml")
                        .content(followUpSync("21", "2", deviceA)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TenantA.Only.App")))
                .andExpect(content().string(not(containsString("TenantB.Only.App"))));

        mockMvc.perform(post("/api/v1/mdm/windows/management")
                        .contentType("application/vnd.syncml.dm+xml")
                        .content(initialSync("22", "1", deviceB)));
        mockMvc.perform(post("/api/v1/mdm/windows/management")
                        .contentType("application/vnd.syncml.dm+xml")
                        .content(followUpSync("22", "2", deviceB)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TenantB.Only.App")))
                .andExpect(content().string(not(containsString("TenantA.Only.App"))));
    }

    private Cookie register(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie("applocker_session");
    }

    private UUID tenantId(Cookie cookie) throws Exception {
        MvcResult me = mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").exists())
                .andReturn();
        String body = me.getResponse().getContentAsString();
        int start = body.indexOf("\"tenantId\":\"") + 12;
        int end = body.indexOf('"', start);
        return UUID.fromString(body.substring(start, end));
    }

    private static String initialSync(String sessionId, String msgId, String deviceId) {
        return """
                <SyncML xmlns="SYNCML:SYNCML1.2">
                  <SyncHdr>
                    <VerDTD>1.2</VerDTD>
                    <VerProto>DM/1.2</VerProto>
                    <SessionID>%s</SessionID>
                    <MsgID>%s</MsgID>
                    <Target><LocURI>https://mdm.example.test/api/v1/mdm/windows/management</LocURI></Target>
                    <Source><LocURI>%s</LocURI></Source>
                  </SyncHdr>
                  <SyncBody><Final/></SyncBody>
                </SyncML>
                """.formatted(sessionId, msgId, deviceId);
    }

    private static String followUpSync(String sessionId, String msgId, String deviceId) {
        return """
                <SyncML xmlns="SYNCML:SYNCML1.2">
                  <SyncHdr>
                    <VerDTD>1.2</VerDTD>
                    <VerProto>DM/1.2</VerProto>
                    <SessionID>%s</SessionID>
                    <MsgID>%s</MsgID>
                    <Target><LocURI>https://mdm.example.test/api/v1/mdm/windows/management</LocURI></Target>
                    <Source><LocURI>%s</LocURI></Source>
                  </SyncHdr>
                  <SyncBody>
                    <Results>
                      <CmdID>1</CmdID>
                      <MsgRef>1</MsgRef>
                      <CmdRef>2</CmdRef>
                      <Item>
                        <Source><LocURI>./Device/Vendor/MSFT/DMClient/Provider/Applocker/EnrollmentType</LocURI></Source>
                        <Data>Device</Data>
                      </Item>
                    </Results>
                    <Results>
                      <CmdID>2</CmdID>
                      <MsgRef>1</MsgRef>
                      <CmdRef>3</CmdRef>
                      <Item>
                        <Source><LocURI>./Vendor/MSFT/AppLocker/ApplicationLaunchRestrictions</LocURI></Source>
                        <Data></Data>
                      </Item>
                    </Results>
                    <Final/>
                  </SyncBody>
                </SyncML>
                """.formatted(sessionId, msgId, deviceId);
    }
}