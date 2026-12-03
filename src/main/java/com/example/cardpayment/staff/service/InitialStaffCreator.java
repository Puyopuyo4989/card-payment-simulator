package com.example.cardpayment.staff.service;

import com.example.cardpayment.staff.domain.InitialStaffSettings;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 起動のときに、担当者が1人もいなければ、最初の担当者を作る（004 spec FR-014・FR-015、research.md R10）。
 *
 * <p>1人以上いるときは、値を読まず、確かめもしない（再起動で重複も上書きもしない）。 0人で値がない・誤りのときは、例外を投げて起動を止める。
 * ログと例外のメッセージには、項目の名前だけを出し、値は出さない。
 */
@Component
@EnableConfigurationProperties(InitialStaffProperties.class)
public class InitialStaffCreator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialStaffCreator.class);

    private final StaffStore store;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final InitialStaffProperties properties;

    public InitialStaffCreator(
            StaffStore store,
            PasswordEncoder passwordEncoder,
            Clock clock,
            InitialStaffProperties properties) {
        this.store = store;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (store.count() > 0) {
            return;
        }
        InitialStaffSettings settings =
                InitialStaffSettings.of(
                        properties.loginId(), properties.name(), properties.password());
        store.insert(
                settings.loginId(),
                settings.staffName(),
                passwordEncoder.encode(settings.password()),
                clock.instant());
        log.info("最初の担当者を作りました");
    }
}
