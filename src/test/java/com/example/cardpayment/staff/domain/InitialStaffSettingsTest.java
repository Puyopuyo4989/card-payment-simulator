package com.example.cardpayment.staff.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** 最初の担当者の値の確かめ（004 data-model.md 3、spec FR-015）。Spring を起動しない。 値はすべてテストの中だけで使う架空のもの。 */
class InitialStaffSettingsTest {

    private static final String LOGIN_ID = "test-staff-a";
    private static final String NAME = "テスト 担当A";
    private static final String PASSWORD = "test-password-0001";

    private static final String LOGIN_ID_MISSING = "APP_INITIAL_STAFF_LOGIN_ID がありません";
    private static final String LOGIN_ID_INVALID =
            "APP_INITIAL_STAFF_LOGIN_ID は半角英数字と . _ - だけで、50文字以内にしてください";
    private static final String NAME_MISSING = "APP_INITIAL_STAFF_NAME がありません";
    private static final String NAME_TOO_LONG = "APP_INITIAL_STAFF_NAME は50文字以内にしてください";
    private static final String PASSWORD_MISSING = "APP_INITIAL_STAFF_PASSWORD がありません";
    private static final String PASSWORD_LENGTH = "APP_INITIAL_STAFF_PASSWORD は12文字以上64文字以下にしてください";
    private static final String PASSWORD_CHARS =
            "APP_INITIAL_STAFF_PASSWORD は半角の英数字と記号だけ（空白なし）にしてください";

    @Test
    void 正しい値なら前後の空白を取り除いたログインIDと担当者名とそのままのパスワードを返す() {
        InitialStaffSettings settings =
                InitialStaffSettings.of(" test-staff-a ", "　テスト 担当A ", PASSWORD);

        assertThat(settings.loginId()).isEqualTo("test-staff-a");
        assertThat(settings.staffName()).isEqualTo("テスト 担当A");
        assertThat(settings.password()).isEqualTo(PASSWORD);
    }

    // (1) ログインID

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void ログインIDがないときはないと言う(String loginId) {
        assertThatThrownBy(() -> InitialStaffSettings.of(loginId, NAME, PASSWORD))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(LOGIN_ID_MISSING);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "テスト",
                "a b",
                "sssssssssssssssssssssssssssssssssssssssssssssssssss" // 51文字
            })
    void ログインIDの形が違うときは形の誤りを言う(String loginId) {
        assertThatThrownBy(() -> InitialStaffSettings.of(loginId, NAME, PASSWORD))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(LOGIN_ID_INVALID);
    }

    @Test
    void ログインIDは50文字まで通る() {
        String loginId = "s".repeat(50);

        assertThat(InitialStaffSettings.of(loginId, NAME, PASSWORD).loginId()).isEqualTo(loginId);
    }

    @Test
    void ログインIDはドットと下線とハイフンを含めて通る() {
        assertThat(InitialStaffSettings.of("A.b_c-1", NAME, PASSWORD).loginId())
                .isEqualTo("A.b_c-1");
    }

    // (2) 担当者名

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"　"})
    void 担当者名がないときはないと言う(String name) {
        assertThatThrownBy(() -> InitialStaffSettings.of(LOGIN_ID, name, PASSWORD))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(NAME_MISSING);
    }

    @Test
    void 担当者名は4バイトの文字を含めて50文字まで通る() {
        String fiftyChars = "𠮷".repeat(10) + "テ".repeat(40);

        assertThat(InitialStaffSettings.of(LOGIN_ID, fiftyChars, PASSWORD).staffName())
                .isEqualTo(fiftyChars);
    }

    @Test
    void 担当者名が51文字のときは長すぎると言う() {
        assertThatThrownBy(() -> InitialStaffSettings.of(LOGIN_ID, "テ".repeat(51), PASSWORD))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(NAME_TOO_LONG);
    }

    // (3) パスワード

    @ParameterizedTest
    @NullAndEmptySource
    void パスワードがないときはないと言う(String password) {
        assertThatThrownBy(() -> InitialStaffSettings.of(LOGIN_ID, NAME, password))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(PASSWORD_MISSING);
    }

    @ParameterizedTest
    @ValueSource(ints = {11, 65})
    void パスワードが12文字未満か64文字を超えるときは長さの誤りを言う(int length) {
        assertThatThrownBy(() -> InitialStaffSettings.of(LOGIN_ID, NAME, "p".repeat(length)))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(PASSWORD_LENGTH);
    }

    @ParameterizedTest
    @ValueSource(ints = {12, 64})
    void パスワードは12文字と64文字なら通る(int length) {
        String password = "p".repeat(length);

        assertThat(InitialStaffSettings.of(LOGIN_ID, NAME, password).password())
                .isEqualTo(password);
    }

    @ParameterizedTest
    @ValueSource(strings = {"パスワードパスワード12", "test password 01", " test-password-0001"})
    void パスワードに全角の文字や空白があるときは文字の誤りを言う(String password) {
        assertThatThrownBy(() -> InitialStaffSettings.of(LOGIN_ID, NAME, password))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(PASSWORD_CHARS);
    }

    @Test
    void パスワードは記号を含めて通る() {
        String password = "!\"#$%&'()*+~";

        assertThat(InitialStaffSettings.of(LOGIN_ID, NAME, password).password())
                .isEqualTo(password);
    }

    // (4) まとめて

    @Test
    void 三つとも誤りのときはログインIDと担当者名とパスワードの順にまとめて言う() {
        assertThatThrownBy(() -> InitialStaffSettings.of(null, null, null))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessage(LOGIN_ID_MISSING + "\n" + NAME_MISSING + "\n" + PASSWORD_MISSING);
    }

    // (5) 値を出さない

    @Test
    void 例外のメッセージに入力した値を含めない() {
        String loginId = "secret login";
        String name = "秘密".repeat(26);
        String password = "secret pass";

        assertThatThrownBy(() -> InitialStaffSettings.of(loginId, name, password))
                .isInstanceOf(InitialStaffSettingsException.class)
                .message()
                .doesNotContain(loginId, name, password, "secret", "秘密");
    }

    @Test
    void toStringに入力した値を含めない() {
        String text = InitialStaffSettings.of(LOGIN_ID, NAME, PASSWORD).toString();

        assertThat(text).doesNotContain(LOGIN_ID, NAME, PASSWORD);
    }
}
