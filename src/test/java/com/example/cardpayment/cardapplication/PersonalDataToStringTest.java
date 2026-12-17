package com.example.cardpayment.cardapplication;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.domain.Operator;
import com.example.cardpayment.cardapplication.domain.ScreeningGuide;
import com.example.cardpayment.cardapplication.domain.StatusHistoryEntry;
import com.example.cardpayment.cardapplication.web.CardApplicationDetailResponse;
import com.example.cardpayment.cardapplication.web.CardApplicationRequest;
import com.example.cardpayment.cardapplication.web.CardApplicationSummaryResponse;
import com.example.cardpayment.cardapplication.web.CorrectionRequest;
import com.example.cardpayment.cardapplication.web.ScreeningGuideResponse;
import com.example.cardpayment.cardapplication.web.StatusHistoryResponse;
import com.example.cardpayment.cardapplication.web.ValidCorrection;
import com.example.cardpayment.staff.domain.InitialStaffSettings;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import com.example.cardpayment.staff.domain.Staff;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 個人情報を持つ record の toString に、個人情報を出さない（research.md R11-1 の4）。 うっかりログや例外に渡しても漏れないようにするため。 */
class PersonalDataToStringTest {

    private static final String NAME_KANJI = "テスト 太郎";
    private static final String NAME_KANA = "テスト　タロウ";
    private static final String BIRTH_DATE = "1990-04-01";
    private static final String ANNUAL_INCOME = "450";
    private static final String EMPLOYER_NAME = "テスト株式会社";
    private static final String PHONE_NUMBER = "0000000000";
    private static final List<String> PERSONAL_DATA =
            List.of(NAME_KANJI, NAME_KANA, BIRTH_DATE, ANNUAL_INCOME, EMPLOYER_NAME, PHONE_NUMBER);

    private static final String STAFF_NAME = "テスト 担当A";
    private static final String REJECTION_REASON = "テスト用の否決理由";

    private static final Instant NOW = Instant.parse("2026-11-25T01:30:00Z");

    @Test
    void 登録の内容のtoStringに個人情報を出さない() {
        var application =
                new NewCardApplication(
                        NAME_KANJI,
                        NAME_KANA,
                        LocalDate.parse(BIRTH_DATE),
                        new BigDecimal(ANNUAL_INCOME),
                        EMPLOYER_NAME,
                        PHONE_NUMBER,
                        new BigDecimal("50"),
                        BigDecimal.ZERO,
                        3);

        assertThat(application.toString()).doesNotContain(PERSONAL_DATA);
    }

    @Test
    void 申込のtoStringに個人情報を出さず申込番号は出す() {
        var application =
                new CardApplication(
                        "A00000001",
                        NAME_KANJI,
                        NAME_KANA,
                        LocalDate.parse(BIRTH_DATE),
                        new BigDecimal(ANNUAL_INCOME),
                        EMPLOYER_NAME,
                        PHONE_NUMBER,
                        new BigDecimal("50"),
                        BigDecimal.ZERO,
                        3,
                        ApplicationStatus.APPLIED,
                        NOW,
                        NOW,
                        0);

        assertThat(application.toString()).doesNotContain(PERSONAL_DATA).contains("A00000001");
    }

    @Test
    void 登録のリクエストのtoStringに個人情報を出さない() {
        var request =
                new CardApplicationRequest(
                        NAME_KANJI,
                        NAME_KANA,
                        BIRTH_DATE,
                        ANNUAL_INCOME,
                        EMPLOYER_NAME,
                        PHONE_NUMBER,
                        "50",
                        "0",
                        "3");

        assertThat(request.toString()).doesNotContain(PERSONAL_DATA);
    }

    @Test
    void 履歴の行のtoStringに担当者名と否決の理由を出さない() {
        var entry =
                new StatusHistoryEntry(
                        NOW,
                        ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.REJECTED,
                        "テスト 担当A",
                        1L,
                        "テスト用の否決理由",
                        null);

        assertThat(entry.toString()).doesNotContain("テスト 担当A", "テスト用の否決理由");
    }

    @Test
    void 差し戻しの履歴の行のtoStringに担当者名と差し戻しの理由を出さない() {
        var entry =
                new StatusHistoryEntry(
                        NOW,
                        ApplicationStatus.APPROVED,
                        ApplicationStatus.UNDER_REVIEW,
                        "テスト 担当C",
                        3L,
                        null,
                        "テスト用の差し戻し理由");

        assertThat(entry.toString()).doesNotContain("テスト 担当C", "テスト用の差し戻し理由");
    }

    @Test
    void 差し戻しのリクエストのtoStringに差し戻しの理由を出さない() {
        // 004 で担当者名の項目をなくした
        var request = new CorrectionRequest("テスト用の差し戻し理由", "2");

        assertThat(request.toString()).doesNotContain("テスト用の差し戻し理由");
    }

    @Test
    void 確かめた差し戻しのtoStringに差し戻しの理由を出さない() {
        var correction = new ValidCorrection("テスト用の差し戻し理由", 2);

        assertThat(correction.toString()).doesNotContain("テスト用の差し戻し理由");
    }

