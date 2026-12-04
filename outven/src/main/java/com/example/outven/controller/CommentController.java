package com.example.outven.controller;

import com.example.outven.entity.Board_comment;
import com.example.outven.service.security.MemberPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.AccessDeniedException;
import com.example.outven.service.BoardService;

import java.time.LocalDateTime;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.*;

@Controller
public class CommentController {

    @Autowired
    private BoardService boardService;

    @PostMapping("/board/commentWrite")
    public String commentWrite(@RequestParam int board_num,
                               @RequestParam String comment_content,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(required = false) Integer parent_comment_num,
                               @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        String boardCategory = boardService.boardView(board_num).getBoardCategory();
        Board_comment comment = new Board_comment();
        
        if (parent_comment_num != null) {
            comment.setParentCommentNum(parent_comment_num);
        }
        
        comment.setBoardNum(board_num);
        comment.setComment_content(comment_content);
        comment.setMember_id(member.getMemberId());
        comment.setNick_name(member.getNickName());
        comment.setCommentLogtime(LocalDateTime.now());

        if (!boardService.saveComment(comment)) throw new IllegalStateException("댓글을 저장하지 못했습니다.");

        return redirectToBoard(board_num, boardCategory, page, redirect);
    }
    
    @PostMapping("/board/commentDelete")
    public String commentDelete(@RequestParam int comment_num,
                                @RequestParam int board_num,
                                @RequestParam String category,
                                @RequestParam(defaultValue = "0") int page,
                                @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        if (!boardService.isCommentAuthor(comment_num, member.getMemberId())) {
            throw new AccessDeniedException("본인의 댓글만 삭제할 수 있습니다.");
        }
        if (!boardService.deleteComment(comment_num)) throw new IllegalStateException("댓글을 삭제하지 못했습니다.");
        return redirectToBoard(board_num, category, page, redirect);
    }

    private String redirectToBoard(int boardNum, String category, int page, RedirectAttributes redirect) {
        redirect.addAttribute("board_num", boardNum);
        redirect.addAttribute("category", category);
        redirect.addAttribute("page", page);
        return "redirect:/board/view";
    }

    @PostMapping("/board/commentRecommend")
    public String recommendComment(@RequestParam int comment_num,
                                   @RequestParam int board_num,
                                   @RequestParam String category,
                                   @RequestParam(defaultValue = "0") int page,
                                   Principal principal,
                                   RedirectAttributes redirect) {
        boolean added = boardService.recommendComment(comment_num, principal.getName());
        if (!added) {
            redirect.addFlashAttribute("recommendMessage", "추천이 추가되지 않았습니다.");
        }
        return redirectToBoard(board_num, category, page, redirect);
    }

}
