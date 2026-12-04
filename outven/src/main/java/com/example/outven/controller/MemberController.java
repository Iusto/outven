package com.example.outven.controller;

import com.example.outven.dto.MemberDTO;
import com.example.outven.service.EmailService;
import com.example.outven.service.MemberService;
import com.example.outven.service.PasswordRecovery;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.time.DateTimeException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class MemberController {
    private final MemberService members;
    private final PasswordRecovery recovery;
    private final EmailService emails;

    public MemberController(MemberService members, PasswordRecovery recovery, EmailService emails) {
        this.members = members;
        this.recovery = recovery;
        this.emails = emails;
    }

    @GetMapping("/loginForm")
    public String loginForm() {
        return "member/loginForm";
    }

    @GetMapping("/joinForm")
    public String joinForm(Principal principal, Model model) {
        if (principal != null) return "redirect:/";
        model.addAttribute("member", new MemberDTO());
        return "member/joinForm";
    }

    @PostMapping("/join")
    public String join(@ModelAttribute MemberDTO member, HttpSession session, RedirectAttributes redirect) {
        if (!emails.consumeSignup(session, member.getEmail())) return "member/joinFail";
        try {
            if (!members.joinMember(member)) return "member/joinFail";
        } catch (DateTimeException | DataIntegrityViolationException | PersistenceException invalid) {
            return "member/joinFail";
        }
        redirect.addFlashAttribute("joinSuccess", true);
        return "redirect:/loginForm";
    }

    @GetMapping({"/membersearch", "/idsearchForm", "/pwsearchForm"})
    public String memberSearch() {
        return "member/memberSearch";
    }

    @PostMapping("/idsearch")
    public String idsearch(@RequestParam String membername, @RequestParam String email, Model model) {
        String id = members.idsearch(membername, email);
        model.addAttribute("message", id == null ? "일치하는 계정을 찾을 수 없습니다." : "회원 아이디는 " + id + "입니다.");
        return "member/memberSearch";
    }

    @PostMapping("/pwsearch")
    public String pwsearch(@RequestParam("member_id") String id, @RequestParam String email, Model model) {
        try {
            recovery.request(id, email);
        } catch (MailException unavailable) {
            // An undelivered challenge rolls back. Keep the public response independent of membership.
        }
        model.addAttribute("memberId", id);
        return "member/pwResetForm";
    }

    @PostMapping("/pwReset")
    public String pwreset(@RequestParam("member_id") String id, @RequestParam String code,
            @RequestParam String password1, @RequestParam String password2, Model model, RedirectAttributes redirect) {
        if (!password1.equals(password2) || !recovery.reset(id, code, password1)) {
            model.addAttribute("memberId", id);
            model.addAttribute("error", "코드의 유효기간과 새 비밀번호를 확인해주세요.");
            return "member/pwResetForm";
        }
        redirect.addFlashAttribute("notice", "비밀번호를 변경했습니다. 다시 로그인해주세요.");
        return "redirect:/loginForm";
    }

    @GetMapping({"/modifyForm", "/memberLeaveForm"})
    public String modifyForm(Principal principal, Model model) {
        model.addAttribute("member", members.findMemberOrThrow(principal.getName()));
        return "member/modifyForm";
    }

    @PostMapping("/modify")
    public String modify(Authentication principal, @RequestParam String currentPassword,
            @RequestParam(defaultValue = "") String password1, @RequestParam String membername,
            @RequestParam String email, @RequestParam String phone, @RequestParam String address,
            HttpServletRequest request, HttpServletResponse response, RedirectAttributes redirect, Model model) {
        if (!members.memberModify(principal.getName(), currentPassword, password1, membername, email, phone, address)) {
            model.addAttribute("error", "현재 비밀번호와 입력값을 확인해주세요.");
            return modifyForm(principal, model);
        }
        endLogin(principal, request, response);
        redirect.addFlashAttribute("notice", "회원정보를 수정했습니다. 다시 로그인해주세요.");
        return "redirect:/loginForm";
    }

    @PostMapping("/memberLeave")
    public String memberLeave(Authentication principal, @RequestParam String password1, HttpServletRequest request, HttpServletResponse response,
            RedirectAttributes redirect, Model model) {
        if (!members.memberLeave(principal.getName(), password1)) {
            model.addAttribute("error", "현재 비밀번호를 확인해주세요.");
            return modifyForm(principal, model);
        }
        endLogin(principal, request, response);
        redirect.addFlashAttribute("notice", "회원 탈퇴를 완료했습니다.");
        return "redirect:/loginForm";
    }

    @GetMapping("/member/checkId")
    @ResponseBody
    public boolean checkId(@RequestParam String id) { return members.checkId(id); }

    @GetMapping("/member/checkEmail")
    @ResponseBody
    public boolean checkEmail(@RequestParam String email) { return members.checkEmail(email); }

    @GetMapping("/member/checkNickName")
    @ResponseBody
    public boolean checkNickName(@RequestParam String nickName) { return members.checkNick(nickName); }

    private static void endLogin(Authentication principal, HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, principal);
        new CookieClearingLogoutHandler("remember-me").logout(request, response, principal);
    }
}
