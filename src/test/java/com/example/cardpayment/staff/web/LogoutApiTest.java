package com.example.cardpayment.staff.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** ログアウト（004 contracts/auth-api.md 2、spec US3-1・US3-2・FR-007）。値はすべてテストの中だけで使う架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LogoutApiTest {

    @Autowired private MockMvcTester mvc;

    /** TestStaff の担当者で本当にログインし（formLogin を通す）、ログインしたあとのセッションを返す。 */
    private MockHttpSession loggedInSession() {
        var result =
                mvc.post()
                        .uri("/api/auth/login")
                        .with(csrf())
                        .session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("loginId", TestStaff.LOGIN_ID)
                        .param("password", TestStaff.PASSWORD)
                        .exchange();
        assertThat(result).hasStatus(HttpStatus.OK);
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MvcTestResult logoutWithCsrf(MockHttpSession session) {
        return mvc.post().uri("/api/auth/logout").with(csrf()).session(session).exchange();
    }

    // (1) ログアウトしたら、同じセッションでは使えない

    @Test
    void ログアウトすると204を返し同じセッションではログイン中の担当者と申込の一覧が401になる() {
        MockHttpSession session = loggedInSession();

        var result = logoutWithCsrf(session);

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(result).doesNotContainHeader("Location");
        assertThat(mvc.get().uri("/api/auth/me").session(session).exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/card-applications").session(session).exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // (2) Cookie JSESSIONID を消す

    @Test
    void ログアウトの応答でCookieのJSESSIONIDを消す() {
        var result = logoutWithCsrf(loggedInSession());

        Cookie cookie = result.getResponse().getCookie("JSESSIONID");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getMaxAge()).isZero();
    }

    // (3) ログインしていなくても 204

    @Test
    void ログインしていなくてもログアウトは204を返す() {
        var result = logoutWithCsrf(new MockHttpSession());

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
    }

    // (4) CSRF のトークンなし

    @Test
    void CSRFのトークンがなければ403でログインしたままにする() {
        MockHttpSession session = loggedInSession();

        var result = mvc.post().uri("/api/auth/logout").session(session).exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.title")
                .isEqualTo("画面を開き直してから、もう一度操作してください");
        assertThat(mvc.get().uri("/api/auth/me").session(session).exchange())
                .hasStatus(HttpStatus.OK);
    }
}
