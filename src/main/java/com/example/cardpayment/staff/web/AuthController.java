package com.example.cardpayment.staff.web;

import com.example.cardpayment.staff.domain.LoggedInStaff;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** ログイン中の担当者（004 contracts/auth-api.md 3）。ログインしていなければ、SecurityConfig が先に 401 を返す。 */
@RestController
public class AuthController {

    @GetMapping("/api/auth/me")
    public StaffResponse me(@AuthenticationPrincipal LoggedInStaff staff) {
        return StaffResponse.from(staff);
    }
}
