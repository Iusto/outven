package com.example.outven.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ImageBoardController {
    @GetMapping("/board/imageBoardView")
    public String view(@RequestParam("board_num") int boardNum, @RequestParam(defaultValue = "1") int pg,
                       @RequestParam(defaultValue = "0") int comPg, RedirectAttributes redirect) {
        redirect.addAttribute("board_num", boardNum);
        redirect.addAttribute("category", "이미지게시판");
        redirect.addAttribute("page", Math.max(0, pg - 1));
        redirect.addAttribute("comPg", Math.max(0, comPg) + 1);
        return "redirect:/board/view";
    }

    @GetMapping("/board/imageBoardWriteForm")
    public String writeForm(RedirectAttributes redirect) {
        redirect.addAttribute("category", "이미지게시판");
        return "redirect:/board/writeForm";
    }

    @GetMapping("/board/imageBoardModifyForm")
    public String modifyForm(@RequestParam("board_num") int boardNum, RedirectAttributes redirect) {
        redirect.addAttribute("board_num", boardNum);
        return "redirect:/board/modifyForm";
    }
}
