package com.example.outven.controller;

import com.example.outven.service.EmailService;
import jakarta.servlet.http.HttpSession;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/email")
public class EmailController {
    private final EmailService emails;

    public EmailController(EmailService emails) {
        this.emails = emails;
    }

    @PostMapping("/sendCode")
    public String sendCode(@RequestParam String email, HttpSession session) {
        try {
            return emails.startSignup(session, email) ? "success" : "fail";
        } catch (MailException unavailable) {
            return "fail";
        }
    }

    @PostMapping("/verifyCode")
    public String verifyCode(@RequestParam String email, @RequestParam String code, HttpSession session) {
        return emails.verifySignup(session, email, code) ? "success" : "fail";
    }
}
