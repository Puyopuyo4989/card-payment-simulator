package com.example.cardpayment.cardapplication.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.Operator;
import com.example.cardpayment.cardapplication.domain.ScreeningGuide;
import com.example.cardpayment.cardapplication.domain.ScreeningLevel;
import com.example.cardpayment.cardapplication.domain.StatusHistoryEntry;
import com.example.cardpayment.cardapplication.domain.StatusTransitionException;
import com.example.cardpayment.cardapplication.domain.StatusTransitionException.Reason;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * 状態の変更の処理の順番（data-model.md 4 の 3〜6）。DB では起こしにくい「読んだあと、保存の前にほかの人が変えた」場合を、
 * リポジトリを手書きで差し替えて確かめる。Spring も DB も使わない。値はすべて架空のもの。
 */
class CardApplicationServiceTest {

    private static final Instant APPLIED_AT = Instant.parse("2026-11-25T01:30:00Z");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-25T02:00:00Z"), ZoneOffset.UTC);

    private static final String CORRECTION_STAFF = "テスト 担当C";
    private static final String CORRECTION_REASON = "テスト用の差し戻し理由";
    // 004：操作した担当者（ログイン中の担当者。data-model.md 2）
    private static final Operator OPERATOR = new Operator(1L, "テスト 担当A");
    private static final Operator CORRECTION_OPERATOR = new Operator(3L, CORRECTION_STAFF);

    private final StubRepository repository = new StubRepository();
    private final CardApplicationService service = new CardApplicationService(repository, CLOCK);

    @Test
    void 保存の時点でほかの人が変えていたらぶつかったことにし履歴を足さない() {
        repository.stored = Optional.of(underReview(1));
        repository.updatedRows = 0;

        assertThatThrownBy(() ->
                        service.changeStatus(
                                "A00000001", ApplicationStatus.APPROVED, OPERATOR, null, 1))
                .isInstanceOf(StatusConflictException.class);
        assertThat(repository.updateCalls).isEqualTo(1);
        assertThat(repository.insertedHistory).isEmpty();
    }

    @Test
    void 読んだ版と送られた版が違うときは保存しない() {
        repository.stored = Optional.of(underReview(1));

        assertThatThrownBy(() ->
                        service.changeStatus(
                                "A00000001", ApplicationStatus.APPROVED, OPERATOR, null, 0))
                .isInstanceOf(StatusConflictException.class);
        assertThat(repository.updateCalls).isZero();
        assertThat(repository.insertedHistory).isEmpty();
    }

    @Test
    void ない申込は見つからない() {
        repository.stored = Optional.empty();

        assertThatThrownBy(() ->
                        service.changeStatus(
                                "A99999999", ApplicationStatus.APPROVED, OPERATOR, null, 0))
                .isInstanceOf(ApplicationNotFoundException.class);
        assertThat(repository.updateCalls).isZero();
    }

    // 差し戻し（2026-12-01。data-model.md 8.3、tasks T113）

    @Test
    void ない申込は差し戻せない() {
        repository.stored = Optional.empty();

        assertThatThrownBy(() ->
                        service.correct("A99999999", CORRECTION_OPERATOR, CORRECTION_REASON, 0))
                .isInstanceOf(ApplicationNotFoundException.class);
        assertThat(repository.updateCalls).isZero();
    }

    @Test
    void 差し戻しで読んだ版と送られた版が違うときは保存しない() {
        repository.stored = Optional.of(in(ApplicationStatus.APPROVED, 2));

        assertThatThrownBy(() ->
                        service.correct("A00000001", CORRECTION_OPERATOR, CORRECTION_REASON, 1))
                .isInstanceOf(StatusConflictException.class);
        assertThat(repository.updateCalls).isZero();
        assertThat(repository.insertedHistory).isEmpty();
    }

    @Test
    void 差し戻しの保存の時点でほかの人が変えていたらぶつかったことにし履歴を足さない() {
        repository.stored = Optional.of(in(ApplicationStatus.REJECTED, 2));
        repository.updatedRows = 0;

        assertThatThrownBy(() ->
                        service.correct("A00000001", CORRECTION_OPERATOR, CORRECTION_REASON, 2))
                .isInstanceOf(StatusConflictException.class);
        assertThat(repository.updateCalls).isEqualTo(1);
        assertThat(repository.insertedHistory).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(
            value = ApplicationStatus.class,
            names = {"APPLIED", "UNDER_REVIEW"})
    void 承認と否決でない申込は差し戻さず何も保存しない(ApplicationStatus status) {
        repository.stored = Optional.of(in(status, 1));

        assertThatThrownBy(() ->
                        service.correct("A00000001", CORRECTION_OPERATOR, CORRECTION_REASON, 1))
                .isInstanceOfSatisfying(
                        StatusTransitionException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.NOT_DECIDED));
        assertThat(repository.updateCalls).isZero();
        assertThat(repository.insertedHistory).isEmpty();
    }

