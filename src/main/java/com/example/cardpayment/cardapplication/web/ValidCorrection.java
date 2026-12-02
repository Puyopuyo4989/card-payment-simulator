package com.example.cardpayment.cardapplication.web;

/** 入力チェックを通った差し戻し（data-model.md 8.3）。 */
public record ValidCorrection(String staffName, String correctionReason, int version) {

    /** 担当者名と差し戻しの理由を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "ValidCorrection[version=" + version + "]";
    }
}
