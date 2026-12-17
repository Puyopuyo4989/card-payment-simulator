package com.example.cardpayment.cardapplication.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.cardpayment.cardapplication.domain.StatusTransitionException.Reason;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** 状態の遷移のルール（data-model.md 3、spec FR-015）。Spring も DB も使わない。値はすべて架空のもの。 */
class CardApplicationTest {

    private static final Instant APPLIED_AT = Instant.parse("2026-11-25T01:30:00Z");
    private static final Instant NOW = Instant.parse("2026-11-25T02:00:00.123456Z");
    private static final String STAFF = "テスト 担当A";
    private static final String REASON = "テスト用の否決理由";
    private static final String CORRECTION_STAFF = "テスト 担当C";
    private static final String CORRECTION_REASON = "テスト用の差し戻し理由";
    // 004：操作した担当者（ログイン中の担当者。data-model.md 2）
    private static final Operator OPERATOR = new Operator(1L, STAFF);
    private static final Operator CORRECTION_OPERATOR = new Operator(3L, CORRECTION_STAFF);

    /** 許される3通り。否決のときは理由を渡す。 */
    @ParameterizedTest(name = "{0} → {1} は許される")
    @CsvSource({
        "APPLIED,      UNDER_REVIEW",
        "UNDER_REVIEW, APPROVED",
        "UNDER_REVIEW, REJECTED",
    })
    void 許される変更は変更後の申込と履歴の1行を返す(ApplicationStatus from, ApplicationStatus to) {
        CardApplication application = applicationIn(from, 3);
        String reason = to == ApplicationStatus.REJECTED ? REASON : null;

        StatusChange change = application.changeStatus(to, OPERATOR, reason, NOW);

        CardApplication changed = change.application();
        assertThat(changed.status()).isEqualTo(to);
        assertThat(changed.updatedAt()).isEqualTo(NOW);
        // version を増やすのは DB（UPDATE … version = version + 1）
        assertThat(changed.version()).isEqualTo(3);
        assertThat(changed.applicationNumber()).isEqualTo("A00000001");
        assertThat(changed.appliedAt()).isEqualTo(APPLIED_AT);
        assertThat(changed.nameKanji()).isEqualTo("テスト 太郎");

        StatusHistoryEntry history = change.history();
        assertThat(history.changedAt()).isEqualTo(NOW);
        assertThat(history.fromStatus()).isEqualTo(from);
        assertThat(history.toStatus()).isEqualTo(to);
        assertThat(history.staffName()).isEqualTo(STAFF);
        assertThat(history.staffId()).isEqualTo(1L);
        assertThat(history.rejectionReason()).isEqualTo(reason);
    }

    /**
     * 許されない13通りと、その理由（data-model.md 3 の表）。承認・否決からは、審査中への変更も含めて CORRECTION_REQUIRED （2026-12-01 に
     * ALREADY_DECIDED から変えた。審査中に戻すのは差し戻し（correct）だけ。spec FR-032）。
     */
    @ParameterizedTest(name = "{0} → {1} は {2}")
    @CsvSource({
        "APPLIED,      APPROVED,     REVIEW_REQUIRED_FIRST",
        "APPLIED,      REJECTED,     REVIEW_REQUIRED_FIRST",
        "APPROVED,     APPLIED,      CORRECTION_REQUIRED",
        "APPROVED,     UNDER_REVIEW, CORRECTION_REQUIRED",
        "APPROVED,     APPROVED,     CORRECTION_REQUIRED",
        "APPROVED,     REJECTED,     CORRECTION_REQUIRED",
        "REJECTED,     APPLIED,      CORRECTION_REQUIRED",
        "REJECTED,     UNDER_REVIEW, CORRECTION_REQUIRED",
        "REJECTED,     APPROVED,     CORRECTION_REQUIRED",
        "REJECTED,     REJECTED,     CORRECTION_REQUIRED",
        "APPLIED,      APPLIED,      NOT_ALLOWED",
        "UNDER_REVIEW, APPLIED,      NOT_ALLOWED",
        "UNDER_REVIEW, UNDER_REVIEW, NOT_ALLOWED",
    })
    void 許されない変更は理由つきの例外(ApplicationStatus from, ApplicationStatus to, Reason expected) {
        CardApplication application = applicationIn(from, 0);

        // 否決の理由を渡しても、遷移の判定は変わらない
        StatusTransitionException exception =
                catchThrowableOfType(
                        StatusTransitionException.class,
                        () -> application.changeStatus(to, OPERATOR, REASON, NOW));

        assertThat(exception.reason()).isEqualTo(expected);
        // 例外のメッセージに担当者名・理由を入れない（research.md R11-1 の2）
        assertThat(exception.getMessage()).doesNotContain(STAFF, REASON);
    }

