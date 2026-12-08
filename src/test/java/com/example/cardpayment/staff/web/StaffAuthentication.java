package com.example.cardpayment.staff.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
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

    /** TestStaff の担当者でログインした状態と、CSRF のトークンを付ける。 */
    public static RequestPostProcessor asTestStaffWithCsrf(StaffRepository repository) {
        RequestPostProcessor login = asTestStaff(repository);
        RequestPostProcessor token = csrf();
        return request -> token.postProcessRequest(login.postProcessRequest(request));
    }
}
