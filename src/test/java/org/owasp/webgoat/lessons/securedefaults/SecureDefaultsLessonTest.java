/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.owasp.webgoat.container.plugins.LessonTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class SecureDefaultsLessonTest extends LessonTest {

  private static final String POST =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <blogPost><title>Hello</title><publishDate>2026-12-16</publishDate>
      <contents>%s</contents><author>WebGoat team</author></blogPost>""";

  private String tokenUrl() throws Exception {
    var body =
        mockMvc
            .perform(get("/SecureDefaults/xml/token-location"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(body, "$.url");
  }

  private ResultActions importXml(String xml) throws Exception {
    return mockMvc.perform(
        post("/SecureDefaults/xml/import").contentType(MediaType.APPLICATION_XML).content(xml));
  }

  private ResultActions importYaml(String yaml) throws Exception {
    return mockMvc.perform(post("/SecureDefaults/yaml/import").param("config", yaml));
  }

  private ResultActions previewYaml(String yaml) throws Exception {
    return mockMvc.perform(post("/SecureDefaults/yaml/preview").param("config", yaml));
  }

  private ResultActions shop(String path) throws Exception {
    return mockMvc.perform(post("/SecureDefaults/chains/request").param("path", path));
  }

  private ResultActions order(String publicApi, String adminApi) throws Exception {
    return mockMvc.perform(
        post("/SecureDefaults/chains/order")
            .param("publicApiOrder", publicApi)
            .param("adminApiOrder", adminApi));
  }

  private ResultActions orderWithCatchAll(String publicApi, String adminApi, String last)
      throws Exception {
    return mockMvc.perform(
        post("/SecureDefaults/chains/order")
            .param("publicApiOrder", publicApi)
            .param("adminApiOrder", adminApi)
            .param("everythingElse", "true")
            .param("everythingElseOrder", last));
  }

  /** {@code levels} lists of {@code width} elements, each element an alias of the level below. */
  static String aliasBomb(int width, int levels) {
    var yaml = new StringBuilder("l0: &l0 [");
    for (int i = 0; i < width; i++) {
      yaml.append(i == 0 ? "" : ", ").append("\"lol\"");
    }
    yaml.append("]\n");
    for (int level = 1; level < levels; level++) {
      yaml.append("l").append(level).append(": &l").append(level).append(" [");
      for (int i = 0; i < width; i++) {
        yaml.append(i == 0 ? "" : ", ").append("*l").append(level - 1);
      }
      yaml.append("]\n");
    }
    return yaml.toString();
  }

  // --- Case 1: XML ---

  @Test
  void anOrdinaryPostIsImportedButDoesNotSolve() throws Exception {
    importXml(POST.formatted("Read the defaults"))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("Read the defaults")));
  }

  @Test
  void anExternalEntityReadsTheDeployToken() throws Exception {
    var url = tokenUrl();
    var token = Files.readString(Path.of(java.net.URI.create(url)));
    var xml =
        POST.formatted("&token;")
            .replace(
                "<blogPost>",
                "<!DOCTYPE blogPost [<!ENTITY token SYSTEM \"" + url + "\">]>\n<blogPost>");
    importXml(xml)
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString(token)));
  }

  @Test
  void theTokenFileIsPerUserAndRenewedOnReset() throws Exception {
    var tokens = wac.getBean(DeployTokens.class);
    var first = tokens.tokenFor("test");
    tokens.reset("test");
    assertThat(tokens.tokenFor("test")).isNotEqualTo(first).startsWith("wg-deploy-");
    assertThat(tokens.fileFor("other")).isNotEqualTo(tokens.fileFor("test"));
  }

  private static String withEntity(String uri) {
    return POST.formatted("&token;")
        .replace(
            "<blogPost>", "<!DOCTYPE blogPost [<!ENTITY token SYSTEM \"" + uri + "\">]>\n<blogPost>");
  }

  @Test
  void anEntityCannotReadFilesOutsideTheDirectoryOfTheLearner(@TempDir Path other)
      throws Exception {
    var file = Files.writeString(other.resolve("other.txt"), "somebody-elses-file");
    var tokens = wac.getBean(DeployTokens.class);
    var tokenOfBob = tokens.tokenFor("bob");
    var directory = tokenUrl().replaceFirst("[^/]+$", "");

    for (var uri :
        List.of(
            file.toUri().toString(),
            tokens.fileFor("bob").toUri().toString(),
            directory + "../bob/" + DeployTokens.FILE_NAME,
            directory,
            "jar:" + file.toUri() + "!/x",
            "relative.txt")) {
      importXml(withEntity(uri))
          .andExpect(jsonPath("$.lessonCompleted", is(false)))
          .andExpect(jsonPath("$.output", not(containsString("somebody-elses-file"))))
          .andExpect(jsonPath("$.output", not(containsString(tokenOfBob))));
    }
  }

  @Test
  void theParserStillFetchesAnExternalDtd() throws Exception {
    var requests = new CopyOnWriteArrayList<String>();
    var server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          requests.add(exchange.getRequestURI().toString());
          exchange.sendResponseHeaders(200, -1);
          exchange.close();
        });
    server.start();
    try {
      var dtd = "http://127.0.0.1:" + server.getAddress().getPort() + "/probe.dtd";
      importXml(
          POST.formatted("x")
              .replace("<blogPost>", "<!DOCTYPE blogPost SYSTEM \"" + dtd + "\"><blogPost>"));
      assertThat(requests).contains("/probe.dtd");
    } finally {
      server.stop(0);
    }
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "NO_ARGS,MAPPER_BUILDER,DEFENSIVE_FACTORY|true|Right",
        "NO_ARGS,DEFENSIVE_FACTORY|false|missed at least one",
        "NO_ARGS,OWN_FACTORY,MAPPER_BUILDER,DEFENSIVE_FACTORY|false|leaked the file",
        "FACTORY_BUILDER|false|leaked the file",
        "''|false|Select at least one",
        "NOPE|false|Select at least one"
      })
  void onlyTheMappersWithAHardenedFactoryBlockTheAttack(
      String mappers, boolean solved, String feedback) throws Exception {
    mockMvc
        .perform(post("/SecureDefaults/xml/mappers").param("mappers", mappers))
        .andExpect(jsonPath("$.lessonCompleted", is(solved)))
        .andExpect(jsonPath("$.feedback", containsString(feedback)));
  }

  @Test
  void brokenXmlGivesTheParserError() throws Exception {
    importXml("<blogPost><title>")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("ParseError")))
        .andExpect(jsonPath("$.output", not(containsString("\\n"))));
  }

  // --- Case 2A: global tags ---

  @Test
  void aConfigWithoutTagsDoesNotSolve() throws Exception {
    importYaml("pipeline:\n  name: nightly\n").andExpect(jsonPath("$.lessonCompleted", is(false)));
  }

  @Test
  void aCanaryForYourselfSolves() throws Exception {
    importYaml("owner: !!org.owasp.webgoat.lessons.securedefaults.Canary [\"test\"]\n")
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("Canary created for test")));
  }

  @Test
  void aCanaryForSomeoneElseDoesNotSolve() throws Exception {
    importYaml("owner: !!org.owasp.webgoat.lessons.securedefaults.Canary [\"bob\"]\n")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("bob")));
  }

  @Test
  void gadgetClassesAreRefusedOnTheSharedServer() throws Exception {
    importYaml(
            "x: !!javax.script.ScriptEngineManager [!!java.net.URLClassLoader [[!!java.net.URL"
                + " [\"http://example.invalid/\"]]]]\n")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("javax.script.ScriptEngineManager")));
    importYaml("x: !!org.owasp.webgoat.lessons.securedefaults.DeployTokens [\"/tmp\"]\n")
        .andExpect(jsonPath("$.feedback", containsString("DeployTokens")));
  }

  @Test
  void harmlessJdkClassesAreCreated() throws Exception {
    importYaml("site: !!java.net.URI [\"https://shop.example.invalid\"]\n")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("java.net.URI")));
  }

  @Test
  void theDefaultSnakeYamlRefusesTheTag() {
    var yaml = new org.yaml.snakeyaml.Yaml();
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> yaml.load("!!org.owasp.webgoat.lessons.securedefaults.Canary [\"test\"]"))
        .hasMessageContaining("Global tag is not allowed");
  }

  // --- Case 2B: aliases ---

  @Test
  void aSmallConfigIsPreviewedAsJson() throws Exception {
    previewYaml("defaults: &d {retries: 3}\nstaging: {settings: *d}\n")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("retries")));
  }

  @Test
  void aGrowingDocumentIsNotPreviewed() throws Exception {
    previewYaml(aliasBomb(9, 5))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", not(containsString("lol"))));
  }

  @Test
  void anAliasBombSolvesAndStopsAtTheCapQuickly() throws Exception {
    var start = Instant.now();
    previewYaml(aliasBomb(9, 9))
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("exceeds the specified max=50")));
    assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(5));
  }

  @Test
  void narrowAndDeepPassesTheDefaultLimit() throws Exception {
    // 17 levels of 3: 48 aliases, below the default of 50, and 129 million strings.
    previewYaml(aliasBomb(3, 17))
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("loads as well")));
  }

  @Test
  void theWalkStopsAtTheCap() {
    var document = YamlPreviewAssignment.teamsYaml().load(aliasBomb(9, 12));
    var start = Instant.now();
    var result = Expansion.count(document, 1_000_000);
    assertThat(result.capped()).isTrue();
    assertThat(result.nodes()).isEqualTo(1_000_000);
    assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(2));
  }

  @Test
  void aRecursiveDocumentIsCappedToo() {
    var document = YamlPreviewAssignment.teamsYaml().load("a: &a [*a]\n");
    assertThat(Expansion.count(document, 10_000).capped()).isTrue();
  }

  @Test
  void tooLongDocumentsAreRefused() throws Exception {
    previewYaml("x".repeat(YamlPreviewAssignment.MAX_DOCUMENT_LENGTH + 1))
        .andExpect(jsonPath("$.lessonCompleted", is(false)));
    importYaml("x".repeat(YamlImportAssignment.MAX_DOCUMENT_LENGTH + 1))
        .andExpect(jsonPath("$.lessonCompleted", is(false)));
  }

  // --- Case 3: filter chains ---

  @Test
  void productsAreServedByThePublicChain() throws Exception {
    shop("/api/products")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("publicApi")))
        .andExpect(jsonPath("$.output", containsString("Goat cheese")))
        .andExpect(jsonPath("$.output", not(containsString("\\n"))));
  }

  @Test
  void theAdminListIsPublicBecauseThePublicChainMatchesFirst() throws Exception {
    shop("/api/admin/users")
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("publicApi")))
        .andExpect(jsonPath("$.output", containsString("ada@shop.example.invalid")));
  }

  @Test
  void unknownAndInvalidPaths() throws Exception {
    shop("/api/nothing").andExpect(jsonPath("$.output", containsString("HTTP 404")));
    shop("/other").andExpect(jsonPath("$.output", containsString("no chain matched")));
    shop("/account/orders")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("no chain matched")))
        .andExpect(jsonPath("$.output", containsString("HTTP 200")));
    shop("../etc").andExpect(jsonPath("$.lessonCompleted", is(false)));
    shop("/api/<script>").andExpect(jsonPath("$.output").doesNotExist());
  }

  @Test
  void theMostSpecificChainFirstAndACatchAllFixIt() throws Exception {
    orderWithCatchAll("2", "1", "3").andExpect(jsonPath("$.lessonCompleted", is(true)));
    orderWithCatchAll("2", "1", "").andExpect(jsonPath("$.lessonCompleted", is(true)));
    orderWithCatchAll("", "1", "").andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void withoutACatchAllTheOtherPathsStayOpen() throws Exception {
    order("2", "1")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("No chain matches that path")));
  }

  @Test
  void aCatchAllThatIsNotLastDoesNotStart() throws Exception {
    for (var last : List.of("0", "1")) {
      orderWithCatchAll("3", "2", last)
          .andExpect(jsonPath("$.lessonCompleted", is(false)))
          .andExpect(jsonPath("$.feedback", containsString("does not start")));
    }
  }

  @Test
  void aCatchAllDoesNotFixTheOrder() throws Exception {
    orderWithCatchAll("1", "2", "3")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("still public")));
  }

  @Test
  void theTeamsOrderOrATieStaysOpen() throws Exception {
    order("1", "2").andExpect(jsonPath("$.lessonCompleted", is(false)));
    order("5", "5")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("declared")));
    order("", "").andExpect(jsonPath("$.lessonCompleted", is(false)));
    order("1", "").andExpect(jsonPath("$.lessonCompleted", is(false)));
    order("x", "1").andExpect(jsonPath("$.lessonCompleted", is(false)));
    order("99999", "1").andExpect(jsonPath("$.lessonCompleted", is(false)));
  }

  @Test
  void theChainsUseSpringSecuritysMatcher() {
    var chains = ShopChains.production().chains();
    assertThat(chains).extracting(ShopChains.Chain::bean).containsExactly("publicApi", "adminApi");
    assertThat(chains.get(0).chain().getRequestMatcher().toString()).contains("/api/**");
  }

  // --- The XML dependency of this lesson does not change WebGoat ---

  @Test
  void webGoatDoesNotAnswerInXml() throws Exception {
    var adapter =
        wac.getBean(
            org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter
                .class);
    assertThat(adapter.getMessageConverters())
        .noneMatch(
            org.springframework.http.converter.xml.JacksonXmlHttpMessageConverter.class
                ::isInstance);
    mockMvc
        .perform(
            post("/SecureDefaults/chains/request")
                .param("path", "/api/products")
                .header(
                    "Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
  }

  // --- Quiz ---

  @Test
  void quiz() throws Exception {
    mockMvc
        .perform(
            post("/SecureDefaults/quiz")
                .param("question_0_solution", "2")
                .param("question_1_solution", "0")
                .param("question_2_solution", "3")
                .param("question_3_solution", "1")
                .param("question_4_solution", "2"))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }
}
