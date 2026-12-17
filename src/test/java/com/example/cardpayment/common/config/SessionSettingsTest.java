package com.example.cardpayment.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.staff.TestStaff;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.apache.catalina.Context;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * セッションの期限と Cookie の設定（004 spec FR-008・US3-4、research.md R7・R12、ADR 0015）。 Cookie
 * の属性と期限切れは、本物のサーバー（Tomcat）が扱うので、 RANDOM_PORT で HTTP を送って確かめる。期限切れは、30分待つ代わりに、Tomcat
 * のセッションを期限切れにして確かめる。
 *
 * <p>このクラスでは MockMvc の csrf() を使わない。同じコンテキストの本物のサーバーの CSRF のトークンの保存先を差し替えてしまい、 あとに流れるほかのクラス（本物の
 * HTTP のログイン）が 403 になるため（2026-12-04 に分かった）。値はすべて架空のもの。
 */
@SpringBootTest(
        classes = CardPaymentSimulatorApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class SessionSettingsTest {

    @LocalServerPort private int port;

    @Autowired private ServerProperties serverProperties;
    @Autowired private ServletWebServerApplicationContext context;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;

    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /** 本物のサーバーにログインした結果。 */
    private record LoggedIn(String session, String token, String sessionSetCookie) {}

    /** 画面を開き（GET /api/auth/me でトークンを受け取り）、TestStaff の担当者でログインする。 */
    private LoggedIn login() throws Exception {
        HttpResponse<String> me =
                client.send(
                        HttpRequest.newBuilder(uri("/api/auth/me")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
        String session = cookieValue(me.headers().allValues("Set-Cookie"), "JSESSIONID");
        String token = cookieValue(me.headers().allValues("Set-Cookie"), "XSRF-TOKEN");
        String form =
                "loginId="
                        + URLEncoder.encode(TestStaff.LOGIN_ID, StandardCharsets.UTF_8)
                        + "&password="
                        + URLEncoder.encode(TestStaff.PASSWORD, StandardCharsets.UTF_8);
        HttpResponse<String> login =
                client.send(
                        HttpRequest.newBuilder(uri("/api/auth/login"))
                                .header("Cookie", "JSESSIONID=" + session + "; XSRF-TOKEN=" + token)
                                .header("X-XSRF-TOKEN", token)
                                .header("Content-Type", "application/x-www-form-urlencoded")
                                .POST(HttpRequest.BodyPublishers.ofString(form))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(login.statusCode()).isEqualTo(200);
        List<String> setCookies = login.headers().allValues("Set-Cookie");
        return new LoggedIn(
                cookieValue(setCookies, "JSESSIONID"),
                cookieValue(setCookies, "XSRF-TOKEN"),
                setCookies.stream()
                        .filter(header -> header.startsWith("JSESSIONID="))
                        .findFirst()
                        .orElseThrow());
    }

    // (1) 期限は 30 分

    @Test
    void 操作のない時間によるセッションの期限は30分() {
        assertThat(serverProperties.getServlet().getSession().getTimeout())
                .isEqualTo(Duration.ofMinutes(30));
    }

    // (2) Cookie JSESSIONID の属性

    @Test
    void セッションのCookieにHttpOnlyが付く() throws Exception {
        assertThat(attributes(login().sessionSetCookie())).contains("httponly");
    }

    @Test
    void セッションのCookieにSameSiteのLaxが付く() throws Exception {
        assertThat(attributes(login().sessionSetCookie())).contains("samesite=lax");
    }

    @Test
    void セッションのCookieにSecureが付かない() throws Exception {
        // EC2 では HTTP で動かすため（ADR 0015）
        assertThat(attributes(login().sessionSetCookie())).doesNotContain("secure");
    }

    // (3) 期限が切れたセッション

    @Test
    void 期限が切れたセッションで状態を変えると401で状態も履歴も変わらない() throws Exception {
        CardApplicationTables.clear(jdbcClient);
        String number =
                repository.insert(
                        new NewCardApplication(
                                "テスト 太郎",
                                "テスト　タロウ",
                                LocalDate.of(1990, 4, 1),
                                new BigDecimal("450"),
                                "テスト株式会社",
                                "0000000000",
                                new BigDecimal("50"),
                                BigDecimal.ZERO,
                                3),
                        Instant.parse("2026-12-04T01:30:00Z"));
        LoggedIn loggedIn = login();

        // 30分が過ぎて、サーバーがセッションを消したときの代わり
        TomcatWebServer server = (TomcatWebServer) context.getWebServer();
        Context tomcatContext = (Context) server.getTomcat().getHost().findChildren()[0];
        tomcatContext.getManager().findSession(loggedIn.session()).expire();

        HttpResponse<String> result =
                client.send(
                        HttpRequest.newBuilder(
                                        uri("/api/card-applications/" + number + "/status-changes"))
                                .header(
                                        "Cookie",
                                        "JSESSIONID="
                                                + loggedIn.session()
                                                + "; XSRF-TOKEN="
                                                + loggedIn.token())
                                .header("X-XSRF-TOKEN", loggedIn.token())
                                .header("Content-Type", "application/json")
                                .POST(
                                        HttpRequest.BodyPublishers.ofString(
                                                "{\"toStatus\":\"UNDER_REVIEW\",\"version\":\"0\"}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());

        assertThat(result.statusCode()).isEqualTo(401);
        assertThat(result.body()).contains("ログインが必要です");
        assertThat(
                        jdbcClient
                                .sql(
                                        "SELECT status FROM card_application WHERE application_number = ?")
                                .param(number)
                                .query(String.class)
                                .single())
                .isEqualTo("APPLIED");
        assertThat(
                        jdbcClient
                                .sql("SELECT count(*) FROM card_application_status_history")
                                .query(Long.class)
                                .single())
                .isZero();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    /** 同じ名前の Set-Cookie が、消すもの（空の値）と新しいものの2つ来ることがあるので、最後の空でない値を返す（ブラウザと同じ）。 */
    private static String cookieValue(List<String> setCookies, String name) {
        return setCookies.stream()
                .filter(header -> header.startsWith(name + "="))
                .map(header -> header.split(";", 2)[0].substring(name.length() + 1))
                .filter(value -> !value.isEmpty())
                .reduce((first, second) -> second)
                .orElseThrow();
    }

    /** Set-Cookie の属性（名前と値のあと）を、小文字にして返す。 */
    private static String attributes(String setCookie) {
        int semicolon = setCookie.indexOf(';');
        return semicolon < 0 ? "" : setCookie.substring(semicolon).toLowerCase(Locale.ROOT);
    }
}
