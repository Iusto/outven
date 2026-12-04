package com.example.outven.controller;

import com.example.outven.service.ChampSkinService;
import com.example.outven.service.security.MemberPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class ChampSkinController {
    private final ChampSkinService service;

    @GetMapping("/champ_skin/champSkinList")
    public String list(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size, Model model) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        model.addAttribute("champions", service.champions(PageRequest.of(page, size)));
        return "champ_skin/champSkinList";
    }

    @GetMapping("/champ_skin/champSkinView")
    public String view(@RequestParam("champ_code") int champCode,
                       @RequestParam(value = "skin_code", defaultValue = "0") int skinCode,
                       @RequestParam(defaultValue = "1") int pg, Model model) {
        if (pg < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        model.addAttribute("champion", service.champion(champCode));
        model.addAttribute("skins", service.skins(champCode));
        if (skinCode == 0) return "champ_skin/champSkinView";
        model.addAttribute("skin", service.skin(champCode, skinCode));
        model.addAttribute("comments", service.comments(skinCode, PageRequest.of(pg - 1, 10)));
        return "champ_skin/champSkinView";
    }

    @PostMapping("/champ_skin/skinRateUpdate")
    public String rate(@RequestParam("champ_code") int champCode, @RequestParam("skin_code") int skinCode,
                       @RequestParam int rate, @AuthenticationPrincipal MemberPrincipal member,
                       RedirectAttributes redirect) {
        if (rate < 1 || rate > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        service.rate(champCode, skinCode, member.getMemberId(), rate);
        return detail(champCode, skinCode, redirect);
    }

    @PostMapping({"/champ_skin/skinComWrite", "/champ_skin/recomment"})
    public String comment(@RequestParam("champ_code") int champCode, @RequestParam("skin_code") int skinCode,
                          @RequestParam("champskin_com") String content, @RequestParam(required = false) Integer parent,
                          @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        if (content.isBlank() || content.length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        service.addComment(champCode, skinCode, member, content.strip(), parent);
        return detail(champCode, skinCode, redirect);
    }

    private String detail(int champCode, int skinCode, RedirectAttributes redirect) {
        redirect.addAttribute("champ_code", champCode);
        redirect.addAttribute("skin_code", skinCode);
        return "redirect:/champ_skin/champSkinView";
    }

    @PostMapping("/checkSkinRate")
    @ResponseBody
    public boolean hasRated(@RequestParam("champ_code") int champCode, @RequestParam("skin_code") int skinCode,
                            @AuthenticationPrincipal MemberPrincipal member) {
        return service.hasRated(champCode, skinCode, member.getMemberId());
    }
}
