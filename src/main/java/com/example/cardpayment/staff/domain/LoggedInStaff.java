package com.example.cardpayment.staff.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * ログイン中の担当者（004 data-model.md 2）。セッションに置く。役割は分けないので、権限は持たない（spec の範囲外）。
 *
 * <p>パスワードのハッシュは、照合のあと Spring Security が {@link #eraseCredentials()} で消す。 toString
 * にハッシュ・ログインID・担当者名を出さない（research.md R13）。
 */
public final class LoggedInStaff implements UserDetails, CredentialsContainer {

    private final long id;
    private final String loginId;
    private final String staffName;
    private String passwordHash;

    public LoggedInStaff(long id, String loginId, String staffName, String passwordHash) {
        this.id = id;
        this.loginId = loginId;
        this.staffName = staffName;
        this.passwordHash = passwordHash;
    }

    public static LoggedInStaff from(Staff staff) {
        return new LoggedInStaff(
                staff.id(), staff.loginId(), staff.staffName(), staff.passwordHash());
    }

    public long id() {
        return id;
    }

    public String loginId() {
        return loginId;
    }

    public String staffName() {
        return staffName;
    }

    @Override
    public String getUsername() {
        return loginId;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    @Override
    public String toString() {
        return "LoggedInStaff[id=" + id + ", loginId=***, staffName=***]";
    }
}
