package com.example.cardpayment.staff.service;

import com.example.cardpayment.common.web.InputRules;
import com.example.cardpayment.staff.domain.LoggedInStaff;
import com.example.cardpayment.staff.repository.StaffRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * ログインのときに、ログインIDで担当者を探す（004 research.md R8）。ログインIDの前後の空白は取り除く。 SecurityConfig が DB
 * に依存しないよう、別のクラスに置く（plan の「既存のテストで変わるもの」）。
 */
@Service
public class StaffDetailsService implements UserDetailsService {

    private final StaffRepository repository;

    public StaffDetailsService(StaffRepository repository) {
        this.repository = repository;
    }

    @Override
    public LoggedInStaff loadUserByUsername(String loginId) {
        return repository
                .findByLoginId(InputRules.strip(loginId))
                .map(LoggedInStaff::from)
                // メッセージにログインIDを入れない（research.md R13）
                .orElseThrow(() -> new UsernameNotFoundException("担当者が見つかりません"));
    }
}
