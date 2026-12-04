package com.example.outven.service;

import com.example.outven.dto.MemberUpdateDTO;
import com.example.outven.entity.Member;
import com.example.outven.repository.MemberRepository;
import com.example.outven.service.security.AccountAccessChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class AdminMemberService {
    private final MemberRepository members;
    private final ApplicationEventPublisher events;

    public AdminMemberService(MemberRepository members, ApplicationEventPublisher events) {
        this.members = members;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Member> listMembers() {
        return members.findAll();
    }

    public void updateLevels(List<MemberUpdateDTO> updates) {
        for (MemberUpdateDTO update : updates) {
            if (update == null || update.getMemberId() == null || update.getLevel() == null
                    || update.getExp() == null || update.getLevel() < 0 || update.getExp() < 0) {
                throw new IllegalArgumentException("회원과 0 이상의 레벨 및 경험치를 입력해주세요.");
            }
            Member member = findMember(update.getMemberId());
            member.setMember_level(update.getLevel().toString());
            member.setMember_exp(update.getExp().toString());
        }
    }

    public void updateRoles(Map<String, String> roles) {
        roles.forEach((id, role) -> {
            if (!"admin".equals(role) && !"user".equals(role)) {
                throw new IllegalArgumentException("지원하지 않는 회원 권한입니다.");
            }
            Member member = findMember(id);
            if (!role.equals(member.getUserRole())) {
                member.setUserRole(role);
                events.publishEvent(new AccountAccessChanged(id));
            }
        });
    }

    public void updateBlacklist(Map<String, String> states) {
        states.forEach((id, state) -> {
            if (!"true".equalsIgnoreCase(state) && !"false".equalsIgnoreCase(state)) {
                throw new IllegalArgumentException("회원 이용 정지 상태를 선택해주세요.");
            }
            Member member = findMember(id);
            boolean blacklist = Boolean.parseBoolean(state);
            if (member.isBlacklist() != blacklist) {
                member.setBlacklist(blacklist);
                events.publishEvent(new AccountAccessChanged(id));
            }
        });
    }

    private Member findMember(String memberId) {
        return members.findForAccountChange(memberId)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다."));
    }
}
