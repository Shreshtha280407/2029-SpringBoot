package com.devconnect.DevConnect;

import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
@AutoConfigureMockMvc
@DirtiesContext
class DevConnectApplicationTests {
    private static final String DEVELOPERS = "/api/v1/developers";
    private static final String PROJECTS = "/api/v1/projects";
    private static final long UNKNOWN = Long.MAX_VALUE;
    private static final String SCHEMA = "devconnect_test_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DeveloperRepository developers;
    @Autowired private ProjectRepository projects;
    @Autowired private SkillRepository skills;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configureSchema(DynamicPropertyRegistry properties) {
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
    }

    @BeforeEach
    void clearTestData() {
        projects.deleteAll();
        developers.deleteAll();
        skills.deleteAll();
    }

    @Test
    void collectionsAndSearchReturnEmptyArraysAndUnknownResourcesReturn404() throws Exception {
        mvc.perform(get(DEVELOPERS)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(PROJECTS)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(DEVELOPERS + "/search").param("skill", "unmatched"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(PROJECTS + "/search").param("skill", "unmatched"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(DEVELOPERS + "/search")).andExpect(status().isBadRequest());
        mvc.perform(get(PROJECTS + "/search").param("skill", " "))
                .andExpect(status().isBadRequest());
        mvc.perform(get(DEVELOPERS + "/{id}", UNKNOWN)).andExpect(status().isNotFound());
        mvc.perform(get(PROJECTS + "/{id}", UNKNOWN)).andExpect(status().isNotFound());
        mvc.perform(get(PROJECTS + "/developers/{id}", UNKNOWN)).andExpect(status().isNotFound());
        mvc.perform(patch(DEVELOPERS + "/{id}", UNKNOWN).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
        mvc.perform(put(DEVELOPERS + "/{id}", UNKNOWN).contentType(APPLICATION_JSON).content(developerBody(1).toString()))
                .andExpect(status().isNotFound());
        mvc.perform(patch(PROJECTS + "/{id}", UNKNOWN).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
        mvc.perform(put(PROJECTS + "/{id}", UNKNOWN).contentType(APPLICATION_JSON).content(projectBody(1).toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void developerWriteSearchAndReplacementPersistAcrossRequests() throws Exception {
        long java = skills.save(new Skill("Java", "Language")).getId();
        long alsoJava = skills.save(new Skill("Java", "Lab fixture")).getId();
        ObjectNode body = developerBody(1);
        body.put("linkedInUrl", "https://example.com/profile");
        body.putArray("skillIds").add(java).add(java).add(alsoJava);
        JsonNode created = createDeveloper(body);
        long id = created.get("id").asLong();
        JsonNode timestamp = created.get("createdAt");
        assertThat(id).isPositive();
        assertThat(created.properties()).extracting(Map.Entry::getKey).containsExactlyInAnyOrder(
                "id", "name", "email", "bio", "yearsOfExperience", "githubUrl", "linkedinUrl", "skills",
                "activeProjectCount", "createdAt", "updatedAt");
        assertThat(created.get("skills").toString()).isEqualTo("[\"Java\"]");
        assertThat(created.get("yearsOfExperience").asDouble()).isEqualTo(2.5);
        assertThat(created.get("linkedinUrl").asString()).isEqualTo("https://example.com/profile");

        assertThat(response(mvc.perform(get(DEVELOPERS + "/{id}", id)).andExpect(status().isOk()))).isEqualTo(created);
        mvc.perform(get(DEVELOPERS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(DEVELOPERS + "/search").param("skill", " jAvA "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(DEVELOPERS + "/search").param("skill", "jav"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));

        String revisedBio = "A".repeat(500);
        JsonNode patched = response(mvc.perform(patch(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON)
                        .content(json.createObjectNode().put("bio", revisedBio).toString()))
                .andExpect(status().isOk()));
        assertThat(patched.get("createdAt")).isEqualTo(timestamp);
        assertThat(patched.get("updatedAt")).isNotEqualTo(created.get("updatedAt"));
        assertThat(patched.get("bio").asString()).isEqualTo(revisedBio);
        assertThat(patched.get("skills")).isEqualTo(created.get("skills"));
        assertThat(patched.get("githubUrl")).isEqualTo(created.get("githubUrl"));

        JsonNode cleared = response(mvc.perform(patch(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON)
                        .content("{\"skillIds\":[]}"))
                .andExpect(status().isOk()));
        assertThat(cleared.get("skills").isEmpty()).isTrue();
        assertThat(cleared.get("bio").asString()).isEqualTo(revisedBio);
        assertThat(cleared.get("updatedAt")).isNotEqualTo(patched.get("updatedAt"));
        assertThat(cleared.get("createdAt")).isEqualTo(timestamp);

        mvc.perform(put(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"bio\":\"Incomplete\"}"))
                .andExpect(status().isBadRequest());
        ObjectNode replacement = developerBody(1);
        replacement.put("name", "Replaced Developer");
        replacement.put("phoneNumber", "+919999900001");
        replacement.putArray("skillIds").add(java);
        replacement.remove("githubUrl");
        JsonNode replaced = response(mvc.perform(put(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON)
                .content(replacement.toString())).andExpect(status().isOk()));
        assertThat(replaced.get("id").asLong()).isEqualTo(id);
        assertThat(replaced.get("createdAt")).isEqualTo(timestamp);
        assertThat(replaced.get("skills").toString()).isEqualTo("[\"Java\"]");
        assertThat(replaced.get("githubUrl").isNull()).isTrue();
        assertThat(replaced.get("linkedinUrl").isNull()).isTrue();
        assertThat(response(mvc.perform(get(DEVELOPERS + "/{id}", id)).andExpect(status().isOk()))).isEqualTo(replaced);
        assertThat(jdbc.queryForObject("select developer_phone_number from " + SCHEMA + ".developers where developer_id = ?",
                String.class, id)).isEqualTo("+919999900001");
        assertThat(jdbc.queryForObject("select skill_id from " + SCHEMA + ".developer_skills where developer_id = ?",
                Long.class, id)).isEqualTo(java);
    }

    @Test
    void developerRejectsDuplicateContactsNullPatchAndServerFields() throws Exception {
        long id = createDeveloper(developerBody(1)).get("id").asLong();
        ObjectNode other = developerBody(2);
        long otherId = createDeveloper(other).get("id").asLong();
        postDeveloper(developerBody(3).put("email", other.get("email").asString())).andExpect(status().isConflict());
        postDeveloper(developerBody(3).put("phoneNumber", other.get("phoneNumber").asString())).andExpect(status().isConflict());

        mvc.perform(patch(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON)
                        .content(json.createObjectNode().set("email", other.get("email")).toString()))
                .andExpect(status().isConflict());
        mvc.perform(put(DEVELOPERS + "/{id}", otherId).contentType(APPLICATION_JSON).content(developerBody(1).toString()))
                .andExpect(status().isConflict());
        mvc.perform(patch(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"githubUrl\":null}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(DEVELOPERS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"yearsOfExperience\":61}"))
                .andExpect(status().isBadRequest());
        postDeveloper(developerBody(3).put("id", 99)).andExpect(status().isBadRequest());
        postDeveloper(developerBody(3).put("createdAt", "2000-01-01T00:00:00")).andExpect(status().isBadRequest());

        ObjectNode invalid = developerBody(3);
        invalid.putArray("skillIds").add(UNKNOWN);
        postDeveloper(invalid).andExpect(status().isNotFound());
        mvc.perform(get(DEVELOPERS + "/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("developer1@example.com"))
                .andExpect(jsonPath("$.githubUrl").value("https://example.com/Git"));
        assertThat(developers.count()).isEqualTo(2);
    }

    @Test
    void projectLifecycleUsesOwnerAndMembershipAndPersistsReplacements() throws Exception {
        long owner = createDeveloper(developerBody(1)).get("id").asLong();
        long contributor = createDeveloper(developerBody(2)).get("id").asLong();
        long outsider = createDeveloper(developerBody(3)).get("id").asLong();
        long java = skills.save(new Skill("Java", "Language")).getId();
        long alsoJava = skills.save(new Skill("java", "Lab fixture")).getId();
        long sql = skills.save(new Skill("SQL", "Database")).getId();

        ObjectNode body = projectBody(owner);
        body.putArray("techStackIds").add(java).add(alsoJava).add(sql);
        body.putArray("members").addObject().put("developerId", owner).put("role", "OWNER");
        body.withArray("members").addObject().put("developerId", contributor).put("role", "CONTRIBUTOR");
        JsonNode created = response(postProject(body).andExpect(status().isCreated()));
        long id = created.get("id").asLong();
        assertThat(created.properties()).extracting(Map.Entry::getKey).containsExactlyInAnyOrder(
                "id", "projectTitle", "description", "ownerId", "techStack", "githubUrl", "members", "createdAt");
        assertThat(created.get("members").get(0).properties()).extracting(Map.Entry::getKey)
                .containsExactlyInAnyOrder("developerId", "role", "joinedAt");
        assertThat(response(mvc.perform(get(PROJECTS + "/{id}", id)).andExpect(status().isOk()))).isEqualTo(created);
        mvc.perform(get(PROJECTS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(PROJECTS + "/search").param("skill", "JAVA")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(PROJECTS + "/search").param("skill", "JavaScript")).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        for (long developerId : List.of(owner, contributor)) {
            mvc.perform(get(PROJECTS + "/developers/{id}", developerId)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id));
        }
        mvc.perform(get(PROJECTS + "/developers/{id}", outsider)).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get(DEVELOPERS + "/{id}", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProjectCount").value(1));

        ObjectNode partial = json.createObjectNode().put("description", "Revised description");
        partial.putArray("members").addObject().put("developerId", contributor).put("role", "ADMIN");
        JsonNode patched = response(mvc.perform(patch(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON)
                .content(partial.toString())).andExpect(status().isOk()));
        assertThat(patched.get("techStack")).isEqualTo(created.get("techStack"));
        assertThat(patched.get("createdAt")).isEqualTo(created.get("createdAt"));
        assertThat(patched.get("description").asString()).isEqualTo("Revised description");
        assertThat(patched.get("members").size()).isEqualTo(1);
        assertThat(patched.get("members").get(0).get("role").asString()).isEqualTo("ADMIN");
        assertThat(patched.get("members").get(0).get("joinedAt")).isEqualTo(created.get("members").get(1).get("joinedAt"));
        mvc.perform(get(PROJECTS + "/developers/{id}", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));

        mvc.perform(put(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"description\":\"Incomplete\"}"))
                .andExpect(status().isBadRequest());
        ObjectNode replacement = projectBody(outsider);
        replacement.remove("githubUrl");
        replacement.putArray("techStackIds").add(sql);
        JsonNode replaced = response(mvc.perform(put(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON)
                .content(replacement.toString())).andExpect(status().isOk()));
        assertThat(replaced.get("id").asLong()).isEqualTo(id);
        assertThat(replaced.get("createdAt")).isEqualTo(created.get("createdAt"));
        assertThat(replaced.get("ownerId").asLong()).isEqualTo(outsider);
        assertThat(replaced.get("githubUrl").isNull()).isTrue();
        assertThat(replaced.get("techStack").toString()).isEqualTo("[\"SQL\"]");
        assertThat(replaced.get("members").isEmpty()).isTrue();
        assertThat(response(mvc.perform(get(PROJECTS + "/{id}", id)).andExpect(status().isOk()))).isEqualTo(replaced);
        mvc.perform(get(PROJECTS + "/developers/{id}", contributor)).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get(PROJECTS + "/developers/{id}", outsider)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        assertThat(jdbc.queryForObject("select count(*) from " + SCHEMA + ".project_members", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select skill_id from " + SCHEMA + ".project_tech_stack where project_id = ?",
                Long.class, id)).isEqualTo(sql);
    }

    @Test
    void projectValidatesRelatedIdsAndRollsBackFailedChanges() throws Exception {
        long owner = createDeveloper(developerBody(1)).get("id").asLong();
        postProject(projectBody(UNKNOWN)).andExpect(status().isNotFound());
        postProject(projectBody(owner).put("projectId", 99)).andExpect(status().isBadRequest());
        ObjectNode duplicate = projectBody(owner);
        duplicate.putArray("members").addObject().put("developerId", owner).put("role", "OWNER");
        duplicate.withArray("members").addObject().put("developerId", owner).put("role", "MENTOR");
        postProject(duplicate).andExpect(status().isConflict());
        ObjectNode invalid = projectBody(owner);
        invalid.putArray("techStackIds").add(UNKNOWN);
        postProject(invalid).andExpect(status().isNotFound());

        JsonNode created = response(postProject(projectBody(owner)).andExpect(status().isCreated()));
        long id = created.get("id").asLong();
        ObjectNode partial = json.createObjectNode().put("description", "This update should roll back");
        partial.putArray("members").addObject().put("developerId", UNKNOWN).put("role", "ADMIN");
        mvc.perform(patch(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON).content(partial.toString()))
                .andExpect(status().isNotFound());
        mvc.perform(patch(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"members\":null}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(PROJECTS + "/{id}", id).contentType(APPLICATION_JSON).content("{\"members\":[{}]}"))
                .andExpect(status().isBadRequest());
        assertThat(response(mvc.perform(get(PROJECTS + "/{id}", id)).andExpect(status().isOk()))).isEqualTo(created);
        assertThat(projects.count()).isEqualTo(1);
    }

    private ObjectNode developerBody(int n) {
        return json.createObjectNode()
                .put("name", "Developer " + n)
                .put("email", "developer" + n + "@example.com")
                .put("phoneNumber", "+91987654000" + n)
                .put("bio", "Builds Spring Boot applications.")
                .put("githubUrl", "https://example.com/Git")
                .put("yearsOfExperience", 2.5);
    }

    private ObjectNode projectBody(long owner) {
        return json.createObjectNode()
                .put("projectTitle", "DevConnect Lab")
                .put("description", "A PostgreSQL project.")
                .put("ownerId", owner)
                .put("githubUrl", "https://example.com/project");
    }

    private ResultActions postDeveloper(ObjectNode request) throws Exception {
        return mvc.perform(post(DEVELOPERS).contentType(APPLICATION_JSON).content(request.toString()));
    }

    private JsonNode createDeveloper(ObjectNode request) throws Exception {
        return response(postDeveloper(request).andExpect(status().isCreated()));
    }

    private ResultActions postProject(ObjectNode request) throws Exception {
        return mvc.perform(post(PROJECTS).contentType(APPLICATION_JSON).content(request.toString()));
    }

    private JsonNode response(ResultActions request) throws Exception {
        return json.readTree(request.andReturn().getResponse().getContentAsString());
    }
}
