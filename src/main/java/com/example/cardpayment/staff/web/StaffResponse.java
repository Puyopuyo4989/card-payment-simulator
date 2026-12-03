package com.example.cardpayment.staff.web;

import com.example.cardpayment.staff.domain.LoggedInStaff;

/**
 * ログインの成功と、ログイン中の担当者の応答（004 contracts/auth-api.md 1・3）。ID とパスワードのハッシュは返さない。
 *
 * @param loginId ログインID
 * @param staffName 担当者名
 */
public record StaffResponse(String loginId, String staffName) {

    public static StaffResponse from(LoggedInStaff staff) {
        return new StaffResponse(staff.loginId(), staff.staffName());
    }

    /** ログインID・担当者名を出さない（research.md R13）。 */
    @Override
    public String toString() {
        return "StaffResponse[loginId=***, staffName=***]";
    }
}
