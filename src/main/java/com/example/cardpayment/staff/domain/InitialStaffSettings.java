package com.example.cardpayment.staff.domain;

import com.example.cardpayment.common.web.InputRules;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 最初の担当者の値（004 data-model.md 3、spec FR-014・FR-015）。Spring に依存しない。
 *
 * <p>ログインIDと担当者名は前後の空白（全角も）を取り除き、パスワードは取り除かない。 誤りは3項目まとめて1つの例外にし、どれを直せばよいかが一度で分かるようにする。
 *
 * @param loginId 前後の空白を取り除いたログインID
 * @param staffName 前後の空白を取り除いた担当者名
 * @param password パスワード（そのまま）。toString に出さない
 */
public record InitialStaffSettings(String loginId, String staffName, String password) {

    private static final Pattern LOGIN_ID = Pattern.compile("[A-Za-z0-9._-]{1,50}");

    /** 半角の英数字と記号（! 〜 ~）だけ。空白を含まない（research.md R4 案A）。 */
    private static final Pattern PASSWORD_CHARS = Pattern.compile("[!-~]+");

    private static final int MAX_NAME_LENGTH = 50;
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_LENGTH = 64;

    /** 3項目を確かめて作る。誤りがあれば {@link InitialStaffSettingsException} を投げる。 */
    public static InitialStaffSettings of(String loginId, String staffName, String password) {
        String strippedLoginId = InputRules.strip(loginId);
        String strippedName = InputRules.strip(staffName);
        String rawPassword = password == null ? "" : password;
        List<String> errors = new ArrayList<>();

        if (strippedLoginId.isEmpty()) {
            errors.add("APP_INITIAL_STAFF_LOGIN_ID がありません");
        } else if (!LOGIN_ID.matcher(strippedLoginId).matches()) {
            errors.add("APP_INITIAL_STAFF_LOGIN_ID は半角英数字と . _ - だけで、50文字以内にしてください");
        }

        if (strippedName.isEmpty()) {
            errors.add("APP_INITIAL_STAFF_NAME がありません");
        } else if (strippedName.codePointCount(0, strippedName.length()) > MAX_NAME_LENGTH) {
            errors.add("APP_INITIAL_STAFF_NAME は50文字以内にしてください");
        }

        if (rawPassword.isEmpty()) {
            errors.add("APP_INITIAL_STAFF_PASSWORD がありません");
        } else if (!PASSWORD_CHARS.matcher(rawPassword).matches()) {
            errors.add("APP_INITIAL_STAFF_PASSWORD は半角の英数字と記号だけ（空白なし）にしてください");
        } else if (rawPassword.length() < MIN_PASSWORD_LENGTH
                || rawPassword.length() > MAX_PASSWORD_LENGTH) {
            // ここでは半角だけなので、文字数とコードポイントの数は同じ
            errors.add("APP_INITIAL_STAFF_PASSWORD は12文字以上64文字以下にしてください");
        }

        if (!errors.isEmpty()) {
            throw new InitialStaffSettingsException(errors);
        }
        return new InitialStaffSettings(strippedLoginId, strippedName, rawPassword);
    }

    /** ログインID・担当者名・パスワードを出さない（research.md R13）。 */
    @Override
    public String toString() {
        return "InitialStaffSettings[loginId=***, staffName=***, password=***]";
    }
}
