package com.example.cardpayment.staff.domain;

import java.util.List;

/**
 * 最初の担当者の値の誤り（004 data-model.md 3）。誤りを、ログインID → 担当者名 → パスワードの順に、1行ずつまとめて持つ。
 * メッセージには項目の名前だけを入れ、入力した値は入れない（spec FR-015、research.md R13）。
 */
public class InitialStaffSettingsException extends RuntimeException {

    public InitialStaffSettingsException(List<String> errors) {
        super(String.join("\n", errors));
    }
}
