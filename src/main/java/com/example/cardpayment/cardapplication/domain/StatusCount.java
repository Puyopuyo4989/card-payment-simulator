package com.example.cardpayment.cardapplication.domain;

/**
 * ある状態の申込の件数（005 data-model.md 2、spec FR-001）。件数で、金額ではない。
 *
 * @param status 状態
 * @param count その状態の申込の件数（0以上）
 */
public record StatusCount(ApplicationStatus status, long count) {}
