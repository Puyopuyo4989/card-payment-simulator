package com.example.cardpayment.staff.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** ログインと、ログイン中の担当者（004 contracts/auth-api.md 1・3、spec US1・FR-004〜FR-006）。 値はすべてテストの中だけで使う架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginApiTest {

    private static final String LOGIN_FAILED = "ログインIDまたはパスワードが正しくありません";

    @Autowired private MockMvcTester mvc;

    private MvcTestResult login(String loginId, String password) {
        return login(loginId, password, new MockHttpSession());
    }

    private MvcTestResult login(String loginId, String password, MockHttpSession session) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("loginId", loginId)
                .param("password", password)
                .exchange();
    }

    private MvcTestResult me(MockHttpSession session) {
        return mvc.get().uri("/api/auth/me").session(session).exchange();
    }

    private static String body(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    // (1) 正しい値

    @Test
    void 正しい値でログインすると200と担当者を返しリダイレクトしない() {
        var result = login(TestStaff.LOGIN_ID, TestStaff.PASSWORD);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).doesNotContainHeader("Location");
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.loginId").isEqualTo(TestStaff.LOGIN_ID);
        json.extractingPath("$.staffName").isEqualTo(TestStaff.NAME);
    }

    // (2) ログインIDの前後の空白と、大文字・小文字

    @Test
    void ログインIDの前後に空白があってもログインできる() {
        var result = login("  " + TestStaff.LOGIN_ID + " ", TestStaff.PASSWORD);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).bodyJson().extractingPath("$.loginId").isEqualTo(TestStaff.LOGIN_ID);
    }

    @Test
    void ログインIDの大文字と小文字を区別する() {
        var result = login("TEST-STAFF-A", TestStaff.PASSWORD);

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // (3) ログインできない

    @Test
    void パスワードが違うときもログインIDがないときも長すぎるときも同じ401を返す() throws Exception {
        var wrongPassword = login(TestStaff.LOGIN_ID, "wrong-password-01");
        var noSuchStaff = login("no-such-staff", TestStaff.PASSWORD);
        var tooLong = login(TestStaff.LOGIN_ID, "p".repeat(65));

        for (var result : List.of(wrongPassword, noSuchStaff, tooLong)) {
            assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
            assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
            var json = assertThat(result).bodyJson();
            json.extractingPath("$.type").isEqualTo("about:blank");
            json.extractingPath("$.title").isEqualTo(LOGIN_FAILED);
            json.extractingPath("$.status").isEqualTo(401);
            json.doesNotHavePath("$.instance"); // ADR 0020
        }
        assertThat(body(noSuchStaff)).isEqualTo(body(wrongPassword));
        assertThat(body(tooLong)).isEqualTo(body(wrongPassword));
    }

    // (4) 未入力

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void ログインIDが未入力なら400で入力を求める(String loginId) {
        var result = login(loginId, TestStaff.PASSWORD);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.title").isEqualTo("入力に誤りがあります");
        json.doesNotHavePath("$.instance"); // ADR 0020
        json.extractingPath("$.errors.length()").isEqualTo(1);
        json.extractingPath("$.errors[0].field").isEqualTo("loginId");
        json.extractingPath("$.errors[0].message").isEqualTo("ログインIDを入力してください");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void パスワードが未入力なら400で入力を求める(String password) {
        var result = login(TestStaff.LOGIN_ID, password);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors.length()").isEqualTo(1);
        json.extractingPath("$.errors[0].field").isEqualTo("password");
        json.extractingPath("$.errors[0].message").isEqualTo("パスワードを入力してください");
    }

    @Test
    void ログインIDの項目を送らなければ400で入力を求める() {
        var result =
                mvc.post()
                        .uri("/api/auth/login")
                        .with(csrf())
                        .session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("password", TestStaff.PASSWORD)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors.length()").isEqualTo(1);
        json.extractingPath("$.errors[0].field").isEqualTo("loginId");
        json.extractingPath("$.errors[0].message").isEqualTo("ログインIDを入力してください");
    }

    @Test
    void パスワードの項目を送らなければ400で入力を求める() {
        var result =
                mvc.post()
                        .uri("/api/auth/login")
                        .with(csrf())
                        .session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("loginId", TestStaff.LOGIN_ID)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors.length()").isEqualTo(1);
        json.extractingPath("$.errors[0].field").isEqualTo("password");
        json.extractingPath("$.errors[0].message").isEqualTo("パスワードを入力してください");
    }

    @Test
    void 両方が未入力ならログインIDとパスワードの順に2件返す() {
        var result = login("", "");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors.length()").isEqualTo(2);
        json.extractingPath("$.errors[0].field").isEqualTo("loginId");
        json.extractingPath("$.errors[1].field").isEqualTo("password");
    }

    // (5) パスワードの空白は取り除かない

    @Test
    void パスワードの前後に空白を付けるとログインできない() {
        var result = login(TestStaff.LOGIN_ID, " " + TestStaff.PASSWORD + " ");

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // (6) CSRF のトークンなし

    @Test
    void CSRFのトークンがなければ403を返す() {
        var result =
                mvc.post()
                        .uri("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("loginId", TestStaff.LOGIN_ID)
                        .param("password", TestStaff.PASSWORD)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
    }

    // (7)(8) ログインしたセッション

    @Test
    void ログインしたセッションでログイン中の担当者と申込の一覧を読める() {
        MockHttpSession session = new MockHttpSession();
        var loggedIn = login(TestStaff.LOGIN_ID, TestStaff.PASSWORD, session);
        MockHttpSession after = (MockHttpSession) loggedIn.getRequest().getSession(false);

        var me = me(after);
        assertThat(me).hasStatus(HttpStatus.OK);
        assertThat(me).bodyJson().extractingPath("$.loginId").isEqualTo(TestStaff.LOGIN_ID);
        assertThat(me).bodyJson().extractingPath("$.staffName").isEqualTo(TestStaff.NAME);

        var list = mvc.get().uri("/api/card-applications").session(after).exchange();
        assertThat(list).hasStatus(HttpStatus.OK);
    }

    @Test
    void ログインせずにログイン中の担当者を読むと401を返す() {
        var result = me(new MockHttpSession());

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("ログインが必要です");
    }

    // (9) パスワードを返さない

    @Test
    void どの応答にも送ったパスワードを含めない() throws Exception {
        MockHttpSession session = new MockHttpSession();
        var ok = login(TestStaff.LOGIN_ID, TestStaff.PASSWORD, session);
        var me = me((MockHttpSession) ok.getRequest().getSession(false));
        var failed = login(TestStaff.LOGIN_ID, "wrong-password-01");
        var tooLong = login(TestStaff.LOGIN_ID, "p".repeat(65));
        var missing = login("", "wrong-password-02");

        assertThat(body(ok)).doesNotContain(TestStaff.PASSWORD).doesNotContain("bcrypt");
        assertThat(body(me)).doesNotContain(TestStaff.PASSWORD).doesNotContain("bcrypt");
        assertThat(body(failed)).doesNotContain("wrong-password-01");
        assertThat(body(tooLong)).doesNotContain("p".repeat(65));
        assertThat(body(missing)).doesNotContain("wrong-password-02");
    }

    // (10) 同時ログイン

    @Test
    void 同じ担当者で2つのセッションにログインしてもどちらも使える() {
        var first = login(TestStaff.LOGIN_ID, TestStaff.PASSWORD, new MockHttpSession());
        var second = login(TestStaff.LOGIN_ID, TestStaff.PASSWORD, new MockHttpSession());

        assertThat(me((MockHttpSession) first.getRequest().getSession(false)))
                .hasStatus(HttpStatus.OK);
        assertThat(me((MockHttpSession) second.getRequest().getSession(false)))
                .hasStatus(HttpStatus.OK);
    }
}
