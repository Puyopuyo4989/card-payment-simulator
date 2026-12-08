package com.example.cardpayment.common.web;

import com.example.cardpayment.common.web.InputValidationException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * コントローラーの外（Spring Security のフィルターやハンドラー）で、Problem Details を書く（004 contracts/auth-api.md）。 形は
 * {@link ApiExceptionHandler} と同じ（type は about:blank、instance はリクエストのパス）。
 */
public final class ProblemWriter {

    private final JsonMapper jsonMapper;

    public ProblemWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** detail が null なら、detail を書かない。 */
    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String title,
            String detail)
            throws IOException {
        write(request, response, status, title, detail, null);
    }

    /** 入力の誤り（400）。errors[] を付ける。 */
    public void writeInputErrors(
            HttpServletRequest request, HttpServletResponse response, List<FieldError> errors)
            throws IOException {
        write(request, response, HttpServletResponse.SC_BAD_REQUEST, "入力に誤りがあります", null, errors);
    }

    private void write(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String title,
            String detail,
            List<FieldError> errors)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status);
        if (detail != null) {
            body.put("detail", detail);
        }
        body.put("instance", request.getRequestURI());
        if (errors != null) {
            body.put("errors", errors);
        }
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), body);
    }
}