    @Test
    void 操作した担当者のtoStringに担当者名を出さない() {
        var operator = new Operator(1L, STAFF_NAME);

        assertThat(operator.toString()).doesNotContain(STAFF_NAME);
    }

    // レスポンス。Spring MVC は DEBUG のとき本文の toString をログに書くので、設定（R11-1 の6）に加えて二重に守る

    @Test
    void 詳細のレスポンスのtoStringに個人情報と担当者名と否決の理由を出さず申込番号は出す() {
        var response =
                new CardApplicationDetailResponse(
                        "A00000001",
                        NAME_KANJI,
                        NAME_KANA,
                        LocalDate.parse(BIRTH_DATE),
                        new BigDecimal(ANNUAL_INCOME),
                        EMPLOYER_NAME,
                        PHONE_NUMBER,
                        new BigDecimal("50"),
                        BigDecimal.ZERO,
                        3,
                        ApplicationStatus.REJECTED,
                        NOW,
                        NOW,
                        2,
                        List.of(rejectedHistory()));

        assertThat(response.toString())
                .doesNotContain(PERSONAL_DATA)
                .doesNotContain(STAFF_NAME, REJECTION_REASON)
                .contains("A00000001");
    }

    @Test
    void 一覧の行のレスポンスのtoStringに氏名を出さず申込番号は出す() {
        var response =
                new CardApplicationSummaryResponse(
                        "A00000001", NAME_KANJI, ApplicationStatus.APPLIED, NOW);

        assertThat(response.toString()).doesNotContain(NAME_KANJI).contains("A00000001");
    }

    @Test
    void 履歴の行のレスポンスのtoStringに担当者名と否決の理由を出さない() {
        assertThat(rejectedHistory().toString()).doesNotContain(STAFF_NAME, REJECTION_REASON);
    }

    @Test
    void 差し戻しの履歴の行のレスポンスのtoStringに担当者名と差し戻しの理由を出さない() {
        var response =
                new StatusHistoryResponse(
                        NOW,
                        ApplicationStatus.REJECTED,
                        ApplicationStatus.UNDER_REVIEW,
                        "テスト 担当C",
                        null,
                        "テスト用の差し戻し理由");

        assertThat(response.toString()).doesNotContain("テスト 担当C", "テスト用の差し戻し理由");
    }

    // 004 の担当者（research.md R13）。パスワード・ハッシュ・ログインIDを出さない

    @Test
    void 最初の担当者の値のtoStringにログインIDと担当者名とパスワードを出さない() {
        var settings = InitialStaffSettings.of("test-staff-a", STAFF_NAME, "test-password-0001");

        assertThat(settings.toString())
                .doesNotContain("test-staff-a", STAFF_NAME, "test-password-0001");
    }

    @Test
    void 担当者のtoStringにハッシュとログインIDと担当者名を出さない() {
        var staff = new Staff(1L, "test-staff-a", STAFF_NAME, "{bcrypt}not-a-real-hash");

        assertThat(staff.toString())
                .doesNotContain("test-staff-a", STAFF_NAME, "{bcrypt}", "not-a-real-hash");
    }

    @Test
    void ログイン中の担当者のtoStringにハッシュとログインIDと担当者名を出さない() {
        var staff = new LoggedInStaff(1L, "test-staff-a", STAFF_NAME, "{bcrypt}not-a-real-hash");

        assertThat(staff.toString())
                .doesNotContain("test-staff-a", STAFF_NAME, "{bcrypt}", "not-a-real-hash");
    }

    // 006 の審査の目安。理由の文の「返済に回せる額」は、ほかの返済が0円なら年収×10,000 と同じになり、年収が分かる

    @Test
    void 目安の結果のtoStringに理由の文を出さず段階は出す() {
        // 年収450万円・利用枠50万円・ほかの返済0円・勤続3年 → 返済に回せる額 4,500,000円
        var guide =
                ScreeningGuide.evaluate(
                        new BigDecimal(ANNUAL_INCOME), new BigDecimal("50"), BigDecimal.ZERO, 3);

        assertThat(guide.toString())
                .doesNotContain("4,500,000", "500,000", guide.reason())
                .contains("GOOD");
    }

    @Test
    void 目安のレスポンスのtoStringに理由の文を出さず段階は出す() {
        var guide =
                ScreeningGuide.evaluate(
                        new BigDecimal(ANNUAL_INCOME), new BigDecimal("50"), BigDecimal.ZERO, 3);
        var response = new ScreeningGuideResponse(guide.level(), guide.reason());

        assertThat(response.toString())
                .doesNotContain("4,500,000", "500,000", guide.reason())
                .contains("GOOD");
    }

    private static StatusHistoryResponse rejectedHistory() {
        return new StatusHistoryResponse(
                NOW,
                ApplicationStatus.UNDER_REVIEW,
                ApplicationStatus.REJECTED,
                STAFF_NAME,
                REJECTION_REASON,
                null);
    }
}
