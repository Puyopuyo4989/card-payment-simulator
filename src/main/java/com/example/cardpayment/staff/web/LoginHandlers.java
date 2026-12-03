package com.example.cardpayment.staff.web;

import com.example.cardpayment.common.web.InputRules;
import com.example.cardpayment.common.web.InputValidationException.FieldError;
import com.example.cardpayment.common.web.ProblemWriter;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * ログインの応答（004 contracts/auth-api.md 1、data-model.md 4、research.md R4・R8）。 Spring Security の
 * formLogin につなぎ、成功は 200 と担当者の JSON、失敗は 401 を返す（リダイレクトしない）。 DB に依存しない（SecurityConfig から作るため）。
 */
public final class LoginHandlers {

    public static final String LOGIN_PATH = "/api/auth/login";
    public static final String LOGIN_ID = "loginId";
    public static final String PASSWORD = "password";

    /** これより長いパスワードは照合しない（spec FR-015 の上限。BCrypt の72バイトより前で止める。research.md R4）。 */
    private static final int MAX_PASSWORD_LENGTH = 64;

    private static final String LOGIN_FAILED = "ログインIDまたはパスワードが正しくありません";

    private final JsonMapper jsonMapper;
    private final ProblemWriter problemWriter;

    public LoginHandlers(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.problemWriter = new ProblemWriter(jsonMapper);
    }

    /** 成功：200 と担当者（ログインIDと担当者名）。 */
    public AuthenticationSuccessHandler success() {
        return (request, response, authentication) -> {
            var staff = (LoggedInStaff) authentication.getPrincipal();
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            jsonMapper.writeValue(response.getWriter(), StaffResponse.from(staff));
        };
    }

    /** 失敗：ログインIDがない・パスワードが違う、のどちらも同じ 401（spec FR-005）。 */
    public AuthenticationFailureHandler failure() {
        return (request, response, exception) -> writeLoginFailed(request, response);
    }

    /** 照合の前に確かめる（data-model.md 4）。未入力なら 400、長すぎるパスワードなら照合せずに 401。 CSRF の確かめのあと、ログインの処理の前に置く。 */
    public OncePerRequestFilter inputCheck() {
        return new OncePerRequestFilter() {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest request) {
                return !(HttpMethod.POST.matches(request.getMethod())
                        && (request.getContextPath() + LOGIN_PATH).equals(request.getRequestURI()));
            }

            @Override
            protected void doFilterInternal(
                    HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                String loginId = InputRules.strip(request.getParameter(LOGIN_ID));
                String password = request.getParameter(PASSWORD);
                List<FieldError> errors = new ArrayList<>();
                if (loginId.isEmpty()) {
                    errors.add(new FieldError(LOGIN_ID, "ログインIDを入力してください"));
                }
                // パスワードの空白は取り除かないが、空白だけは未入力とする（spec US1-4）
                if (password == null || password.isBlank()) {
                    errors.add(new FieldError(PASSWORD, "パスワードを入力してください"));
                }
                if (!errors.isEmpty()) {
                    problemWriter.writeInputErrors(request, response, errors);
                    return;
                }
                if (password.length() > MAX_PASSWORD_LENGTH) {
                    writeLoginFailed(request, response);
                    return;
                }
                chain.doFilter(request, response);
            }
        };
    }

    private void writeLoginFailed(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        problemWriter.write(
                request, response, HttpServletResponse.SC_UNAUTHORIZED, LOGIN_FAILED, null);
    }
}
