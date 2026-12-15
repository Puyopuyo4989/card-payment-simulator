package com.example.cardpayment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * PostgreSQL のイメージの版を compose.yaml から読む。版は compose.yaml・compose.prod.yaml・テスト・E2E で同じにする（ADR
 * 0008・ADR 0019）。
 */
class PostgresImageTests {

    @Test
    void composeYamlのdbのイメージを読む() {
        String text =
                """
                services:
                  db:
                    # コメント
                    image: postgres:18.6
                    environment:
                      POSTGRES_DB: x
                """;

        assertThat(PostgresImage.parse(text)).isEqualTo("postgres:18.6");
    }

    @Test
    void ダイジェストつきでもそのまま読む() {
        String text = "services:\n  db:\n    image: postgres:18.6@sha256:abc123\n";

        assertThat(PostgresImage.parse(text)).isEqualTo("postgres:18.6@sha256:abc123");
    }

    @Test
    void postgresのイメージがなければ止める() {
        assertThatThrownBy(() -> PostgresImage.parse("services:\n  app:\n    image: foo:1\n"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("postgres");
    }

    @Test
    void postgresのイメージが2つ以上あれば止める() {
        String text = "services:\n  a:\n    image: postgres:18.6\n  b:\n    image: postgres:17.1\n";

        assertThatThrownBy(() -> PostgresImage.parse(text))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2");
    }

    @Test
    void 開発用と本番用のcomposeで版が同じ() {
        // Dependabot が片方だけ上げたときに、CI で気づけるようにする
        assertThat(PostgresImage.read(Path.of("compose.prod.yaml")))
                .isEqualTo(PostgresImage.read(Path.of("compose.yaml")));
    }
}
