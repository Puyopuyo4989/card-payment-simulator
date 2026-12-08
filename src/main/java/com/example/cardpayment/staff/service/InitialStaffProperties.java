package com.example.cardpayment.staff.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 最初の担当者の値（004 research.md R10）。環境変数では APP_INITIAL_STAFF_LOGIN_ID・APP_INITIAL_STAFF_NAME・
 * APP_INITIAL_STAFF_PASSWORD。ないときは null。確かめは {@link
 * com.example.cardpayment.staff.domain.InitialStaffSettings} で行う。
 */
@ConfigurationProperties("app.initial-staff")
public record InitialStaffProperties(String loginId, String name, String password) {

    /** ログインID・担当者名・パスワードを出さない（research.md R13）。 */
    @Override
    public String toString() {
        return "InitialStaffProperties[loginId=***, name=***, password=***]";
    }
}
