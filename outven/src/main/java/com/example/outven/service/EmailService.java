package com.example.outven.service;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private static final String SIGNUP = EmailService.class.getName() + ".signup";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JavaMailSender sender;

    public EmailService(JavaMailSender sender) {
        this.sender = sender;
    }

    public boolean startSignup(HttpSession session, String email) {
        if (!validAddress(email)) return false;
        var previous = (SignupCode) session.getAttribute(SIGNUP);
        Instant now = Instant.now();
        if (previous != null && now.isBefore(previous.created.plusSeconds(60))) return false;
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        send(email, "[Outven] 회원가입 이메일 인증", "10분 이내에 인증번호를 입력하세요.\n" + code);
        session.setAttribute(SIGNUP, new SignupCode(email, code, now));
        return true;
    }

    static boolean validAddress(String email) {
        return email != null && email.length() <= 254 && email.matches("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[^\\s@,;<>]+");
    }

    public boolean verifySignup(HttpSession session, String email, String code) {
        var challenge = (SignupCode) session.getAttribute(SIGNUP);
        return challenge != null && challenge.verify(email, code);
    }

    public boolean consumeSignup(HttpSession session, String email) {
        var challenge = (SignupCode) session.getAttribute(SIGNUP);
        return challenge != null && challenge.consume(email);
    }

    public void sendResetCode(String email, String code) {
        send(email, "[Outven] 비밀번호 재설정", "15분 이내에 비밀번호 재설정 화면에 아래 코드를 입력하세요.\n" + code);
    }

    private void send(String to, String subject, String text) {
        var message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }

    private static final class SignupCode implements Serializable {
        final String email;
        final String code;
        final Instant created;
        int attempts;
        boolean verified;
        boolean used;

        SignupCode(String email, String code, Instant created) {
            this.email = email;
            this.code = code;
            this.created = created;
        }

        synchronized boolean verify(String address, String submitted) {
            if (used || !email.equals(address) || attempts >= 5 || Instant.now().isAfter(created.plusSeconds(600))) return false;
            attempts++;
            verified = code.equals(submitted);
            return verified;
        }

        synchronized boolean consume(String address) {
            if (used || !verified || !email.equals(address) || Instant.now().isAfter(created.plusSeconds(600))) return false;
            used = true;
            return true;
        }
    }
}
