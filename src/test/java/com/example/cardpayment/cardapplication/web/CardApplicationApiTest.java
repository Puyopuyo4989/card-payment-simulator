package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaffWithCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.common.config.MutableTestClock;
import com.example.cardpayment.common.config.TestClockConfiguration;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import com.example.cardpayment.staff.domain.Staff;
import com.example.cardpayment.staff.repository.StaffRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 申込管理の API（contracts/card-application-api.md）。値はすべて架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
class CardApplicationApiTest {

    private static final String VALID_REQUEST =
            """
            {"nameKanji":"テスト 太郎","nameKana":"テスト　タロウ","birthDate":"1990-04-01",
             "annualIncome":"450","employerName":"テスト株式会社","phoneNumber":"0000000000",
             "desiredCreditLimit":"50","otherMonthlyRepayment":"0","yearsOfService":"3"}
            """;

    private static final String CORRECTION_REQUIRED = "承認・否決を変えるときは、先に「審査中」に差し戻してください";

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private MutableTestClock clock;
    @Autowired private CardApplicationRepository repository;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
        clock.set(TestClockConfiguration.START);
    }

    // 1. 申込を登録する（US1）

    @Test
    void 登録すると201と申込番号の場所と詳細を返す() {
        var result = register(VALID_REQUEST);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
        assertThat(result).headers().hasValue("Location", "/api/card-applications/A00000001");
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.applicationNumber").isEqualTo("A00000001");
        json.extractingPath("$.nameKanji").isEqualTo("テスト 太郎");
        json.extractingPath("$.nameKana").isEqualTo("テスト　タロウ");
        json.extractingPath("$.birthDate").isEqualTo("1990-04-01");
        json.extractingPath("$.annualIncome").isEqualTo(450);
        json.extractingPath("$.employerName").isEqualTo("テスト株式会社");
        json.extractingPath("$.phoneNumber").isEqualTo("0000000000");
        json.extractingPath("$.status").isEqualTo("APPLIED");
        json.extractingPath("$.appliedAt").isEqualTo("2026-11-25T01:30:00Z");
        json.extractingPath("$.updatedAt").isEqualTo("2026-11-25T01:30:00Z");
        json.extractingPath("$.version").isEqualTo(0);
        json.extractingPath("$.history").asArray().isEmpty();
    }

    @Test
    void 年収は整数のまま返す() {
        var result = register(VALID_REQUEST);

        // JSON を読み込んでから比べると 450 と 450.0 の違いが消えるので、本文の文字列で確かめる
        assertThat(result)
                .body()
                .asString()
                .contains("\"annualIncome\":450")
                .doesNotContain("450.0", "4.5E+2");
    }

    @Test
    void 項目にJSONの数値が来ても文字列として受け付ける() {
        var result =
                register(
                        """
                        {"nameKanji":"テスト 太郎","nameKana":"テスト　タロウ","birthDate":"1990-04-01",
                         "annualIncome":450,"employerName":"テスト株式会社","phoneNumber":"0000000000",
                         "desiredCreditLimit":50,"otherMonthlyRepayment":0,"yearsOfService":3}
                        """);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.annualIncome").isEqualTo(450);
    }

    @Test
    void 登録した内容はDBに残る() {
        register(VALID_REQUEST);

        CardApplication saved = repository.findByNumber("A00000001").orElseThrow();
        assertThat(saved.nameKanji()).isEqualTo("テスト 太郎");
        assertThat(saved.birthDate()).isEqualTo(LocalDate.of(1990, 4, 1));
        assertThat(saved.annualIncome()).isEqualByComparingTo("450");
        assertThat(saved.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(saved.appliedAt()).isEqualTo(Instant.parse("2026-11-25T01:30:00Z"));
    }

    @Test
    void 同じ内容を2回登録すると別の申込番号になる() {
        register(VALID_REQUEST);
        var second = register(VALID_REQUEST);

        assertThat(second).bodyJson().extractingPath("$.applicationNumber").isEqualTo("A00000002");
        assertThat(countApplications()).isEqualTo(2);
    }

    @Test
    void 誤りのある入力は400と項目ごとのエラーを返し何も保存しない() {
        var result =
                register(
                        """
                        {"nameKanji":"","nameKana":"てすと","birthDate":"2026-02-30",
                         "annualIncome":"10000","employerName":"テスト株式会社","phoneNumber":"03-0000-0000",
                         "desiredCreditLimit":"50","otherMonthlyRepayment":"0","yearsOfService":"3"}
                        """);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.type").isEqualTo("about:blank");
        json.extractingPath("$.title").isEqualTo("入力に誤りがあります");
        json.extractingPath("$.status").isEqualTo(400);
        json.doesNotHavePath("$.instance"); // ADR 0020
        json.extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly(
                        "nameKanji", "nameKana", "birthDate", "annualIncome", "phoneNumber");
        json.extractingPath("$.errors[0].message").isEqualTo("氏名（漢字）を入力してください");
        assertThat(result).body().asString().doesNotContain("てすと", "03-0000-0000", "2026-02-30");
        assertThat(countApplications()).isZero();
    }

    @Test
    void 本文がJSONとして読めないときは400でerrorsを付けない() {
        var result = register("{");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.title").isEqualTo("リクエストの形式が正しくありません");
        json.doesNotHavePath("$.errors");
        json.doesNotHavePath("$.instance"); // ADR 0020
        assertThat(countApplications()).isZero();
    }

    // 2. 申込の一覧（US2）

    @Test
    void 一覧は申込日時の新しい順で4項目だけを返す() {
        registerThreeMinutesApart();

        var result =
                mvc.get()
                        .uri("/api/card-applications")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000003", "A00000002", "A00000001");
        json.extractingPath("$.items[0].nameKanji").isEqualTo("テスト 太郎");
        json.extractingPath("$.items[0].status").isEqualTo("APPLIED");
        json.extractingPath("$.items[0].appliedAt").isEqualTo("2026-11-25T01:32:00Z");
        // 一覧に要らない個人情報は返さない（research.md R8）
        assertThat(result)
                .body()
                .asString()
                .doesNotContain(
                        "birthDate", "phoneNumber", "annualIncome", "nameKana", "employerName");
    }

    @Test
    void 一覧を状態で絞り込める() {
        registerThreeMinutesApart();
        setStatus("A00000002", "UNDER_REVIEW");

        var underReview =
                mvc.get()
                        .uri("/api/card-applications?status=UNDER_REVIEW")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        var applied =
                mvc.get()
                        .uri("/api/card-applications?status=APPLIED")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(underReview)
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000002");
        assertThat(applied)
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000003", "A00000001");
    }

    @Test
    void 状態が空のときはすべてを返す() {
        registerThreeMinutesApart();

        var result =
                mvc.get()
                        .uri("/api/card-applications?status=")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(result).bodyJson().extractingPath("$.items").asArray().hasSize(3);
    }

    @Test
    void 該当する申込がないときは空のitemsを返す() {
        var none =
                mvc.get()
                        .uri("/api/card-applications")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        registerThreeMinutesApart();
        var rejected =
                mvc.get()
                        .uri("/api/card-applications?status=REJECTED")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(none).hasStatus(HttpStatus.OK);
        // 本文全体ではなく items だけを比べる（Should で page などの項目を足したため。research.md R13）
        assertThat(none).bodyJson().extractingPath("$.items").asArray().isEmpty();
        assertThat(rejected).bodyJson().extractingPath("$.items").asArray().isEmpty();
    }

    @Test
    void 状態が4つの値のどれでもないときは400() {
        var result =
                mvc.get()
                        .uri("/api/card-applications?status=applied")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.title").isEqualTo("入力に誤りがあります");
        json.extractingPath("$.errors[0].field").isEqualTo("status");
        json.extractingPath("$.errors[0].message")
                .isEqualTo("状態は APPLIED・UNDER_REVIEW・APPROVED・REJECTED のどれかを指定してください");
    }

    // 3. 申込の詳細（US2）

    @Test
    void 詳細は全項目と変更履歴を古い順に返す() {
        register(VALID_REQUEST);
        setStatus("A00000001", "REJECTED");
        insertHistory(
                "A00000001",
                "2026-11-25T03:10:00Z",
                "UNDER_REVIEW",
                "REJECTED",
                "テスト 担当B",
                "テスト用の否決理由");
        insertHistory(
                "A00000001", "2026-11-25T02:00:00Z", "APPLIED", "UNDER_REVIEW", "テスト 担当A", null);

        var result =
                mvc.get()
                        .uri("/api/card-applications/A00000001")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.applicationNumber").isEqualTo("A00000001");
        json.extractingPath("$.nameKana").isEqualTo("テスト　タロウ");
        json.extractingPath("$.birthDate").isEqualTo("1990-04-01");
        json.extractingPath("$.annualIncome").isEqualTo(450);
        json.extractingPath("$.employerName").isEqualTo("テスト株式会社");
        json.extractingPath("$.phoneNumber").isEqualTo("0000000000");
        json.extractingPath("$.status").isEqualTo("REJECTED");
        json.extractingPath("$.appliedAt").isEqualTo("2026-11-25T01:30:00Z");
        json.extractingPath("$.version").isEqualTo(0);
        json.extractingPath("$.history[0].changedAt").isEqualTo("2026-11-25T02:00:00Z");
        json.extractingPath("$.history[0].fromStatus").isEqualTo("APPLIED");
        json.extractingPath("$.history[0].toStatus").isEqualTo("UNDER_REVIEW");
        json.extractingPath("$.history[0].staffName").isEqualTo("テスト 担当A");
        json.extractingPath("$.history[0].rejectionReason").isNull();
        json.extractingPath("$.history[1].toStatus").isEqualTo("REJECTED");
        json.extractingPath("$.history[1].staffName").isEqualTo("テスト 担当B");
        json.extractingPath("$.history[1].rejectionReason").isEqualTo("テスト用の否決理由");
    }

    @Test
    void ない申込の詳細は404() {
        register(VALID_REQUEST);

        for (String number : new String[] {"A99999999", "abc"}) {
            var result =
                    mvc.get()
                            .uri("/api/card-applications/" + number)
                            .with(asTestStaffWithCsrf(staffRepository))
                            .exchange();

            assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
            var json = assertThat(result).bodyJson();
            json.extractingPath("$.type").isEqualTo("about:blank");
            json.extractingPath("$.title").isEqualTo("申込が見つかりません");
            json.extractingPath("$.status").isEqualTo(404);
            json.extractingPath("$.detail").isEqualTo("申込番号を確かめてください");
            json.doesNotHavePath("$.instance"); // ADR 0020
        }
    }

    // 4. 状態を変える（US3）

    @Test
    void 申込を審査中にすると変更後の詳細と履歴の1行を返す() {
        register(VALID_REQUEST);
        clock.advance(Duration.ofMinutes(30));

        var result = changeStatus("A00000001", review(0));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("UNDER_REVIEW");
        json.extractingPath("$.appliedAt").isEqualTo("2026-11-25T01:30:00Z");
        json.extractingPath("$.updatedAt").isEqualTo("2026-11-25T02:00:00Z");
        json.extractingPath("$.version").isEqualTo(1);
        json.extractingPath("$.history").asArray().hasSize(1);
        json.extractingPath("$.history[0].changedAt").isEqualTo("2026-11-25T02:00:00Z");
        json.extractingPath("$.history[0].fromStatus").isEqualTo("APPLIED");
        json.extractingPath("$.history[0].toStatus").isEqualTo("UNDER_REVIEW");
        json.extractingPath("$.history[0].staffName").isEqualTo("テスト 担当A");
        json.extractingPath("$.history[0].rejectionReason").isNull();
    }

    @Test
    void 審査中から承認すると履歴が古い順に2行になる() {
        registerUnderReview();
        clock.advance(Duration.ofMinutes(10));

        var result =
                changeStatus(
                        "A00000001",
                        """
                        {"toStatus":"APPROVED","version":1}
                        """);

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("APPROVED");
        json.extractingPath("$.version").isEqualTo(2);
        json.extractingPath("$.history[*].toStatus")
                .asArray()
                .containsExactly("UNDER_REVIEW", "APPROVED");
        json.extractingPath("$.history[1].fromStatus").isEqualTo("UNDER_REVIEW");
        // 004：担当者名は、ログイン中の担当者から記録する（spec US2-1）
        json.extractingPath("$.history[1].staffName").isEqualTo("テスト 担当A");
        json.extractingPath("$.history[1].changedAt").isEqualTo("2026-11-25T01:40:00Z");
    }

    @Test
    void 審査中から理由つきで否決すると履歴に理由が残る() {
        registerUnderReview();

        var result = changeStatus("A00000001", reject("テスト用の否決理由", "1"));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("REJECTED");
        json.extractingPath("$.history[1].toStatus").isEqualTo("REJECTED");
        json.extractingPath("$.history[1].rejectionReason").isEqualTo("テスト用の否決理由");
    }

    @Test
    void 否決の理由がないときは400で何も変えない() {
        registerUnderReview();

        for (String reason : new String[] {"", "　 "}) {
            var result = changeStatus("A00000001", reject(reason, "1"));

            assertInputError(result, "rejectionReason", "否決の理由を入力してください");
        }
        var noField =
                changeStatus(
                        "A00000001",
                        """
                        {"toStatus":"REJECTED","version":"1"}
                        """);
        assertInputError(noField, "rejectionReason", "否決の理由を入力してください");
        assertUnchanged("UNDER_REVIEW", 1, 1);
    }

    // 004 の操作した担当者（spec FR-017〜FR-019・US2・SC-003、tasks T034）

    /**
     * 守りのテスト（tasks T041a (2)）。Spring Boot（Jackson）は JSON の知らない項目を無視するので、このテストは実装の前から
     * 通っていた可能性がある（red にならないテスト）。それでも、担当者名を送られても読まず、400 にもしないこと（spec FR-019、US2-5）を
     * 守るために残す。あとで知らない項目をエラーにする設定（{@code FAIL_ON_UNKNOWN_PROPERTIES} など）に変えたり、リクエストに
     * 担当者名を戻したりしたときに気づけるようにするため。
     */
    @Test
    void 担当者名を送ってもログイン中の担当者で記録し400にしない() {
        register(VALID_REQUEST);

        var result =
                changeStatus(
                        "A00000001",
                        """
                        {"toStatus":"UNDER_REVIEW","staffName":"テスト 担当Z","version":"0"}
                        """);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).bodyJson().extractingPath("$.history[0].staffName").isEqualTo("テスト 担当A");
    }

    @Test
    void ほかの担当者でログインして変えるとその担当者の名前とIDで記録しその担当者も差し戻せる() {
        staffRepository.insert("test-staff-b", "テスト 担当B", "{bcrypt}not-a-real-hash", Instant.EPOCH);
        try {
            Staff staffB = staffRepository.findByLoginId("test-staff-b").orElseThrow();
            LoggedInStaff loggedInB = LoggedInStaff.from(staffB);
            loggedInB.eraseCredentials();
            RequestPostProcessor asStaffB =
                    request ->
                            csrf().postProcessRequest(
                                            authentication(
                                                            UsernamePasswordAuthenticationToken
                                                                    .authenticated(
                                                                            loggedInB, null,
                                                                            List.of()))
                                                    .postProcessRequest(request));
            registerUnderReview();

            var approved =
                    mvc.post()
                            .uri("/api/card-applications/A00000001/status-changes")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(approve("1"))
                            .with(asStaffB)
                            .exchange();
            var corrected =
                    mvc.post()
                            .uri("/api/card-applications/A00000001/corrections")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(correction("2"))
                            .with(asStaffB)
                            .exchange();

            assertThat(approved).hasStatus(HttpStatus.OK);
            assertThat(approved)
                    .bodyJson()
                    .extractingPath("$.history[1].staffName")
                    .isEqualTo("テスト 担当B");
            assertThat(corrected).hasStatus(HttpStatus.OK);
            assertThat(corrected)
                    .bodyJson()
                    .extractingPath("$.history[2].staffName")
                    .isEqualTo("テスト 担当B");
            List<Long> staffIds =
                    jdbcClient
                            .sql("SELECT staff_id FROM card_application_status_history ORDER BY id")
                            .query(Long.class)
                            .list();
            long staffAId = staffRepository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().id();
            assertThat(staffIds).containsExactly(staffAId, staffB.id(), staffB.id());
        } finally {
            // 担当者Bを参照する履歴を先に消してから、担当者Bを消す
            CardApplicationTables.clear(jdbcClient);
            jdbcClient.sql("DELETE FROM staff WHERE login_id = 'test-staff-b'").update();
        }
    }

    // 004：「担当者名がないときは400で何も変えない」を消した。担当者名の項目がなくなったため
    // （004 spec「003 の要件の変更」の表の US3-5・US3-12・FR-016 の行。tasks T034 (4)）

    @Test
    void 申込から承認や否決にはできない() {
        register(VALID_REQUEST);

        var approve =
                changeStatus(
                        "A00000001",
                        """
                        {"toStatus":"APPROVED","version":"0"}
                        """);
        var rejectResult = changeStatus("A00000001", reject("テスト用の否決理由", "0"));

        assertInputError(approve, "toStatus", "承認・否決の前に、先に「審査中」にしてください");
        assertInputError(rejectResult, "toStatus", "承認・否決の前に、先に「審査中」にしてください");
        assertUnchanged("APPLIED", 0, 0);
    }

    /** 2026-12-01 に文と名前を変えた。承認・否決は、審査中への変更も状態の変更ではできず、差し戻しを使う（spec FR-032・US3-7）。 */
    @Test
    void 承認した申込は状態の変更では審査中に戻せず差し戻しを促す() {
        registerApproved();

        var result = changeStatus("A00000001", review(2));

        assertInputError(result, "toStatus", CORRECTION_REQUIRED);
        assertUnchanged("APPROVED", 2, 2);
    }

    @Test
    void 否決した申込も状態の変更では審査中に戻せず差し戻しを促す() {
        registerRejected();

        var result = changeStatus("A00000001", review(2));

        assertInputError(result, "toStatus", CORRECTION_REQUIRED);
        assertUnchanged("REJECTED", 2, 2);
    }

    @Test
    void 同じ状態や前の状態には変えられない() {
        registerUnderReview();

        var result = changeStatus("A00000001", review(1));

        assertInputError(result, "toStatus", "この状態には変えられません。変えられるのは「申込→審査中」「審査中→承認」「審査中→否決」だけです");
        assertUnchanged("UNDER_REVIEW", 1, 1);
    }

    @Test
    void 古い版で変えようとすると409で何も変えない() {
        registerUnderReview();

        var result =
                changeStatus(
                        "A00000001",
                        """
                        {"toStatus":"APPROVED","version":"0"}
                        """);

        assertConflict(result);
        assertUnchanged("UNDER_REVIEW", 1, 1);
    }

    @Test
    void ない申込の状態は変えられない() {
        var result = changeStatus("A99999999", review(0));

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("申込が見つかりません");
    }

    @Test
    void ない申込でも入力の誤りを先に返す() {
        var result =
                changeStatus(
                        "A99999999",
                        """
                        {"toStatus":"","version":"0"}
                        """);

        // 004：担当者名の項目がなくなったので、入力の誤りの例を変更後の状態の未入力にした
        assertInputError(result, "toStatus", "変更後の状態を指定してください");
    }

    @Test
    void 古い版で許されない変更をすると遷移より先に409を返す() {
        registerUnderReview();

        // 審査中→審査中は許されないが、版が古いことを先に返す（data-model.md 4 の順番）
        var result = changeStatus("A00000001", review(0));

        assertConflict(result);
        assertUnchanged("UNDER_REVIEW", 1, 1);
    }

    @Test
    void 状態の変更の本文がJSONとして読めないときは400() {
        register(VALID_REQUEST);

        var result = changeStatus("A00000001", "{");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().doesNotHavePath("$.errors");
        assertUnchanged("APPLIED", 0, 0);
    }

    // 7. 承認・否決を審査中に差し戻す（2026-12-01。contracts 7、spec FR-027〜FR-032、tasks T115）

    @Test
    void 否決を差し戻すと審査中になり前の行を変えずに履歴が1行増える() throws Exception {
        registerRejected();
        clock.advance(Duration.ofMinutes(30));
        List<Object> before = historyRows(getDetail("A00000001"));

        var result = correct("A00000001", correction("2"));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("UNDER_REVIEW");
        json.extractingPath("$.version").isEqualTo(3);
        json.extractingPath("$.updatedAt").isEqualTo("2026-11-25T02:00:00Z");
        json.extractingPath("$.history").asArray().hasSize(3);
        json.extractingPath("$.history[2].changedAt").isEqualTo("2026-11-25T02:00:00Z");
        json.extractingPath("$.history[2].fromStatus").isEqualTo("REJECTED");
        json.extractingPath("$.history[2].toStatus").isEqualTo("UNDER_REVIEW");
        // 004：担当者名は、ログイン中の担当者から記録する（spec US2-3）
        json.extractingPath("$.history[2].staffName").isEqualTo("テスト 担当A");
        json.extractingPath("$.history[2].correctionReason").isEqualTo("テスト用の差し戻し理由");
        json.extractingPath("$.history[2].rejectionReason").isNull();
        // 前の行は差し戻しの前と同じ（否決の理由も残る。FR-028）
        assertThat(before).hasSize(2);
        assertThat(historyRows(result).subList(0, 2)).isEqualTo(before);
        json.extractingPath("$.history[1].rejectionReason").isEqualTo("テスト用の否決理由");
    }

    @Test
    void 承認も差し戻せる() {
        registerApproved();

        var result = correct("A00000001", correction("2"));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("UNDER_REVIEW");
        json.extractingPath("$.history[2].fromStatus").isEqualTo("APPROVED");
        json.extractingPath("$.history[2].toStatus").isEqualTo("UNDER_REVIEW");
        assertUnchanged("UNDER_REVIEW", 3, 3);
    }

    @Test
    void 差し戻しのversionはJSONの数値で送ってもよい() {
        // contracts 7 の「JSON の数値でもよい」を、差し戻しの API でも確かめる（2026-12-02 の PR 前の確認での指摘）
        registerApproved();

        var result =
                correct(
                        "A00000001",
                        """
                        {"correctionReason":"テスト用の差し戻し理由","version":2}
                        """);

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("UNDER_REVIEW");
        assertUnchanged("UNDER_REVIEW", 3, 3);
    }

    @Test
    void 差し戻したあと否決に選び直せる() {
        registerApproved();
        assertThat(correct("A00000001", correction("2"))).hasStatus(HttpStatus.OK);

        var result = changeStatus("A00000001", reject("テスト用の否決理由", "3"));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.status").isEqualTo("REJECTED");
        json.extractingPath("$.history[*].fromStatus")
                .asArray()
                .containsExactly("APPLIED", "UNDER_REVIEW", "APPROVED", "UNDER_REVIEW");
        json.extractingPath("$.history[*].toStatus")
                .asArray()
                .containsExactly("UNDER_REVIEW", "APPROVED", "UNDER_REVIEW", "REJECTED");
    }

    @Test
    void 差し戻しの入力が2つとも誤りなら一度に返し何も変えない() {
        // 004：担当者名の項目がなくなったので、3つから2つにした
        registerRejected();

        var result =
                correct(
                        "A00000001",
                        """
                        {"correctionReason":"　 ","version":"x"}
                        """);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.title").isEqualTo("入力に誤りがあります");
        json.extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("correctionReason", "version");
        json.extractingPath("$.errors[*].message")
                .asArray()
                .containsExactly("差し戻しの理由を入力してください", "画面を開き直してから、もう一度操作してください");
        assertUnchanged("REJECTED", 2, 2);
    }

    @Test
    void 申込の段階の申込は差し戻せない() {
        register(VALID_REQUEST);

        var result = correct("A00000001", correction("0"));

        assertInputError(result, "status", "差し戻せるのは、承認・否決の申込だけです");
        assertUnchanged("APPLIED", 0, 0);
    }

    @Test
    void 審査中の申込は差し戻せない() {
        registerUnderReview();

        var result = correct("A00000001", correction("1"));

        assertInputError(result, "status", "差し戻せるのは、承認・否決の申込だけです");
        assertUnchanged("UNDER_REVIEW", 1, 1);
    }

    @Test
    void 古い版で差し戻すと409で何も変えない() {
        registerRejected();

        var result = correct("A00000001", correction("1"));

        assertConflict(result);
        assertUnchanged("REJECTED", 2, 2);
    }

    /** ほかの担当者が差し戻して選び直し、状態が同じ否決に戻っていても、版が違うので 409（research.md R21）。 */
    @Test
    void ほかの担当者が差し戻して選び直したあとに元の版で差し戻すと409() {
        registerRejected();
        assertThat(correct("A00000001", correction("2"))).hasStatus(HttpStatus.OK);
        assertThat(changeStatus("A00000001", reject("テスト用の否決理由", "3"))).hasStatus(HttpStatus.OK);

        var result = correct("A00000001", correction("2"));

        assertConflict(result);
        assertUnchanged("REJECTED", 4, 4);
    }

    @Test
    void ない申込は差し戻せない() {
        var result = correct("A99999999", correction("0"));

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("申込が見つかりません");
    }

    @Test
    void 差し戻しの本文がJSONとして読めないときは400() {
        registerRejected();

        var result = correct("A00000001", "{");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().doesNotHavePath("$.errors");
        assertUnchanged("REJECTED", 2, 2);
    }

    @Test
    void 詳細の差し戻しでない行にも差し戻しの理由の項目がありnull() {
        registerUnderReview();

        var json = assertThat(getDetail("A00000001")).bodyJson();

        json.hasPath("$.history[0].correctionReason");
        json.extractingPath("$.history[0].correctionReason").isNull();
    }

    /** 2回差し戻しても、前の行は変わらず、履歴は6行になる（spec のエッジケース・FR-028。analyze の C1）。 */
    @Test
    void 二回差し戻すと履歴が6行になり前の行は変わらない() throws Exception {
        registerApproved();
        assertThat(correct("A00000001", correction("2"))).hasStatus(HttpStatus.OK);
        assertThat(changeStatus("A00000001", reject("テスト用の否決理由", "3"))).hasStatus(HttpStatus.OK);
        clock.advance(Duration.ofMinutes(5));
        List<Object> before = historyRows(getDetail("A00000001"));

        assertThat(correct("A00000001", correction("4"))).hasStatus(HttpStatus.OK);
        var result = changeStatus("A00000001", approve("5"));

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.version").isEqualTo(6);
        json.extractingPath("$.history[*].fromStatus")
                .asArray()
                .containsExactly(
                        "APPLIED",
                        "UNDER_REVIEW",
                        "APPROVED",
                        "UNDER_REVIEW",
                        "REJECTED",
                        "UNDER_REVIEW");
        json.extractingPath("$.history[*].toStatus")
                .asArray()
                .containsExactly(
                        "UNDER_REVIEW",
                        "APPROVED",
                        "UNDER_REVIEW",
                        "REJECTED",
                        "UNDER_REVIEW",
                        "APPROVED");
        // 2回目の差し戻しの前の4行は変わらない（4行目の否決の理由も残る）
        assertThat(before).hasSize(4);
        assertThat(historyRows(result).subList(0, 4)).isEqualTo(before);
        json.extractingPath("$.history[3].rejectionReason").isEqualTo("テスト用の否決理由");
    }

    // 006 の審査の目安に使う3項目（006 contracts 1・2、tasks T011）

    @Test
    void 目安の3項目を付けて登録すると詳細に整数で返す() {
        var result =
                register(
                        """
                        {"nameKanji":"テスト 太郎","nameKana":"テスト　タロウ","birthDate":"1990-04-01",
                         "annualIncome":"300","employerName":"テスト株式会社","phoneNumber":"0000000000",
                         "desiredCreditLimit":"80","otherMonthlyRepayment":"20000","yearsOfService":"3"}
                        """);

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result)
                .body()
                .asString()
                .contains(
                        "\"desiredCreditLimit\":80",
                        "\"otherMonthlyRepayment\":20000",
                        "\"yearsOfService\":3");
        assertThat(getDetail("A00000001"))
                .body()
                .asString()
                .contains(
                        "\"desiredCreditLimit\":80",
                        "\"otherMonthlyRepayment\":20000",
                        "\"yearsOfService\":3");
    }

    @Test
    void 目安の3項目がない登録は400で3項目の必須のメッセージを返す() {
        var result =
                register(
                        """
                        {"nameKanji":"テスト 太郎","nameKana":"テスト　タロウ","birthDate":"1990-04-01",
                         "annualIncome":"300","employerName":"テスト株式会社","phoneNumber":"0000000000"}
                        """);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("desiredCreditLimit", "otherMonthlyRepayment", "yearsOfService");
        json.extractingPath("$.errors[*].message")
                .asArray()
                .containsExactly(
                        "希望する利用枠を入力してください",
                        "ほかの借入の毎月の返済額を入力してください（借入がないときは0）",
                        "勤続年数を入力してください（1年未満は0）");
        assertThat(countApplications()).isZero();
    }

    @Test
    void この機能より前の申込の詳細は目安の3項目がnull() {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, status, applied_at, updated_at)
                        VALUES ('テスト 太郎', 'テスト　タロウ', DATE '1990-04-01', 450,
                                'テスト株式会社', '0000000000', 'APPLIED', :now, :now)
                        """)
                .param(
                        "now",
                        OffsetDateTime.ofInstant(TestClockConfiguration.START, ZoneOffset.UTC))
                .update();

        var result = getDetail("A00000001");

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.hasPathSatisfying("$.desiredCreditLimit", value -> assertThat(value).isNull());
        json.hasPathSatisfying("$.otherMonthlyRepayment", value -> assertThat(value).isNull());
        json.hasPathSatisfying("$.yearsOfService", value -> assertThat(value).isNull());
    }

    @Test
    void 状態の変更と差し戻しの返事にも目安の3項目が入り目安は入らない() {
        registerUnderReview();
        var approved = changeStatus("A00000001", approve("1"));
        var corrected = correct("A00000001", correction("2"));

        for (var result : List.of(approved, corrected)) {
            assertThat(result).hasStatus(HttpStatus.OK);
            assertThat(result)
                    .body()
                    .asString()
                    .contains(
                            "\"desiredCreditLimit\":50",
                            "\"otherMonthlyRepayment\":0",
                            "\"yearsOfService\":3")
                    .doesNotContain("\"level\"", "\"reason\"");
        }
    }

    // 5. 登録・変更しないもの（spec FR-006。tasks.md T075）

    @Test
    void 申込の内容の変更と削除はできない() throws Exception {
        register(VALID_REQUEST);
        String before = detailBody("A00000001");

        var put =
                mvc.put()
                        .uri("/api/card-applications/A00000001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST.replace("テスト 太郎", "見本 花子"))
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        var patch =
                mvc.patch()
                        .uri("/api/card-applications/A00000001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nameKanji\":\"見本 花子\"}")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();
        var delete =
                mvc.delete()
                        .uri("/api/card-applications/A00000001")
                        .with(asTestStaffWithCsrf(staffRepository))
                        .exchange();

        assertThat(put).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(patch).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(delete).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(detailBody("A00000001")).isEqualTo(before);
        assertThat(countApplications()).isEqualTo(1);
    }

    private String detailBody(String number) throws Exception {
        return mvc.get()
                .uri("/api/card-applications/" + number)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    /** 日本時間 10:30・10:31・10:32 に1件ずつ登録する（A00000001〜A00000003）。 */
    private void registerThreeMinutesApart() {
        for (int i = 0; i < 3; i++) {
            register(VALID_REQUEST);
            clock.advance(Duration.ofMinutes(1));
        }
    }

    /** 状態の更新の API は US3 で作るので、ここでは SQL で直接変える。 */
    private void setStatus(String number, String status) {
        jdbcClient
                .sql(
                        "UPDATE card_application SET status = :status WHERE application_number = :number")
                .param("status", status)
                .param("number", number)
                .update();
    }

    /** 履歴を足す API は US3 で作るので、ここでは SQL で直接入れる。 */
    private void insertHistory(
            String number,
            String changedAt,
            String from,
            String to,
            String staffName,
            String reason) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name, rejection_reason)
                        VALUES (:number, :changedAt, :from, :to, :staffName, :reason)
                        """)
                .param("number", number)
                .param(
                        "changedAt",
                        OffsetDateTime.ofInstant(Instant.parse(changedAt), ZoneOffset.UTC))
                .param("from", from)
                .param("to", to)
                .param("staffName", staffName)
                .param("reason", reason)
                .update();
    }

    /** 1件登録し、審査中にしてから承認する（version 2・履歴2行）。操作するのはログイン中の「テスト 担当A」（004）。 */
    private void registerApproved() {
        registerUnderReview();
        assertThat(changeStatus("A00000001", approve("1"))).hasStatus(HttpStatus.OK);
    }

    /** 1件登録し、審査中にしてから理由つきで否決する（version 2・履歴2行）。操作するのはログイン中の「テスト 担当A」（004）。 */
    private void registerRejected() {
        registerUnderReview();
        assertThat(changeStatus("A00000001", reject("テスト用の否決理由", "1"))).hasStatus(HttpStatus.OK);
    }

    private static String approve(String version) {
        return "{\"toStatus\":\"APPROVED\",\"version\":\"" + version + "\"}";
    }

    /** 理由つきで差し戻す本文。 */
    private static String correction(String version) {
        return "{\"correctionReason\":\"テスト用の差し戻し理由\",\"version\":\"" + version + "\"}";
    }

    private MvcTestResult correct(String number, String body) {
        return mvc.post()
                .uri("/api/card-applications/" + number + "/corrections")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    private MvcTestResult getDetail(String number) {
        return mvc.get()
                .uri("/api/card-applications/" + number)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    /** レスポンスの history の各行（項目と値の組）。前後で同じ値かを比べるのに使う。 */
    private static List<Object> historyRows(MvcTestResult result) throws Exception {
        return JsonPath.read(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.history");
    }

    /** 1件登録し、審査中にする（version 1・履歴1行）。操作するのはログイン中の「テスト 担当A」（004）。 */
    private void registerUnderReview() {
        register(VALID_REQUEST);
        assertThat(changeStatus("A00000001", review(0))).hasStatus(HttpStatus.OK);
    }

    private static String review(int version) {
        return "{\"toStatus\":\"UNDER_REVIEW\",\"version\":\"" + version + "\"}";
    }

    private static String reject(String reason, String version) {
        return "{\"toStatus\":\"REJECTED\",\"rejectionReason\":\""
                + reason
                + "\",\"version\":\""
                + version
                + "\"}";
    }

    private MvcTestResult changeStatus(String number, String body) {
        return mvc.post()
                .uri("/api/card-applications/" + number + "/status-changes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    private static void assertInputError(MvcTestResult result, String field, String message) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.title").isEqualTo("入力に誤りがあります");
        json.extractingPath("$.errors").asArray().hasSize(1);
        json.extractingPath("$.errors[0].field").isEqualTo(field);
        json.extractingPath("$.errors[0].message").isEqualTo(message);
    }

    static void assertConflict(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.type").isEqualTo("about:blank");
        json.extractingPath("$.title").isEqualTo("ほかの担当者が先に状態を変えました");
        json.extractingPath("$.status").isEqualTo(409);
        json.extractingPath("$.detail").isEqualTo("最新の状態を確かめてから、もう一度操作してください");
        json.doesNotHavePath("$.errors");
        json.doesNotHavePath("$.instance"); // ADR 0020
    }

    /** A00000001 の状態・版・履歴の件数が、期待どおりのまま変わっていない。 */
    private void assertUnchanged(String status, int version, int historyCount) {
        CardApplication saved = repository.findByNumber("A00000001").orElseThrow();
        assertThat(saved.status()).isEqualTo(ApplicationStatus.valueOf(status));
        assertThat(saved.version()).isEqualTo(version);
        assertThat(repository.findHistory("A00000001")).hasSize(historyCount);
    }

    private MvcTestResult register(String body) {
        return mvc.post()
                .uri("/api/card-applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(asTestStaffWithCsrf(staffRepository))
                .exchange();
    }

    private int countApplications() {
        return jdbcClient
                .sql("SELECT count(*) FROM card_application")
                .query(Integer.class)
                .single();
    }
}
