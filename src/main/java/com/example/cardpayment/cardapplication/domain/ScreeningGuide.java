package com.example.cardpayment.cardapplication.domain;

import java.math.BigDecimal;

/**
 * 審査の目安（006 spec FR-004、data-model.md 3）。段階と、その段階になった理由の文の組。保存しない。
 *
 * <p>研修用の簡単な参考で、本物の審査の計算（割賦販売法の支払可能見込額など）ではない（006 spec「この機能の目安は、本物の審査ではない」）。
 *
 * @param level 段階
 * @param reason 理由の文（research.md R3 の表）
 */
public record ScreeningGuide(ScreeningLevel level, String reason) {

    private static final BigDecimal MAN_YEN = BigDecimal.valueOf(10_000);
    private static final BigDecimal MONTHS_PER_YEAR = BigDecimal.valueOf(12);
    private static final BigDecimal GOOD_MULTIPLIER = BigDecimal.valueOf(5);
    private static final BigDecimal CAUTION_MULTIPLIER = BigDecimal.valueOf(3);

    /**
     * 4つの値だけから目安を出す（spec FR-008：氏名・生年月日・電話番号・勤務先名は受け取らない）。 金額は掛け算・引き算・大小の比べだけで扱い、割り算と丸めはしない（spec
     * FR-004 (d)・FR-007）。
     *
     * @param annualIncome 年収（万円、0以上の整数）
     * @param desiredCreditLimit 希望する利用枠（万円、1以上の整数）
     * @param otherMonthlyRepayment ほかの借入の毎月の返済額（円、0以上の整数）
     * @param yearsOfService 勤続年数（年、0以上。1年未満は0）
     */
    public static ScreeningGuide evaluate(
            BigDecimal annualIncome,
            BigDecimal desiredCreditLimit,
            BigDecimal otherMonthlyRepayment,
            int yearsOfService) {
        // (a) 比べる前に、金額をすべて円にそろえる
        BigDecimal annualIncomeYen = annualIncome.multiply(MAN_YEN);
        BigDecimal annualRepaymentYen = otherMonthlyRepayment.multiply(MONTHS_PER_YEAR);
        BigDecimal available = annualIncomeYen.subtract(annualRepaymentYen);
        BigDecimal limitYen = desiredCreditLimit.multiply(MAN_YEN);

        // (b) 段階を決める（上から順に、最初に当てはまったもの）
        if (available.signum() <= 0) {
            return new ScreeningGuide(
                    ScreeningLevel.DIFFICULT, "返済に回せる額（" + yen(available) + "）は、0円以下です。");
        }
        String head = "希望する利用枠（" + yen(limitYen) + "）は、返済に回せる額（" + yen(available) + "）の";
        if (limitYen.multiply(GOOD_MULTIPLIER).compareTo(available) <= 0) {
            // (c) 勤続年数が0年のときだけ、「よさそう」を「要注意」に1段階下げる（spec FR-008a）
            if (yearsOfService == 0) {
                return new ScreeningGuide(
                        ScreeningLevel.CAUTION, head + "5分の1以下ですが、勤続年数（0年）が1年未満のため、1段階下げました。");
            }
            return new ScreeningGuide(ScreeningLevel.GOOD, head + "5分の1以下です。");
        }
        if (limitYen.multiply(CAUTION_MULTIPLIER).compareTo(available) <= 0) {
            return new ScreeningGuide(ScreeningLevel.CAUTION, head + "5分の1を超え、3分の1以下です。");
        }
        return new ScreeningGuide(ScreeningLevel.DIFFICULT, head + "3分の1を超えます。");
    }

    /**
     * 円の金額を3桁ごとに区切り「円」を付ける。マイナスは「−」（U+2212）を前に付ける。 整数のまま区切り、丸めない（整数でない値が来たら toBigIntegerExact
     * が例外を投げる。この計算では掛け算・引き算だけなので来ない）。
     */
    private static String yen(BigDecimal amount) {
        String digits = amount.toBigIntegerExact().abs().toString();
        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                grouped.append(',');
            }
            grouped.append(digits.charAt(i));
        }
        return (amount.signum() < 0 ? "−" : "") + grouped + "円";
    }

    /**
     * 段階だけを出す。理由の文は出さない（003 research.md R11-1 の4）。理由の文の「返済に回せる額」は、ほかの返済が0円なら年収×10,000
     * と同じになり、年収が分かるため。
     */
    @Override
    public String toString() {
        return "ScreeningGuide[level=" + level + "]";
    }
}
