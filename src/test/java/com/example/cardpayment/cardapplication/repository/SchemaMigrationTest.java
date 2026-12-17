package com.example.cardpayment.cardapplication.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Flyway の V2 で作る表と制約（data-model.md 1）。SQL を直接実行して確かめる。値はすべて架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class SchemaMigrationTest {

    private static final OffsetDateTime NOW =
            OffsetDateTime.of(2026, 11, 25, 1, 30, 0, 0, ZoneOffset.UTC);

    @Autowired private JdbcClient jdbcClient;

    @BeforeEach
    void clearTables() {
        CardApplicationTables.clear(jdbcClient);
    }

    @Test
    void FlywayがV2を当てている() {
        Boolean success =
                jdbcClient
                        .sql("SELECT success FROM flyway_schema_history WHERE version = '2'")
                        .query(Boolean.class)
                        .single();

        assertThat(success).isTrue();
    }

    @Test
    void 申込番号はAと8桁の連番になる() {
        assertThat(insertApplication("テスト 太郎", 450, "0000000000")).isEqualTo("A00000001");
        assertThat(insertApplication("見本 花子", 450, "0000000000")).isEqualTo("A00000002");
    }

    @Test
    void 片付けたあとは申込番号が1から始まる() {
        // 前のテストの順番によらず、各テストの前の片付けで連番が1に戻っていることを確かめる
        assertThat(insertApplication("テスト 太郎", 450, "0000000000")).isEqualTo("A00000001");
    }

    @Test
    void 氏名は4バイトの文字を含めて50文字まで入る() {
        String fiftyChars = "𠮷".repeat(10) + "テ".repeat(40);

        assertThat(insertApplication(fiftyChars, 450, "0000000000")).isEqualTo("A00000001");
    }

    @Test
    void 氏名が51文字のときは入らない() {
        assertThatThrownBy(() -> insertApplication("テ".repeat(51), 450, "0000000000"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {10000, -1})
    void 年収が0から9999の外のときは入らない(int annualIncome) {
        assertThatThrownBy(() -> insertApplication("テスト 太郎", annualIncome, "0000000000"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"03-0000-0000", "1000000000"})
    void 電話番号の形が違うときは入らない(String phoneNumber) {
        assertThatThrownBy(() -> insertApplication("テスト 太郎", 450, phoneNumber))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 状態が4つの値のどれでもないときは入らない() {
        assertThatThrownBy(() ->
                        jdbcClient
                                .sql(
                                        """
                                        INSERT INTO card_application
                                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                                           phone_number, status, applied_at, updated_at)
                                        VALUES ('テスト 太郎', 'テスト　タロウ', DATE '1990-04-01', 450,
                                                'テスト株式会社', '0000000000', 'UNKNOWN', :now, :now)
                                        """)
                                .param("now", NOW)
                                .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 否決の履歴は理由がないと入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() -> insertHistory(number, "UNDER_REVIEW", "REJECTED", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 否決でない履歴は理由があると入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() -> insertHistory(number, "APPLIED", "UNDER_REVIEW", "テスト用の否決理由"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 否決の履歴は理由があれば入る() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        insertHistory(number, "UNDER_REVIEW", "REJECTED", "テスト用の否決理由");

        Integer count =
                jdbcClient
                        .sql("SELECT count(*) FROM card_application_status_history")
                        .query(Integer.class)
                        .single();
        assertThat(count).isEqualTo(1);
    }

    @Test
    void ない申込の履歴は入らない() {
        assertThatThrownBy(() -> insertHistory("A99999999", "APPLIED", "UNDER_REVIEW", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void versionを指定せずに入れると0になる() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        Integer version =
                jdbcClient
                        .sql(
                                "SELECT version FROM card_application WHERE application_number = :number")
                        .param("number", number)
                        .query(Integer.class)
                        .single();
        assertThat(version).isZero();
    }

    // 以下は 2026-12-01 の差し戻し（V3。data-model.md 8.1、tasks T104）

    @Test
    void FlywayがV3を当てている() {
        Boolean success =
                jdbcClient
                        .sql("SELECT success FROM flyway_schema_history WHERE version = '3'")
                        .query(Boolean.class)
                        .single();

        assertThat(success).isTrue();
    }

    @Test
    void 差し戻しの理由の制約には名前が付いている() {
        // 自動で付く名前に頼らず、後で V4 から名前で外したり変えたりできるようにする（ADR 0011。2026-12-02 の PR 前の確認での指摘）
        String definition =
                jdbcClient
                        .sql(
                                """
                                SELECT pg_get_constraintdef(oid) FROM pg_constraint
                                WHERE conrelid = 'card_application_status_history'::regclass
                                  AND conname = 'status_history_correction_reason_check'
                                """)
                        .query(String.class)
                        .single();

        assertThat(definition).startsWith("CHECK").contains("correction_reason IS NOT NULL");
    }

    @ParameterizedTest
    @ValueSource(strings = {"APPROVED", "REJECTED"})
    void 差し戻しの履歴は理由がないと入らない(String from) {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(
                        () -> insertHistoryWithCorrection(number, from, "UNDER_REVIEW", null, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 申込から審査中の履歴は差し戻しの理由があると入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() ->
                        insertHistoryWithCorrection(
                                number, "APPLIED", "UNDER_REVIEW", null, "テスト用の差し戻し理由"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 審査中から承認の履歴は差し戻しの理由があると入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() ->
                        insertHistoryWithCorrection(
                                number, "UNDER_REVIEW", "APPROVED", null, "テスト用の差し戻し理由"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 否決の履歴は差し戻しの理由があると入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() ->
                        insertHistoryWithCorrection(
                                number, "UNDER_REVIEW", "REJECTED", "テスト用の否決理由", "テスト用の差し戻し理由"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 差し戻しの履歴は否決の理由があると入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() ->
                        insertHistoryWithCorrection(
                                number, "REJECTED", "UNDER_REVIEW", "テスト用の否決理由", "テスト用の差し戻し理由"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 差し戻しの理由は4バイトの文字を含めて500文字まで入る() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");
        String fiveHundredChars = "𠮷".repeat(10) + "テ".repeat(490);

        insertHistoryWithCorrection(number, "APPROVED", "UNDER_REVIEW", null, fiveHundredChars);

        String saved =
                jdbcClient
                        .sql("SELECT correction_reason FROM card_application_status_history")
                        .query(String.class)
                        .single();
        assertThat(saved).isEqualTo(fiveHundredChars);
    }

    @Test
    void 差し戻しの理由が501文字のときは入らない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        assertThatThrownBy(() ->
                        insertHistoryWithCorrection(
                                number, "APPROVED", "UNDER_REVIEW", null, "テ".repeat(501)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 差し戻しでない履歴は差し戻しの理由を指定しなくても今までどおり入る() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        insertHistory(number, "APPLIED", "UNDER_REVIEW", null);
        insertHistory(number, "UNDER_REVIEW", "REJECTED", "テスト用の否決理由");

        Integer count =
                jdbcClient
                        .sql("SELECT count(*) FROM card_application_status_history")
                        .query(Integer.class)
                        .single();
        assertThat(count).isEqualTo(2);
    }

    // 以下は 004 の担当者（V4。004 data-model.md 1、tasks T006）。
    // ここで足す担当者は、各テストの中で消す。TestStaff の担当者（test-staff-a）には触らない

    @Test
    void FlywayがV4を当てている() {
        Boolean success =
                jdbcClient
                        .sql("SELECT success FROM flyway_schema_history WHERE version = '4'")
                        .query(Boolean.class)
                        .single();

        assertThat(success).isTrue();
    }

    @Test
    void 担当者の表の列は決めた型と制約になっている() {
        var columns =
                jdbcClient
                        .sql(
                                """
                                SELECT column_name, data_type, character_maximum_length, is_nullable, is_identity
                                FROM information_schema.columns
                                WHERE table_name = 'staff' ORDER BY ordinal_position
                                """)
                        .query((rs, i) ->
                                rs.getString(1)
                                        + ":"
                                        + rs.getString(2)
                                        + ":"
                                        + rs.getString(3)
                                        + ":"
                                        + rs.getString(4)
                                        + ":"
                                        + rs.getString(5))
                        .list();

        assertThat(columns)
                .containsExactly(
                        "id:bigint:null:NO:YES",
                        "login_id:character varying:50:NO:NO",
                        "staff_name:character varying:50:NO:NO",
                        "password_hash:character varying:100:NO:NO",
                        "created_at:timestamp with time zone:null:NO:NO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"schema-test", "A.b_c-1"})
    void ログインIDは半角英数字とドットと下線とハイフンなら入る(String loginId) {
        try {
            insertStaff(loginId, "テスト 担当B");
        } finally {
            deleteStaff(loginId);
        }
    }

    @Test
    void ログインIDは50文字まで入る() {
        String loginId = "s".repeat(50);
        try {
            insertStaff(loginId, "テスト 担当B");
        } finally {
            deleteStaff(loginId);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"テスト", "a b", ""})
    void ログインIDの形が違うときは入らない(String loginId) {
        try {
            assertThatThrownBy(() -> insertStaff(loginId, "テスト 担当B"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            deleteStaff(loginId);
        }
    }

    @Test
    void ログインIDが51文字のときは入らない() {
        String loginId = "s".repeat(51);
        try {
            assertThatThrownBy(() -> insertStaff(loginId, "テスト 担当B"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            deleteStaff(loginId);
        }
    }

    @Test
    void 同じログインIDは2人入らない() {
        try {
            insertStaff("schema-test", "テスト 担当B");
            assertThatThrownBy(() -> insertStaff("schema-test", "テスト 担当C"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            deleteStaff("schema-test");
        }
    }

    @Test
    void 担当者名が空のときは入らない() {
        try {
            assertThatThrownBy(() -> insertStaff("schema-test", ""))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            deleteStaff("schema-test");
        }
    }

    @Test
    void 担当者名は50文字まで入る() {
        try {
            insertStaff("schema-test", "𠮷".repeat(10) + "テ".repeat(40));
        } finally {
            deleteStaff("schema-test");
        }
    }

    @Test
    void 変更履歴の担当者のIDはNULLでも入る() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");

        insertHistory(number, "APPLIED", "UNDER_REVIEW", null);

        Long staffId =
                jdbcClient
                        .sql("SELECT staff_id FROM card_application_status_history")
                        .query(Long.class)
                        .optional()
                        .orElse(null);
        assertThat(staffId).isNull();
    }

    @Test
    void 変更履歴の担当者のIDは担当者を参照する() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");
        try {
            long staffId = insertStaff("schema-test", "テスト 担当B");
            insertHistoryWithStaff(number, staffId);

            assertThatThrownBy(() -> insertHistoryWithStaff(number, -1L))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            CardApplicationTables.clear(jdbcClient);
            deleteStaff("schema-test");
        }
    }

    @Test
    void 変更履歴から参照されている担当者は消せない() {
        String number = insertApplication("テスト 太郎", 450, "0000000000");
        try {
            long staffId = insertStaff("schema-test", "テスト 担当B");
            insertHistoryWithStaff(number, staffId);

            assertThatThrownBy(() -> deleteStaff("schema-test"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            // 参照する履歴を先に消してから、担当者を消す
            CardApplicationTables.clear(jdbcClient);
            deleteStaff("schema-test");
        }
    }

    private long insertStaff(String loginId, String staffName) {
        return jdbcClient
                .sql(
                        """
                        INSERT INTO staff (login_id, staff_name, password_hash, created_at)
                        VALUES (:loginId, :staffName, '{bcrypt}not-a-real-hash', :now)
                        RETURNING id
                        """)
                .param("loginId", loginId)
                .param("staffName", staffName)
                .param("now", NOW)
                .query(Long.class)
                .single();
    }

    private void deleteStaff(String loginId) {
        jdbcClient
                .sql("DELETE FROM staff WHERE login_id = :loginId")
                .param("loginId", loginId)
                .update();
    }

    private void insertHistoryWithStaff(String number, long staffId) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name, staff_id)
                        VALUES (:number, :now, 'APPLIED', 'UNDER_REVIEW', 'テスト 担当B', :staffId)
                        """)
                .param("number", number)
                .param("now", NOW)
                .param("staffId", staffId)
                .update();
    }

    // 以下は 006 の審査の目安に使う3項目（V5。006 data-model.md 1、tasks T004）

    @Test
    void FlywayがV5を当てている() {
        Boolean success =
                jdbcClient
                        .sql("SELECT success FROM flyway_schema_history WHERE version = '5'")
                        .query(Boolean.class)
                        .single();

        assertThat(success).isTrue();
    }

    @Test
    void 目安の3列は決めた型になっている() {
        var columns =
                jdbcClient
                        .sql(
                                """
                                SELECT column_name, data_type, numeric_precision, numeric_scale, is_nullable
                                FROM information_schema.columns
                                WHERE table_name = 'card_application'
                                  AND column_name IN ('desired_credit_limit', 'other_monthly_repayment', 'years_of_service')
                                ORDER BY column_name
                                """)
                        .query((rs, i) ->
                                rs.getString(1)
                                        + ":"
                                        + rs.getString(2)
                                        + ":"
                                        + rs.getString(3)
                                        + ":"
                                        + rs.getString(4)
                                        + ":"
                                        + rs.getString(5))
                        .list();

        assertThat(columns)
                .containsExactly(
                        "desired_credit_limit:numeric:3:0:YES",
                        "other_monthly_repayment:numeric:7:0:YES",
                        "years_of_service:smallint:16:0:YES");
    }

    @ParameterizedTest
    @CsvSource({"1, 0, 0", "999, 9999999, 80", "50, 20000, 3"})
    void 目安の3列は範囲の中なら入る(int limit, int repayment, int years) {
        assertThat(insertWithGuideFields(limit, repayment, years)).isEqualTo("A00000001");
    }

    @ParameterizedTest
    @CsvSource({
        "0,    0,        0",
        "1000, 0,        0",
        "1,    -1,       0",
        "1,    10000000, 0",
        "1,    0,        -1",
        "1,    0,        81",
    })
    void 目安の3列は範囲の外なら入らない(int limit, int repayment, int years) {
        assertThatThrownBy(() -> insertWithGuideFields(limit, repayment, years))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 目安の3列がすべてNULLなら入る() {
        // この機能より前の申込（006 spec エッジケース）
        assertThat(insertWithGuideFields(null, null, null)).isEqualTo("A00000001");
    }

    @ParameterizedTest
    @CsvSource(
            nullValues = "NULL",
            value = {
                "NULL, 0,    3",
                "50,   NULL, 3",
                "50,   0,    NULL",
                "NULL, NULL, 3",
                "NULL, 0,    NULL",
                "50,   NULL, NULL",
            })
    void 目安の3列は一部だけNULLなら入らない(Integer limit, Integer repayment, Integer years) {
        assertThatThrownBy(() -> insertWithGuideFields(limit, repayment, years))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private String insertWithGuideFields(Integer limit, Integer repayment, Integer years) {
        return jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, status, applied_at, updated_at,
                           desired_credit_limit, other_monthly_repayment, years_of_service)
                        VALUES ('テスト 太郎', 'テスト　タロウ', DATE '1990-04-01', 300,
                                'テスト株式会社', '0000000000', 'APPLIED', :now, :now,
                                :limit, :repayment, :years)
                        RETURNING application_number
                        """)
                .param("now", NOW)
                .param("limit", limit, java.sql.Types.NUMERIC)
                .param("repayment", repayment, java.sql.Types.NUMERIC)
                .param("years", years, java.sql.Types.SMALLINT)
                .query(String.class)
                .single();
    }

    private String insertApplication(String nameKanji, int annualIncome, String phoneNumber) {
        return jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, status, applied_at, updated_at)
                        VALUES (:nameKanji, 'テスト　タロウ', DATE '1990-04-01', :annualIncome,
                                'テスト株式会社', :phoneNumber, 'APPLIED', :now, :now)
                        RETURNING application_number
                        """)
                .param("nameKanji", nameKanji)
                .param("annualIncome", annualIncome)
                .param("phoneNumber", phoneNumber)
                .param("now", NOW)
                .query(String.class)
                .single();
    }

    private void insertHistory(String number, String from, String to, String reason) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name, rejection_reason)
                        VALUES (:number, :now, :from, :to, 'テスト 担当A', :reason)
                        """)
                .param("number", number)
                .param("now", NOW)
                .param("from", from)
                .param("to", to)
                .param("reason", reason)
                .update();
    }

    private void insertHistoryWithCorrection(
            String number,
            String from,
            String to,
            String rejectionReason,
            String correctionReason) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name,
                           rejection_reason, correction_reason)
                        VALUES (:number, :now, :from, :to, 'テスト 担当C', :rejectionReason, :correctionReason)
                        """)
                .param("number", number)
                .param("now", NOW)
                .param("from", from)
                .param("to", to)
                .param("rejectionReason", rejectionReason)
                .param("correctionReason", correctionReason)
                .update();
    }
}
