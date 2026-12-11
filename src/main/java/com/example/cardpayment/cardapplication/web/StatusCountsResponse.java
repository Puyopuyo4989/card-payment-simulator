package com.example.cardpayment.cardapplication.web;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.cardapplication.domain.StatusCount;
import java.util.List;

/**
 * 状態ごとの件数（005 contracts 1）。4つの状態を、状態が進む順で返す。0件の状態も入れる。数と状態だけで、個人情報は入れない。
 *
 * @param counts 状態ごとの件数
 */
public record StatusCountsResponse(List<Item> counts) {

    /**
     * 1つの状態の件数。
     *
     * @param status 状態
     * @param count 件数
     */
    public record Item(ApplicationStatus status, long count) {}

    static StatusCountsResponse from(List<StatusCount> counts) {
        return new StatusCountsResponse(
                counts.stream().map(c -> new Item(c.status(), c.count())).toList());
    }
}
