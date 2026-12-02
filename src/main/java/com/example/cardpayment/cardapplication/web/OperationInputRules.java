package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.common.web.InputRules.isInteger;
import static com.example.cardpayment.common.web.InputRules.isTooLong;

import com.example.cardpayment.common.web.InputValidationException.FieldError;
import java.util.List;
import java.util.Optional;

/**
 * 状態の変更と差し戻しで共通の入力チェック（担当者名・version・文字数の数え方。data-model.md 4・8.3）。 メッセージに入力の値を入れない（research.md
 * R11-1）。
 */
final class OperationInputRules {

    static final int STAFF_NAME_MAX_LENGTH = 50;
    static final int REASON_MAX_LENGTH = 500;
    static final String VERSION_INVALID = "画面を開き直してから、もう一度操作してください";

    private static final int INT_MAX_DIGITS = String.valueOf(Integer.MAX_VALUE).length();

    private OperationInputRules() {}

    /** 担当者名（前後の空白を取り除いた値）を確かめ、誤りを errors に足す。 */
    static void checkStaffName(String value, List<FieldError> errors) {
        if (value.isEmpty()) {
            errors.add(new FieldError("staffName", "担当者名を入力してください"));
        } else if (length(value) > STAFF_NAME_MAX_LENGTH) {
            errors.add(new FieldError("staffName", "担当者名は50文字以内で入力してください"));
        }
    }

    /** version を読み、読めないときは誤りを errors に足して空を返す。 */
    static Optional<Integer> checkVersion(String value, List<FieldError> errors) {
        Optional<Integer> version = parseVersion(value);
        if (version.isEmpty()) {
            errors.add(new FieldError("version", VERSION_INVALID));
        }
        return version;
    }

    /** 半角数字だけで、int に収まるときだけ読む。長すぎる文字列は数に変える前に除く（data-model.md 4）。 */
    private static Optional<Integer> parseVersion(String value) {
        if (!isInteger(value) || isTooLong(value)) {
            return Optional.empty();
        }
        String digits = value.replaceFirst("^0+(?=.)", "");
        if (digits.length() > INT_MAX_DIGITS) {
            return Optional.empty();
        }
        long parsed = Long.parseLong(digits);
        return parsed > Integer.MAX_VALUE ? Optional.empty() : Optional.of((int) parsed);
    }

    /** 文字数をコードポイントで数える（research.md R9）。 */
    static int length(String value) {
        return value.codePointCount(0, value.length());
    }
}
