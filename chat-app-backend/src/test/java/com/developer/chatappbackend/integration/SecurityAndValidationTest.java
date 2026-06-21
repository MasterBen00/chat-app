package com.developer.chatappbackend.integration;

import com.developer.chatappbackend.support.AbstractIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Controller-layer behavior through the real security chain: validation, IDOR, auth. */
@AutoConfigureMockMvc
class SecurityAndValidationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    private String registerAndToken() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String body = """
                {"email":"%s@x.com","username":"u%s","displayName":"U %s","password":"passw0rd1"}
                """.formatted(s, s, s);
        MvcResult r = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void validationFailureReturnsFieldErrors() throws Exception {
        String bad = """
                {"email":"not-an-email","username":"X","displayName":"","password":"short"}
                """;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/conversations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void idorAccessingAnothersConversationIsForbidden() throws Exception {
        String tokenA = registerAndToken();
        String tokenB = registerAndToken();

        // A creates a private group.
        MvcResult created = mockMvc.perform(post("/api/v1/conversations/group")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Secret\",\"memberIds\":[]}"))
                .andExpect(status().isCreated()).andReturn();
        String convId = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // B (not a member) is denied.
        mockMvc.perform(get("/api/v1/conversations/" + convId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CONVERSATION_ACCESS_DENIED"));
    }
}
