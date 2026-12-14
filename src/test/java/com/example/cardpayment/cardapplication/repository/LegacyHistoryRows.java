package com.example.cardpayment.cardapplication.repository;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.StatusHistoryEntry;
import java.time.Instant;

/**
 * テストの補助（005 tasks T013、research.md R3・R9）。変更履歴の行を、状態は変えずに直接足す。 004 より前の行（操作した担当者の ID
 * がなく、自己申告の担当者名だけ）を作るのに使う。値はすべて架空のもの。
 */
public final class LegacyHistoryRows {

    private LegacyHistoryRows() {}

    /** staff_id が NULL の、004 より前の形の「申込→審査中」の行を足す。 */
    public static void insertSelfReported(
            CardApplicationRepository repository,
            String applicationNumber,
            String staffName,
            Instant changedAt) {
        repository.insertHistory(
                applicationNumber,
                new StatusHistoryEntry(
                        changedAt,
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.UNDER_REVIEW,
                        staffName,
                        null,
                        null,
                        null));
    }

    /** 担当者の ID つきの「申込→審査中」の行を足す（004 のあとの形）。 */
    public static void insertByStaff(
            CardApplicationRepository repository,
            String applicationNumber,
            long staffId,
            String staffName,
            Instant changedAt) {
        repository.insertHistory(
                applicationNumber,
                new StatusHistoryEntry(
                        changedAt,
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.UNDER_REVIEW,
                        staffName,
                        staffId,
                        null,
                        null));
    }
}
