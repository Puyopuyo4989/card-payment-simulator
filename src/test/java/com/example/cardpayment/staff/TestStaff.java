package com.example.cardpayment.staff;

/**
 * テストの担当者（004 research.md R5 案A）。テストの中だけで使う架空の値。本番やほかの環境では使わない。 TestcontainersConfiguration
 * が、起動のときにこの値で最初の担当者を作る。
 */
public final class TestStaff {

    public static final String LOGIN_ID = "test-staff-a";
    public static final String NAME = "テスト 担当A";
    public static final String PASSWORD = "test-password-0001";

    /** 2人目の担当者（005 tasks T013）。テストのコードで staff の表に入れる。ログインの API では使わない。 */
    public static final String LOGIN_ID_B = "test-staff-b";

    public static final String NAME_B = "テスト 担当B";

    /** 2人目のパスワードのハッシュ。BCrypt の形ではない架空の値で、どのパスワードとも一致しない（ログインできない）。 */
    public static final String PASSWORD_HASH_B = "{bcrypt}not-a-hash-for-tests-only";

    private TestStaff() {}
}
