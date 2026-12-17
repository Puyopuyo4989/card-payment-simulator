package com.example.cardpayment.cardapplication.domain;

/**
 * 審査の目安の段階（006 spec FR-004、data-model.md 3）。画面の名前は「よさそう」「要注意」「きびしい」。 NOT_AVAILABLE
 * は、目安に使う3項目が未登録で、目安を出せないとき（006 spec エッジケース）。
 */
public enum ScreeningLevel {
    GOOD,
    CAUTION,
    DIFFICULT,
    NOT_AVAILABLE
}
