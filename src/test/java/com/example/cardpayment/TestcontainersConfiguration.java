package com.example.cardpayment;

import com.example.cardpayment.staff.TestStaff;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** テスト用の PostgreSQL を Testcontainers で起動する（ADR 0011）。版は compose.yaml から読み、ここには書かない（ADR 0019）。 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // テスト全体で1つだけ持つ。テストの設定が違って Spring のコンテキストが別になっても、同じコンテナを使う
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(PostgresImage.fromCompose()) {
                @Override
                public void stop() {
                    // Spring はコンテキストを閉じるときにコンテナも閉じる。
                    // ほかのコンテキストが使っていても止まってしまうので、ここでは止めない。
                    // 後片付けは JVM の終了時に Testcontainers（Ryuk）が行う
                }
            };

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return POSTGRES;
    }

    /**
     * 最初の担当者の値（004 research.md R5 案A）。テストの DB は空なので、起動のときにこの値で TestStaff の担当者が作られる。
     * 値はテストの中だけで使う架空のもの。
     */
    @Bean
    DynamicPropertyRegistrar initialStaffProperties() {
        return registry -> {
            registry.add("app.initial-staff.login-id", () -> TestStaff.LOGIN_ID);
            registry.add("app.initial-staff.name", () -> TestStaff.NAME);
            registry.add("app.initial-staff.password", () -> TestStaff.PASSWORD);
        };
    }
}
