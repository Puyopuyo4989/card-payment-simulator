package com.example.cardpayment.cardapplication.web;

/** 差し戻しのリクエスト（contracts 7）。3項目とも文字列で受ける。JSON の数値が来ても、文字列として受け付ける。 */
public record CorrectionRequest(String staffName, String correctionReason, String version) {

    /** 担当者名と差し戻しの理由を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "CorrectionRequest[担当者名と理由は表示しない]";
    }
}
