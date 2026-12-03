package com.example.cardpayment.cardapplication.domain;

/**
 * 状態を変えた担当者（ログイン中の担当者。004 data-model.md 2、spec FR-018）。履歴に、担当者のIDと、そのときの担当者名を残す。
 *
 * @param id 担当者のID（staff.id）
 * @param staffName そのときの担当者名
 */
public record Operator(long id, String staffName) {

    /** 担当者名を出さない（research.md R11-1 の4）。 */
    @Override
    public String toString() {
        return "Operator[id=" + id + "]";
    }
}
