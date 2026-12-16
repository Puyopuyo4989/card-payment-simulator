package com.example.cardpayment.staff.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 担当者の応答の toString に、ログインID・担当者名を出さない（004 research.md R13）。 値はテストの中だけで使う架空のもの。 */
class StaffResponseTest {

    private static final String LOGIN_ID = "fictional-login-id";
    private static final String NAME = "架空 担当者";

    @Test
    void toStringにログインIDと担当者名を出さない() {
        String text = new StaffResponse(LOGIN_ID, NAME).toString();

        assertThat(text).doesNotContain(LOGIN_ID).doesNotContain(NAME);
    }
}
