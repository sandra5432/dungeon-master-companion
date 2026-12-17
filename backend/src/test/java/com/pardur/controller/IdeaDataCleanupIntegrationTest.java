package com.pardur.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.repository.IdeaImageRepository;
import com.pardur.repository.IdeaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Exercises idea test-data cleanup against the actual H2 schema and REST API. */
@SpringBootTest(properties = {"app.discord.webhook-url=",
        "spring.datasource.url=${PARDUR_LAB_CLEANUP:jdbc:h2:mem:pardur-idea-cleanup;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE}"})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class IdeaDataCleanupIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired IdeaRepository ideas;
    @Autowired IdeaImageRepository images;

    @Test
    void deletingIdeaWithImageDeletesOnlyItsOwnData() throws Exception {
        int ideaId = createIdea("Cleanup with image");
        int otherId = createIdea("Cleanup unaffected idea");
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode("UklGRiQAAABXRUJQVlA4IBgAAAAwAQCdASoEAAQAAgA0JaQAA3AA/vv9UAA=");
            var upload = mvc.perform(multipart("/api/ideas/{id}/images", ideaId)
                    .file(new MockMultipartFile("file", "test.webp", "image/webp", bytes))
                    .with(httpBasic("admin", "4711")))
                    .andExpect(status().isCreated()).andReturn();
            int imageId = mapper.readTree(upload.getResponse().getContentAsString()).get("id").asInt();
            assertThat(images.existsById(imageId)).isTrue();

            mvc.perform(delete("/api/ideas/{id}", ideaId).with(httpBasic("admin", "4711")))
                    .andExpect(status().isNoContent());
            assertThat(ideas.existsById(ideaId)).isFalse();
            assertThat(images.existsById(imageId)).isFalse();
            assertThat(ideas.existsById(otherId)).isTrue();
        } finally {
            if (ideas.existsById(ideaId)) mvc.perform(delete("/api/ideas/{id}", ideaId).with(httpBasic("admin", "4711")));
            mvc.perform(delete("/api/ideas/{id}", otherId).with(httpBasic("admin", "4711")))
                    .andExpect(status().isNoContent());
        }
    }

    private int createIdea(String title) throws Exception {
        var result = mvc.perform(post("/api/ideas").with(httpBasic("admin", "4711"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(java.util.Map.of("title", title))))
                .andExpect(status().isCreated()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }
}
