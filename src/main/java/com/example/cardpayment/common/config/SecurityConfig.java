package com.example.cardpayment.common.config;

import com.example.cardpayment.common.web.ProblemWriter;
import com.example.cardpayment.staff.web.LoginHandlers;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * ログインが要る範囲と、CSRF の対策（004 ADR 0014、contracts/auth-api.md「共通」、research.md R6・R8・R9・R14）。
 *
 * <p>表にないパスは、すべてログインが要る（足し忘れても守る側に倒れる）。 シミュレーションの2つの API は、ログインも CSRF のトークンも要らない（R6 案A）。
 * ログインしていないときは 401、CSRF のトークンがない・合わないときは 403 を、 Problem Details（ApiExceptionHandler
 * と同じ形）で返し、画面へリダイレクトしない（spec FR-003）。
 *
 * <p>ログインは formLogin（POST /api/auth/login、項目は loginId・password）を、JSON を返すハンドラーで使う （Phase 1 の T002
 * で確かめた。research.md R16）。ログインしたらセッション ID と CSRF のトークンが付け替わる（spec FR-010）。
 *
 * <p>DB の Bean（リポジトリ）に直接依存しない。シミュレーションの @WebMvcTest が読み込むため。
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final String LOGOUT_PATH = "/api/auth/logout";

    private static final String[] SIMULATIONS = {
        "/api/installment-simulations", "/api/revolving-simulations"
    };

    /** 画面のファイル（vite の出力）。ログインの画面もここから出す。 */
    private static final String[] STATIC_FILES = {
        "/", "/index.html", "/assets/**", "/favicon.ico", "/*.svg", "/*.png"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) {
        ProblemWriter problemWriter = new ProblemWriter(jsonMapper);
        LoginHandlers login = new LoginHandlers(jsonMapper);
        http.authorizeHttpRequests(auth ->
                        auth.requestMatchers(HttpMethod.POST, SIMULATIONS)
                                .permitAll()
                                .requestMatchers(HttpMethod.POST, LOGOUT_PATH)
                                .permitAll()
                                .requestMatchers(HttpMethod.GET, STATIC_FILES)
                                .permitAll()
                                .requestMatchers("/actuator/health", "/error")
                                .permitAll()
                                .anyRequest()
                                .authenticated())
                // Cookie XSRF-TOKEN（HttpOnly なし）とヘッダー X-XSRF-TOKEN（Phase 1 の T001 で確かめた。research.md
                // R16）
                .csrf(csrf -> csrf.spa().ignoringRequestMatchers(SIMULATIONS))
                .formLogin(form ->
                        form.loginProcessingUrl(LoginHandlers.LOGIN_PATH)
                                .usernameParameter(LoginHandlers.LOGIN_ID)
                                .passwordParameter(LoginHandlers.PASSWORD)
                                .successHandler(login.success())
                                .failureHandler(login.failure())
                                .permitAll())
                // ログアウト：セッションを消し、Cookie JSESSIONID を消して 204（contracts/auth-api.md 2、spec FR-007）。
                // ログインしていなくても 204。CSRF のトークンは要る（POST だけを受ける）
                .logout(logout ->
                        logout.logoutUrl(LOGOUT_PATH)
                                .logoutSuccessHandler(
                                        new HttpStatusReturningLogoutSuccessHandler(
                                                HttpStatus.NO_CONTENT))
                                .deleteCookies("JSESSIONID"))
                // 未入力（400）と長すぎるパスワード（401）は、照合の前に返す（data-model.md 4）
                .addFilterBefore(login.inputCheck(), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint((request, response, e) ->
                                        problemWriter.write(
                                                request,
                                                response,
                                                HttpServletResponse.SC_UNAUTHORIZED,
                                                "ログインが必要です",
                                                "ログインしてから、もう一度操作してください"))
                                .accessDeniedHandler((request, response, e) ->
                                        problemWriter.write(
                                                request,
                                                response,
                                                HttpServletResponse.SC_FORBIDDEN,
                                                "画面を開き直してから、もう一度操作してください",
                                                null)));
        return http.build();
    }
}
