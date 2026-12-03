package com.example.cardpayment.cardapplication.web;

/**
 * 差し戻しのリクエスト（contracts 7）。2項目とも文字列で受ける。JSON の数値が来ても、文字列として受け付ける。
 *
 * <p>004 で担当者名の項目をなくした。送られても読まない（ログイン中の担当者で記録する。004 spec FR-019）。
 */
public record CorrectionRequest(String correctionReason, String version) {

    /** 差し戻しの理由を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "CorrectionRequest[理由は表示しない]";
    }
}
