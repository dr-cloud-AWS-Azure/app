package com.petclinic;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import static org.junit.jupiter.api.Assertions.*;

@TestExecutionListeners(listeners=DependencyInjectionTestExecutionListener.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=jdbc:h2:mem:readonly;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE","spring.datasource.driver-class-name=org.h2.Driver",
 "spring.datasource.username=sa","spring.datasource.password=","spring.sql.init.mode=always","spring.flyway.enabled=false",
 "spring.session.jdbc.initialize-schema=always","petclinic.read-only=true"})
class ReadOnlyModeTest {
 @LocalServerPort int port;
 @Autowired JdbcTemplate db;
 @Autowired PasswordEncoder encoder;
 @Autowired LiveMonitor monitor;
 private final ObjectMapper json = new ObjectMapper();
 private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();

 private HttpResponse<String> send(String method, String path, String body, String type) throws Exception {
  var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
  if (!method.equals("GET")) {
   var csrf = json.readTree(send("GET", "/api/auth/csrf", null, null).body());
   request.header(csrf.path("headerName").asText(), csrf.path("token").asText());
  }
  if (type != null) request.header("Content-Type", type);
  request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
  return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
 }

 @BeforeEach void member() {
  if (db.queryForObject("SELECT COUNT(*) FROM users", Integer.class) == 0) {
   db.update("INSERT INTO users(username,password_hash) VALUES(?,?)", "reader", encoder.encode("reader-password"));
   db.update("INSERT INTO quests(owner_id,game,title) SELECT id,'g','q' FROM users");
   db.update("INSERT INTO schedules(owner_id,title,event_date,start_time,end_time) SELECT id,'기존 일정',DATE '2026-12-24',TIME '10:00:00',TIME '11:00:00' FROM users");
  }
 }

 @Test void readsWorkAndEveryWriteIsRejected() throws Exception {
  var status = json.readTree(send("GET", "/api/status", null, null).body());
  assertTrue(status.path("readOnly").asBoolean());
  assertEquals(ReadOnlyMode.MESSAGE, status.path("message").asText());

  assertEquals(200, send("POST", "/api/auth/login", "username=reader&password=reader-password", "application/x-www-form-urlencoded").statusCode());
  assertEquals(1, json.readTree(send("GET", "/api/schedules?date=2026-12-24", null, null).body()).size());

  long schedule = db.queryForObject("SELECT id FROM schedules", Long.class), quest = db.queryForObject("SELECT id FROM quests", Long.class);
  String type = "application/json", body = "{\"title\":\"t\",\"date\":\"2026-12-24\",\"startTime\":\"10:00\",\"endTime\":\"11:00\",\"status\":\"예정\"}";
  String[][] writes = {
   {"POST", "/api/schedules", body}, {"PUT", "/api/schedules/" + schedule, body}, {"DELETE", "/api/schedules/" + schedule, null},
   {"POST", "/api/quests", "{\"game\":\"g\",\"title\":\"q\"}"}, {"DELETE", "/api/quests/" + quest, null},
   {"PUT", "/api/quests/" + quest + "/check", "{\"date\":\"2026-12-24\",\"completed\":true}"},
   {"POST", "/api/channels", "{\"channelId\":\"c\",\"name\":\"n\"}"}, {"DELETE", "/api/channels/c", null},
   {"POST", "/api/auth/register", "{\"username\":\"newuser\",\"password\":\"new-user-password\"}"}};
  for (String[] write : writes) {
   var response = send(write[0], write[1], write[2], type);
   assertEquals(503, response.statusCode(), write[0] + " " + write[1]);
   assertEquals(ReadOnlyMode.MESSAGE, json.readTree(response.body()).path("message").asText());
  }
  assertEquals("기존 일정", db.queryForObject("SELECT title FROM schedules", String.class));
  assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM quests", Integer.class));
  assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM quest_checks", Integer.class));
  assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM users", Integer.class));

  assertEquals(204, send("POST", "/api/auth/logout", null, null).statusCode());
 }

 @Test void broadcastMonitorDoesNotWrite() {
  var before = db.queryForList("SELECT status,next_poll_at FROM monitor_coordination");
  monitor.poll();
  assertEquals(before, db.queryForList("SELECT status,next_poll_at FROM monitor_coordination"));
 }
}
