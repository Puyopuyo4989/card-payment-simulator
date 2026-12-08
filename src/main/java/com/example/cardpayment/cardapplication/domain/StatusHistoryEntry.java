package com.example.cardpayment.cardapplication.domain;

import java.time.Instant;

/**
 * 状態の変更履歴の1行（data-model.md 1.2・5）。
 *
 * @param changedAt 変更日時
 * @param fromStatus 変更前の状態
 * @param toStatus 変更後の状態
 * @param staffName 操作した担当者の名前の写し。この機能の前の行は自己申告（ADR 0014、004 spec FR-020）
 * @param staffId 操作した担当者のID。004 より前の行は null（spec FR-020）
 * @param rejectionReason 否決の理由。否決の行だけにあり、ほかの行は null
 * @param correctionReason 差し戻しの理由。差し戻しの行（承認・否決 → 審査中）だけにあり、ほかの行は null（data-model.md 8）
 */
public record StatusHistoryEntry(
        Instant changedAt,
        ApplicationStatus fromStatus,
        ApplicationStatus toStatus,
        String staffName,
        Long staffId,
        String rejectionReason,
        String correctionReason) {

    /** 担当者名と理由（否決・差し戻し）を出さず、状態の変化だけを出す（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "StatusHistoryEntry[" + fromStatus + " -> " + toStatus + "]";
    }
}
