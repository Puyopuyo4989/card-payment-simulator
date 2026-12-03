package com.example.cardpayment.cardapplication.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.common.web.InputValidationException;
import com.example.cardpayment.common.web.InputValidationException.FieldError;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 状態の変更の入力チェック（data-model.md 4、contracts 4 のメッセージの一覧）。値はすべて架空のもの。
 *
 * <p>004 で担当者名の項目をなくした（担当者名はログイン中の担当者から記録する。004 spec FR-018・FR-019、
 * contracts/card-application-api-changes.md 2）。担当者名の未入力・50文字・コードポイントのテストは消した。 消したテストは、004 spec「003
 * の要件の変更」の表の US3-5・US3-12・FR-016 の行に当たる。
 */
class StatusChangeInputValidatorTest {

    static final String TO_STATUS_REQUIRED = "変更後の状態を指定してください";
    static final String TO_STATUS_INVALID =
            "変更後の状態は APPLIED・UNDER_REVIEW・APPROVED・REJECTED のどれかを指定してください";
    static final String REASON_REQUIRED = "否決の理由を入力してください";
    static final String REASON_TOO_LONG = "否決の理由は500文字以内で入力してください";
    static final String VERSION_INVALID = "画面を開き直してから、もう一度操作してください";

    private static final String REASON = "テスト用の否決理由";

    private final StatusChangeInputValidator validator = new StatusChangeInputValidator();

    @Test
    void 正しい入力を読む() {
        ValidStatusChange result =
                validator.validate(new StatusChangeRequest("UNDER_REVIEW", null, " 3 "));

        assertThat(result.toStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(result.rejectionReason()).isNull();
        assertThat(result.version()).isEqualTo(3);
    }

    @Test
    void 否決のときは前後の空白を取り除いた理由を返す() {
        ValidStatusChange result =
                validator.validate(new StatusChangeRequest("REJECTED", " テスト用の否決理由　", "1"));

        assertThat(result.toStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(REASON);
    }

    // toStatus

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "　 "})
    void 変更後の状態の未入力(String toStatus) {
        assertThat(errorsOf(toStatus, null, "0"))
                .containsExactly(new FieldError("toStatus", TO_STATUS_REQUIRED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"approved", "X"})
    void 変更後の状態の値の誤り(String toStatus) {
        assertThat(errorsOf(toStatus, null, "0"))
                .containsExactly(new FieldError("toStatus", TO_STATUS_INVALID));
    }

    // rejectionReason

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "　 "})
    void 否決のときの理由の未入力(String reason) {
        assertThat(errorsOf("REJECTED", reason, "0"))
                .containsExactly(new FieldError("rejectionReason", REASON_REQUIRED));
    }

    @Test
    void 否決の理由は500文字まで() {
        assertThat(validator.validate(request("REJECTED", "あ".repeat(500), "0")).rejectionReason())
                .hasSize(500);
        assertThat(errorsOf("REJECTED", "あ".repeat(501), "0"))
                .containsExactly(new FieldError("rejectionReason", REASON_TOO_LONG));
    }

    @ParameterizedTest
    @ValueSource(strings = {"APPLIED", "UNDER_REVIEW", "APPROVED"})
    void 否決でないときは理由を確かめず保存もしない(String toStatus) {
        ValidStatusChange result = validator.validate(request(toStatus, "あ".repeat(501), "0"));

        assertThat(result.rejectionReason()).isNull();
    }

    // version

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
        assertThat(errorsOf("UNDER_REVIEW", null, version))
                .containsExactly(new FieldError("version", VERSION_INVALID));
    }

    @Test
    void 版は0から通り先頭の0は読み飛ばす() {
        assertThat(validator.validate(request("UNDER_REVIEW", null, "0")).version()).isZero();
        assertThat(validator.validate(request("UNDER_REVIEW", null, "01")).version()).isEqualTo(1);
        assertThat(validator.validate(request("UNDER_REVIEW", null, "2147483647")).version())
                .isEqualTo(Integer.MAX_VALUE);
    }

    // 並びと、理由を確かめない場合

    /** toStatus が誤りのときは理由を確かめないので、3項目が同時に誤りになることはない。 否決を指定し、ほかの2項目を誤りにしたときの並びを確かめる。 */
    @Test
    void 否決でほかの2項目が誤りなら項目の順に返す() {
        assertThat(errorsOf("REJECTED", "", "x"))
                .extracting(FieldError::field)
                .containsExactly("rejectionReason", "version");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"rejected"})
    void 変更後の状態が誤りなら理由は確かめない(String toStatus) {
        assertThat(errorsOf(toStatus, "", "x"))
                .extracting(FieldError::field)
                .containsExactly("toStatus", "version");
    }

    // 個人情報を出さない（research.md R11-1）

    @Test
    void メッセージに入力の値を入れない() {
        String longReason = "テスト理由" + "あ".repeat(500);

        InputValidationException exception =
                catchThrowableOfType(
                        InputValidationException.class,
                        () -> validator.validate(request("REJECTED", longReason, "x")));

        assertThat(exception.getMessage()).doesNotContain("テスト理由");
        assertThat(exception.errors())
                .extracting(FieldError::message)
                .allSatisfy(message -> assertThat(message).doesNotContain("テスト理由"));
    }

    @Test
    void 確かめた結果のtoStringに理由を出さない() {
        ValidStatusChange result = validator.validate(request("REJECTED", REASON, "0"));

        assertThat(result.toString()).doesNotContain(REASON).contains("REJECTED");
    }

    @Test
    void リクエストのtoStringに理由を出さない() {
        assertThat(request("REJECTED", REASON, "0").toString()).doesNotContain(REASON);
    }

    private static StatusChangeRequest request(String toStatus, String reason, String version) {
        return new StatusChangeRequest(toStatus, reason, version);
    }

    private List<FieldError> errorsOf(String toStatus, String reason, String version) {
        return catchThrowableOfType(
                        InputValidationException.class,
                        () -> validator.validate(request(toStatus, reason, version)))
                .errors();
    }
}
