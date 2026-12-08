package com.example.cardpayment.staff.repository;

import com.example.cardpayment.staff.domain.Staff;
import com.example.cardpayment.staff.service.StaffStore;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** 担当者の表を読み書きする（004 data-model.md 1.1）。この機能のコードは、行を足すだけで、変えも消しもしない。 */
@Repository
public class StaffRepository implements StaffStore {

    private final JdbcClient jdbcClient;

    public StaffRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public long count() {
        return jdbcClient.sql("SELECT count(*) FROM staff").query(Long.class).single();
    }

    /** 担当者を足す。作った日時は、DB の精度（マイクロ秒）に切り捨てて渡す（四捨五入されないように）。 */
    @Override
    public void insert(String loginId, String staffName, String passwordHash, Instant createdAt) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO staff (login_id, staff_name, password_hash, created_at)
                        VALUES (:loginId, :staffName, :passwordHash, :createdAt)
                        """)
                .param("loginId", loginId)
                .param("staffName", staffName)
                .param("passwordHash", passwordHash)
                .param(
                        "createdAt",
                        OffsetDateTime.ofInstant(
                                createdAt.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC))
                .update();
    }

    /** ログインIDで探す。大文字・小文字を区別する。 */
    public Optional<Staff> findByLoginId(String loginId) {
        return jdbcClient
                .sql(
                        "SELECT id, login_id, staff_name, password_hash FROM staff WHERE login_id = :loginId")
                .param("loginId", loginId)
                .query((rs, rowNum) ->
                        new Staff(
                                rs.getLong("id"),
                                rs.getString("login_id"),
                                rs.getString("staff_name"),
                                rs.getString("password_hash")))
                .optional();
    }
}
