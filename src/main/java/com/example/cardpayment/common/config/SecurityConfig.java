package com.example.cardpayment.common.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * ログインが要る範囲と、CSRF の対策（004 ADR 0014、contracts/auth-api.md「共通」、research.md R6・R9・R14）。
 *
 * <p>表にないパスは、すべてログインが要る（足し忘れても守る側に倒れる）。 シミュレーションの2つの API は、ログインも CSRF のトークンも要らない（R6 案A）。
 * ログインしていないときは 401、CSRF のトークンがない・合わないときは 403 を、 Problem Details（ApiExceptionHandler
 * と同じ形）で返し、画面へリダイレクトしない（spec FR-003）。
 *
 * <p>DB の Bean（リポジトリ）に直接依存しない。シミュレーションの @WebMvcTest が読み込むため。
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final String[] SIMULATIONS = {
        "/api/installment-simulations", "/api/revolving-simulations"
    };

    /** 画面のファイル（vite の出力）。ログインの画面もここから出す。 */
    private static final String[] STATIC_FILES = {
        "/", "/index.html", "/assets/**", "/favicon.ico", "/*.svg", "/*.png"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) {
        http.authorizeHttpRequests(auth ->
                        auth.requestMatchers(HttpMethod.POST, SIMULATIONS)
                                .permitAll()
                                .requestMatchers(
                                        HttpMethod.POST, "/api/auth/login", "/api/auth/logout")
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
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint((request, response, e) ->
                                        writeProblem(
                                                jsonMapper,
                                                request,
                                                response,
                                                HttpServletResponse.SC_UNAUTHORIZED,
                                                "ログインが必要です",
                                                "ログインしてから、もう一度操作してください"))
                                .accessDeniedHandler((request, response, e) ->
                                        writeProblem(
                                                jsonMapper,
                                                request,
                                                response,
                                                HttpServletResponse.SC_FORBIDDEN,
                                                "画面を開き直してから、もう一度操作してください",
                                                null)));
        return http.build();
    }

    /** ApiExceptionHandler と同じ形（type は about:blank、instance はリクエストのパス）で書く。 */
    private static void writeProblem(
            JsonMapper jsonMapper,
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String title,
            String detail)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status);
        if (detail != null) {
            body.put("detail", detail);
        }
        body.put("instance", request.getRequestURI());
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), body);
    }
}
