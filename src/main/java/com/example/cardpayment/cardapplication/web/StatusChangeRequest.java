package com.example.cardpayment.cardapplication.web;

/**
 * 状態の変更のリクエスト（contracts 4）。3項目とも文字列で受ける。JSON の数値が来ても、文字列として受け付ける。
 *
 * <p>004 で担当者名の項目をなくした。送られても読まない（ログイン中の担当者で記録する。004 spec FR-019）。
 */
public record StatusChangeRequest(String toStatus, String rejectionReason, String version) {

    /** 否決の理由を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "StatusChangeRequest[理由は表示しない]";
    }
}
