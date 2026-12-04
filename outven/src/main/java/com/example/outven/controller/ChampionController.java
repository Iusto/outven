package com.example.outven.controller;

import com.example.outven.service.ChampionService;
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
public class ChampionController {
    private final ChampionService service;

    @GetMapping("/champ_board/championList")
    public String list(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size, Model model) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        model.addAttribute("champions", service.champions(PageRequest.of(page, size)));
        return "champ_board/championList";
    }

    @GetMapping("/champ_board/championView")
    public String view(@RequestParam("champ_code") int champCode,
                       @RequestParam(defaultValue = "1") int pg, Model model) {
        if (pg < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        model.addAttribute("champion", service.champion(champCode));
        model.addAttribute("comments", service.comments(champCode, PageRequest.of(pg - 1, 10)));
        return "champ_board/championView";
    }

    @PostMapping("/champ_board/championRateUpdate")
    public String rate(@RequestParam("champ_code") int champCode,
                       @RequestParam int rate, @AuthenticationPrincipal MemberPrincipal member,
                       RedirectAttributes redirect) {
        if (rate < 1 || rate > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        service.rate(champCode, member.getMemberId(), rate);
        return detail(champCode, redirect);
    }

    @PostMapping({"/champ_board/commentWrite", "/champ_board/recomment"})
    public String comment(@RequestParam("champ_code") int champCode,
                          @RequestParam("champ_comment") String content, @RequestParam(required = false) Integer parent,
                          @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        if (content.isBlank() || content.length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        service.addComment(champCode, member, content.strip(), parent);
        return detail(champCode, redirect);
    }

    private String detail(int champCode, RedirectAttributes redirect) {
        redirect.addAttribute("champ_code", champCode);
        return "redirect:/champ_board/championView";
    }

    @PostMapping("/checkRate")
    @ResponseBody
    public boolean hasRated(@RequestParam("champ_code") int champCode,
                            @AuthenticationPrincipal MemberPrincipal member) {
        return service.hasRated(champCode, member.getMemberId());
    }
}
