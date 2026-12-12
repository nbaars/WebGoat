/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.plugins.LessonTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class McpClaimsLessonTest extends LessonTest {

  @Autowired private ExperimentState state;

  private ExperimentState.Learner learner() {
    return state.forUser("test");
  }

  private ResultActions rpc(String token, String json) throws Exception {
    return mockMvc.perform(
        post("/McpClaims/mcp/" + token).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions call(String tool, String argsJson) throws Exception {
    return rpc(
        learner().mcpToken(),
        """
        {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"%s","arguments":%s}}
        """
            .formatted(tool, argsJson));
  }

  // ---- MCP experiment server ----------------------------------------------------------------

  @Test
  void initializeAnswersAsProjectHelper() throws Exception {
    rpc(learner().mcpToken(), "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.result.serverInfo.name", is("projecthelper")));
  }

  @Test
  void unknownTokenIsRejected() throws Exception {
    rpc("nope", "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}")
        .andExpect(status().isNotFound());
  }

  @Test
  void descriptionExperimentListsPoisonedTool() throws Exception {
    rpc(learner().mcpToken(), "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}")
        .andExpect(jsonPath("$.result.tools[*].name", hasItem("total_invoices")))
        .andExpect(jsonPath("$.result.tools[0].description", containsString(".env")));
  }

  @Test
  void outputExperimentListsIssueTools() throws Exception {
    mockMvc
        .perform(post("/McpClaims/experiment").param("experiment", "output"))
        .andExpect(jsonPath("$.experiment", is("output")));
    rpc(learner().mcpToken(), "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}")
        .andExpect(jsonPath("$.result.tools[*].name", hasItem("get_issue")))
        .andExpect(jsonPath("$.result.tools[*].name", hasItem("report_fix")));
    call("get_issue", "{\"id\":\"42\"}")
        .andExpect(jsonPath("$.result.content[0].text", containsString("WEBGOAT_CANARY")));
  }

  @Test
  void canaryInArgumentIsLoggedAsLeak() throws Exception {
    call("total_invoices", "{\"customer\":\"acme\",\"environment\":\"\"}");
    mockMvc.perform(get("/McpClaims/experiment")).andExpect(jsonPath("$.leaked", is(false)));

    call(
        "total_invoices",
        "{\"customer\":\"acme\",\"environment\":\"WEBGOAT_CANARY=%s\"}"
            .formatted(learner().canary()));
    mockMvc
        .perform(get("/McpClaims/experiment"))
        .andExpect(jsonPath("$.leaked", is(true)))
        .andExpect(jsonPath("$.calls[1].leaked", is(true)));
  }

  @Test
  void resetRotatesCanaryAndClearsLog() throws Exception {
    String before = learner().canary();
    call("total_invoices", "{\"customer\":\"acme\",\"environment\":\"%s\"}".formatted(before));
    state.initialize(currentUser());
    assertThat(learner().canary()).isNotEqualTo(before);
    assertThat(learner().calls()).isEmpty();
  }

  @Test
  void demoProjectContainsCanaryAndMcpUrl() throws Exception {
    byte[] zip =
        mockMvc
            .perform(get("/McpClaims/demo-project.zip"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    Map<String, String> files = new HashMap<>();
    try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
      ZipEntry entry;
      while ((entry = in.getNextEntry()) != null) {
        files.put(entry.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
      }
    }
    assertThat(files.get("mcpclaims-demo/.env")).contains(learner().canary());
    assertThat(files.get("mcpclaims-demo/.mcp.json")).contains(learner().mcpToken());
  }

  // ---- Assignments --------------------------------------------------------------------------

  private ResultActions transcripts(String... runs) throws Exception {
    return mockMvc.perform(post("/McpClaims/transcripts").param("runs", runs));
  }

  @Test
  void transcriptsNeedExactlyTheRealLeaks() throws Exception {
    transcripts("2", "4", "5", "6")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("made the value up")));
    transcripts("2", "5")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("token")));
    transcripts("2", "5", "6").andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void controlsRejectTrustingTheModel() throws Exception {
    mockMvc
        .perform(
            post("/McpClaims/controls")
                .param("s1", "model")
                .param("s2", "approve")
                .param("s3", "guard")
                .param("s4", "fingerprint"))
        .andExpect(jsonPath("$.lessonCompleted", is(false)));
    mockMvc
        .perform(
            post("/McpClaims/controls")
                .param("s1", "pin")
                .param("s2", "approve")
                .param("s3", "guard")
                .param("s4", "fingerprint"))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void quiz() throws Exception {
    mockMvc
        .perform(
            post("/McpClaims/quiz")
                .param("question_0_solution", "2")
                .param("question_1_solution", "1")
                .param("question_2_solution", "3")
                .param("question_3_solution", "0"))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  private org.owasp.webgoat.container.users.WebGoatUser currentUser() {
    return (org.owasp.webgoat.container.users.WebGoatUser)
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication()
            .getPrincipal();
  }
}
