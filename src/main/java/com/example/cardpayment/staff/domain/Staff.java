package com.example.cardpayment.staff.domain;

/**
 * 担当者の表の1行（004 data-model.md 2）。
 *
 * @param id 担当者の ID。画面と API には出さない
 * @param loginId ログインID
 * @param staffName 担当者名
 * @param passwordHash {bcrypt} ＋ BCrypt のハッシュ。toString に出さない
 */
public record Staff(long id, String loginId, String staffName, String passwordHash) {

    /** ハッシュ・ログインID・担当者名を出さない（research.md R13）。 */
    @Override
    public String toString() {
        return "Staff[id=" + id + ", loginId=***, staffName=***, passwordHash=***]";
    }
}
