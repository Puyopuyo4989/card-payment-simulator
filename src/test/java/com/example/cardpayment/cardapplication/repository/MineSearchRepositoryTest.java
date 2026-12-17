package com.example.cardpayment.cardapplication.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import com.example.cardpayment.staff.web.StaffAuthentication;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 「担当分のみ」の絞り込み（005 spec FR-007〜FR-010、data-model.md 4、tasks T014）。 担当者A は起動のときに作られる最初の担当者、担当者B
 * はテストの中で入れて、テストのあとで消す。値はすべて架空のもの。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class MineSearchRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T01:30:00Z");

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

    /** minutes 分後に申込んだ1件を登録し、申込番号を返す。 */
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

    /** 担当者が操作した（担当者の ID つきの）履歴を1行足す。状態は変えない。 */
    private void operate(String number, long staffId, String staffName) {
        LegacyHistoryRows.insertByStaff(repository, number, staffId, staffName, NOW);
    }

    private CardApplicationSearchResult mine(long staffId) {
        return repository.search(Optional.empty(), Optional.empty(), Optional.of(staffId), 1);
    }

    private static List<String> numbers(CardApplicationSearchResult result) {
        return result.items().stream().map(CardApplication::applicationNumber).toList();
    }

    @Test
    void それぞれの担当者が操作した申込だけを新しい順で返す() {
        String x = insert(0);
        String y = insert(1);
        String z = insert(2);
        insert(3); // 誰も操作していない
        operate(x, staffA, TestStaff.NAME);
        operate(y, staffA, TestStaff.NAME);
        operate(z, staffB, TestStaff.NAME_B);

        assertThat(numbers(mine(staffA))).containsExactly(y, x);
        assertThat(numbers(mine(staffB))).containsExactly(z);
    }

    @Test
    void 一度でも操作していればあとでほかの担当者が操作しても両方に出る() {
        String x = insert(0);
        operate(x, staffA, TestStaff.NAME);
        operate(x, staffB, TestStaff.NAME_B);

        assertThat(numbers(mine(staffA))).containsExactly(x);
        assertThat(numbers(mine(staffB))).containsExactly(x);
    }

    @Test
    void 担当者のIDがない古い行は名前が同じでも自分の担当にしない() {
        String legacyOnly = insert(0);
        String legacyAndNew = insert(1);
        LegacyHistoryRows.insertSelfReported(repository, legacyOnly, TestStaff.NAME, NOW);
        LegacyHistoryRows.insertSelfReported(repository, legacyAndNew, TestStaff.NAME, NOW);
        operate(legacyAndNew, staffA, TestStaff.NAME);

        assertThat(numbers(mine(staffA))).containsExactly(legacyAndNew);
    }

    @Test
    void 登録しただけの申込は自分の担当にしない() {
        insert(0);

        var result = mine(staffA);

        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isZero();
    }

    @Test
    void 同じ申込を何回操作しても1回だけ返す() {
        String x = insert(0);
        operate(x, staffA, TestStaff.NAME);
        operate(x, staffA, TestStaff.NAME);
        operate(x, staffA, TestStaff.NAME);

        var result = mine(staffA);

        assertThat(numbers(result)).containsExactly(x);
        assertThat(result.totalItems()).isEqualTo(1);
    }

    @Test
    void 状態とキーワードと組み合わせるとすべての条件に合う申込だけを返す() {
        String taroUnderReview = insert("テスト 太郎", "テスト　タロウ", 0);
        String hanakoUnderReview = insert("見本 花子", "ミホン　ハナコ", 1);
        String taroApplied = insert("テスト 太郎", "テスト　タロウ", 2);
        String taroUnderReviewByB = insert("テスト 太郎", "テスト　タロウ", 3);
        repository.updateStatus(taroUnderReview, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        repository.updateStatus(hanakoUnderReview, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        repository.updateStatus(taroUnderReviewByB, ApplicationStatus.UNDER_REVIEW, NOW, 0);
        operate(taroUnderReview, staffA, TestStaff.NAME);
        operate(hanakoUnderReview, staffA, TestStaff.NAME);
        operate(taroApplied, staffA, TestStaff.NAME);
        operate(taroUnderReviewByB, staffB, TestStaff.NAME_B);

        var result =
                repository.search(
                        Optional.of(ApplicationStatus.UNDER_REVIEW),
                        Optional.of("タロウ"),
                        Optional.of(staffA),
                        1);

        assertThat(numbers(result)).containsExactly(taroUnderReview);
        assertThat(result.totalItems()).isEqualTo(1);
    }

    @Test
    void 自分の担当が25件なら20件ずつのページに分ける() {
        for (int i = 0; i < 25; i++) {
            operate(insert(i), staffA, TestStaff.NAME);
        }
        insert(30); // 誰も操作していない

        var first = mine(staffA);
        var second = repository.search(Optional.empty(), Optional.empty(), Optional.of(staffA), 2);

        assertThat(first.items()).hasSize(20);
        assertThat(second.items()).hasSize(5);
        assertThat(first.totalItems()).isEqualTo(25);
        assertThat(first.totalPages()).isEqualTo(2);
        assertThat(numbers(first).getFirst()).isEqualTo("A00000025");
        assertThat(numbers(second).getLast()).isEqualTo("A00000001");
    }

    @Test
    void 担当者の指定がなければ今までと同じくすべての申込を返す() {
        String x = insert(0);
        String y = insert(1);
        operate(x, staffA, TestStaff.NAME);

        var result = repository.search(Optional.empty(), Optional.empty(), Optional.empty(), 1);

        assertThat(numbers(result)).containsExactly(y, x);
        assertThat(result.totalItems()).isEqualTo(2);
    }
}
