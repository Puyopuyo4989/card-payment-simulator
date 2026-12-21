package com.example.cardpayment.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.test.context.TestPropertySource;

/**
 * 本番と同じログの形（1行1件の JSON、logstash の形）での確かめ（007 research.md R4・R6、ADR 0021）。
 *
 * <p>{@link LogPrivacyTest} の5本（ログに個人情報が出ない）を、この形でも流す。あわせて、ERROR のログが1行の JSON に {@code
 * "level":"ERROR"} とスタックトレースを持って出ることを確かめる。CloudWatch のメトリクスフィルター {@code { $.level = "ERROR" }}
 * は、この形に頼っている。
 *
 * <p>注意：ログの形は、Spring のテストの文脈（コンテキスト）を起動したときに切りかわり、JVM 全体に効く。この文脈のあとに、起動済みの別の文脈を使い回す テストでは、ログが JSON
 * のままになることがある（{@link LogPrivacyTest} も、流れる順によっては JSON の形で動く）。今のテストのうち、ログの中身を見る {@code
 * InitialStaffCreatorTest} は、JSON の形でも日本語がそのまま出るので通る。ログの文の形に頼るテストを足すときは、このことを考える。
 */
@TestPropertySource(properties = "logging.structured.format.console=logstash")
class LogPrivacyLogstashTest extends LogPrivacyTest {

    private static final Logger log = LoggerFactory.getLogger(LogPrivacyLogstashTest.class);

    @Test
    void ERRORのログは1行のJSONでlevelとスタックトレースを持つ(CapturedOutput output) {
        log.error("log-format-check", new IllegalStateException("log-format-check-cause"));

        List<String> lines =
                output.getAll().lines().filter(line -> line.contains("log-format-check")).toList();
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0))
                .startsWith("{")
                .endsWith("}")
                .contains("\"level\":\"ERROR\"")
                .contains("\"stack_trace\":")
                .contains("IllegalStateException");
    }
}
