package com.example.outven;

import com.example.outven.entity.Board;
import com.example.outven.entity.Board_comment;
import com.example.outven.entity.CommentRecommend;
import com.example.outven.repository.BoardCommentRepository;
import com.example.outven.repository.BoardRepository;
import com.example.outven.repository.CommentRecommendRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BoardPersistenceTest {
    @Autowired BoardRepository boards;
    @Autowired BoardCommentRepository comments;
    @Autowired CommentRecommendRepository recommendations;
    @Autowired EntityManager em;

    @Test
    void roundTripsBoardCommentAndGeneratedRecommendationIds() {
        Board board = new Board();
        board.setBoardTitle("synthetic board");
        boards.saveAndFlush(board);
        Board_comment comment = new Board_comment();
        comment.setBoardNum(board.getBoardNum());
        comment.setComment_content("synthetic comment");
        comments.saveAndFlush(comment);
        CommentRecommend vote = new CommentRecommend(comment.getComment_num(), "fixture-member");
        recommendations.saveAndFlush(vote);
        assertThat(board.getBoardNum()).isPositive();
        assertThat(comment.getComment_num()).isPositive();
        assertThat(vote.getId()).isPositive();

        em.clear();
        Board storedBoard = boards.findById(board.getBoardNum()).orElseThrow();
        Board_comment storedComment = comments.findById(comment.getComment_num()).orElseThrow();
        assertThat(storedComment.getBoardNum()).isEqualTo(storedBoard.getBoardNum());
        storedBoard.setBoardTitle("updated board");
        storedComment.setComment_content("updated comment");
        em.flush();
        em.clear();
        assertThat(boards.findById(board.getBoardNum()).orElseThrow().getBoardTitle()).isEqualTo("updated board");
        assertThat(comments.findById(comment.getComment_num()).orElseThrow().getComment_content()).isEqualTo("updated comment");
        recommendations.deleteById(vote.getId());
        comments.deleteById(comment.getComment_num());
        boards.deleteById(board.getBoardNum());
        em.flush();
        em.clear();
        assertThat(recommendations.findById(vote.getId())).isEmpty();
        assertThat(comments.findById(comment.getComment_num())).isEmpty();
        assertThat(boards.findById(board.getBoardNum())).isEmpty();
    }
}
