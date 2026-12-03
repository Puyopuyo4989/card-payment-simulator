package com.example.cardpayment.staff;

/**
 * テストの担当者（004 research.md R5 案A）。テストの中だけで使う架空の値。本番やほかの環境では使わない。 TestcontainersConfiguration
 * が、起動のときにこの値で最初の担当者を作る。
 */
public final class TestStaff {

    public static final String LOGIN_ID = "test-staff-a";
    public static final String NAME = "テスト 担当A";
    public static final String PASSWORD = "test-password-0001";

    private TestStaff() {}
}
