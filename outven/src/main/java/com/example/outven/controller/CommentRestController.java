package com.example.outven.controller;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.outven.repository.CommentRecommendRepository;

@RestController
public class CommentRestController {

    @Autowired
    private CommentRecommendRepository commentRecommendRepository;

    @PostMapping("/checkCommentRecommend")
    public boolean checkCommentRecommend(@RequestParam int comment_num,
                                         Principal principal) {
        return commentRecommendRepository.existsByCommentNumAndMemberId(comment_num, principal.getName());
    }
}
