package com.pardur.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.model.*;
import com.pardur.repository.*;
import com.pardur.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import java.util.UUID;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=${PARDUR_LAB_UPLOAD:jdbc:h2:mem:pardur-image-uploads;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE}")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ImageUploadIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired WorldRepository worlds;
    @Autowired WikiEntryRepository entries;
    @Autowired IdeaRepository ideas;
    @Autowired McpAccessService access;
    @Autowired BCryptPasswordEncoder encoder;
    @MockBean McpFileDownloader downloader;

    private User user(String role) {
        var u = new User();
        u.setUsername("image-" + UUID.randomUUID()); u.setPassword(encoder.encode("test-only"));
        u.setRole(role); u.setMcpEnabled(true);
        return users.save(u);
    }
    private World world() {
        var w = new World(); w.setName("image-" + UUID.randomUUID()); w.setUserCanEdit(true);
        return worlds.save(w);
    }
    private WikiEntry entry(World world, User owner) {
        var e = new WikiEntry(); e.setWorld(world); e.setCreatedBy(owner); e.setTitle("Existing wiki");
        e.setType(WikiEntryType.TERM); e.setBody("Keep this body");
        return entries.save(e);
    }
    private byte[] png() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(24, 16, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
    private String rpc(String name, Map<String, ?> args) throws Exception {
        return mapper.writeValueAsString(Map.of("jsonrpc","2.0","id",1,"method","tools/call",
                "params",Map.of("name",name,"arguments",args)));
    }

    @Test
    void attachesChatGptFileAndRejectsUnauthorizedBeforeDownloading() throws Exception {
        User owner = user("USER"), other = user("USER");
        World world = world();
        WikiEntry e = entry(world, owner);
        String url = "https://files.oaiusercontent.com/test";
        when(downloader.download(url, 10 * 1024 * 1024)).thenReturn(png());
        var args = Map.of("id", e.getId(), "caption", "Map", "file", Map.of("file_id","file-test","download_url",url));
        String request = rpc("attach_wiki_image", args);
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(other.getId()))
                        .contentType("application/json").content(request))
                .andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(downloader);
        var res = mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(owner.getId()))
                        .contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        var result = mapper.readTree(mapper.readTree(res).at("/result/content/0/text").asText());
        int imageId = result.at("/image/id").asInt();
        assertThat(imageId).isPositive();
        assertThat(entries.findById(e.getId()).orElseThrow().getBody()).isEqualTo("Keep this body");
        mvc.perform(get("/api/wiki/images/" + imageId)).andExpect(status().isForbidden());
        var bytes = mvc.perform(get("/api/wiki/images/" + imageId)
                        .with(httpBasic(owner.getUsername(), "test-only"))).andExpect(status().isOk())
                .andExpect(content().contentType("image/webp")).andReturn().getResponse().getContentAsByteArray();
        assertThat(WebpImages.isWebp(bytes)).isTrue();
        world.setUserCanEdit(false); worlds.save(world);
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(owner.getId()))
                        .contentType("application/json").content(request)).andExpect(jsonPath("$.result.isError").value(true));
        verify(downloader, times(1)).download(url, 10 * 1024 * 1024);
    }

    @Test
    void normalBrowserUploadsStoreWebpForWikiIdeasAndMap() throws Exception {
        User admin = user("ADMIN"); World world = world(); WikiEntry e = entry(world, admin);
        Idea idea = new Idea(); idea.setTitle("Image idea"); idea.setCreatedBy(admin); idea = ideas.save(idea);
        byte[] png = png();
        var file = new MockMultipartFile("file","picture.png","image/png",png);
        String wikiJson = mvc.perform(multipart("/api/wiki/" + e.getId() + "/images").file(file)
                .with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int wi = mapper.readTree(wikiJson).path("id").asInt();
        mvc.perform(get("/api/wiki/images/" + wi)).andExpect(status().isForbidden());
        assertThat(WebpImages.isWebp(mvc.perform(get("/api/wiki/images/" + wi)
                        .with(httpBasic(admin.getUsername(), "test-only"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray())).isTrue();
        String ideaJson = mvc.perform(multipart("/api/ideas/" + idea.getId() + "/images").file(file)
                .with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/webp")).andReturn().getResponse().getContentAsString();
        int ii = mapper.readTree(ideaJson).path("id").asInt();
        assertThat(WebpImages.isWebp(mvc.perform(get("/api/ideas/" + idea.getId() + "/images/" + ii + "/data")
                .with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray())).isTrue();
        mvc.perform(multipart("/api/worlds/" + world.getId() + "/map/background").file(file)
                .with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isNoContent());
        assertThat(WebpImages.isWebp(mvc.perform(get("/api/worlds/" + world.getId() + "/map/background"))
                .andExpect(status().isOk()).andExpect(content().contentType("image/webp"))
                .andReturn().getResponse().getContentAsByteArray())).isTrue();
    }
}
