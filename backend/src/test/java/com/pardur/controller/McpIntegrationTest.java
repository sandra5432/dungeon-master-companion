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
    void explicitRevocationRequiresHeaderAndInvalidatesToken() throws Exception {
        User user = user(true);
        String token = access.issue(user.getId());
        mvc.perform(delete("/api/mcp/token").with(httpBasic(user.getUsername(), "test-only")))
                .andExpect(status().isForbidden());
        mvc.perform(rpc(token, "tools/list", Map.of())).andExpect(status().isOk());
        mvc.perform(delete("/api/mcp/token").header("X-Pardur-MCP","1")
                .with(httpBasic(user.getUsername(), "test-only"))).andExpect(status().isNoContent());
        mvc.perform(rpc(token, "tools/list", Map.of())).andExpect(status().isUnauthorized());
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
                .andExpect(jsonPath("$.result.tools.length()").value(7));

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

    private com.fasterxml.jackson.databind.JsonNode tool(String token, String name, Map<String, ?> args, boolean error) throws Exception {
        var res = mvc.perform(rpc(token,"tools/call",Map.of("name",name,"arguments",args)))
                .andExpect(status().isOk()).andReturn().getResponse();
        var result = mapper.readTree(res.getContentAsByteArray()).required("result");
        assertThat(result.path("isError").asBoolean()).as(name+" "+result).isEqualTo(error);
        return error ? result : mapper.readTree(result.at("/content/0/text").asText());
    }

    // AL-E2-001 AL-E2-002 AL-E2-003 AL-E2-004 AL-E2-005 AL-B2-018 AL-B2-019
    @Test void wikiToolsRespectVisibilityAndPersistChanges() throws Exception {
        var owner = user(true);
        var reader = user(true);
        String token = access.issue(owner.getId()), second = access.issue(reader.getId());
        World w = new World();
        w.setName("Flow-"+UUID.randomUUID());
        w.setUserCanRead(true);
        w.setUserCanEdit(true);
        worlds.save(w);
        int id = w.getId();
        var list = tool(second,"list_worlds",Map.of(),false);
        var match = list.findParents("id").stream().filter(n->n.path("id").asInt()==id).findFirst().orElseThrow();
        assertThat(match.path("name").asText()).isEqualTo(w.getName());
        assertThat(match.required("wikiEnabled").booleanValue()).isTrue();
        String create = "create_wiki_entry", update = "update_wiki_entry", getTool = "get_wiki_entry";
        tool(token,create,Map.of("worldId",id,"type","TERM"),true);
        int parent = tool(token,create,Map.of("worldId",id,"title","Root","type","TERM","body",""),false).required("id").asInt();
        var child = tool(token,create,Map.of("worldId",id,"title","Branch","type","TERM","parentId",parent,
                "body","Public\n\n:::spoiler Private\nHiddenABC\n:::"),false);
        int entry = child.required("id").asInt();
        var key = Map.of("id",entry);
        var stored = tool(token,getTool,key,false);
        assertThat(stored.required("createdByUserId").asInt()).isEqualTo(owner.getId());
        assertThat(stored.required("parentId").asInt()).isEqualTo(parent);
        var results = tool(second,"list_wiki_entries",Map.of("worldId",id,"query","ranc"),false);
        assertThat(results.size()).isOne();
        assertThat(results.get(0).path("id").asInt()).isEqualTo(entry);
        assertThat(tool(second,"list_wiki_entries",Map.of("worldId",id,"query","absent"),false).size()).isZero();
        assertThat(tool(second,getTool,key,false).toString()).doesNotContain("HiddenABC");
        mvc.perform(post("/api/wiki/"+entry+"/spoiler-readers/"+reader.getId()).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(status().is2xxSuccessful());
        assertThat(tool(second,getTool,key,false).path("body").asText()).contains("HiddenABC");
        mvc.perform(delete("/api/wiki/"+entry+"/spoiler-readers/"+reader.getId()).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(status().is2xxSuccessful());
        assertThat(tool(second,getTool,key,false).toString()).doesNotContain("HiddenABC");
        tool(token,update,Map.of("id",entry,"title","Changed","type","TERM","body","New","parentId",parent),false);
        w.setUserCanEdit(false);
        worlds.save(w);
        tool(second,update,Map.of("id",entry,"title","Blocked","type","TERM","body","Bad"),true);
        var after = tool(second,getTool,key,false);
        assertThat(after.path("title").asText()).isEqualTo("Changed");
        assertThat(after.path("body").asText()).isEqualTo("New");
        assertThat(after.required("worldId").asInt()).isEqualTo(id);
        w.setUserCanRead(false);
        w.setUserCanDelete(false);
        worlds.save(w);
        assertThat(tool(second,"list_worlds",Map.of(),false).toString()).doesNotContain(w.getName());
        tool(second,"list_wiki_entries",Map.of("worldId",id),true);
        tool(second,getTool,key,true);
    }
}
