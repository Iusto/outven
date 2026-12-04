package com.example.outven.service.security;

import com.example.outven.entity.Member;
import org.springframework.security.core.userdetails.User;

import java.io.Serializable;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public final class MemberPrincipal extends User {
    public record Profile(String memberId, String nickName, String userRole, String level, String exp)
            implements Serializable { }

    private final Profile profile;

    MemberPrincipal(Member member) {
        super(member.getMemberId(), member.getPassword(), true, true, true, !member.isBlacklist(),
                List.of(new SimpleGrantedAuthority("admin".equalsIgnoreCase(member.getUserRole()) ? "ROLE_ADMIN" : "ROLE_USER")));
        profile = new Profile(member.getMemberId(), member.getNickName(), member.getUserRole(),
                member.getMember_level(), member.getMember_exp());
    }

    public String getMemberId() {
        return getUsername();
    }

    public String getNickName() {
        return profile.nickName();
    }

    public Profile getProfile() {
        return profile;
    }
}