    @Test
    void 承認の申込を審査中に差し戻し履歴を1行足して詳細を返す() {
        repository.stored = Optional.of(in(ApplicationStatus.APPROVED, 2));

        CardApplicationDetail detail =
                service.correct("A00000001", CORRECTION_OPERATOR, CORRECTION_REASON, 2);

        assertThat(repository.updateCalls).isEqualTo(1);
        assertThat(repository.updatedTo).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(repository.updatedExpectedVersion).isEqualTo(2);
        assertThat(repository.insertedHistory)
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.fromStatus()).isEqualTo(ApplicationStatus.APPROVED);
                    assertThat(entry.toStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
                    assertThat(entry.staffName()).isEqualTo(CORRECTION_STAFF);
                    assertThat(entry.staffId()).isEqualTo(3L);
                    assertThat(entry.correctionReason()).isEqualTo(CORRECTION_REASON);
                    assertThat(entry.changedAt()).isEqualTo(CLOCK.instant());
                });
        assertThat(detail.history()).isEqualTo(repository.insertedHistory);
    }

    // 006 の審査の目安（006 contracts 3、tasks T013）

    @Test
    void 目安は申込の4つの値から出す() {
        // 年収450万円・利用枠50万円・ほかの返済0円・勤続3年
        repository.stored = Optional.of(underReview(1));

        ScreeningGuide guide = service.screeningGuide("A00000001");

        assertThat(guide.level()).isEqualTo(ScreeningLevel.GOOD);
        assertThat(guide.reason()).isEqualTo("希望する利用枠（500,000円）は、返済に回せる額（4,500,000円）の5分の1以下です。");
    }

    @Test
    void 目安の3項目がない申込は目安を出せない() {
        repository.stored = Optional.of(withoutGuideFields());

        ScreeningGuide guide = service.screeningGuide("A00000001");

        assertThat(guide.level()).isEqualTo(ScreeningLevel.NOT_AVAILABLE);
        assertThat(guide.reason())
                .isEqualTo("目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。");
    }

    /** DB の制約（V5）で起きないが、どれか1つでも null なら計算しない（006 data-model.md 3）。 */
    @ParameterizedTest(name = "{0}番目だけが null")
    @org.junit.jupiter.params.provider.ValueSource(ints = {0, 1, 2})
    void 目安の3項目のどれか1つでもnullなら目安を出せない(int nullIndex) {
        repository.stored =
                Optional.of(
                        new CardApplication(
                                "A00000001",
                                "テスト 太郎",
                                "テスト　タロウ",
                                LocalDate.of(1990, 4, 1),
                                new BigDecimal("450"),
                                "テスト株式会社",
                                "0000000000",
                                nullIndex == 0 ? null : new BigDecimal("50"),
                                nullIndex == 1 ? null : BigDecimal.ZERO,
                                nullIndex == 2 ? null : 3,
                                ApplicationStatus.APPLIED,
                                APPLIED_AT,
                                APPLIED_AT,
                                0));

        assertThat(service.screeningGuide("A00000001").level())
                .isEqualTo(ScreeningLevel.NOT_AVAILABLE);
    }

    @Test
    void ない申込の目安は見つからない() {
        repository.stored = Optional.empty();

        assertThatThrownBy(() -> service.screeningGuide("A99999999"))
                .isInstanceOf(ApplicationNotFoundException.class);
    }

    @Test
    void 目安を出しても状態を変えず履歴も足さない() {
        repository.stored = Optional.of(underReview(1));

        service.screeningGuide("A00000001");

        assertThat(repository.updateCalls).isZero();
        assertThat(repository.insertedHistory).isEmpty();
    }

    /** この機能より前に登録された申込（目安の3項目が null）。 */
    private static CardApplication withoutGuideFields() {
        return new CardApplication(
                "A00000001",
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                null,
                null,
                null,
                ApplicationStatus.APPLIED,
                APPLIED_AT,
                APPLIED_AT,
                0);
    }

    private static CardApplication underReview(int version) {
        return in(ApplicationStatus.UNDER_REVIEW, version);
    }

    private static CardApplication in(ApplicationStatus status, int version) {
        return new CardApplication(
                "A00000001",
                "テスト 太郎",
                "テスト　タロウ",
                LocalDate.of(1990, 4, 1),
                new BigDecimal("450"),
                "テスト株式会社",
                "0000000000",
                new BigDecimal("50"),
                BigDecimal.ZERO,
                3,
                status,
                APPLIED_AT,
                APPLIED_AT,
                version);
    }

    /** 状態の変更で使うメソッドだけを差し替える。DB には触らない。 */
    private static final class StubRepository extends CardApplicationRepository {

        Optional<CardApplication> stored = Optional.empty();
        int updatedRows = 1;
        int updateCalls;
        ApplicationStatus updatedTo;
        int updatedExpectedVersion;
        final List<StatusHistoryEntry> insertedHistory = new ArrayList<>();

        StubRepository() {
            super(null);
        }

        @Override
        public Optional<CardApplication> findByNumber(String applicationNumber) {
            return stored;
        }

        @Override
        public int updateStatus(
                String applicationNumber, ApplicationStatus to, Instant now, int expectedVersion) {
            updateCalls++;
            updatedTo = to;
            updatedExpectedVersion = expectedVersion;
            return updatedRows;
        }

        @Override
        public void insertHistory(String applicationNumber, StatusHistoryEntry entry) {
            insertedHistory.add(entry);
        }

        @Override
        public List<StatusHistoryEntry> findHistory(String applicationNumber) {
            return List.copyOf(insertedHistory);
        }
    }
}
