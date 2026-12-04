package com.example.outven.controller;

import com.example.outven.service.security.MemberPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class CurrentMemberAdvice {
    @ModelAttribute("currentMember")
    public MemberPrincipal.Profile currentMember(@AuthenticationPrincipal MemberPrincipal member) {
        return member == null ? null : member.getProfile();
    }
}
