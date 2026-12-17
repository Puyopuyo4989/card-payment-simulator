package com.example.cardpayment.cardapplication.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.cardapplication.CardApplicationTables;
import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.domain.StatusCount;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 状態ごとの件数（005 spec FR-001・FR-004、tasks T002）。値はすべて架空のもの。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class StatusCountRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T01:30:00Z");

    @Autowired private JdbcClient jdbcClient;
    @Autowired private CardApplicationRepository repository;

    @BeforeEach
    void clearTables() {
        CardApplicationTables.clear(jdbcClient);
    }

    private static NewCardApplication application() {
        return new NewCardApplication(
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                new BigDecimal("50"),
                BigDecimal.ZERO,
                3);
    }

    /** 状態「申込」で1件登録し、指定した状態まで順に進める。 */
    private void insertWithStatus(ApplicationStatus... path) {
        String number = repository.insert(application(), NOW);
        int version = 0;
        for (ApplicationStatus to : path) {
            repository.updateStatus(number, to, NOW, version);
            version++;
        }
    }

    private void insertMany(int count, ApplicationStatus... path) {
        for (int i = 0; i < count; i++) {
            insertWithStatus(path);
        }
    }

    @Test
    void 状態ごとの件数を申込から否決の順で返す() {
        insertMany(3);
        insertMany(5, ApplicationStatus.UNDER_REVIEW);
        insertMany(2, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED);
        insertMany(1, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED);

        assertThat(repository.countByStatus())
                .containsExactly(
                        new StatusCount(ApplicationStatus.APPLIED, 3),
                        new StatusCount(ApplicationStatus.UNDER_REVIEW, 5),
                        new StatusCount(ApplicationStatus.APPROVED, 2),
                        new StatusCount(ApplicationStatus.REJECTED, 1));
    }

    @Test
    void 申込が0件なら4つとも0を返す() {
        assertThat(repository.countByStatus())
                .containsExactly(
                        new StatusCount(ApplicationStatus.APPLIED, 0),
                        new StatusCount(ApplicationStatus.UNDER_REVIEW, 0),
                        new StatusCount(ApplicationStatus.APPROVED, 0),
                        new StatusCount(ApplicationStatus.REJECTED, 0));
    }

    @Test
    void 否決だけ0件でも否決の0を含めて4つ返す() {
        insertMany(1);
        insertMany(1, ApplicationStatus.UNDER_REVIEW);
        insertMany(1, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED);

        assertThat(repository.countByStatus())
                .containsExactly(
                        new StatusCount(ApplicationStatus.APPLIED, 1),
                        new StatusCount(ApplicationStatus.UNDER_REVIEW, 1),
                        new StatusCount(ApplicationStatus.APPROVED, 1),
                        new StatusCount(ApplicationStatus.REJECTED, 0));
    }

    @Test
    void 差し戻した申込は審査中に数える() {
        insertWithStatus(
                ApplicationStatus.UNDER_REVIEW,
                ApplicationStatus.APPROVED,
                ApplicationStatus.UNDER_REVIEW);

        assertThat(repository.countByStatus())
                .containsExactly(
                        new StatusCount(ApplicationStatus.APPLIED, 0),
                        new StatusCount(ApplicationStatus.UNDER_REVIEW, 1),
                        new StatusCount(ApplicationStatus.APPROVED, 0),
                        new StatusCount(ApplicationStatus.REJECTED, 0));
    }
}
