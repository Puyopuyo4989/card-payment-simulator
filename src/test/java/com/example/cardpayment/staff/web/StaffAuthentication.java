package com.example.cardpayment.staff.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import com.example.cardpayment.staff.domain.Staff;
import com.example.cardpayment.staff.repository.StaffRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * テストの補助（004 tasks T016）。MockMvc のリクエストに、TestStaff の担当者でログインした状態（と CSRF のトークン）を付ける。
 * 担当者は、起動のときに作られた行を DB から読む（ID を本物にするため）。
 */
public final class StaffAuthentication {

    private StaffAuthentication() {}

    /** TestStaff の担当者でログインした状態を付ける。 */
    public static RequestPostProcessor asTestStaff(StaffRepository repository) {
        LoggedInStaff staff =
                LoggedInStaff.from(repository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow());
        staff.eraseCredentials();
        return authentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        staff, null, staff.getAuthorities()));
    }

    /**
     * 2人目の担当者（TestStaff の B）の行を、なければ入れる（005 tasks T013）。同じテストの中で何回呼んでも1行だけ。 入れた（またはあった）担当者を返す。
     * 使ったテストのクラスは、各テストのあとで {@link #deleteTestStaffB} を呼んで消す （004 のテストと同じく、足した担当者はテストのあとで消す。
     * 消さないと、担当者の数や test-staff-b を確かめる 004 のテストとぶつかる）。
     */
    public static Staff ensureTestStaffB(StaffRepository repository, JdbcClient jdbcClient) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO staff (login_id, staff_name, password_hash, created_at)
                        VALUES (:loginId, :name, :hash, now())
                        ON CONFLICT (login_id) DO NOTHING
                        """)
                .param("loginId", TestStaff.LOGIN_ID_B)
                .param("name", TestStaff.NAME_B)
                .param("hash", TestStaff.PASSWORD_HASH_B)
                .update();
        return repository.findByLoginId(TestStaff.LOGIN_ID_B).orElseThrow();
    }

    /** 2人目の担当者（TestStaff の B）でログインした状態を付ける。行がなければ入れる。 */
    public static RequestPostProcessor asTestStaffB(
            StaffRepository repository, JdbcClient jdbcClient) {
        return loggedInAs(ensureTestStaffB(repository, jdbcClient));
    }

    /**
     * 2人目の担当者（TestStaff の B）を消す（005 tasks T013）。変更履歴が担当者を指していると消せないので、
     * 先に申込と変更履歴の表を空にする。2人目がいないときは何もしない。
     */
    public static void deleteTestStaffB(JdbcClient jdbcClient) {
        CardApplicationTables.clear(jdbcClient);
        jdbcClient
                .sql("DELETE FROM staff WHERE login_id = :loginId")
                .param("loginId", TestStaff.LOGIN_ID_B)
                .update();
    }

    private static RequestPostProcessor loggedInAs(Staff found) {
        LoggedInStaff staff = LoggedInStaff.from(found);
        staff.eraseCredentials();
        return authentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        staff, null, staff.getAuthorities()));
    }

    /** TestStaff の担当者でログインした状態と、CSRF のトークンを付ける。 */
    public static RequestPostProcessor asTestStaffWithCsrf(StaffRepository repository) {
        RequestPostProcessor login = asTestStaff(repository);
        RequestPostProcessor token = csrf();
        return request -> token.postProcessRequest(login.postProcessRequest(request));
    }
}
