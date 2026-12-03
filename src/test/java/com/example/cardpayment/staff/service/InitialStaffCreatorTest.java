package com.example.cardpayment.staff.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.cardpayment.staff.domain.InitialStaffSettingsException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 最初の担当者を作る・作らないの判断（004 spec FR-014・FR-015、research.md R10）。Spring を起動せず、担当者の表は偽物で確かめる。
 * 値はすべてテストの中だけで使う架空のもの。
 */
@ExtendWith(OutputCaptureExtension.class)
class InitialStaffCreatorTest {

    private static final String LOGIN_ID = "test-staff-c";
    private static final String NAME = "テスト 担当C";
    private static final String PASSWORD = "test-password-0003";
    private static final Instant NOW = Instant.parse("2026-12-03T01:30:00Z");

    private final PasswordEncoder encoder =
            PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    /** 担当者の表の偽物。足した行を覚える。 */
    private static final class FakeStaffStore implements StaffStore {
        private final long initialCount;
        private final List<Inserted> inserted = new ArrayList<>();

        FakeStaffStore(long initialCount) {
            this.initialCount = initialCount;
        }

        @Override
        public long count() {
            return initialCount + inserted.size();
        }

        @Override
        public void insert(
                String loginId, String staffName, String passwordHash, Instant createdAt) {
            inserted.add(new Inserted(loginId, staffName, passwordHash, createdAt));
        }
    }

    private record Inserted(
            String loginId, String staffName, String passwordHash, Instant createdAt) {}

    private void run(FakeStaffStore store, InitialStaffProperties properties) {
        new InitialStaffCreator(store, encoder, clock, properties)
                .run(new DefaultApplicationArguments());
    }

    // (1) 0人・正しい値

    @Test
    void 担当者が0人で値が正しければ1人作る() {
        FakeStaffStore store = new FakeStaffStore(0);

        run(store, new InitialStaffProperties(" " + LOGIN_ID + " ", NAME, PASSWORD));

        assertThat(store.inserted).hasSize(1);
        Inserted staff = store.inserted.getFirst();
        assertThat(staff.loginId()).isEqualTo(LOGIN_ID);
        assertThat(staff.staffName()).isEqualTo(NAME);
        assertThat(staff.createdAt()).isEqualTo(NOW);
    }

    @Test
    void パスワードはそのままではなくbcryptのハッシュにして保存する() {
        FakeStaffStore store = new FakeStaffStore(0);

        run(store, new InitialStaffProperties(LOGIN_ID, NAME, PASSWORD));

        String hash = store.inserted.getFirst().passwordHash();
        assertThat(hash).startsWith("{bcrypt}").doesNotContain(PASSWORD);
        assertThat(encoder.matches(PASSWORD, hash)).isTrue();
    }

    // (2) 1人以上

    @Test
    void 担当者が1人以上いれば正しい値でも作らない() {
        FakeStaffStore store = new FakeStaffStore(1);

        run(store, new InitialStaffProperties(LOGIN_ID, NAME, PASSWORD));

        assertThat(store.inserted).isEmpty();
    }

    @Test
    void 担当者が1人以上いれば値がなくても誤りでも例外を出さず作らない() {
        FakeStaffStore store = new FakeStaffStore(1);

        run(store, new InitialStaffProperties(null, null, null));
        run(store, new InitialStaffProperties("テスト", "テ".repeat(51), "short"));

        assertThat(store.inserted).isEmpty();
    }

    // (3) 0人・値がない・誤り

    @Test
    void 担当者が0人で値がなければ起動を止める() {
        FakeStaffStore store = new FakeStaffStore(0);

        assertThatThrownBy(() -> run(store, new InitialStaffProperties(null, null, null)))
                .isInstanceOf(InitialStaffSettingsException.class)
                .hasMessageContaining("APP_INITIAL_STAFF_PASSWORD がありません");
        assertThat(store.inserted).isEmpty();
    }

    @Test
    void 担当者が0人で値が誤りなら起動を止めメッセージに値を入れない() {
        FakeStaffStore store = new FakeStaffStore(0);
        String password = "short pass";

        assertThatThrownBy(() -> run(store, new InitialStaffProperties(LOGIN_ID, NAME, password)))
                .isInstanceOf(InitialStaffSettingsException.class)
                .message()
                .doesNotContain(LOGIN_ID, NAME, password);
        assertThat(store.inserted).isEmpty();
    }

    // (4) ログ

    @Test
    void 作ったときのログに値を出さない(CapturedOutput output) {
        FakeStaffStore store = new FakeStaffStore(0);

        run(store, new InitialStaffProperties(LOGIN_ID, NAME, PASSWORD));

        assertThat(output.getAll())
                .contains("最初の担当者を作りました")
                .doesNotContain(LOGIN_ID, NAME, PASSWORD);
    }

    @Test
    void 値の型のtoStringに値を出さない() {
        assertThat(new InitialStaffProperties(LOGIN_ID, NAME, PASSWORD).toString())
                .doesNotContain(LOGIN_ID, NAME, PASSWORD);
    }
}
