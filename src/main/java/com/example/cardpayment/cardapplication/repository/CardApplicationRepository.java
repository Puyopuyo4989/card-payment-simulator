package com.example.cardpayment.cardapplication.repository;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.CardApplication;
import com.example.cardpayment.cardapplication.domain.NewCardApplication;
import com.example.cardpayment.cardapplication.domain.StatusCount;
import com.example.cardpayment.cardapplication.domain.StatusHistoryEntry;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * 申込の表を読み書きする（data-model.md 1）。時刻は OffsetDateTime（UTC）にして渡し、読むときに Instant に戻す。 timestamptz
 * は時刻そのものを持つので、DB の接続のタイムゾーンでは値が変わらない（research.md R10）。
 */
@Repository
public class CardApplicationRepository {

    private static final String SELECT_COLUMNS =
            """
            SELECT application_number, name_kanji, name_kana, birth_date, annual_income, employer_name,
                   phone_number, desired_credit_limit, other_monthly_repayment, years_of_service,
                   status, applied_at, updated_at, version
              FROM card_application
            """;

    /** 【Should】1ページの件数（research.md R13。固定）。 */
    public static final int PAGE_SIZE = 20;

    private final JdbcClient jdbcClient;

    public CardApplicationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** 状態「申込」・version 0 で登録し、DB が割り当てた申込番号を返す（spec FR-004）。 */
    public String insert(NewCardApplication application, Instant now) {
        return jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, desired_credit_limit, other_monthly_repayment, years_of_service,
                           status, applied_at, updated_at)
                        VALUES (:nameKanji, :nameKana, :birthDate, :annualIncome, :employerName,
                                :phoneNumber, :desiredCreditLimit, :otherMonthlyRepayment, :yearsOfService,
                                :status, :now, :now)
                        RETURNING application_number
                        """)
                .param("nameKanji", application.nameKanji())
                .param("nameKana", application.nameKana())
                .param("birthDate", application.birthDate())
                .param("annualIncome", application.annualIncome())
                .param("employerName", application.employerName())
                .param("phoneNumber", application.phoneNumber())
                // 006 の3項目。null（この機能より前と同じ形）でも型が決まるよう、型を指定する
                .param("desiredCreditLimit", application.desiredCreditLimit(), Types.NUMERIC)
                .param("otherMonthlyRepayment", application.otherMonthlyRepayment(), Types.NUMERIC)
                .param("yearsOfService", application.yearsOfService(), Types.SMALLINT)
                .param("status", ApplicationStatus.APPLIED.name())
                .param("now", toDb(now))
                .query(String.class)
                .single();
    }

    public Optional<CardApplication> findByNumber(String applicationNumber) {
        return jdbcClient
                .sql(SELECT_COLUMNS + " WHERE application_number = :number")
                .param("number", applicationNumber)
                .query(CardApplicationRepository::toApplication)
                .optional();
    }

    /**
     * 版が expectedVersion のときだけ状態と更新日時を変え、版を1増やす（楽観ロック、research.md R4）。 更新した行の数を返す（0
     * なら、ほかの人が先に変えたか、申込がない）。
     */
    public int updateStatus(
            String applicationNumber, ApplicationStatus to, Instant now, int expectedVersion) {
        return jdbcClient
                .sql(
                        """
                        UPDATE card_application
                           SET status = :status, updated_at = :now, version = version + 1
                         WHERE application_number = :number AND version = :version
                        """)
                .param("status", to.name())
                .param("now", toDb(now))
                .param("number", applicationNumber)
                .param("version", expectedVersion)
                .update();
    }

    /** 履歴に1行足す（spec FR-017）。 */
    public void insertHistory(String applicationNumber, StatusHistoryEntry entry) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name,
                           staff_id, rejection_reason, correction_reason)
                        VALUES (:number, :changedAt, :from, :to, :staffName, :staffId, :reason,
                                :correctionReason)
                        """)
                .param("number", applicationNumber)
                .param("changedAt", toDb(entry.changedAt()))
                .param("from", entry.fromStatus().name())
                .param("to", entry.toStatus().name())
                .param("staffName", entry.staffName())
                .param("staffId", entry.staffId(), java.sql.Types.BIGINT)
                .param("reason", entry.rejectionReason())
                .param("correctionReason", entry.correctionReason())
                .update();
    }

    /** 【Should】キーワードと状態で絞り込み、page ページ目（1から）を返す（research.md R13）。 */
    public CardApplicationSearchResult search(
            Optional<ApplicationStatus> status,
            Optional<String> keyword,
            Optional<Long> staffId,
            int page) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        Map<String, Object> params = new HashMap<>();
        status.ifPresent(s -> {
            where.append(" AND status = :status");
            params.put("status", s.name());
        });
        keyword.ifPresent(k -> {
            where.append(
                    " AND (name_kanji ILIKE :pattern ESCAPE '\\'"
                            + " OR name_kana ILIKE :pattern ESCAPE '\\'"
                            + " OR application_number ILIKE :pattern ESCAPE '\\')");
            params.put("pattern", "%" + escapeLike(k) + "%");
        });
        // 005「担当分のみ」：その担当者が一度でも状態の変更・差し戻しをした申込（spec FR-007）。
        // staff_id が NULL の、004 より前の行は等しくならないので外れる。staff_name は見ない（FR-008、research.md R3）。
        // EXISTS なので、何回操作した申込も1回だけ数える
        staffId.ifPresent(id -> {
            where.append(
                    " AND EXISTS (SELECT 1 FROM card_application_status_history h"
                            + " WHERE h.application_number = card_application.application_number"
                            + " AND h.staff_id = :staffId)");
            params.put("staffId", id);
        });
        long totalItems =
                jdbcClient
                        .sql("SELECT count(*) FROM card_application" + where)
                        .params(params)
                        .query(Long.class)
                        .single();
        List<CardApplication> items =
                jdbcClient
                        .sql(
                                SELECT_COLUMNS
                                        + where
                                        + " ORDER BY applied_at DESC, application_number DESC"
                                        + " LIMIT :limit OFFSET :offset")
                        .params(params)
                        .param("limit", PAGE_SIZE)
                        .param("offset", (long) (page - 1) * PAGE_SIZE)
                        .query(CardApplicationRepository::toApplication)
                        .list();
        return new CardApplicationSearchResult(items, page, totalItems);
    }

    /**
     * すべての申込を状態ごとに数える（005 spec FR-001・FR-002・FR-004）。DB は行のない状態を返さないので、その状態は 0 にし、
     * 状態が進む順（ApplicationStatus の並び）で4つ返す。
     */
    public List<StatusCount> countByStatus() {
        Map<ApplicationStatus, Long> counted = new EnumMap<>(ApplicationStatus.class);
        jdbcClient
                .sql("SELECT status, count(*) AS count FROM card_application GROUP BY status")
                .query((rs, rowNum) ->
                        new StatusCount(
                                ApplicationStatus.valueOf(rs.getString("status")),
                                rs.getLong("count")))
                .list()
                .forEach(row -> counted.put(row.status(), row.count()));
        return Arrays.stream(ApplicationStatus.values())
                .map(status -> new StatusCount(status, counted.getOrDefault(status, 0L)))
                .toList();
    }

    /** LIKE の特別な文字（\・%・_）を、文字そのものとして探すようにエスケープする。 */
    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 申込の変更履歴。変更日時の古い順で、同じ日時なら入れた順（spec FR-018）。 */
    public List<StatusHistoryEntry> findHistory(String applicationNumber) {
        return jdbcClient
                .sql(
                        """
                        SELECT changed_at, from_status, to_status, staff_name, staff_id,
                               rejection_reason, correction_reason
                          FROM card_application_status_history
                         WHERE application_number = :number
                         ORDER BY changed_at, id
                        """)
                .param("number", applicationNumber)
                .query((rs, rowNum) ->
                        new StatusHistoryEntry(
                                fromDb(rs, "changed_at"),
                                ApplicationStatus.valueOf(rs.getString("from_status")),
                                ApplicationStatus.valueOf(rs.getString("to_status")),
                                rs.getString("staff_name"),
                                rs.getObject("staff_id", Long.class),
                                rs.getString("rejection_reason"),
                                rs.getString("correction_reason")))
                .list();
    }

    private static CardApplication toApplication(ResultSet rs, int rowNum) throws SQLException {
        return new CardApplication(
                rs.getString("application_number"),
                rs.getString("name_kanji"),
                rs.getString("name_kana"),
                rs.getObject("birth_date", LocalDate.class),
                rs.getBigDecimal("annual_income"),
                rs.getString("employer_name"),
                rs.getString("phone_number"),
                rs.getBigDecimal("desired_credit_limit"),
                rs.getBigDecimal("other_monthly_repayment"),
                rs.getObject("years_of_service", Integer.class),
                ApplicationStatus.valueOf(rs.getString("status")),
                fromDb(rs, "applied_at"),
                fromDb(rs, "updated_at"),
                rs.getInt("version"));
    }

    private static OffsetDateTime toDb(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant fromDb(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }
}
