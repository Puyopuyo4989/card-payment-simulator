package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaff;
import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaffB;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.cardapplication.repository.LegacyHistoryRows;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import com.example.cardpayment.staff.web.StaffAuthentication;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 一覧の「担当分のみ」（005 contracts 2、spec FR-007〜FR-012、tasks T015）。担当者A は最初の担当者、担当者B
 * はテストの中で入れて、テストのあとで消す。値はすべて架空のもの。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MineFilterApiTest {

    private static final Instant NOW = Instant.parse("2026-12-11T01:30:00Z");
    private static final String MINE_INVALID = "担当は true か false を指定してください";

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;
    @Autowired private StaffRepository staffRepository;

    private long staffA;
    private long staffB;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
        staffA = staffRepository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().id();
        staffB = StaffAuthentication.ensureTestStaffB(staffRepository, jdbcClient).id();
    }

    @AfterEach
    void deleteStaffB() {
        StaffAuthentication.deleteTestStaffB(jdbcClient);
    }

    private String insert(String nameKanji, String nameKana, int minutes) {
        return repository.insert(
                new NewCardApplication(
                        nameKanji,
                        nameKana,
                        LocalDate.of(1990, 4, 1),
                        new BigDecimal("450"),
                        "テスト株式会社",
                        "0000000000",
                        new BigDecimal("50"),
                        BigDecimal.ZERO,
                        3),
                NOW.plus(Duration.ofMinutes(minutes)));
    }

    private String insert(int minutes) {
        return insert("テスト 太郎", "テスト　タロウ", minutes);
    }

    private void operate(String number, long staffId, String staffName) {
        LegacyHistoryRows.insertByStaff(repository, number, staffId, staffName, NOW);
    }

    private MvcTestResult list(String query, RequestPostProcessor login) {
        return mvc.get().uri("/api/card-applications" + query).with(login).exchange();
    }

    private RequestPostProcessor asA() {
        return asTestStaff(staffRepository);
    }

    private RequestPostProcessor asB() {
        return asTestStaffB(staffRepository, jdbcClient);
    }

    /** X・Y を A が、Z を B が操作し、W は誰も操作していない。申込番号は A00000001〜A00000004。 */
    private void insertXyzw() {
        operate(insert(0), staffA, TestStaff.NAME); // X = A00000001
        operate(insert(1), staffA, TestStaff.NAME); // Y = A00000002
        operate(insert(2), staffB, TestStaff.NAME_B); // Z = A00000003
        insert(3); // W = A00000004
    }

    @Test
    void ログインした担当者が操作した申込だけを返す() {
        insertXyzw();

        assertThat(list("?mine=true", asA()))
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000002", "A00000001");
        assertThat(list("?mine=true", asB()))
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000003");
    }

    @ParameterizedTest
    @ValueSource(strings = {"?mine=false", "?mine=", ""})
    void 担当の指定がfalseか空か省略ならすべての申込を返す(String query) {
        insertXyzw();

        var result = list(query, asA());

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000004", "A00000003", "A00000002", "A00000001");
    }

    @Test
    void 担当にtrueとfalse以外を指定すると400() {
        var result = list("?mine=yes", asA());

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.errors[*].field").asArray().containsExactly("mine");
        json.extractingPath("$.errors[0].message").isEqualTo(MINE_INVALID);
    }

    @Test
    void 誤りが4つあれば状態とキーワードとページと担当の順に並べる() {
        var result = list("?status=X&keyword=" + "あ".repeat(51) + "&page=0&mine=yes", asA());

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors[*].field")
                .asArray()
                .containsExactly("status", "keyword", "page", "mine");
    }

    @Test
    void 状態とキーワードと組み合わせるとすべての条件に合う申込だけを返す() {
        String match = insert("テスト 太郎", "テスト　タロウ", 0);
        String otherName = insert("見本 花子", "ミホン　ハナコ", 1);
        String otherStatus = insert("テスト 太郎", "テスト　タロウ", 2);
        String otherStaff = insert("テスト 太郎", "テスト　タロウ", 3);
        repository.updateStatus(match, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        repository.updateStatus(otherName, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        repository.updateStatus(otherStaff, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        operate(match, staffA, TestStaff.NAME);
        operate(otherName, staffA, TestStaff.NAME);
        operate(otherStatus, staffA, TestStaff.NAME);
        operate(otherStaff, staffB, TestStaff.NAME_B);

        var json = assertThat(list("?mine=true&status=UNDER_REVIEW&keyword=タロウ", asA())).bodyJson();

        json.extractingPath("$.items[*].applicationNumber").asArray().containsExactly(match);
        json.extractingPath("$.totalItems").isEqualTo(1);
    }

    @Test
    void リクエストに別の担当者を書いてもログインした担当者で絞り込む() {
        insertXyzw();

        var result = list("?mine=true&staffId=" + staffB + "&staffName=" + TestStaff.NAME_B, asA());

        assertThat(result)
                .bodyJson()
                .extractingPath("$.items[*].applicationNumber")
                .asArray()
                .containsExactly("A00000002", "A00000001");
    }

    @Test
    void 一度も操作していなければ空の一覧を200で返す() {
        operate(insert(0), staffB, TestStaff.NAME_B);
        insert(1);

        var result = list("?mine=true", asA());

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.items").asArray().isEmpty();
        json.extractingPath("$.totalItems").isEqualTo(0);
    }

    @Test
    void ログインしていなければ401() {
        assertThat(mvc.get().uri("/api/card-applications?mine=true").exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
