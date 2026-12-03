package com.example.cardpayment.staff.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.domain.Staff;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * 担当者の表を読み書きする（004 data-model.md 1.1）。このテストで足す担当者（test-staff-b）は、各テストのあとで消す。 TestStaff
 * の担当者（test-staff-a）には触らない。値はすべてテストの中だけで使う架空のもの。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class StaffRepositoryTest {

    private static final String LOGIN_ID = "test-staff-b";
    private static final String NAME = "テスト 担当B";
    private static final String HASH = "{bcrypt}not-a-real-hash";
    private static final Instant NOW = Instant.parse("2026-12-03T01:30:00.123456789Z");

    @Autowired private StaffRepository repository;
    @Autowired private JdbcClient jdbcClient;

    @AfterEach
    void deleteAddedStaff() {
        jdbcClient
                .sql("DELETE FROM staff WHERE login_id = :loginId")
                .param("loginId", LOGIN_ID)
                .update();
    }

    @Test
    void 担当者の数を返す() {
        long before = repository.count();

        repository.insert(LOGIN_ID, NAME, HASH, NOW);

        assertThat(repository.count()).isEqualTo(before + 1);
    }

    @Test
    void 足した担当者をログインIDで見つける() {
        repository.insert(LOGIN_ID, NAME, HASH, NOW);

        Optional<Staff> found = repository.findByLoginId(LOGIN_ID);

        assertThat(found).isPresent();
        Staff staff = found.orElseThrow();
        assertThat(staff.id()).isPositive();
        assertThat(staff.loginId()).isEqualTo(LOGIN_ID);
        assertThat(staff.staffName()).isEqualTo(NAME);
        assertThat(staff.passwordHash()).isEqualTo(HASH);
    }

    @Test
    void ログインIDは大文字と小文字を区別する() {
        repository.insert(LOGIN_ID, NAME, HASH, NOW);

        assertThat(repository.findByLoginId("TEST-STAFF-B")).isEmpty();
    }

    @Test
    void ないログインIDでは空を返す() {
        assertThat(repository.findByLoginId("no-such-staff")).isEmpty();
    }

    @Test
    void 作った日時はマイクロ秒に切り捨てて保存する() {
        repository.insert(LOGIN_ID, NAME, HASH, NOW);

        OffsetDateTime saved =
                jdbcClient
                        .sql("SELECT created_at FROM staff WHERE login_id = :loginId")
                        .param("loginId", LOGIN_ID)
                        .query(OffsetDateTime.class)
                        .single();
        assertThat(saved.toInstant()).isEqualTo(Instant.parse("2026-12-03T01:30:00.123456Z"));
    }
}
