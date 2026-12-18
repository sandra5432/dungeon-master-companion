package com.pardur.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.model.User;
import com.pardur.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full MVC requests against isolated dev data. Each request gets a fresh persistence context. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class FeatureFlowsIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired BCryptPasswordEncoder encoder;
    private User admin, owner, other;
    private final String name = "Test-" + UUID.randomUUID().toString().substring(0, 10);
    private int world;

    private User account(String role) {
        User user = new User();
        user.setUsername("account-" + UUID.randomUUID());
        user.setPassword(encoder.encode("test-only"));
        user.setRole(role);
        return users.save(user);
    }

    private MockHttpServletRequestBuilder as(User actor, MockHttpServletRequestBuilder req, Object body) throws Exception {
        if (actor != null) req.with(httpBasic(actor.getUsername(), "test-only"));
        return req.contentType("application/json").content(mapper.writeValueAsBytes(body));
    }

    private JsonNode ok(User actor, MockHttpServletRequestBuilder req, Object body) throws Exception {
        var result = mvc.perform(as(actor, req, body)).andExpect(status().is2xxSuccessful()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private JsonNode read(User actor, String path) throws Exception {
        return ok(actor, get(path), Map.of());
    }

    private void denied(User actor, MockHttpServletRequestBuilder req, Object body) throws Exception {
        mvc.perform(as(actor, req, body)).andExpect(status().isForbidden());
    }

    @BeforeEach void setup() throws Exception {
        admin = account("ADMIN");
        owner = account("USER");
        other = account("USER");
        world = ok(admin, post("/api/worlds"), Map.of("name", name)).required("id").asInt();
    }

    @Test void worldRolesAndAccountLifecycle() throws Exception {
        String base = "/api/admin/users";
        var body = Map.of("username",name,"role","USER","colorHex","#123abc");
        denied(owner, post(base), body);
        int id = ok(admin, post(base), body).required("id").asInt();
        assertThat(read(admin,base).toString()).contains(name).doesNotContain("$2a$");
        assertThat(read(admin,base+"/names").toString()).contains(name);
        denied(other, put(base+"/"+id), Map.of("role","ADMIN"));
        assertThat(ok(admin,put(base+"/"+id),Map.of("role","ADMIN")).path("role").asText()).isEqualTo("ADMIN");
        ok(admin,delete(base+"/"+id),Map.of());
        assertThat(users.findById(id)).isEmpty();
        mvc.perform(as(null,post("/api/login"),Map.of("username",owner.getUsername(),"password","test-only","rememberMe",true)))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie().exists("remember-me"));
        ok(owner,post("/api/auth/change-password"),Map.of("currentPassword","test-only","newPassword","new-test-only"));
        assertThat(encoder.matches("new-test-only", users.findById(owner.getId()).orElseThrow().getPassword())).isTrue();
        String path = "/api/worlds/"+world;
        denied(other, delete(path), Map.of());
        assertThat(ok(admin, put(path), Map.of("name",name,"userCanEdit",false)).required("userCanEdit").asBoolean()).isFalse();
        denied(other, post(path+"/events"), Map.of("title","No","type","WORLD"));
        ok(admin,delete(path),Map.of());
        assertThat(read(admin,"/api/worlds").toString()).doesNotContain(name);
    }

    @Test void wikiSpoilerVisibilityRevocationAndCycle() throws Exception {
        String wiki = "/api/wiki";
        String secret = "Text\n\n:::spoiler Private\nHiddenABC\n:::";
        int id = ok(owner,post(wiki),Map.of("worldId",world,"title",name,"type","TERM","body",secret)).required("id").asInt();
        String path = wiki+"/"+id;
        assertThat(read(other,path).path("body").asText()).doesNotContain("HiddenABC");
        String search = wiki+"?worldId="+world+"&q=HiddenABC";
        assertThat(read(other,search).size()).isZero();
        assertThat(read(owner,search).size()).isOne();
        int hidden = ok(owner,post(wiki),Map.of("worldId",world,"title","HiddenABC","type","TERM","body","")).required("id").asInt();
        assertThat(read(other,path+"/linked-entries").size()).isZero();
        assertThat(read(other,wiki+"/"+hidden+"/linked-entries").size()).isZero();
        assertThat(read(other,wiki+"/graph?worldId="+world).required("edges").size()).isZero();
        assertThat(read(owner,wiki+"/graph?worldId="+world).required("edges").size()).isOne();
        assertThat(read(admin,path+"/preview").path("preview").asText()).isEqualTo("Text");
        String readers = path+"/spoiler-readers";
        String reader = readers+"/"+other.getId();
        denied(other,post(reader),Map.of());
        ok(owner,post(reader),Map.of());
        assertThat(read(owner,readers).size()).isEqualTo(1);
        assertThat(read(other,path).path("body").asText()).contains("HiddenABC");
        ok(owner,delete(reader),Map.of());
        assertThat(read(other,path).path("body").asText()).doesNotContain("HiddenABC");
        ok(other,put(path),Map.of("title",name,"type","TERM","body","Edited\n:::spoiler New\nInjected\n:::"));
        assertThat(read(owner,path).path("body").asText()).contains("Edited","HiddenABC").doesNotContain("Injected");
        int child = ok(owner,post(wiki),Map.of("worldId",world,"title","Child","type","TERM","parentId",id,
                "body","[["+name+"]]")).required("id").asInt();
        mvc.perform(as(owner,put(path),Map.of("title",name,"body","bad","type","TERM","parentId",child)))
                .andExpect(status().isBadRequest());
        assertThat(read(owner,path+"/linked-entries").isArray()).isTrue();
        int privateWorld = ok(admin,post("/api/worlds"),Map.of("name",name+"2","userCanRead",false,
                "userCanEdit",false,"userCanDelete",false)).required("id").asInt();
        for (int target : List.of(world,privateWorld)) {
            ok(admin,post("/api/worlds/"+target+"/events"),Map.of("title",name,"type","WORLD"));
        }
        assertThat(read(owner,path+"/linked-events").size()).isOne();
        assertThat(read(admin,path+"/linked-events").size()).isEqualTo(2);
        assertThat(read(owner,wiki+"/graph?worldId="+world).toString()).contains(name);
        ok(admin,put("/api/worlds/"+world),Map.of("name",name,"userCanEdit",false));
        denied(owner,post(reader),Map.of());
    }

    @Test void ideaOwnerVotesCommentsAndSingleWikiStub() throws Exception {
        String base = "/api/ideas";
        var body = Map.of("title",name,"description","Details","tags",List.of(name));
        int id = ok(owner,post(base),body).required("id").asInt();
        String path = base+"/"+id;
        denied(other,put(path),body);
        denied(other,patch(path+"/status"),Map.of("status","done"));
        ok(owner,put(path),body);
        assertThat(read(owner,base).toString()).contains(name);
        for (boolean voted : List.of(true,false)) {
            var vote = ok(other,post(path+"/votes"),Map.of());
            assertThat(vote.required("votedByMe").asBoolean()).isEqualTo(voted);
            assertThat(read(other,path).required("voteCount").asInt()).isEqualTo(voted?1:0);
        }
        ok(other,post(path+"/comments"),Map.of("body","Comment"));
        assertThat(read(owner,path+"/comments").toString()).contains("Comment");
        for (boolean created : List.of(true,false)) {
            var done = ok(owner,patch(path+"/status"),Map.of("status","done"));
            assertThat(done.required("wikiStubCreated").asBoolean()).isEqualTo(created);
        }
        assertThat(read(owner,path+"/activity").toString()).contains("done");
        assertThat(read(owner,"/api/wiki?worldId="+world).size()).isEqualTo(1);
        ok(owner,delete(path),Map.of());
    }

    @Test void marketplaceValidationAndTags() throws Exception {
        String base = "/api/items";
        var item = Map.of("name",name,"price",5,"tags",List.of(name));
        mvc.perform(as(admin,post(base),Map.of("name",name,"price",-1))).andExpect(status().isBadRequest());
        int id = ok(admin,post(base),item).required("id").asInt();
        denied(owner,delete(base+"/"+id),Map.of());
        assertThat(read(owner,base).toString()).contains(name);
        assertThat(read(owner,base+"/tags").toString()).contains(name.toLowerCase(Locale.ROOT));
        String path = base+"/"+id;
        ok(admin,put(path),Map.of("name",name,"price",7,"tags",List.of()));
        assertThat(read(owner,path).required("price").asInt()).isEqualTo(7);
        ok(admin,delete(path),Map.of());
        assertThat(read(owner,base).toString()).doesNotContain(name);
    }

    @Test void mapPoiAndTypeLifecycle() throws Exception {
        String types = "/api/poi-types";
        var type = Map.of("name",name,"icon","X");
        denied(owner,post(types),type);
        int typeId = ok(admin,post(types),type).required("id").asInt();
        ok(admin,put(types+"/"+typeId),Map.of("name",name+"2"));
        assertThat(read(owner,types).toString()).contains(name+"2");
        String base = "/api/worlds/"+world+"/map/pois";
        var point = Map.of("poiTypeId",typeId,"xPct",10,"yPct",20,"label",name);
        denied(null,post(base),point);
        int id = ok(owner,post(base),point).required("id").asInt();
        String path = base+"/"+id;
        ok(owner,put(path),Map.of("label","Edited"));
        denied(other,put(path),Map.of("label","Not mine"));
        denied(other,delete(path),Map.of());
        mvc.perform(as(admin,delete("/api/worlds/999999/map/pois/"+id),Map.of())).andExpect(status().isNotFound());
        assertThat(read(owner,base).toString()).contains("Edited");
        ok(owner,delete(path),Map.of());
        assertThat(read(owner,base).size()).isZero();
        ok(admin,delete(types+"/"+typeId),Map.of());
    }

    @Test void timelinePositionEpochAndUnplace() throws Exception {
        String root = "/api/worlds/"+world;
        String base = root+"/events";
        var event = Map.of("title",name,"type","WORLD","tags",List.of(name));
        int id = ok(owner,post(base),event).required("id").asInt();
        String path = base+"/"+id;
        assertThat(read(owner,base+"/unpositioned").size()).isEqualTo(1);
        ok(owner,put(path),event);
        ok(owner,patch(path+"/assign-position"),Map.of());
        assertThat(read(owner,path).required("sequenceOrder").asInt()).isPositive();
        assertThat(read(owner,base+"/tags").toString()).contains(name.toLowerCase(Locale.ROOT));
        String epochs = root+"/epochs";
        var epoch = Map.of("label","First","startAtEventId",id,"color","#123abc");
        denied(null,get(epochs),Map.of());
        int another = ok(owner,post(base),event).required("id").asInt();
        mvc.perform(as(owner,patch(path+"/assign-position"),Map.of("afterEventId",another)))
                .andExpect(status().isBadRequest());
        ok(owner,patch(base+"/"+another+"/assign-position"),Map.of("afterEventId",id));
        assertThat(read(owner,base+"/"+another).path("sequenceOrder").asInt())
                .isGreaterThan(read(owner,path).path("sequenceOrder").asInt());
        int secondWorld = ok(admin,post("/api/worlds"),Map.of("name",name+"2")).required("id").asInt();
        mvc.perform(as(admin,post("/api/worlds/"+secondWorld+"/epochs"),epoch)).andExpect(status().isNotFound());
        int epochId = ok(admin,post(epochs),epoch).required("id").asInt();
        ok(admin,put(epochs+"/"+epochId),epoch);
        ok(admin,put(root),Map.of("name",name,"userCanEdit",false,"userCanDelete",false));
        denied(owner,put(epochs+"/"+epochId),epoch);
        denied(owner,delete(epochs+"/"+epochId),Map.of());
        ok(admin,delete(epochs+"/"+epochId),Map.of());
        ok(admin,put(root),Map.of("name",name,"userCanEdit",true,"userCanDelete",true));
        ok(owner,delete(path+"/position"),Map.of());
        assertThat(read(owner,path).required("sequenceOrder").isNull()).isTrue();
        ok(owner,delete(path),Map.of());
    }

    @Test void completingIdeaCannotCreateWikiEntryInReadOnlyWorld() throws Exception {
        ok(admin,put("/api/worlds/"+world),Map.of("name",name,"userCanEdit",false));
        int id = ok(owner,post("/api/ideas"),Map.of("title",name,"tags",List.of(name))).required("id").asInt();
        var done = ok(owner,patch("/api/ideas/"+id+"/status"),Map.of("status","done"));
        assertThat(done.required("wikiStubCreated").asBoolean()).isFalse();
        assertThat(read(admin,"/api/wiki?worldId="+world).size()).isZero();
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate db;

    // AL-C2-005 Check persisted rows, including tags which have no direct world ID.
    @Test void worldDeletionOnlyRemovesItsOwnDependencies() throws Exception {
        int keep = ok(admin,post("/api/worlds"),Map.of("name",name+"-keep")).required("id").asInt();
        int type = ok(admin,post("/api/poi-types"),Map.of("name",name,"icon","X")).required("id").asInt();
        var events = new java.util.HashMap<Integer,Integer>();
        for (int id : List.of(world,keep)) {
            String base = "/api/worlds/"+id;
            int event = ok(owner,post(base+"/events"),Map.of("title",name,"type","WORLD","tags",List.of(name)))
                    .required("id").asInt();
            events.put(id,event);
            ok(owner,patch(base+"/events/"+event+"/assign-position"),Map.of());
            ok(admin,post(base+"/epochs"),Map.of("label","Age","startAtEventId",event,"color","#123abc"));
            ok(owner,post("/api/wiki"),Map.of("title",name,"worldId",id,"type","TERM","body","Test"));
            ok(owner,post(base+"/map/pois"),Map.of("poiTypeId",type,"xPct",0.5,"yPct",0.5,"label",name));
            checkWorldRows(id,event,1);
        }
        ok(admin,delete("/api/worlds/"+world),Map.of());
        checkWorldRows(world,events.get(world),0);
        checkWorldRows(keep,events.get(keep),1);
    }

    private void checkWorldRows(int id,int event,int expected) {
        for (String sql : List.of("select count(*) from timeline_events where world_id=?",
                "select count(*) from timeline_epochs where world_id=?",
                "select count(*) from wiki_entries where world_id=?",
                "select count(*) from map_poi where world_id=?")) {
            assertThat(db.queryForObject(sql,Integer.class,id)).as(sql).isEqualTo(expected);
        }
        assertThat(db.queryForObject("select count(*) from event_tags where event_id=?",Integer.class,event))
                .isEqualTo(expected);
    }

    // AL-D2-001 MariaDB can give several comments the same second.
    @Test void newestCommentWinsTimestampTie() throws Exception {
        int idea = ok(owner,post("/api/ideas"),Map.of("title",name)).required("id").asInt();
        String path = "/api/ideas/"+idea+"/comments";
        for (String text : List.of("first","second","third")) {
            ok(owner,post(path),Map.of("body",text));
        }
        assertThat(db.update("update idea_comments set created_at=? where idea_id=?",
                java.sql.Timestamp.valueOf("2026-01-02 12:00:00"),idea)).isEqualTo(3);
        assertThat(read(owner,path).findValuesAsText("body")).containsExactly("third","second","first");
    }
}
