package com.example.cardpayment.staff.web;

import static com.example.cardpayment.staff.web.StaffAuthentication.asTestStaffB;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.cardpayment.CardPaymentSimulatorApplication;
import com.example.cardpayment.TestcontainersConfiguration;
import com.example.cardpayment.staff.TestStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** テストの補助の確かめ（005 tasks T013）：2人目の架空の担当者でログインした状態を作れること。 */
@SpringBootTest(classes = CardPaymentSimulatorApplication.class)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TestStaffBAuthenticationTest {

    @Autowired private MockMvcTester mvc;
    @Autowired private StaffRepository staffRepository;
    @Autowired private JdbcClient jdbcClient;

    @AfterEach
    void deleteStaffB() {
        StaffAuthentication.deleteTestStaffB(jdbcClient);
    }

    @Test
    void 二人目の担当者でログインした状態になり何回呼んでも行は1行だけ() {
        for (int i = 0; i < 2; i++) {
            var result =
                    mvc.get()
                            .uri("/api/auth/me")
                            .with(asTestStaffB(staffRepository, jdbcClient))
                            .exchange();

            assertThat(result).hasStatus(HttpStatus.OK);
            assertThat(result).bodyJson().extractingPath("$.staffName").isEqualTo(TestStaff.NAME_B);
        }
        long rows =
                jdbcClient
                        .sql("SELECT count(*) FROM staff WHERE login_id = :loginId")
                        .param("loginId", TestStaff.LOGIN_ID_B)
                        .query(Long.class)
                        .single();
        assertThat(rows).isEqualTo(1);
    }
}
