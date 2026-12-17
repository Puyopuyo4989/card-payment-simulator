package com.example.cardpayment.cardapplication.web;

/**
 * 申込の登録のリクエスト（contracts 1）。9項目とも、画面に入力されたままの文字列で受ける。 JSON の数値が来ても、文字列として受け付ける。
 * 希望する利用枠・ほかの借入の毎月の返済額・勤続年数は 006 で足した（006 contracts 1）。
 */
public record CardApplicationRequest(
        String nameKanji,
        String nameKana,
        String birthDate,
        String annualIncome,
        String employerName,
        String phoneNumber,
        String desiredCreditLimit,
        String otherMonthlyRepayment,
        String yearsOfService) {

    /** 個人情報を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "CardApplicationRequest[個人情報は表示しない]";
    }
}