    @Test
    void 否決で理由がnullならコードの誤り() {
        CardApplication application = applicationIn(ApplicationStatus.UNDER_REVIEW, 0);

        assertThatThrownBy(() ->
                        application.changeStatus(ApplicationStatus.REJECTED, OPERATOR, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .message()
                .doesNotContain(STAFF);
    }

    @ParameterizedTest
    @EnumSource(
            value = ApplicationStatus.class,
            names = {"UNDER_REVIEW", "APPROVED"})
    void 否決でない変更では理由を履歴に残さない(ApplicationStatus to) {
        ApplicationStatus from =
                to == ApplicationStatus.UNDER_REVIEW
                        ? ApplicationStatus.APPLIED
                        : ApplicationStatus.UNDER_REVIEW;

        StatusChange change = applicationIn(from, 0).changeStatus(to, OPERATOR, REASON, NOW);

        assertThat(change.history().rejectionReason()).isNull();
    }

    @ParameterizedTest(name = "{0} → {1} の履歴に差し戻しの理由はない")
    @CsvSource({
        "APPLIED,      UNDER_REVIEW",
        "UNDER_REVIEW, APPROVED",
        "UNDER_REVIEW, REJECTED",
    })
    void 状態の変更の履歴には差し戻しの理由を残さない(ApplicationStatus from, ApplicationStatus to) {
        String reason = to == ApplicationStatus.REJECTED ? REASON : null;

        StatusChange change = applicationIn(from, 0).changeStatus(to, OPERATOR, reason, NOW);

        assertThat(change.history().correctionReason()).isNull();
    }

    // 以下は 2026-12-01 の差し戻し（data-model.md 8.2、spec FR-027・FR-032、tasks T107）

    @ParameterizedTest
    @EnumSource(
            value = ApplicationStatus.class,
            names = {"APPROVED", "REJECTED"})
    void 承認と否決は審査中に差し戻せる(ApplicationStatus from) {
        CardApplication application = applicationIn(from, 2);

        StatusChange change = application.correct(CORRECTION_OPERATOR, CORRECTION_REASON, NOW);

        CardApplication changed = change.application();
        assertThat(changed.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(changed.updatedAt()).isEqualTo(NOW);
        // version を増やすのは DB
        assertThat(changed.version()).isEqualTo(2);
        assertThat(changed.applicationNumber()).isEqualTo("A00000001");
        assertThat(changed.appliedAt()).isEqualTo(APPLIED_AT);

        StatusHistoryEntry history = change.history();
        assertThat(history.changedAt()).isEqualTo(NOW);
        assertThat(history.fromStatus()).isEqualTo(from);
        assertThat(history.toStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(history.staffName()).isEqualTo(CORRECTION_STAFF);
        assertThat(history.staffId()).isEqualTo(3L);
        assertThat(history.correctionReason()).isEqualTo(CORRECTION_REASON);
        assertThat(history.rejectionReason()).isNull();
    }

    @ParameterizedTest
    @EnumSource(
            value = ApplicationStatus.class,
            names = {"APPLIED", "UNDER_REVIEW"})
    void 承認と否決でない申込は差し戻せない(ApplicationStatus from) {
        CardApplication application = applicationIn(from, 0);

        StatusTransitionException exception =
                catchThrowableOfType(
                        StatusTransitionException.class,
                        () -> application.correct(CORRECTION_OPERATOR, CORRECTION_REASON, NOW));

        assertThat(exception.reason()).isEqualTo(Reason.NOT_DECIDED);
        assertThat(exception.getMessage()).doesNotContain(CORRECTION_STAFF, CORRECTION_REASON);
    }

    @Test
    void 差し戻しで理由がnullならコードの誤り() {
        CardApplication application = applicationIn(ApplicationStatus.APPROVED, 0);

        assertThatThrownBy(() -> application.correct(CORRECTION_OPERATOR, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .message()
                .doesNotContain(CORRECTION_STAFF);
    }

    @Test
    void 差し戻しても元の申込は変わらない() {
        CardApplication application = applicationIn(ApplicationStatus.REJECTED, 2);

        application.correct(CORRECTION_OPERATOR, CORRECTION_REASON, NOW);

        assertThat(application.status()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(application.updatedAt()).isEqualTo(APPLIED_AT);
    }

    @Test
    void 元の申込は変わらない() {
        CardApplication application = applicationIn(ApplicationStatus.APPLIED, 0);

        application.changeStatus(ApplicationStatus.UNDER_REVIEW, OPERATOR, null, NOW);

        assertThat(application.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(application.updatedAt()).isEqualTo(APPLIED_AT);
    }

    // 006 の審査の目安に使う3項目（006 tasks T006）。状態を変えても、申込の内容は変わらない（003 FR-006）

    @Test
    void 状態を変えても目安の3項目は同じ値のまま() {
        CardApplication application = applicationIn(ApplicationStatus.APPLIED, 0);

        CardApplication changed =
                application
                        .changeStatus(ApplicationStatus.UNDER_REVIEW, OPERATOR, null, NOW)
                        .application();

        assertThat(changed.desiredCreditLimit()).isEqualByComparingTo("80");
        assertThat(changed.otherMonthlyRepayment()).isEqualByComparingTo("20000");
        assertThat(changed.yearsOfService()).isEqualTo(3);
    }

    @Test
    void 差し戻しても目安の3項目は同じ値のまま() {
        CardApplication application = applicationIn(ApplicationStatus.APPROVED, 2);

        CardApplication corrected =
                application.correct(CORRECTION_OPERATOR, CORRECTION_REASON, NOW).application();

        assertThat(corrected.desiredCreditLimit()).isEqualByComparingTo("80");
        assertThat(corrected.otherMonthlyRepayment()).isEqualByComparingTo("20000");
        assertThat(corrected.yearsOfService()).isEqualTo(3);
    }

    private static CardApplication applicationIn(ApplicationStatus status, int version) {
        return new CardApplication(
                "A00000001",
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                new BigDecimal("80"),
                new BigDecimal("20000"),
                3,
                status,
                APPLIED_AT,
                APPLIED_AT,
                version);
    }
}
