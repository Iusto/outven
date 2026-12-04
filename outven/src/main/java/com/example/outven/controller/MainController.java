package com.example.outven.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.outven.entity.Board;
import com.example.outven.service.BoardService;

@Controller
public class MainController {

    @Autowired
    private BoardService boardService;

    // 메인 홈페이지로 이동
    @GetMapping({"/", "/index"})
    public String index(Model model) {

        // 최신 게시글 8개씩 가져오기
        Pageable pageable8 = PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt"));
        Pageable pageable10 = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        Pageable pageable4 = PageRequest.of(0, 4, Sort.by(Sort.Direction.DESC, "createdAt"));

        // 추천 게시판 (추천수 5 이상)
        List<Board> recommendBoard = boardService.getHomeRecommendations(5, pageable8);
        // 이미지 게시판 (최신순 4개)
        List<Board> artBoard = boardService.getHomeCategory("이미지게시판", pageable4);
        // 패치 & 정보 게시판 (최신순 10개)
        List<Board> patchBoard = boardService.getHomeCategory("패치 & 정보 게시판", pageable10);
        // 팁 & 공략 게시판 (최신순 10개)
        List<Board> tipBoard = boardService.getHomeCategory("팁 & 공략 게시판", pageable10);
        // 포지션 게시판 (최신순 10개)
        List<Board> positionBoard = boardService.getHomeCategory("포지션 게시판", pageable10);
        // 사건 & 사고 게시판 (최신순 10개)
        List<Board> accBoard = boardService.getHomeCategory("사건 & 사고 게시판", pageable10);

        // 데이터 공유
        model.addAttribute("recommend_board", recommendBoard);
        model.addAttribute("art_board", artBoard);
        model.addAttribute("patch_board", patchBoard);
        model.addAttribute("tip_board", tipBoard);
        model.addAttribute("position_board", positionBoard);
        model.addAttribute("acc_board", accBoard);

        return "main/index";
    }
}
