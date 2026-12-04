package com.example.outven.controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.outven.dto.PageInfo;
import com.example.outven.entity.Board;
import com.example.outven.service.BoardService;

@Controller
public class SearchController {

    @Autowired
    BoardService boardService;

    @GetMapping("/mainSearch")
    public String BoardSearch(@RequestParam(name = "keyword", defaultValue = "") String keyword,
                               @RequestParam(name = "page", defaultValue = "0") int page,
                               Model model) {

        Pageable pageable = PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "boardNum"));

        Page<Board> boardPage = boardService.searchByTitle(keyword, pageable);

        int totalPages = boardPage.getTotalPages();
        int currentPage = boardPage.getNumber(); // 여기서는 0부터 시작 (주의)
        int startPage = Math.max(currentPage - 2, 0);
        int endPage = Math.min(currentPage + 2, totalPages - 1);

        List<Integer> pageNumbers = new ArrayList<>();
        for (int i = startPage; i <= endPage; i++) {
            pageNumbers.add(i);
        }

        PageInfo pageInfo = new PageInfo(currentPage, totalPages, pageNumbers); // 🔥 추가

        model.addAttribute("page", boardPage);
        model.addAttribute("pageInfo", pageInfo); // 🔥 추가
        model.addAttribute("keyword", keyword);

        return "board/BoardMainSearchList";
    }


    @GetMapping("/board/boardMainSearchView")
    public String boardMainSearchView(@RequestParam int board_num, @RequestParam(defaultValue = "0") int pg,
                                      @RequestParam(defaultValue = "") String keyword, Model model, Principal principal) {
        boardService.updateHit(board_num);
        Board board = boardService.boardView(board_num);

        model.addAttribute("board", board);
        model.addAttribute("pg", pg);
        model.addAttribute("board_num", board_num);
        model.addAttribute("keyword", keyword);
        model.addAttribute("isMemId", principal != null && principal.getName().equals(board.getMemberId()));

        return "board/BoardMainSearchView";
    }
}
