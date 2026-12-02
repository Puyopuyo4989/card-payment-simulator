package com.example.cardpayment.cardapplication.web;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import java.time.Instant;

/**
 * 詳細の history[] の1行（contracts 3・7）。rejectionReason は否決の行だけ、correctionReason は差し戻しの行だけにあり、 ほかは
 * null（項目そのものは返す）。
 */
public record StatusHistoryResponse(
        Instant changedAt,
        ApplicationStatus fromStatus,
        ApplicationStatus toStatus,
        String staffName,
        String rejectionReason,
        String correctionReason) {

    /** 担当者名と理由（否決・差し戻し）を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "StatusHistoryResponse[" + fromStatus + " -> " + toStatus + "]";
    }
}
