package com.example.cardpayment.cardapplication;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaff;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import com.example.cardpayment.staff.web.StaffAuthentication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * 履歴が多いときの速さ（005 research.md R4-1、spec SC-004、tasks T023）。データを入れるのに時間がかかるので、 ふだんの verify
 * では動かさない。流し方：{@code ./mvnw test -Dtest=StaffFilterPerformanceTest -Dperf=true}。
 * 値はすべて架空のもの。ログには件数と時間だけを出し、個人情報は出さない。
 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@EnabledIfSystemProperty(named = "perf", matches = "true")
class StaffFilterPerformanceTest {

    private static final Logger LOG = LoggerFactory.getLogger(StaffFilterPerformanceTest.class);
    private static final int APPLICATIONS = 2_000;

    /** 1件の申込につく履歴の行（担当者A・担当者B・004 より前の行を順に混ぜる）。2,000 × 5 = 1万行。 */
    private static final int HISTORY_PER_APPLICATION = 5;

    private static final long LIMIT_MILLIS = 1_000;
    private static final int RUNS = 3;

    @Autowired private MockMvcTester mvc;
    @Autowired private JdbcClient jdbcClient;
    @Autowired private StaffRepository staffRepository;

    @BeforeEach
    void setUp() {
        CardApplicationTables.clear(jdbcClient);
    }

    @AfterEach
    void cleanUp() {
        StaffAuthentication.deleteTestStaffB(jdbcClient);
    }

    @Test
    void 履歴1万行でも件数と担当分のみの一覧はそれぞれ1秒以内に返る() {
        long staffA = staffRepository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().id();
        long staffB = StaffAuthentication.ensureTestStaffB(staffRepository, jdbcClient).id();
        insertData(staffA, staffB);
        long applications =
                jdbcClient.sql("SELECT count(*) FROM card_application").query(Long.class).single();
        long histories =
                jdbcClient
                        .sql("SELECT count(*) FROM card_application_status_history")
                        .query(Long.class)
                        .single();
        assertThat(applications).isEqualTo(APPLICATIONS);
        assertThat(histories).isEqualTo((long) APPLICATIONS * HISTORY_PER_APPLICATION);

        long[] counts = measure("/api/card-applications/status-counts");
        long[] mine = measure("/api/card-applications?mine=true");

        LOG.info(
                "速さの測定（005 R4-1）：申込 {} 件・変更履歴 {} 行。件数の API {} ms、担当分のみの一覧 {} ms（それぞれ {} 回）",
                applications,
                histories,
                java.util.Arrays.toString(counts),
                java.util.Arrays.toString(mine),
                RUNS);
        assertThat(java.util.Arrays.stream(counts).max().orElseThrow()).isLessThan(LIMIT_MILLIS);
        assertThat(java.util.Arrays.stream(mine).max().orElseThrow()).isLessThan(LIMIT_MILLIS);
    }

    /** 1回呼んで温めてから、RUNS 回の時間（ミリ秒）を測る。 */
    private long[] measure(String uri) {
        call(uri);
        long[] millis = new long[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            call(uri);
            millis[i] = (System.nanoTime() - start) / 1_000_000;
        }
        return millis;
    }

    private void call(String uri) {
        var result = mvc.get().uri(uri).with(asTestStaff(staffRepository)).exchange();
        assertThat(result).hasStatus(HttpStatus.OK);
    }

    /** 架空の申込 2,000 件（状態は4つを順に）と、1件に5行の履歴（担当者A・担当者B・004 より前の行を順に）を、 DB の中でまとめて入れる。 */
    private void insertData(long staffA, long staffB) {
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application
                          (name_kanji, name_kana, birth_date, annual_income, employer_name,
                           phone_number, status, applied_at, updated_at)
                        SELECT 'テスト 太郎', 'テスト　タロウ', DATE '1990-04-01', 450, 'テスト株式会社',
                               '0000000000',
                               (ARRAY['APPLIED','UNDER_REVIEW','APPROVED','REJECTED'])[1 + i % 4],
                               TIMESTAMPTZ '2026-12-11 01:30:00+00' + i * INTERVAL '1 minute',
                               TIMESTAMPTZ '2026-12-11 01:30:00+00' + i * INTERVAL '1 minute'
                          FROM generate_series(1, :count) AS i
                        """)
                .param("count", APPLICATIONS)
                .update();
        jdbcClient
                .sql(
                        """
                        INSERT INTO card_application_status_history
                          (application_number, changed_at, from_status, to_status, staff_name, staff_id)
                        SELECT a.application_number, a.applied_at, 'APPLIED', 'UNDER_REVIEW',
                               CASE j % 3 WHEN 0 THEN :nameA WHEN 1 THEN :nameB ELSE :nameA END,
                               CASE j % 3 WHEN 0 THEN :staffA WHEN 1 THEN :staffB ELSE NULL END
                          FROM card_application a
                          CROSS JOIN generate_series(1, :perApplication) AS j
                        """)
                .param("nameA", TestStaff.NAME)
                .param("nameB", TestStaff.NAME_B)
                .param("staffA", staffA)
                .param("staffB", staffB)
                .param("perApplication", HISTORY_PER_APPLICATION)
                .update();
    }
}
