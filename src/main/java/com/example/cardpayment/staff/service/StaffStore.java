package com.example.cardpayment.staff.service;

import java.time.Instant;

/** 最初の担当者を作る処理が使う、担当者の表の最小の操作（004 tasks T012）。テストで偽物に差し替えるために分ける。 */
public interface StaffStore {

    long count();

    void insert(String loginId, String staffName, String passwordHash, Instant createdAt);
}
