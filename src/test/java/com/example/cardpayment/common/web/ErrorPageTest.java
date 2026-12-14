package com.example.cardpayment.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * アプリのエラーの画面（004 spec FR-023、tasks T063）。画面（ブラウザ）から開いたときは、Whitelabel Error Page ではなく
 * アプリのエラーの画面（static/error/404.html・5xx.html）を出し、API の応答（JSON）は変えない。
 *
 * <p>エラーの画面は、Spring Boot がエラーを /error に回してから選ぶ。MockMvc ではこの回し方が動かないので、本物のサーバーに HTTP で送る。
 */
@SpringBootTest(
        classes = CardPaymentSimulatorApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// classes を指定しているので、入れ子の @TestConfiguration は自動では読まれない。@Import で読む
@Import({TestcontainersConfiguration.class, ErrorPageTest.ThrowingControllerConfig.class})
class ErrorPageTest {

    private static final String THROWING_PATH = "/test-only/throw";

    private static final String NOT_FOUND = "ページが見つかりません";

    private static final String SERVER_ERROR = "エラーが発生しました";

    private static final String CLIENT_ERROR = "このページは表示できません";

    private static final String WHITELABEL = "Whitelabel";

    @LocalServerPort private int port;

    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /** 500 を起こすための、テストのときだけある場所。ログインが要る（ほかの場所と同じ）。 */
    @TestConfiguration
    static class ThrowingControllerConfig {
        @Bean
        ThrowingController throwingController() {
            return new ThrowingController();
        }
    }

    @RestController
    static class ThrowingController {
        @GetMapping(THROWING_PATH)
        String fail() {
            throw new IllegalStateException("テストのためにわざと起こす誤り");
        }
    }

    @Test
    void ログインしていない人が画面でloginを開くとアプリの404の画面が出る() throws Exception {
        HttpResponse<String> response = send(browser("/login"), new LinkedHashMap<>());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("text/html"));
        assertThat(response.body()).contains(NOT_FOUND).doesNotContain(WHITELABEL);
    }

    @Test
    void ログインした人が画面でない場所を開くとアプリの404の画面が出る() throws Exception {
        HttpResponse<String> response = send(browser("/no-such-page"), loggedIn());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains(NOT_FOUND).doesNotContain(WHITELABEL);
    }

    @Test
    void 画面でサーバーの中の誤りが起きるとアプリの500の画面が出る() throws Exception {
        HttpResponse<String> response = send(browser(THROWING_PATH), loggedIn());

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body())
                .contains(SERVER_ERROR)
                .doesNotContain(WHITELABEL)
                .doesNotContain("テストのためにわざと起こす誤り");
    }

    @Test
    void 画面で404以外の4xxになるとアプリの4xxの画面が出る() throws Exception {
        // PR #62 のコードレビューの Minor 2。計算の API は POST だけを受けるので、画面で開く（GET）と 405 になる。
        // ログインなしで使えるのは POST だけで（SecurityConfig の SIMULATIONS）、GET はログインが要る。
        // ログインしていないと 401 の JSON になり 405 まで届かないので、ログインしてから開く
        // （PR #62 の2回目のコードレビューの Minor 2）
        HttpResponse<String> response = send(browser("/api/installment-simulations"), loggedIn());

        assertThat(response.statusCode()).isEqualTo(405);
        assertThat(response.body()).contains(CLIENT_ERROR).doesNotContain(WHITELABEL);
    }

    /**
     * PR #62 のコードレビューの Minor 3。エラーの画面の応答には charset が付かないので、ブラウザは先頭（1024 バイトまで）の meta charset
     * で文字コードを決める。日本語（ASCII でない文字）より前、1024 バイトより前に置く。
     */
    @Test
    void エラーの画面は日本語より前の先頭に文字コードを宣言している() throws Exception {
        for (String page : List.of("404.html", "4xx.html", "5xx.html")) {
            byte[] bytes;
            try (InputStream in = new ClassPathResource("static/error/" + page).getInputStream()) {
                bytes = in.readAllBytes();
            }
            String head =
                    new String(bytes, 0, Math.min(bytes.length, 1024), StandardCharsets.US_ASCII);
            int meta = head.indexOf("<meta charset=\"utf-8\"");
            int firstNonAscii = 0;
            while (firstNonAscii < bytes.length && bytes[firstNonAscii] >= 0) {
                firstNonAscii++;
            }
            assertThat(meta).as(page).isNotNegative().isLessThan(firstNonAscii);
        }
    }

    @Test
    void APIのない場所は今までどおりJSONで404を返す() throws Exception {
        HttpResponse<String> response =
                send(
                        request("/api/no-such-api").header("Accept", "application/json").GET(),
                        loggedIn());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).contains("json"));
        assertThat(response.body()).doesNotContain(NOT_FOUND);
    }

    @Test
    void ログインしていない人がない場所を開いたときは今までどおり401のJSONを返す() throws Exception {
        // spec FR-023：この場合は、この機能では変えない（2026-12-14 にユーザーが決定）
        HttpResponse<String> response = send(browser("/no-such-page"), new LinkedHashMap<>());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).doesNotContain(NOT_FOUND);
    }

    /** ブラウザでアドレスを開いたときと同じ Accept で GET する。 */
    private HttpRequest.Builder browser(String path) {
        return request(path)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .GET();
    }

    /** 画面を開いて（GET /api/auth/me でトークンを受け取り）、TestStaff の担当者でログインした Cookie を返す。 */
    private Map<String, String> loggedIn() throws Exception {
        Map<String, String> cookies = new LinkedHashMap<>();
        send(request("/api/auth/me").GET(), cookies);
        String form =
                "loginId="
                        + URLEncoder.encode(TestStaff.LOGIN_ID, StandardCharsets.UTF_8)
                        + "&password="
                        + URLEncoder.encode(TestStaff.PASSWORD, StandardCharsets.UTF_8);
        HttpResponse<String> login =
                send(
                        request("/api/auth/login")
                                .header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"))
                                .header("Content-Type", "application/x-www-form-urlencoded")
                                .POST(HttpRequest.BodyPublishers.ofString(form)),
                        cookies);
        assertThat(login.statusCode()).isEqualTo(200);
        return cookies;
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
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
