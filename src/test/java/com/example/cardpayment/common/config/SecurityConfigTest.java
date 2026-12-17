package com.example.cardpayment.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.staff.TestStaff;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * ログインが要る範囲と、401・403 の応答（004 contracts/auth-api.md「共通」、spec FR-001〜FR-003・FR-011、research.md
 * R6・R9・R14）。値はすべて架空のもの。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityConfigTest {

    private static final String LOGIN_REQUIRED = "ログインが必要です";
    private static final String LOGIN_REQUIRED_DETAIL = "ログインしてから、もう一度操作してください";
    private static final String CSRF_TITLE = "画面を開き直してから、もう一度操作してください";

    private static final String VALID_APPLICATION =
            """
            {"nameKanji":"テスト 太郎","nameKana":"テスト　タロウ","birthDate":"1990-04-01",
             "annualIncome":"450","employerName":"テスト株式会社","phoneNumber":"0000000000",
             "desiredCreditLimit":"50","otherMonthlyRepayment":"0","yearsOfService":"3"}
            """;
    private static final String STATUS_CHANGE =
            """
            {"toStatus":"UNDER_REVIEW","staffName":"テスト 担当A","version":"0"}
            """;
    private static final String CORRECTION =
            """
            {"staffName":"テスト 担当A","correctionReason":"テスト用の差し戻し理由","version":"0"}
            """;

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;

    private String number;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
        number =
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
                        Instant.parse("2026-12-03T01:30:00Z"));
    }

    // (1) ログインせずに GET

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/api/card-applications",
                "/api/card-applications/A00000001",
                "/api/auth/me"
            })
    void ログインせずに申込管理とログイン中の担当者を読むと401でリダイレクトしない(String path) {
        var result = mvc.get().uri(path).exchange();

        assertLoginRequired(result);
    }

    // (2) ログインせずに、CSRF のトークン付きで POST

    @Test
    void ログインせずに登録すると401で申込は増えない() {
        var result =
                mvc.post()
                        .uri("/api/card-applications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_APPLICATION)
                        .exchange();

        assertLoginRequired(result);
        assertThat(count("card_application")).isEqualTo(1);
    }

    @Test
    void ログインせずに状態を変えると401で状態も履歴も変わらない() {
        String path = "/api/card-applications/" + number + "/status-changes";
        var result =
                mvc.post()
                        .uri(path)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(STATUS_CHANGE)
                        .exchange();

        assertLoginRequired(result);
        assertThat(status()).isEqualTo("APPLIED");
        assertThat(count("card_application_status_history")).isZero();
    }

    @Test
    void ログインせずに差し戻すと401で履歴は増えない() {
        String path = "/api/card-applications/" + number + "/corrections";
        var result =
                mvc.post()
                        .uri(path)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORRECTION)
                        .exchange();

        assertLoginRequired(result);
        assertThat(count("card_application_status_history")).isZero();
    }

    // (3) ログインして、CSRF のトークンなしで POST

    @Test
    void ログインしていてもCSRFのトークンがなければ403で状態は変わらない() {
        String path = "/api/card-applications/" + number + "/status-changes";
        var result =
                mvc.post()
                        .uri(path)
                        .with(user(TestStaff.LOGIN_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(STATUS_CHANGE)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.type").isEqualTo("about:blank");
        json.extractingPath("$.title").isEqualTo(CSRF_TITLE);
        json.extractingPath("$.status").isEqualTo(403);
        json.doesNotHavePath("$.instance"); // ADR 0020
        assertThat(status()).isEqualTo("APPLIED");
    }

    // (4) シミュレーションは、ログインもトークンも要らない

    @Test
    void 分割払いのシミュレーションはログインもCSRFのトークンもなしで使える() {
        var result =
                mvc.post()
                        .uri("/api/installment-simulations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {"amount":"100000","paymentCount":"12","annualRate":"15.0"}
                                """)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
    }

    @Test
    void リボ払いのシミュレーションはログインもCSRFのトークンもなしで使える() {
        var result =
                mvc.post()
                        .uri("/api/revolving-simulations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {"balance":"100000","monthlyPayment":"10000","annualRate":"15.0"}
                                """)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
    }

    // (5) health と画面

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/"})
    void healthと画面はログインせずに読める(String path) {
        var result = mvc.get().uri(path).exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
    }

    // (6) 表にないパス

    @Test
    void 表にないパスはログインしていなければ401になる() {
        var result = mvc.get().uri("/api/unknown").exchange();

        assertLoginRequired(result);
    }

    private void assertLoginRequired(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).doesNotContainHeader("Location");
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.type").isEqualTo("about:blank");
        json.extractingPath("$.title").isEqualTo(LOGIN_REQUIRED);
        json.extractingPath("$.status").isEqualTo(401);
        json.extractingPath("$.detail").isEqualTo(LOGIN_REQUIRED_DETAIL);
        json.doesNotHavePath("$.instance"); // ADR 0020
    }

    private String status() {
        return jdbcClient
                .sql("SELECT status FROM card_application WHERE application_number = :number")
                .param("number", number)
                .query(String.class)
                .single();
    }

    private int count(String table) {
        return jdbcClient.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
    }
}
