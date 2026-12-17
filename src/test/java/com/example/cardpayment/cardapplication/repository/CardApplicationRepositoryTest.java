package com.example.cardpayment.cardapplication.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.domain.StatusHistoryEntry;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 申込のリポジトリ（data-model.md 1）。値はすべて架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class CardApplicationRepositoryTest {

    /** マイクロ秒までの時刻（保存する時刻は BusinessTime.now でマイクロ秒に切り捨ててから渡す）。 */
    private static final Instant NOW = Instant.parse("2026-11-25T01:30:00.123456Z");

    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void clearTables() {
        CardApplicationTables.clear(jdbcClient);
    }

    private static NewCardApplication taro() {
        return new NewCardApplication(
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                new BigDecimal("50"),
                BigDecimal.ZERO,
                3);
    }

    // 登録（US1）

    @Test
    void 登録すると申込番号を連番で返す() {
        assertThat(repository.insert(taro(), NOW)).isEqualTo("A00000001");
        assertThat(repository.insert(taro(), NOW)).isEqualTo("A00000002");
    }

    @Test
    void 登録した申込を申込番号で読める() {
        String number = repository.insert(taro(), NOW);

        CardApplication found = repository.findByNumber(number).orElseThrow();

        assertThat(found.applicationNumber()).isEqualTo("A00000001");
        assertThat(found.nameKanji()).isEqualTo("テスト 太郎");
        assertThat(found.nameKana()).isEqualTo("テスト　タロウ");
        assertThat(found.birthDate()).isEqualTo(LocalDate.of(1990, 4, 1));
        assertThat(found.annualIncome()).isEqualByComparingTo("450");
        assertThat(found.employerName()).isEqualTo("テスト株式会社");
        assertThat(found.phoneNumber()).isEqualTo("0000000000");
        assertThat(found.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(found.appliedAt()).isEqualTo(NOW);
        assertThat(found.updatedAt()).isEqualTo(NOW);
        assertThat(found.version()).isZero();
    }

    @Test
    void 読んだ年収は小数のないBigDecimal() {
        String number = repository.insert(taro(), NOW);

        assertThat(repository.findByNumber(number).orElseThrow().annualIncome().scale()).isZero();
    }

    @Test
    void ない申込番号は空を返す() {
        repository.insert(taro(), NOW);

        assertThat(repository.findByNumber("A99999999")).isEmpty();
        assertThat(repository.findByNumber("abc")).isEmpty();
    }

    // 状態の更新（US3）

    @Test
    void 版が合えば状態と更新日時を変えて版を1増やす() {
        String number = repository.insert(taro(), NOW);
        Instant later = NOW.plusSeconds(600);

        int rows = repository.updateStatus(number, ApplicationStatus.UNDER_REVIEW, later, 0);

        assertThat(rows).isEqualTo(1);
        CardApplication found = repository.findByNumber(number).orElseThrow();
        assertThat(found.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(found.updatedAt()).isEqualTo(later);
        assertThat(found.appliedAt()).isEqualTo(NOW);
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    void 古い版では何も変えず0を返す() {
        String number = repository.insert(taro(), NOW);
        repository.updateStatus(number, ApplicationStatus.UNDER_REVIEW, NOW.plusSeconds(60), 0);

        int rows =
                repository.updateStatus(
                        number, ApplicationStatus.APPROVED, NOW.plusSeconds(120), 0);

        assertThat(rows).isZero();
        CardApplication found = repository.findByNumber(number).orElseThrow();
        assertThat(found.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(found.updatedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    void ない申込の更新は0を返す() {
        repository.insert(taro(), NOW);

        assertThat(repository.updateStatus("A99999999", ApplicationStatus.UNDER_REVIEW, NOW, 0))
                .isZero();
    }

    @Test
    void 足した履歴を読める() {
        String number = repository.insert(taro(), NOW);
        var review =
                new StatusHistoryEntry(
                        NOW.plusSeconds(60),
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.UNDER_REVIEW,
                        "テスト 担当A",
                        null,
                        null,
                        null);
        var reject =
                new StatusHistoryEntry(
                        NOW.plusSeconds(120),
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.REJECTED,
                        "テスト 担当B",
                        null,
                        "テスト用の否決理由",
                        null);

        repository.insertHistory(number, review);
        repository.insertHistory(number, reject);

        assertThat(repository.findHistory(number)).containsExactly(review, reject);
    }

    // 004 の操作した担当者（data-model.md 1.2、spec FR-018・FR-020、tasks T031）

    @Test
    void 履歴の行に操作した担当者のIDを書き読める() {
        String number = repository.insert(taro(), NOW);
        long staffId = staffRepository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().id();
        var review =
                new StatusHistoryEntry(
                        NOW.plusSeconds(60),
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.UNDER_REVIEW,
                        TestStaff.NAME,
                        staffId,
                        null,
                        null);

        repository.insertHistory(number, review);

        Long saved =
                jdbcClient
                        .sql("SELECT staff_id FROM card_application_status_history")
                        .query(Long.class)
                        .single();
        assertThat(saved).isEqualTo(staffId);
        assertThat(repository.findHistory(number)).singleElement().isEqualTo(review);
    }

    @Test
    void この機能の前の担当者のIDがない行も入れた名前のまま読める() {
        String number = repository.insert(taro(), NOW);
        // この機能の前の行は staff_id が NULL（V4 で足した列。spec FR-020）
        insertHistory(number, NOW.plusSeconds(60), "APPLIED", "UNDER_REVIEW", null);

        StatusHistoryEntry entry = repository.findHistory(number).getFirst();

        assertThat(entry.staffId()).isNull();
        assertThat(entry.staffName()).isEqualTo("テスト 担当A");
    }

    // 差し戻し（2026-12-01。data-model.md 8、tasks T112）

    @Test
    void 差し戻しの行は差し戻しの理由とともに読める() {
        String number = repository.insert(taro(), NOW);
        var correction =
                new StatusHistoryEntry(
                        NOW.plusSeconds(60),
                        ApplicationStatus.APPROVED,
                        ApplicationStatus.UNDER_REVIEW,
                        "テスト 担当C",
                        null,
                        null,
                        "テスト用の差し戻し理由");

        repository.insertHistory(number, correction);

        assertThat(repository.findHistory(number))
                .singleElement()
                .extracting(StatusHistoryEntry::correctionReason)
                .isEqualTo("テスト用の差し戻し理由");
    }

    @Test
    void 差し戻しでない行の差し戻しの理由はnull() {
        String number = repository.insert(taro(), NOW);
        repository.insertHistory(
                number,
                new StatusHistoryEntry(
                        NOW.plusSeconds(60),
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.UNDER_REVIEW,
                        "テスト 担当A",
                        null,
                        null,
                        null));

        assertThat(repository.findHistory(number))
                .singleElement()
                .extracting(StatusHistoryEntry::correctionReason)
                .isNull();
    }

    @Test
    void 否決して差し戻して承認した4行を入れた順に読める() {
        String number = repository.insert(taro(), NOW);
        var review =
                entry(60, ApplicationStatus.APPLIED, ApplicationStatus.UNDER_REVIEW, null, null);
        var reject =
                entry(
                        120,
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.REJECTED,
                        "テスト用の否決理由",
                        null);
        var correction =
                entry(
                        180,
                        ApplicationStatus.REJECTED,
                        ApplicationStatus.UNDER_REVIEW,
                        null,
                        "テスト用の差し戻し理由");
        var approve =
                entry(240, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED, null, null);

        for (var e : List.of(review, reject, correction, approve)) {
            repository.insertHistory(number, e);
        }

        List<StatusHistoryEntry> history = repository.findHistory(number);
        assertThat(history).containsExactly(review, reject, correction, approve);
        assertThat(history.get(1).rejectionReason()).isEqualTo("テスト用の否決理由");
    }

    private static StatusHistoryEntry entry(
            long seconds,
            ApplicationStatus from,
            ApplicationStatus to,
            String rejectionReason,
            String correctionReason) {
        return new StatusHistoryEntry(
                NOW.plusSeconds(seconds),
                from,
                to,
                "テスト 担当A",
                null,
                rejectionReason,
                correctionReason);
    }

    // 変更履歴（US2）

    @Test
    void 履歴は変更日時の古い順で同じ日時なら行の順() {
        String number = repository.insert(taro(), NOW);
        // 古い行をあとから入れても、変更日時の古い順に返す
        insertHistory(number, NOW.plusSeconds(120), "UNDER_REVIEW", "REJECTED", "テスト用の否決理由");
        insertHistory(number, NOW.plusSeconds(60), "APPLIED", "UNDER_REVIEW", null);

        List<StatusHistoryEntry> history = repository.findHistory(number);

        assertThat(history)
                .extracting(StatusHistoryEntry::toStatus)
                .containsExactly(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED);
        StatusHistoryEntry first = history.get(0);
        assertThat(first.changedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(first.fromStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(first.staffName()).isEqualTo("テスト 担当A");
        assertThat(first.rejectionReason()).isNull();
        assertThat(history.get(1).rejectionReason()).isEqualTo("テスト用の否決理由");
    }

    @Test
    void 変更日時が同じ履歴は入れた順() {
        String number = repository.insert(taro(), NOW);
        insertHistory(number, NOW, "APPLIED", "UNDER_REVIEW", null);
        insertHistory(number, NOW, "UNDER_REVIEW", "APPROVED", null);

        assertThat(repository.findHistory(number))
                .extracting(StatusHistoryEntry::toStatus)
                .containsExactly(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED);
    }

    @Test
    void ほかの申込の履歴は返さない() {
        String mine = repository.insert(taro(), NOW);
        String other = repository.insert(taro(), NOW);
        insertHistory(other, NOW, "APPLIED", "UNDER_REVIEW", null);

        assertThat(repository.findHistory(mine)).isEmpty();
    }

    // 006 の審査の目安に使う3項目（006 data-model.md 1、tasks T006）

    @Test
    void 目安の3項目を上限の値で登録すると同じ値で読める() {
        String number = repository.insert(withGuideFields("999", "9999999", 80), NOW);

        CardApplication found = repository.findByNumber(number).orElseThrow();

        assertThat(found.desiredCreditLimit()).isEqualByComparingTo("999");
        assertThat(found.otherMonthlyRepayment()).isEqualByComparingTo("9999999");
        assertThat(found.yearsOfService()).isEqualTo(80);
    }

    @Test
    void 目安の3項目を下限の値で登録すると同じ値で読める() {
        String number = repository.insert(withGuideFields("1", "0", 0), NOW);

        CardApplication found = repository.findByNumber(number).orElseThrow();

        assertThat(found.desiredCreditLimit()).isEqualByComparingTo("1");
        assertThat(found.otherMonthlyRepayment()).isEqualByComparingTo("0");
        assertThat(found.yearsOfService()).isZero();
    }

    @Test
    void この機能より前の申込は目安の3項目がnullで読める() {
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

        CardApplication found = repository.findByNumber("A00000001").orElseThrow();

        assertThat(found.desiredCreditLimit()).isNull();
        assertThat(found.otherMonthlyRepayment()).isNull();
        assertThat(found.yearsOfService()).isNull();
        assertThat(found.nameKanji()).isEqualTo("テスト 太郎");
        assertThat(found.annualIncome()).isEqualByComparingTo("450");
        assertThat(found.status()).isEqualTo(ApplicationStatus.APPLIED);
    }

    private static NewCardApplication withGuideFields(
            String limit, String repayment, int yearsOfService) {
        return new NewCardApplication(
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                new BigDecimal(limit),
                new BigDecimal(repayment),
                yearsOfService);
    }

    @Test
    void 同じ内容を2回登録すると別の申込になる() {
        String first = repository.insert(taro(), NOW);
        String second = repository.insert(taro(), NOW);

        assertThat(first).isNotEqualTo(second);
        assertThat(repository.findByNumber(first)).isPresent();
        assertThat(repository.findByNumber(second)).isPresent();
    }

    /** 履歴を足す処理は US3 で作るので、ここでは SQL で直接入れる。 */
    private void insertHistory(
            String number, Instant changedAt, String from, String to, String reason) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name, rejection_reason)
                        VALUES (:number, :changedAt, :from, :to, 'テスト 担当A', :reason)
                        """)
                .param("number", number)
                .param("changedAt", OffsetDateTime.ofInstant(changedAt, ZoneOffset.UTC))
                .param("from", from)
                .param("to", to)
                .param("reason", reason)
                .update();
    }
}
