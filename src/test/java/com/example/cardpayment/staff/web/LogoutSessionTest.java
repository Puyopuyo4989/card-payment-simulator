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
 * ログアウトのあとの、セッションと CSRF のトークン（004 tasks T042a、spec US3-1・FR-007）。 画面と同じように、Cookie を手で持ち、CSRF
 * のトークンが要るリクエストを送るたびに Cookie XSRF-TOKEN を読み直す（contracts/auth-api.md「CSRF のトークン」）。 MockMvc ではセッション
 * ID と Cookie の受け渡しを本物どおりに確かめられないので、本物のサーバーに HTTP で送る。
 *
 * <p>ログアウトの応答（204 など）は LogoutApiTest で確かめる。ここでは、ログアウトのあとに画面が困らないこと（新しいトークンが届く、
 * 前のセッションが使えない、続けてログインできる）だけを確かめる。
 */
@SpringBootTest(
        classes = CardPaymentSimulatorApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class LogoutSessionTest {

    @LocalServerPort private int port;

    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /** 画面を開いて（GET /api/auth/me でトークンを受け取り）、TestStaff の担当者でログインした Cookie を返す。 */
    private Map<String, String> loggedIn() throws Exception {
        Map<String, String> cookies = new LinkedHashMap<>();
        send(get("/api/auth/me"), cookies);
        assertThat(login(cookies).statusCode()).isEqualTo(200);
        assertThat(cookies.get("JSESSIONID")).isNotNull();
        assertThat(cookies.get("XSRF-TOKEN")).isNotNull();
        return cookies;
    }

    private HttpResponse<String> login(Map<String, String> cookies) throws Exception {
        String form =
                "loginId="
                        + URLEncoder.encode(TestStaff.LOGIN_ID, StandardCharsets.UTF_8)
                        + "&password="
                        + URLEncoder.encode(TestStaff.PASSWORD, StandardCharsets.UTF_8);
        return send(
                withToken(request("/api/auth/login"), cookies)
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form)),
                cookies);
    }

    private HttpResponse<String> logout(Map<String, String> cookies) throws Exception {
        return send(
                withToken(request("/api/auth/logout"), cookies)
                        .POST(HttpRequest.BodyPublishers.noBody()),
                cookies);
    }

    // (1) 新しいトークンが届く

    @Test
    void ログアウトのあと画面を開き直すとログインのときと違う新しいCSRFのトークンが届く() throws Exception {
        Map<String, String> cookies = loggedIn();
        String tokenWhileLoggedIn = cookies.get("XSRF-TOKEN");

        logout(cookies);
        // 画面は、ログアウトのあと GET /api/auth/me で確かめる（ログインの画面を出す）
        assertThat(send(get("/api/auth/me"), cookies).statusCode()).isEqualTo(401);

        assertThat(cookies.get("XSRF-TOKEN")).isNotNull().isNotEqualTo(tokenWhileLoggedIn);
    }

    // (2) 前のセッションは使えない

    @Test
    void ログアウトの前のセッションIDではログイン中の担当者を読めず401になる() throws Exception {
        Map<String, String> cookies = loggedIn();
        String sessionWhileLoggedIn = cookies.get("JSESSIONID");

        logout(cookies);

        Map<String, String> old = new LinkedHashMap<>(Map.of("JSESSIONID", sessionWhileLoggedIn));
        assertThat(send(get("/api/auth/me"), old).statusCode()).isEqualTo(401);
    }

    // (3) 続けてログインしても 403 にならない

    @Test
    void ログアウトのあと画面を開き直して続けてログインすると200になり403にならない() throws Exception {
        Map<String, String> cookies = loggedIn();

        logout(cookies);
        send(get("/api/auth/me"), cookies);
        var again = login(cookies);

        assertThat(again.statusCode()).isEqualTo(200);
        assertThat(send(get("/api/auth/me"), cookies).statusCode()).isEqualTo(200);
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpRequest.Builder get(String path) {
        return request(path).GET();
    }

    /** 画面と同じく、送る直前に Cookie XSRF-TOKEN を読み、あればヘッダー X-XSRF-TOKEN に付ける。 */
    private static HttpRequest.Builder withToken(
            HttpRequest.Builder builder, Map<String, String> cookies) {
        String token = cookies.get("XSRF-TOKEN");
        return token == null ? builder : builder.header("X-XSRF-TOKEN", token);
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
