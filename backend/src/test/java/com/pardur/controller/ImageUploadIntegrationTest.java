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
    void advertisesChatGptFileParameterForWikiImages() throws Exception {
        var response = mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(user("USER").getId()))
                        .contentType("application/json")
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var tool = java.util.stream.StreamSupport.stream(mapper.readTree(response).at("/result/tools").spliterator(), false)
                .filter(t -> "attach_wiki_image".equals(t.path("name").asText())).findFirst().orElseThrow();
        assertThat(tool.path("_meta").path("openai/fileParams")).isEqualTo(mapper.readTree("[\"file\"]"));
        assertThat(tool.path("_meta").path("openai/widgetAccessible").asBoolean()).isTrue();
        assertThat(tool.path("description").asText()).contains("source=chat").doesNotContain("choose_wiki_image");
        var file = tool.at("/inputSchema/properties/file");
        assertThat(file.path("type").asText()).isEqualTo("object");
        assertThat(file.path("required")).isEqualTo(mapper.readTree("[\"download_url\",\"file_id\"]"));
        for (String field : java.util.List.of("download_url", "file_id", "mime_type", "file_name")) {
            assertThat(file.path("properties").path(field).path("type").asText()).isEqualTo("string");
        }
    }

    @Test
    void pickerRequiresEditAccessAndServesOnlyItsOwnWidget() throws Exception {
        User owner = user("USER"), other = user("USER");
        var entry = entry(world(), owner);
        String bearer = "Bearer " + access.issue(owner.getId());
        var request = rpc("choose_wiki_image", Map.of("id", entry.getId(), "caption", "Map"));
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(other.getId()))
                        .contentType("application/json").content(request))
                .andExpect(jsonPath("$.result.isError").value(true));
        mvc.perform(post("/mcp").header("Authorization", bearer).contentType("application/json").content(request))
                .andExpect(jsonPath("$.result.structuredContent.id").value(entry.getId()))
                .andExpect(jsonPath("$.result.structuredContent.title").value("Existing wiki"))
                .andExpect(jsonPath("$.result.structuredContent.caption").value("Map"))
                .andExpect(jsonPath("$.result.structuredContent.body").doesNotExist());
        var list = mvc.perform(post("/mcp").header("Authorization", bearer).contentType("application/json")
                .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"resources/list\"}"))
                .andReturn().getResponse().getContentAsString();
        String uri = mapper.readTree(list).at("/result/resources/0/uri").asText();
        assertThat(uri).isEqualTo("ui://pardur/wiki-image-v6.html");
        for (String resource : java.util.List.of(uri, "ui://pardur/wiki-image-v5.html", "ui://pardur/wiki-image-v4.html", "ui://pardur/wiki-image-v3.html", "file:///application.yml")) {
            var read = mvc.perform(post("/mcp").header("Authorization", bearer).contentType("application/json")
                    .content(mapper.writeValueAsString(Map.of("jsonrpc","2.0","id",1,"method","resources/read",
                            "params",Map.of("uri",resource)))));
            if (resource.startsWith("ui://")) {
                read.andExpect(jsonPath("$.result.contents[0].uri").value(resource)).andExpect(jsonPath("$.result.contents[0].mimeType").value("text/html;profile=mcp-app"))
                    .andExpect(jsonPath("$.result.contents[0].text").value(org.hamcrest.Matchers.containsString("selectFiles")));
            } else read.andExpect(jsonPath("$.error").exists());
        }
        verifyNoInteractions(downloader);
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void expiredDirectFileReportsDownloadFailureWithoutPicker(org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        var owner = user("USER");
        var entry = entry(world(), owner);
        String url = "https://files.oaiusercontent.com/expired";
        when(downloader.download(url, 10 * 1024 * 1024)).thenThrow(
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Expired"));
        var args = Map.of("id", entry.getId(), "source", "chat",
                "file", Map.of("file_id", "file-test", "download_url", url));
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(owner.getId()))
                        .contentType("application/json").content(rpc("attach_wiki_image", args)))
                .andExpect(jsonPath("$.result.isError").value(true))
                .andExpect(jsonPath("$.result.content[0].text").value("IMAGE_DOWNLOAD_FAILED: Expired"));
        verify(downloader).download(url, 10 * 1024 * 1024);
        assertThat(output.getOut().lines().filter(line -> line.contains("MCP_IMAGE")).toList().toString())
                .contains("operation=upload stage=download outcome=http_400")
                .doesNotContain(url, "file-test", "Expired", "Bearer");
    }

    @Test
    void attachesChatGptFileAndRejectsUnauthorizedBeforeDownloading() throws Exception {
        User owner = user("USER"), other = user("USER");
        World world = world();
        WikiEntry e = entry(world, owner);
        String url = "https://files.oaiusercontent.com/test";
        when(downloader.download(url, 10 * 1024 * 1024)).thenReturn(png());
        var args = Map.of("id", e.getId(), "caption", "Map", "file", Map.of("file_id","file-test","download_url",url));
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(owner.getId()))
                        .contentType("application/json").content(rpc("attach_wiki_image", args)))
                .andExpect(jsonPath("$.result.isError").value(true))
                .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.containsString("which source")));
        var selected = new java.util.HashMap<String,Object>(args);
        selected.put("source", "chat");
        String request = rpc("attach_wiki_image", selected);
        mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(other.getId()))
                        .contentType("application/json").content(request))
                .andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(downloader);
        // AL-E2-006 preserve an existing gallery image and its bytes.
        var prior = mvc.perform(multipart("/api/wiki/" + e.getId() + "/images")
                .file(new MockMultipartFile("file","prior.png","image/png",png()))
                .with(httpBasic(owner.getUsername(),"test-only"))).andExpect(status().isCreated())
                .andReturn().getResponse();
        int oldId = mapper.readTree(prior.getContentAsByteArray()).required("id").asInt();
        var original = mvc.perform(get("/api/wiki/images/"+oldId).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var res = mvc.perform(post("/mcp").header("Authorization","Bearer " + access.issue(owner.getId()))
                        .contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        var result = mapper.readTree(mapper.readTree(res).at("/result/content/0/text").asText());
        int imageId = result.at("/image/id").asInt();
        assertThat(imageId).isPositive().isNotEqualTo(oldId);
        mvc.perform(get("/api/wiki/"+e.getId()).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(jsonPath("$.images[*].id",org.hamcrest.Matchers.containsInAnyOrder(oldId,imageId)));
        mvc.perform(get("/api/wiki/images/"+oldId).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(content().bytes(original));
        String name = result.path("fileName").asText();
        assertThat(mapper.readTree(res).at("/result/structuredContent/fileName").asText()).isEqualTo(name);
        assertThat(name).matches("existing_wiki_\\d{8}-\\d{6}-\\d{3}Z\\.webp");
        assertThat(result.at("/image/caption").asText()).isEqualTo("Map");
        assertThat(entries.findById(e.getId()).orElseThrow().getBody()).isEqualTo("Keep this body");
        mvc.perform(get("/api/wiki/images/" + imageId)).andExpect(status().isForbidden());
        var bytes = mvc.perform(get("/api/wiki/images/" + imageId)
                        .with(httpBasic(owner.getUsername(), "test-only"))).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "inline; filename=\"" + name + "\""))
                .andExpect(content().contentType("image/webp")).andReturn().getResponse().getContentAsByteArray();
        assertThat(WebpImages.isWebp(bytes)).isTrue();
        assertThat(ImageIO.read(new java.io.ByteArrayInputStream(bytes)).getWidth()).isEqualTo(24);
        String imagePath = "/api/wiki/images/" + imageId;
        mvc.perform(put(imagePath).with(httpBasic(other.getUsername(), "test-only"))
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(put(imagePath).with(httpBasic(owner.getUsername(), "test-only"))
                .contentType("application/json").content("{\"caption\":\"New caption\",\"sortOrder\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.caption").value("New caption"));
        world.setUserCanEdit(false); worlds.save(world);
        mvc.perform(delete(imagePath).with(httpBasic(owner.getUsername(), "test-only"))).andExpect(status().isForbidden());
        mvc.perform(delete(imagePath).with(httpBasic(user("ADMIN").getUsername(), "test-only"))).andExpect(status().isNoContent());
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
        String ideaImages = "/api/ideas/" + idea.getId() + "/images";
        mvc.perform(get(ideaImages).with(httpBasic(admin.getUsername(),"test-only"))).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(delete(ideaImages+"/"+ii).with(httpBasic(user("USER").getUsername(),"test-only"))).andExpect(status().isForbidden());
        mvc.perform(delete(ideaImages+"/"+ii).with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isNoContent());
        mvc.perform(multipart("/api/worlds/" + world.getId() + "/map/background").file(file)
                .with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isNoContent());
        String bg = "/api/worlds/" + world.getId() + "/map/background";
        mvc.perform(get(bg)).andExpect(status().isForbidden());
        mvc.perform(patch(bg+"/scale").with(httpBasic(admin.getUsername(),"test-only")).contentType("application/json")
                .content("{\"scale\":2}")).andExpect(status().isNoContent());
        assertThat(WebpImages.isWebp(mvc.perform(get(bg).with(httpBasic(admin.getUsername(),"test-only")))
                .andExpect(header().string("X-Bg-Scale","2.0"))
                .andExpect(status().isOk()).andExpect(content().contentType("image/webp"))
                .andReturn().getResponse().getContentAsByteArray())).isTrue();
        mvc.perform(delete(bg).with(httpBasic(admin.getUsername(),"test-only"))).andExpect(status().isNoContent());
    }

    // AL-E2-007 Browser and server share the actual resource, arguments and response.
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="PARDUR_WIDGET_BROWSER",matches="1")
    @org.junit.jupiter.api.Timeout(60)
    void confirmedBrowserSelectionPersistsThroughMcp() throws Exception {
        var owner = user("USER");
        var article = entry(world(), owner);
        String bearer = "Bearer " + access.issue(owner.getId());
        var picker = mcpResult(bearer, rpc("choose_wiki_image",Map.of("id",article.getId(),"caption","Library")));
        var uri = mcpResult(bearer,"{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"resources/list\"}")
                .at("/result/resources/0/uri").asText();
        var html = mcpResult(bearer,mapper.writeValueAsString(Map.of("jsonrpc","2.0","id",2,
                "method","resources/read","params",Map.of("uri",uri)))).at("/result/contents/0/text").asText();
        byte[] image = png();
        when(downloader.download("https://files.oaiusercontent.com/roundtrip",10 * 1024 * 1024)).thenReturn(image);
        Process browser = new ProcessBuilder("node","src/test/js/widgetRoundTrip.cjs")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (var writer = browser.outputWriter(java.nio.charset.StandardCharsets.UTF_8);
             var reader = browser.inputReader(java.nio.charset.StandardCharsets.UTF_8)) {
            writer.write(mapper.writeValueAsString(Map.of("html",html,"picker",picker.required("result"),"png",image))+"\n");
            writer.flush();
            var line = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try { return reader.readLine(); }
                catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
            }).orTimeout(30, java.util.concurrent.TimeUnit.SECONDS).whenComplete((v,e)->{
                if (e!=null) browser.destroyForcibly();
            }).get();
            assertThat(line).isNotBlank();
            var call = mapper.readTree(line);
            assertThat(call.at("/params/name").asText()).isEqualTo("attach_wiki_image");
            assertThat(call.at("/params/arguments/source").asText()).isEqualTo("chat");
            assertThat(call.at("/params/arguments/id").asInt()).isEqualTo(article.getId());
            var reply = mcpResult(bearer,line);
            writer.write(mapper.writeValueAsString(reply)+"\n");
            writer.flush();
            assertThat(browser.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            assertThat(browser.exitValue()).isZero();
            int id = reply.at("/result/structuredContent/image/id").asInt();
            mvc.perform(get("/api/wiki/"+article.getId()).with(httpBasic(owner.getUsername(),"test-only")))
                    .andExpect(jsonPath("$.images.length()").value(1))
                    .andExpect(jsonPath("$.images[0].id").value(id))
                    .andExpect(jsonPath("$.images[0].caption").value("Library"))
                    .andExpect(jsonPath("$.body").value("Keep this body"));
        } finally { browser.destroyForcibly(); }
    }

    @Test
    void directTransferRequiresConnectorFileBeforeWriting() throws Exception {
        var owner = user("USER");
        var article = entry(world(), owner);
        String bearer = "Bearer " + access.issue(owner.getId());
        var tools = mcpResult(bearer, """
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}
                """).at("/result/tools");
        for (var tool : tools) {
            if ("attach_wiki_image".equals(tool.path("name").asText())) {
                assertThat(tool.at("/inputSchema/required")).isEqualTo(mapper.readTree("[\"id\",\"source\"]"));
                assertThat(tool.at("/inputSchema/properties/file/description").asText()).contains("automatically");
            }
        }
        var args = new java.util.HashMap<String,Object>();
        args.put("id", article.getId());
        args.put("source", "chat");
        for (String code : java.util.List.of("IMAGE_FILE_MISSING", "IMAGE_FILE_INVALID")) {
            mvc.perform(post("/mcp").header("Authorization", bearer).contentType("application/json")
                            .content(rpc("attach_wiki_image", args)))
                    .andExpect(jsonPath("$.result.isError").value(true))
                    .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.startsWith(code)));
            args.put("file", Map.of("file_id","test","download_url"," "));
        }
        verifyNoInteractions(downloader);
        mvc.perform(get("/api/wiki/"+article.getId()).with(httpBasic(owner.getUsername(),"test-only")))
                .andExpect(jsonPath("$.images.length()").value(0));
    }

    private com.fasterxml.jackson.databind.JsonNode mcpResult(String bearer, String message) throws Exception {
        var response = mvc.perform(post("/mcp").header("Authorization",bearer)
                .contentType("application/json").content(message))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").doesNotExist())
                .andReturn().getResponse();
        return mapper.readTree(response.getContentAsByteArray());
    }
}
