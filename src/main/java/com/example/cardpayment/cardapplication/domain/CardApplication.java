package com.example.cardpayment.cardapplication.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 保存された申込（data-model.md 1・5）。登録したあとは、状態・更新日時・version だけが変わる（spec FR-006）。
 *
 * @param applicationNumber 申込番号（例：A00000001）
 * @param nameKanji 氏名（漢字）
 * @param nameKana 氏名（カナ）
 * @param birthDate 生年月日
 * @param annualIncome 年収（万円、小数なし）
 * @param employerName 勤務先名
 * @param phoneNumber 電話番号
 * @param desiredCreditLimit 希望する利用枠（万円、小数なし）。006 より前の申込は null（006 spec エッジケース）
 * @param otherMonthlyRepayment ほかの借入の毎月の返済額（円、小数なし）。006 より前の申込は null
 * @param yearsOfService 勤続年数（年）。006 より前の申込は null
 * @param status 今の状態
 * @param appliedAt 申込日時
 * @param updatedAt 更新日時
 * @param version 楽観ロックの版（状態を変えるたびに1増える）
 */
public record CardApplication(
        String applicationNumber,
        String nameKanji,
        String nameKana,
        LocalDate birthDate,
        BigDecimal annualIncome,
        String employerName,
        String phoneNumber,
        BigDecimal desiredCreditLimit,
        BigDecimal otherMonthlyRepayment,
        Integer yearsOfService,
        ApplicationStatus status,
        Instant appliedAt,
        Instant updatedAt,
        int version) {

    /**
     * 状態を変える（data-model.md 3、spec FR-015）。この申込は変えず、変更後の申込と履歴の1行を返す。 version を増やすのは DB（UPDATE …
     * version = version + 1）なので、ここでは変えない。
     *
     * @param rejectionReason 否決の理由。否決のときは必須（入力チェックで先に確かめる）。ほかの状態のときは捨てる
     * @throws StatusTransitionException 許されない変更
     */
    public StatusChange changeStatus(
            ApplicationStatus to, Operator operator, String rejectionReason, Instant now) {
        if (status.isDecided()) {
            // 承認・否決は、審査中への変更も含めて状態の変更では変えない。差し戻し（correct）を使う（spec FR-032）
            throw new StatusTransitionException(
                    StatusTransitionException.Reason.CORRECTION_REQUIRED, status, to);
        }
        if (status == ApplicationStatus.APPLIED && to.isDecided()) {
            throw new StatusTransitionException(
                    StatusTransitionException.Reason.REVIEW_REQUIRED_FIRST, status, to);
        }
        if (!status.canChangeTo(to)) {
            throw new StatusTransitionException(
                    StatusTransitionException.Reason.NOT_ALLOWED, status, to);
        }
        boolean rejecting = to == ApplicationStatus.REJECTED;
        if (rejecting && rejectionReason == null) {
            throw new IllegalArgumentException("否決には理由が要ります");
        }
        var history =
                new StatusHistoryEntry(
                        now,
                        status,
                        to,
                        operator.staffName(),
                        operator.id(),
                        rejecting ? rejectionReason : null,
                        null);
        return new StatusChange(withStatus(to, now), history);
    }

    /**
     * 承認・否決の申込を審査中に差し戻す（data-model.md 8.2、spec FR-027・FR-032）。この申込は変えず、変更後の申込と、
     * 差し戻しの理由のある履歴の1行を返す。version を増やすのは DB なので、ここでは変えない。
     *
     * @param correctionReason 差し戻しの理由。必須（入力チェックで先に確かめる）
     * @throws StatusTransitionException 承認・否決でない申込（NOT_DECIDED）
     */
    public StatusChange correct(Operator operator, String correctionReason, Instant now) {
        ApplicationStatus to = ApplicationStatus.UNDER_REVIEW;
        if (!status.isDecided()) {
            throw new StatusTransitionException(
                    StatusTransitionException.Reason.NOT_DECIDED, status, to);
        }
        if (correctionReason == null) {
            throw new IllegalArgumentException("差し戻しには理由が要ります");
        }
        var history =
                new StatusHistoryEntry(
                        now,
                        status,
                        to,
                        operator.staffName(),
                        operator.id(),
                        null,
                        correctionReason);
        return new StatusChange(withStatus(to, now), history);
    }

    /** 状態と更新日時だけを変えた申込。 */
    private CardApplication withStatus(ApplicationStatus to, Instant now) {
        return new CardApplication(
                applicationNumber,
                nameKanji,
                nameKana,
                birthDate,
                annualIncome,
                employerName,
                phoneNumber,
                desiredCreditLimit,
                otherMonthlyRepayment,
                yearsOfService,
                to,
                appliedAt,
                now,
                version);
    }

    /** 個人情報を出さず、申込番号と状態だけを出す（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "CardApplication[applicationNumber="
                + applicationNumber
                + ", status="
                + status
                + "]";
    }
}
