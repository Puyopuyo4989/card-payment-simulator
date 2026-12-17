package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaff;
import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaffWithCsrf;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.staff.repository.StaffRepository;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * 審査の目安の API（006 contracts 3、spec FR-001・FR-005・FR-006・FR-008・FR-010・FR-011、tasks T014）。
 * 値はすべて架空のもの。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ScreeningGuideApiTest {

    private static final Instant NOW = Instant.parse("2026-12-17T01:30:00Z");
    private static final String CAUTION_REASON =
            "希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。";
    private static final String NOT_AVAILABLE_REASON =
            "目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。";

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
    }

    @Test
    void 目安の段階と理由を返す() {
        String number = insert(application(300, 80, 20000, 3));

        var result = guide(number);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.level").isEqualTo("CAUTION");
        json.extractingPath("$.reason").isEqualTo(CAUTION_REASON);
    }

    @Test
    void 状態が4つのどれでも同じ目安を返す() {
        String applied = insert(application(300, 80, 20000, 3));
        String underReview = insert(application(300, 80, 20000, 3), ApplicationStatus.UNDER_REVIEW);
        String approved =
                insert(
                        application(300, 80, 20000, 3),
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.APPROVED);
        String rejected =
                insert(
                        application(300, 80, 20000, 3),
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.REJECTED);

        for (String number : new String[] {applied, underReview, approved, rejected}) {
            var json = assertThat(guide(number)).bodyJson();
            json.extractingPath("$.level").isEqualTo("CAUTION");
            json.extractingPath("$.reason").isEqualTo(CAUTION_REASON);
        }
    }

    @Test
    void 目安の3項目がない申込は目安を出せない() {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, status, applied_at, updated_at)
                        VALUES ('テスト 太郎', 'テスト　タロウ', DATE '1990-04-01', 450,
                                'テスト株式会社', '0000000000', 'APPLIED', :now, :now)
                        """)
                .param("now", OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC))
                .update();

        var result = guide("A00000001");

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.level").isEqualTo("NOT_AVAILABLE");
        json.extractingPath("$.reason").isEqualTo(NOT_AVAILABLE_REASON);
    }

    @Test
    void ない申込の目安は404() {
        insert(application(300, 80, 20000, 3));

        for (String number : new String[] {"A99999999", "abc"}) {
            var result = guide(number);

            assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
            var json = assertThat(result).bodyJson();
            json.extractingPath("$.title").isEqualTo("申込が見つかりません");
            json.extractingPath("$.detail").isEqualTo("申込番号を確かめてください");
            json.doesNotHavePath("$.instance"); // ADR 0020
        }
    }

    @Test
    void ログインしていなければ401() {
        String number = insert(application(300, 80, 20000, 3));

        assertThat(mvc.get().uri(path(number)).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 目安を見ても状態と版と変更履歴は変わらず承認の操作もできる() throws Exception {
        // 年収300万円・ほかの返済2万円・利用枠100万円 → きびしい（spec US1 場面4・5）
        String number = insert(application(300, 100, 20000, 3), ApplicationStatus.UNDER_REVIEW);
        String before = detailBody(number);

        for (int i = 0; i < 3; i++) {
            assertThat(guide(number)).bodyJson().extractingPath("$.level").isEqualTo("DIFFICULT");
        }

        assertThat(detailBody(number)).isEqualTo(before);
        var approved =
                mvc.post()
                        .uri("/api/card-applications/" + number + "/status-changes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"APPROVED\",\"version\":\"1\"}")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        assertThat(approved).hasStatus(HttpStatus.OK);
        assertThat(approved).bodyJson().extractingPath("$.status").isEqualTo("APPROVED");
    }

    @Test
    void 生年月日と氏名と電話番号と勤務先名だけが違っても同じ目安になる() {
        String first =
                insert(
                        new NewCardApplication(
                                "テスト 太郎",
                                "テスト　タロウ",
                                LocalDate.of(1950, 1, 1),
                                new BigDecimal("300"),
                                "テスト株式会社",
                                "0000000000",
                                new BigDecimal("80"),
                                new BigDecimal("20000"),
                                3));
        String second =
                insert(
                        new NewCardApplication(
                                "見本 花子",
                                "ミホン　ハナコ",
                                LocalDate.of(2000, 1, 1),
                                new BigDecimal("300"),
                                "見本商事",
                                "09000000000",
                                new BigDecimal("80"),
                                new BigDecimal("20000"),
                                3));

        // 2件とも目安が出ていることを先に確かめる（両方 404 でも本文が同じになるため）
        assertThat(guide(first)).bodyJson().extractingPath("$.level").isEqualTo("CAUTION");
        String firstBody = guideBody(first);

        assertThat(guideBody(second)).isEqualTo(firstBody);
    }

    @Test
    void 本文は段階と理由だけで個人情報を含まない() {
        String number = insert(application(300, 80, 20000, 3));

        String body = guideBody(number);

        Map<String, Object> fields = JsonPath.read(body, "$");
        assertThat(fields).containsOnlyKeys("level", "reason");
        assertThat(body).doesNotContain("テスト 太郎", "テスト　タロウ", "1990-04-01", "テスト株式会社", "0000000000");
    }

    @Test
    void 一覧には目安を出さない() {
        insert(application(300, 80, 20000, 3));

        var result =
                mvc.get()
                        .uri("/api/card-applications")
                        .with(asTestStaff(staffRepository))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).body().asString().doesNotContain("\"level\"", "\"reason\"");
    }

    private static NewCardApplication application(
            int annualIncome, int desiredCreditLimit, int otherMonthlyRepayment, int years) {
        return new NewCardApplication(
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                BigDecimal.valueOf(annualIncome),
                "テスト株式会社",
                "0000000000",
                BigDecimal.valueOf(desiredCreditLimit),
                BigDecimal.valueOf(otherMonthlyRepayment),
                years);
    }

    /** 申込を登録し、指定した状態まで順に進める（状態の表だけを変える。履歴は足さない）。 */
    private String insert(NewCardApplication application, ApplicationStatus... path) {
        String number = repository.insert(application, NOW);
        int version = 0;
        for (ApplicationStatus to : path) {
            repository.updateStatus(number, to, NOW, version);
            version++;
        }
        return number;
    }

    private static String path(String number) {
        return "/api/card-applications/" + number + "/screening-guide";
    }

    private MvcTestResult guide(String number) {
        return mvc.get().uri(path(number)).with(asTestStaff(staffRepository)).exchange();
    }

    private String guideBody(String number) {
        try {
            return guide(number).getResponse().getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String detailBody(String number) throws Exception {
        return mvc.get()
                .uri("/api/card-applications/" + number)
                .with(asTestStaff(staffRepository))
                .exchange()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
