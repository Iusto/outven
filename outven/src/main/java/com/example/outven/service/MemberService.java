package com.example.outven.service;

import com.example.outven.dto.MemberDTO;
import com.example.outven.entity.Member;
import com.example.outven.entity.MemberIdClaim;
import com.example.outven.repository.MemberRepository;
import com.example.outven.repository.PasswordResetRepository;
import com.example.outven.service.security.AccountAccessChanged;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.LocalDate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {
    private final MemberRepository members;
    private final PasswordResetRepository resets;
    private final PasswordEncoder passwords;
    private final EntityManager em;
    private final ApplicationEventPublisher events;

    public MemberService(MemberRepository members, PasswordResetRepository resets,
            PasswordEncoder passwords, EntityManager em, ApplicationEventPublisher events) {
        this.members = members;
        this.resets = resets;
        this.passwords = passwords;
        this.em = em;
        this.events = events;
    }

    public String idsearch(String name, String email) {
        return members.findByMembernameAndEmail(name, email).map(Member::getMemberId).orElse(null);
    }

    static boolean validNewPassword(String password) {
        return password != null && password.length() >= 8 && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Transactional
    public boolean memberModify(String id, String currentPassword, String newPassword, String name,
            String email, String phone, String address) {
        Member member = members.findForAccountChange(id).orElse(null);
        if (member == null || !passwords.matches(currentPassword, member.getPassword())
                || !EmailService.validAddress(email) || name.isBlank()
                || (!email.equals(member.getEmail()) && members.existsByEmail(email))) return false;
        if (!newPassword.isEmpty()) {
            if (!validNewPassword(newPassword)) return false;
            member.setPassword(passwords.encode(newPassword));
        }
        member.setEmail(email);
        member.setPhone(phone);
        member.setAddress(address);
        member.setMembername(name);
        resets.deleteById(id);
        events.publishEvent(new AccountAccessChanged(id));
        return true;
    }

    @Transactional
    public boolean joinMember(MemberDTO dto) {
        if (!validNewPassword(dto.getPassword()) || dto.getMemberId() == null
                || !dto.getMemberId().matches("[A-Za-z0-9]{4,64}") || checkId(dto.getMemberId())
                || !EmailService.validAddress(dto.getEmail()) || members.existsByEmail(dto.getEmail())) return false;
        Member member = new Member();
        member.setMemberId(dto.getMemberId());
        member.setPassword(passwords.encode(dto.getPassword()));
        member.setMembername(dto.getMemberName());
        member.setNickName(dto.getNickName());
        member.setEmail(dto.getEmail());
        member.setPhone(dto.getPhone());
        member.setAddress(dto.getAddress());
        member.setGender(dto.getGender());
        member.setUserRole("user");
        member.setJointime(Date.valueOf(LocalDate.now()));
        LocalDate birth = dto.getBirthDate();
        if (birth == null) birth = LocalDate.of(dto.getYear(), dto.getMonth(), dto.getDay());
        member.setBirth(birth.toString());
        member.setMember_level("1");
        member.setMember_exp("0");
        // Both inserts commit together. The unique author ID claim survives account deletion.
        em.persist(new MemberIdClaim(AccountDigest.hex(dto.getMemberId())));
        em.persist(member);
        em.flush();
        return true;
    }

    public boolean checkEmail(String email) { return members.existsByEmail(email); }
    public boolean checkId(String id) {
        return members.existsById(id) || em.find(MemberIdClaim.class, AccountDigest.hex(id)) != null;
    }
    public boolean checkNick(String nick) { return members.existsByNickName(nick); }

    @Transactional
    public boolean memberLeave(String id, String password) {
        Member member = members.findForAccountChange(id).orElse(null);
        if (member == null || !passwords.matches(password, member.getPassword())) return false;
        String digest = AccountDigest.hex(id);
        if (em.find(MemberIdClaim.class, digest) == null) em.persist(new MemberIdClaim(digest));
        resets.deleteById(id);
        members.delete(member);
        events.publishEvent(new AccountAccessChanged(id));
        return true;
    }

    public Member findMemberOrThrow(String id) {
        return members.findById(id).orElseThrow(() -> new UsernameNotFoundException("존재하지 않는 회원입니다."));
    }
}
