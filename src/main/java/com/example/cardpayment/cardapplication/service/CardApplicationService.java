package com.example.cardpayment.cardapplication.service;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.domain.Operator;
import com.example.cardpayment.cardapplication.domain.ScreeningGuide;
import com.example.cardpayment.cardapplication.domain.ScreeningLevel;
import com.example.cardpayment.cardapplication.domain.StatusChange;
import com.example.cardpayment.cardapplication.domain.StatusCount;
import com.example.cardpayment.cardapplication.repository.CardApplicationRepository;
import com.example.cardpayment.cardapplication.repository.CardApplicationSearchResult;
import com.example.cardpayment.common.time.BusinessTime;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 申込管理の処理の流れ（data-model.md 4）。トランザクションはここでまとめる。 */
@Service
public class CardApplicationService {

    /** 目安に使う3項目が未登録の申込の理由の文（006 research.md R3 の表）。 */
    private static final String NOT_AVAILABLE_REASON =
            "目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。";

    private final CardApplicationRepository repository;
    private final Clock clock;

    public CardApplicationService(CardApplicationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** 申込を登録し、保存した内容を読み直して返す（spec FR-004）。 */
    @Transactional
    public CardApplication register(NewCardApplication application) {
        String applicationNumber = repository.insert(application, BusinessTime.now(clock));
        return repository.findByNumber(applicationNumber).orElseThrow();
    }

    /**
     * 【Should】キーワードと状態で絞り込んだ一覧の page ページ目（spec FR-012・FR-013、research.md R13）。 staffId
     * があるときは、その担当者が操作した申込だけ（005「担当分のみ」、spec FR-007）。
     */
    @Transactional(readOnly = true)
    public CardApplicationSearchResult search(
            Optional<ApplicationStatus> status,
            Optional<String> keyword,
            Optional<Long> staffId,
            int page) {
        return repository.search(status, keyword, staffId, page);
    }

    /** すべての申込の、状態ごとの件数（005 spec FR-001・FR-002・FR-004）。状態が進む順で4つ。 */
    @Transactional(readOnly = true)
    public List<StatusCount> statusCounts() {
        return repository.countByStatus();
    }

    /**
     * 審査の目安（006 spec FR-001・FR-004）。読むだけで、状態・version・変更履歴を変えない（006 spec FR-005）。
     * 目安に使う3項目がない申込（この機能より前）は、目安を出せない（006 spec エッジケース）。ないときは ApplicationNotFoundException。
     */
    @Transactional(readOnly = true)
    public ScreeningGuide screeningGuide(String applicationNumber) {
        CardApplication application =
                repository
                        .findByNumber(applicationNumber)
                        .orElseThrow(() -> new ApplicationNotFoundException(applicationNumber));
        // 3項目は「全部あるか、全部ないか」（V5 の制約）なので、1つで見分けられるが、念のため3つとも確かめる
        if (application.desiredCreditLimit() == null
                || application.otherMonthlyRepayment() == null
                || application.yearsOfService() == null) {
            return new ScreeningGuide(ScreeningLevel.NOT_AVAILABLE, NOT_AVAILABLE_REASON);
        }
        // 4つの値だけを渡す。氏名・生年月日・電話番号・勤務先名は渡さない（006 spec FR-008）
        return ScreeningGuide.evaluate(
                application.annualIncome(),
                application.desiredCreditLimit(),
                application.otherMonthlyRepayment(),
                application.yearsOfService());
    }

    /** 詳細と変更履歴（spec FR-010）。ないときは ApplicationNotFoundException。 */
    @Transactional(readOnly = true)
    public CardApplicationDetail detail(String applicationNumber) {
        CardApplication application =
                repository
                        .findByNumber(applicationNumber)
                        .orElseThrow(() -> new ApplicationNotFoundException(applicationNumber));
        return new CardApplicationDetail(application, repository.findHistory(applicationNumber));
    }

    /**
     * 状態を変え、履歴に1行足す（data-model.md 4 の 3〜6）。申込がない → 404、版が違う → 409、 許されない遷移 →
     * StatusTransitionException、保存の時点で0行 → 409（トランザクションを戻し、履歴を足さない）。
     */
    @Transactional
    public CardApplicationDetail changeStatus(
            String applicationNumber,
            ApplicationStatus to,
            Operator operator,
            String rejectionReason,
            int version) {
        return apply(
                applicationNumber,
                version,
                (current, now) -> current.changeStatus(to, operator, rejectionReason, now));
    }

    /**
     * 承認・否決の申込を審査中に差し戻し、差し戻しの理由のある履歴を1行足す（data-model.md 8.3、spec FR-027・FR-032）。 申込がない → 404、版が違う →
     * 409、承認・否決でない → StatusTransitionException（NOT_DECIDED）、 保存の時点で0行 → 409。
     */
    @Transactional
    public CardApplicationDetail correct(
            String applicationNumber, Operator operator, String correctionReason, int version) {
        return apply(
                applicationNumber,
                version,
                (current, now) -> current.correct(operator, correctionReason, now));
    }

    /** 状態の変更と差し戻しで共通の流れ：読む → 404 → 版 → ドメイン → 保存（0行なら 409）→ 履歴 → 詳細（research.md R19）。 */
    private CardApplicationDetail apply(
            String applicationNumber,
            int version,
            BiFunction<CardApplication, Instant, StatusChange> operation) {
        CardApplication current =
                repository
                        .findByNumber(applicationNumber)
                        .orElseThrow(() -> new ApplicationNotFoundException(applicationNumber));
        if (current.version() != version) {
            throw new StatusConflictException(applicationNumber);
        }
        StatusChange change = operation.apply(current, BusinessTime.now(clock));
        CardApplication changed = change.application();
        if (repository.updateStatus(
                        applicationNumber, changed.status(), changed.updatedAt(), version)
                == 0) {
            throw new StatusConflictException(applicationNumber);
        }
        repository.insertHistory(applicationNumber, change.history());
        return detail(applicationNumber);
    }
}
