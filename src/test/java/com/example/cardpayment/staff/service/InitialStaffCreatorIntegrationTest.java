package com.example.cardpayment.staff.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.domain.Staff;
import com.example.cardpayment.staff.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 起動のときに最初の担当者が1人だけ作られ、もう一度動いても増えも変わりもしない（004 spec FR-014・SC-005）。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@Import(TestcontainersConfiguration.class)
class InitialStaffCreatorIntegrationTest {

    @Autowired private InitialStaffCreator creator;
    @Autowired private StaffRepository repository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void 起動したあとテストの担当者が1人いる() {
        Staff staff = repository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow();

        assertThat(repository.count()).isEqualTo(1);
        assertThat(staff.staffName()).isEqualTo(TestStaff.NAME);
        assertThat(passwordEncoder.matches(TestStaff.PASSWORD, staff.passwordHash())).isTrue();
    }

    @Test
    void もう一度動いても1人のままでハッシュも変わらない() {
        String before = repository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().passwordHash();

        creator.run(new DefaultApplicationArguments());

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findByLoginId(TestStaff.LOGIN_ID).orElseThrow().passwordHash())
                .isEqualTo(before);
    }
}
