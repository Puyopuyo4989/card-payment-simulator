package com.example.cardpayment.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;

/**
 * 本番のログの形（1行1件の JSON、logstash の形）（007 research.md R4、ADR 0021）。
 *
 * <p>本番は {@code
 * LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash}（compose.prod.yaml、ProdComposeLoggingTests）で、Spring
 * Boot のこの部品がログを JSON にする。CloudWatch のメトリクスフィルター {@code { $.level = "ERROR" }} は、ERROR のログが1行の JSON
 * で {@code level} の項目を持つことに頼っているので、その形をここで確かめる。
 *
 * <p>Spring のテストの文脈では確かめない。Logback は JVM の中で一度設定されると、後から起動した文脈の設定を使わないため、流れる順によって結果が変わる。
 * そのため、部品を直接動かす。ログに個人情報が出ないことは {@link LogPrivacyTest} で確かめる（JSON は同じ文とスタックトレースを項目に入れるだけ）。
 */
class LogstashFormatTest {

    // 一番外側の項目であること。メトリクスフィルター $.level は一番外側の level を見るので、入れ子の項目（例：ecs の形の
    // "log" の中の "level"）や、名前の一部（"log.level"）に当たってはならない。一番外側の項目は、JSON の最初の項目（文字列の
    // 先頭の波かっこの直後）か、ほかの項目のあと（カンマの直後）に来る。入れ子の最初の項目は文字列の先頭にはないので当たらない

    private static final String TOP_LEVEL = "(?:^\\{|,)";

    @Test
    void ERRORのログは1行のJSONでlevelとスタックトレースを持ち日本語はそのまま出る() {
        String json =
                encode(Level.ERROR, "形の確認", new IllegalStateException("log-format-check-cause"));

        assertThat(json.strip().lines()).hasSize(1);
        assertThat(json.strip())
                .startsWith("{")
                .endsWith("}")
                .containsPattern(TOP_LEVEL + "\"level\":\"ERROR\"")
                .containsPattern(TOP_LEVEL + "\"message\":\"形の確認\"")
                .containsPattern(TOP_LEVEL + "\"stack_trace\":")
                .contains("log-format-check-cause");
    }

    @Test
    void INFOのログのlevelはINFO() {
        assertThat(encode(Level.INFO, "info-check", null))
                .containsPattern(TOP_LEVEL + "\"level\":\"INFO\"");
    }

    private static String encode(Level level, String message, Throwable throwable) {
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        context.putObject(Environment.class.getName(), new StandardEnvironment());
        StructuredLogEncoder encoder = new StructuredLogEncoder();
        encoder.setContext(context);
        encoder.setFormat("logstash");
        encoder.setCharset(StandardCharsets.UTF_8);
        encoder.start();
        try {
            LoggingEvent event =
                    new LoggingEvent(
                            LogstashFormatTest.class.getName(),
                            context.getLogger("format-check"),
                            level,
                            message,
                            throwable,
                            null);
            return new String(encoder.encode(event), StandardCharsets.UTF_8);
        } finally {
            encoder.stop();
            context.stop();
        }
    }
}
