package com.example.cardpayment.cardapplication.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.cardpayment.common.web.InputValidationException;
import com.example.cardpayment.common.web.InputValidationException.FieldError;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 差し戻しの入力チェック（data-model.md 8.3、contracts 7 のメッセージの一覧。spec FR-027）。DB も Spring も使わない。 値はすべて架空のもの。
 */
class CorrectionInputValidatorTest {

    static final String STAFF_NAME_REQUIRED = "担当者名を入力してください";
    static final String STAFF_NAME_TOO_LONG = "担当者名は50文字以内で入力してください";
    static final String REASON_REQUIRED = "差し戻しの理由を入力してください";
    static final String REASON_TOO_LONG = "差し戻しの理由は500文字以内で入力してください";
    static final String VERSION_INVALID = "画面を開き直してから、もう一度操作してください";

    private static final String STAFF = "テスト 担当C";
    private static final String REASON = "テスト用の差し戻し理由";

    private final CorrectionInputValidator validator = new CorrectionInputValidator();

    @Test
    void 正しい入力を前後の空白を取り除いて読む() {
        ValidCorrection result =
                validator.validate(new CorrectionRequest("　 テスト 担当C ", " テスト用の差し戻し理由　", " 2 "));

        assertThat(result.staffName()).isEqualTo(STAFF);
        assertThat(result.correctionReason()).isEqualTo(REASON);
        assertThat(result.version()).isEqualTo(2);
    }

    // staffName

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "　 "})
    void 担当者名の未入力(String staffName) {
        assertThat(errorsOf(staffName, REASON, "0"))
                .containsExactly(new FieldError("staffName", STAFF_NAME_REQUIRED));
    }

    @Test
    void 担当者名は4バイトの文字を含めて50文字まで() {
        String fifty = "𠮷".repeat(10) + "あ".repeat(40);

        assertThat(validator.validate(request(fifty, REASON, "0")).staffName()).isEqualTo(fifty);
        assertThat(errorsOf("あ".repeat(51), REASON, "0"))
                .containsExactly(new FieldError("staffName", STAFF_NAME_TOO_LONG));
    }

    // correctionReason

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "　 ", "　　"})
    void 差し戻しの理由の未入力(String reason) {
        assertThat(errorsOf(STAFF, reason, "0"))
                .containsExactly(new FieldError("correctionReason", REASON_REQUIRED));
    }

    @Test
    void 差し戻しの理由は4バイトの文字を含めて500文字まで() {
        String fiveHundred = "𠮷".repeat(10) + "あ".repeat(490);

        assertThat(validator.validate(request(STAFF, fiveHundred, "0")).correctionReason())
                .isEqualTo(fiveHundred);
        assertThat(errorsOf(STAFF, "あ".repeat(501), "0"))
                .containsExactly(new FieldError("correctionReason", REASON_TOO_LONG));
    }

    // version（StatusChangeInputValidatorTest と同じ値）

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "-1",
                "1.0",
                "abc",
                "１",
                "2147483648",
                "99999999999",
                "123456789012345678901"
            })
    void 版の誤り(String version) {
        assertThat(errorsOf(STAFF, REASON, version))
                .containsExactly(new FieldError("version", VERSION_INVALID));
    }

    @Test
    void 版は0から通り先頭の0は読み飛ばす() {
        assertThat(validator.validate(request(STAFF, REASON, "0")).version()).isZero();
        assertThat(validator.validate(request(STAFF, REASON, "01")).version()).isEqualTo(1);
        assertThat(validator.validate(request(STAFF, REASON, "2147483647")).version())
                .isEqualTo(Integer.MAX_VALUE);
    }

    // 並び（誤りはすべて一度に返す。research.md R17）

    @Test
    void 三項目とも誤りなら項目の順に一度に返す() {
        assertThat(errorsOf("", "", "x"))
                .containsExactly(
                        new FieldError("staffName", STAFF_NAME_REQUIRED),
                        new FieldError("correctionReason", REASON_REQUIRED),
                        new FieldError("version", VERSION_INVALID));
    }

    // 個人情報を出さない（research.md R11-1）

    @Test
    void メッセージに入力の値を入れない() {
        String longStaff = "テスト担当" + "あ".repeat(50);
        String longReason = "テスト理由" + "あ".repeat(500);

        InputValidationException exception =
                catchThrowableOfType(
                        InputValidationException.class,
                        () -> validator.validate(request(longStaff, longReason, "x")));

        assertThat(exception.getMessage()).doesNotContain("テスト担当", "テスト理由");
        assertThat(exception.errors())
                .extracting(FieldError::message)
                .allSatisfy(message -> assertThat(message).doesNotContain("テスト担当", "テスト理由"));
    }

    private static CorrectionRequest request(String staffName, String reason, String version) {
        return new CorrectionRequest(staffName, reason, version);
    }

    private List<FieldError> errorsOf(String staffName, String reason, String version) {
        return catchThrowableOfType(
                        InputValidationException.class,
                        () -> validator.validate(request(staffName, reason, version)))
                .errors();
    }
}
