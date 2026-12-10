package com.example.cardpayment.staff.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * ログインしたらセッション ID と CSRF のトークンが付け替わる（004 spec FR-010、research.md R8）。 MockMvc ではセッション ID
 * を比べられないので、本物のサーバーに HTTP で送り、Cookie を手で持つ。
 */
@SpringBootTest(
        classes = CardPaymentSimulatorApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class SessionFixationTest {

    @LocalServerPort private int port;

    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    @Test
    void ログインするとセッションIDとCSRFのトークンが新しくなり前のセッションIDは使えない() throws Exception {
        Map<String, String> cookies = new LinkedHashMap<>();

        // ログインの前：401 の応答でセッションと XSRF-TOKEN が届く
        assertThat(send(get("/api/auth/me"), cookies).statusCode()).isEqualTo(401);
        String sessionBefore = cookies.get("JSESSIONID");
        String tokenBefore = cookies.get("XSRF-TOKEN");
        assertThat(sessionBefore).isNotNull();
        assertThat(tokenBefore).isNotNull();

        String form =
                "loginId="
                        + URLEncoder.encode(TestStaff.LOGIN_ID, StandardCharsets.UTF_8)
                        + "&password="
                        + URLEncoder.encode(TestStaff.PASSWORD, StandardCharsets.UTF_8);
        var login =
                send(
                        request("/api/auth/login")
                                .header("Content-Type", "application/x-www-form-urlencoded")
                                .header("X-XSRF-TOKEN", tokenBefore)
                                .POST(HttpRequest.BodyPublishers.ofString(form)),
                        cookies);
        assertThat(login.statusCode()).isEqualTo(200);

        String sessionAfter = cookies.get("JSESSIONID");
        assertThat(sessionAfter).isNotNull().isNotEqualTo(sessionBefore);
        assertThat(cookies.get("XSRF-TOKEN")).isNotNull().isNotEqualTo(tokenBefore);

        // 新しいセッション ID では使え、前のセッション ID では使えない
        assertThat(send(get("/api/auth/me"), cookies).statusCode()).isEqualTo(200);
        Map<String, String> old = new LinkedHashMap<>(Map.of("JSESSIONID", sessionBefore));
        assertThat(send(get("/api/auth/me"), old).statusCode()).isEqualTo(401);
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpRequest.Builder get(String path) {
        return request(path).GET();
    }

    /** Cookie を付けて送り、応答の Set-Cookie で Cookie を更新する（ブラウザの代わり）。 */
    private HttpResponse<String> send(HttpRequest.Builder builder, Map<String, String> cookies)
            throws Exception {
        if (!cookies.isEmpty()) {
            StringBuilder header = new StringBuilder();
            cookies.forEach((name, value) -> {
                if (!header.isEmpty()) {
                    header.append("; ");
                }
                header.append(name).append('=').append(value);
            });
            builder.header("Cookie", header.toString());
        }
        HttpResponse<String> response =
                client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        for (String setCookie : response.headers().allValues("Set-Cookie")) {
            String pair = setCookie.split(";", 2)[0];
            String name = pair.substring(0, pair.indexOf('='));
            String value = pair.substring(pair.indexOf('=') + 1);
            if (value.isEmpty() || setCookie.toLowerCase(Locale.ROOT).contains("max-age=0")) {
                cookies.remove(name);
            } else {
                cookies.put(name, value);
            }
        }
        return response;
    }
}
