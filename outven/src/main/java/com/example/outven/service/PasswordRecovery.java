package com.example.outven.service;

import com.example.outven.entity.Member;
import com.example.outven.entity.PasswordReset;
import com.example.outven.repository.MemberRepository;
import com.example.outven.repository.PasswordResetRepository;
import com.example.outven.service.security.AccountAccessChanged;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordRecovery {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int VALID_MINUTES = 15;
    private final MemberRepository members;
    private final PasswordResetRepository resets;
    private final PasswordEncoder passwords;
    private final EmailService emails;
    private final ApplicationEventPublisher events;

    public PasswordRecovery(MemberRepository members, PasswordResetRepository resets,
            PasswordEncoder passwords, EmailService emails, ApplicationEventPublisher events) {
        this.members = members;
        this.resets = resets;
        this.passwords = passwords;
        this.emails = emails;
        this.events = events;
    }

    @Transactional
    public void request(String id, String email) {
        Member member = members.findForAccountChange(id).orElse(null);
        if (member == null || member.getEmail() == null || !member.getEmail().equals(email)) return;
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        PasswordReset previous = resets.findById(id).orElse(null);
        if (previous != null && now.isBefore(previous.getExpiresAt().minusMinutes(VALID_MINUTES).plusSeconds(60))) return;

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        resets.save(new PasswordReset(id, AccountDigest.hex(code), now.plusMinutes(VALID_MINUTES)));
        emails.sendResetCode(member.getEmail(), code);
    }

    @Transactional
    public boolean reset(String id, String code, String password) {
        if (code == null || code.length() != 43 || !MemberService.validNewPassword(password)) return false;
        Member member = members.findForAccountChange(id).orElse(null);
        if (member == null) return false;
        PasswordReset reset = resets.findById(id).orElse(null);
        if (reset == null || !reset.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))
                || !MessageDigest.isEqual(HexFormat.of().parseHex(reset.getTokenDigest()), AccountDigest.sha256(code))) return false;
        member.setPassword(passwords.encode(password));
        resets.delete(reset);
        events.publishEvent(new AccountAccessChanged(id));
        return true;
    }

}
