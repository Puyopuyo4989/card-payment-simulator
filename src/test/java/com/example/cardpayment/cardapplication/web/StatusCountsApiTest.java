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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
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

/** 状態ごとの件数の API（005 contracts 1、spec FR-001〜FR-004、tasks T003）。値はすべて架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StatusCountsApiTest {

    private static final Instant NOW = Instant.parse("2026-12-11T01:30:00Z");
    private static final String PATH = "/api/card-applications/status-counts";

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
    }

    private String insert(ApplicationStatus... path) {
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
                        NOW);
        int version = 0;
        for (ApplicationStatus to : path) {
            repository.updateStatus(number, to, NOW, version);
            version++;
        }
        return number;
    }

    private MvcTestResult counts() {
        return mvc.get().uri(PATH).with(asTestStaff(staffRepository)).exchange();
    }

    @Test
    void 状態ごとの件数を4つの状態の順で返す() {
        insert();
        insert();
        insert(ApplicationStatus.UNDER_REVIEW);
        insert(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED);
        insert(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED);

        var result = counts();

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.counts[*].status")
                .asArray()
                .containsExactly("APPLIED", "UNDER_REVIEW", "APPROVED", "REJECTED");
        json.extractingPath("$.counts[*].count").asArray().containsExactly(2, 1, 1, 1);
    }

    @Test
    void 件数が0件の状態も0で返す() {
        insert();

        var json = assertThat(counts()).bodyJson();

        json.extractingPath("$.counts[*].status")
                .asArray()
                .containsExactly("APPLIED", "UNDER_REVIEW", "APPROVED", "REJECTED");
        json.extractingPath("$.counts[*].count").asArray().containsExactly(1, 0, 0, 0);
    }

    @Test
    void 状態を変えたあとに呼ぶと新しい件数を返す() {
        String number = insert();
        assertThat(counts())
                .bodyJson()
                .extractingPath("$.counts[*].count")
                .asArray()
                .containsExactly(1, 0, 0, 0);

        var change =
                mvc.post()
                        .uri("/api/card-applications/" + number + "/status-changes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"UNDER_REVIEW\",\"version\":\"0\"}")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        assertThat(change).hasStatus(HttpStatus.OK);

        assertThat(counts())
                .bodyJson()
                .extractingPath("$.counts[*].count")
                .asArray()
                .containsExactly(0, 1, 0, 0);
    }

    @Test
    void ログインしていなければ401() {
        assertThat(mvc.get().uri(PATH).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 詳細のAPIは今までどおり申込番号で読める() {
        String number = insert();

        var result =
                mvc.get()
                        .uri("/api/card-applications/" + number)
                        .with(asTestStaff(staffRepository))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).bodyJson().extractingPath("$.applicationNumber").isEqualTo(number);
    }

    @Test
    void 本文に個人情報を含まない() throws Exception {
        insert();

        var result = counts();

        assertThat(result).hasStatus(HttpStatus.OK);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body)
                .doesNotContain("テスト 太郎")
                .doesNotContain("テスト　タロウ")
                .doesNotContain("0000000000")
                .doesNotContain("テスト株式会社");
    }
}
