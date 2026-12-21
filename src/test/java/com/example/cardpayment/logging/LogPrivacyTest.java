package com.example.cardpayment.logging;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaffWithCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * ログに個人情報が出ないこと（007 spec US1・FR-001、research.md R6 の1）。
 *
 * <p>spec FR-001 の操作を、目立つ架空の値で行い、そのあいだにアプリが出したログ（標準出力と標準エラー）に、その値が1つも入っていないことを確かめる。
 * 値はすべて架空のもの（constitution 原則IV）。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class LogPrivacyTest {

    private static final String NAME_KANJI = "ログ確認 太郎";
    private static final String NAME_KANA = "ログカクニン　タロウ";
    private static final String BIRTH_DATE = "1987-06-05";
    private static final String ANNUAL_INCOME = "3579";
    private static final String EMPLOYER = "ログ確認商事";
    private static final String PHONE = "09000001234";
    private static final String WRONG_PASSWORD = "wrong-pass-log-check-9876";

    /**
     * ログに出てはならない値。担当者名・パスワードを含む（spec FR-001）。
     *
     * <p>年収は4桁の数字で、ログの時刻・PID・ポート番号の数字と偶然に一致しうるので、値そのものは探さない。代わりに、年収をログに出すときに 一緒に出るはずの項目の名前（リクエストの
     * {@code annualIncome}、型の項目の名前、日本語の「年収」）を探す。
     */
    private static final String[] PERSONAL_VALUES = {
        NAME_KANJI,
        NAME_KANA,
        BIRTH_DATE,
        "annualIncome",
        "年収",
        EMPLOYER,
        PHONE,
        TestStaff.NAME,
        TestStaff.PASSWORD,
        WRONG_PASSWORD,
    };

    private static final String REQUEST =
            """
            {"nameKanji":"%s","nameKana":"%s","birthDate":"%s",
             "annualIncome":"%s","employerName":"%s","phoneNumber":"%s",
             "desiredCreditLimit":"50","otherMonthlyRepayment":"0","yearsOfService":"3"}
            """
                    .formatted(NAME_KANJI, NAME_KANA, BIRTH_DATE, ANNUAL_INCOME, EMPLOYER, PHONE);

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
    }

    @Test
    void 申込の登録と状態の変更と差し戻しのログに個人情報が出ない(CapturedOutput output) {
        assertThat(register(REQUEST)).hasStatus(HttpStatus.CREATED);
        assertThat(changeStatus("{\"toStatus\":\"UNDER_REVIEW\",\"version\":\"0\"}"))
                .hasStatus(HttpStatus.OK);
        assertThat(changeStatus("{\"toStatus\":\"APPROVED\",\"version\":\"1\"}"))
                .hasStatus(HttpStatus.OK);
        assertThat(correct("{\"correctionReason\":\"ログ確認の差し戻し\",\"version\":\"2\"}"))
                .hasStatus(HttpStatus.OK);

        assertNoPersonalValues(output);
    }

    @Test
    void 入力のエラーのログに個人情報が出ない(CapturedOutput output) {
        String invalid = REQUEST.replace("\"" + PHONE + "\"", "\"" + PHONE + "x\"");

        assertThat(register(invalid)).hasStatus(HttpStatus.BAD_REQUEST);

        assertNoPersonalValues(output);
    }

    @Test
    void 状態のぶつかりのログに個人情報が出ない(CapturedOutput output) {
        assertThat(register(REQUEST)).hasStatus(HttpStatus.CREATED);
        assertThat(changeStatus("{\"toStatus\":\"UNDER_REVIEW\",\"version\":\"0\"}"))
                .hasStatus(HttpStatus.OK);

        assertThat(changeStatus("{\"toStatus\":\"APPROVED\",\"version\":\"0\"}"))
                .hasStatus(HttpStatus.CONFLICT);

        assertNoPersonalValues(output);
    }

    @Test
    void DBの制約の違反による予期しないエラーのログに個人情報が出ない(CapturedOutput output) {
        // 実際に起こりうる形として、DB の制約の違反を起こす。PostgreSQL は違反した行の中身（氏名など）を返すことがある
        // （003 research.md R11-1）。この制約はテストの中だけで足し、必ず消す
        jdbcClient
                .sql(
                        "ALTER TABLE card_application ADD CONSTRAINT log_privacy_test_reject"
                                + " CHECK (name_kanji <> '"
                                + NAME_KANJI
                                + "')")
                .update();
        Throwable failure;
        try {
            failure = register(REQUEST).getUnresolvedException();
        } finally {
            jdbcClient
                    .sql(
                            "ALTER TABLE card_application DROP CONSTRAINT IF EXISTS"
                                    + " log_privacy_test_reject")
                    .update();
        }

        // 本番では、この例外は Tomcat が ERROR でスタックトレースごとログに書く。MockMvc は Tomcat を通らずに例外を
        // テストに返すので、ログに書かれるはずの中身（例外の文とスタックトレース）を、ここで直接確かめる
        assertThat(failure).isNotNull();
        StringWriter trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        assertThat(trace.toString())
                .contains("log_privacy_test_reject")
                .doesNotContain(PERSONAL_VALUES);
        assertNoPersonalValues(output);
    }

    @Test
    void ログインとログインの失敗とログアウトのログに担当者名とパスワードが出ない(CapturedOutput output) {
        assertThat(login(TestStaff.LOGIN_ID, WRONG_PASSWORD, new MockHttpSession()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        MockHttpSession session = new MockHttpSession();
        assertThat(login(TestStaff.LOGIN_ID, TestStaff.PASSWORD, session)).hasStatus(HttpStatus.OK);
        assertThat(mvc.post().uri("/api/auth/logout").with(csrf()).session(session).exchange())
                .hasStatus2xxSuccessful();

        assertNoPersonalValues(output);
    }

    private static void assertNoPersonalValues(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(PERSONAL_VALUES);
    }

    private MvcTestResult register(String body) {
        return mvc.post()
                .uri("/api/card-applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    private MvcTestResult changeStatus(String body) {
        return mvc.post()
                .uri("/api/card-applications/A00000001/status-changes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    private MvcTestResult correct(String body) {
        return mvc.post()
                .uri("/api/card-applications/A00000001/corrections")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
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
}
