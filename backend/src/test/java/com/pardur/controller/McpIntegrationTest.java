package com.pardur.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.model.User;
import com.pardur.model.World;
import com.pardur.repository.UserRepository;
import com.pardur.repository.WorldRepository;
import com.pardur.service.McpAccessService;
import com.pardur.service.UserService;
import com.pardur.dto.request.UpdateUserRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class McpIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired WorldRepository worlds;
    @Autowired UserService userService;
    @Autowired McpAccessService access;
    @Autowired BCryptPasswordEncoder encoder;

    private User user(boolean enabled) {
        User user = new User();
        user.setUsername("mcp-" + UUID.randomUUID());
        user.setPassword(encoder.encode("test-only"));
        user.setMcpEnabled(enabled);
        return users.save(user);
    }

    private MockHttpServletRequestBuilder rpc(String token, String method, Map<String, ?> params) throws Exception {
        return post("/mcp").header("Authorization", "Bearer " + token)
                .contentType("application/json").content(mapper.writeValueAsString(
                        Map.of("jsonrpc", "2.0", "id", 1, "method", method, "params", params)));
    }

    @Test
    void tokenLifecycleAndWikiPermissions() throws Exception {
        User user = user(true);
        String response = mvc.perform(post("/api/mcp/token").header("X-Pardur-MCP", "1")
                        .with(httpBasic(user.getUsername(), "test-only")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(response).get("token").asText();
        assertThat(users.findById(user.getId()).orElseThrow().getMcpTokenHash()).isNotEqualTo(token);
        mvc.perform(rpc(token, "initialize", Map.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.serverInfo.name").value("pardur"));
        mvc.perform(rpc(token, "tools/list", Map.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.tools.length()").value(6));

        World world = new World();
        world.setName("MCP test " + UUID.randomUUID());
        world.setUserCanEdit(false);
        world = worlds.save(world);
        var args = Map.of("worldId", world.getId(), "title", "MCP Test", "type", "TERM", "body", "Test");
        var call = Map.of("name", "create_wiki_entry", "arguments", args);
        mvc.perform(rpc(token, "tools/call", call)).andExpect(jsonPath("$.result.isError").value(true));
        world.setUserCanEdit(true);
        worlds.save(world);
        mvc.perform(rpc(token, "tools/call", call)).andExpect(jsonPath("$.result.isError").doesNotExist());

        mvc.perform(rpc(token, "tools/list", Map.of()).with(r -> { r.setRemoteAddr("192.0.2.1"); return r; }))
                .andExpect(status().isForbidden());
        mvc.perform(rpc(token, "tools/list", Map.of()).header("Origin", "https://other.example"))
                .andExpect(status().isForbidden());

        UpdateUserRequest update = new UpdateUserRequest();
        update.setMcpEnabled(false);
        userService.updateUser(user.getId(), update);
        mvc.perform(rpc(token, "tools/list", Map.of())).andExpect(status().isUnauthorized());
        update.setMcpEnabled(true);
        userService.updateUser(user.getId(), update);
        mvc.perform(rpc(token, "tools/list", Map.of())).andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountCannotIssueTokenAndNonAdminCannotEnable() throws Exception {
        User user = user(false);
        mvc.perform(post("/api/mcp/token").header("X-Pardur-MCP", "1")
                .with(httpBasic(user.getUsername(), "test-only"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/users/" + user.getId()).contentType("application/json")
                .content("{\"mcpEnabled\":true}").with(httpBasic(user.getUsername(), "test-only")))
                .andExpect(status().isForbidden());
    }
}