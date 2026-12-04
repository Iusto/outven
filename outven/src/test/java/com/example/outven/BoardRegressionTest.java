package com.example.outven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.example.outven.entity.Board;
import com.example.outven.entity.Board_comment;
import com.example.outven.repository.BoardCommentRepository;
import com.example.outven.repository.BoardRepository;
import com.example.outven.service.BoardService;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class BoardRegressionTest {
    @Autowired BoardRepository boards;
    @Autowired BoardCommentRepository comments;
    @Autowired BoardService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    private Board post(String category, String title, String content, int votes) {
        Board board = new Board();
        board.setBoardCategory(category);
        board.setBoardTitle(title);
        board.setBoardContent(content);
        board.setMemberId("fixture-author");
        board.setBoardRecommend(votes);
        return boards.saveAndFlush(board);
    }

    @Test
    @Transactional
    void populatedHomeRendersRecommendationsImagesAndWorkingDetailLinks() throws Exception {
        Board post = post("패치 & 정보 게시판", "fixture-patch-news", "content", 12);
        Board image = post("팬아트/카툰 게시판", "fixture-art", "image", 0);

        String html = mvc.perform(get("/")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("fixture-patch-news", "fixture-art", "/board/view?board_num=" + post.getBoardNum(),
                "/board/view?board_num=" + image.getBoardNum()).doesNotContain("/storage/null");
        String detail = mvc.perform(get("/board/view").param("board_num", String.valueOf(post.getBoardNum()))
                        .param("category", post.getBoardCategory()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(detail).contains("fixture-patch-news");
        String searchHtml = mvc.perform(get("/mainSearch").param("keyword", "fixture-patch-news"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(searchHtml).contains("/board/boardMainSearchView?board_num=" + post.getBoardNum());
        String fromSearch = mvc.perform(get("/board/boardMainSearchView").param("board_num", String.valueOf(post.getBoardNum()))
                        .param("keyword", "fixture-patch-news"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(fromSearch).contains("fixture-patch-news", "/mainSearch?keyword=fixture-patch-news");
    }

    @Test
    @Transactional
    void titleAndContentSearchKeepsResultsAndPageTotalsInsideSelectedBoard() throws Exception {
        String category = "자유 게시판";
        String keyword = "find_%_literal";
        Board titleMatch = post(category, keyword, "different body", 0);
        Board contentMatch = post("자유게시판", "another title", keyword, 0);
        contentMatch.setDetailCategory("detail");
        post("패치 & 정보 게시판", keyword, keyword, 0);
        post(category, "find-22-literal", "different body", 0);

        var firstPage = PageRequest.of(0, 1, Sort.by("boardNum"));
        var first = service.searchByTitleOrContentAndCategory(keyword, category, firstPage);
        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(first.getTotalPages()).isEqualTo(2);
        assertThat(first.getContent()).extracting(Board::getBoardNum).containsExactly(titleMatch.getBoardNum());
        assertThat(service.searchByTitleOrContentAndCategory(keyword, category, firstPage.next()).getContent())
                .extracting(Board::getBoardNum).containsExactly(contentMatch.getBoardNum());
        assertThat(service.searchByTitleAndCategory(keyword, category, firstPage).getContent())
                .extracting(Board::getBoardNum).containsExactly(titleMatch.getBoardNum());
        assertThat(service.getBoardCount(category)).isEqualTo(3);
        assertThat(service.getDetailCount(category, "detail")).isOne();
        assertThat(service.getBoardsByCategoryAndDetail(category, "detail", firstPage).getContent())
                .extracting(Board::getBoardNum).containsExactly(contentMatch.getBoardNum());
        String html = mvc.perform(get("/board/freeBoardList").param("name", "subjcont").param("keyword", keyword))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("/board/freeBoardList", "another title");
    }

    @Test
    void concurrentRecommendationsCountEachMemberExactlyOnceAndPreserveRetries() throws Exception {
        Board_comment comment = new Board_comment();
        comment.setComment_content("fixture");
        int id = comments.saveAndFlush(comment).getComment_num();
        List<String> members = List.of("a", "a", "a", "b", "b", "c");
        ExecutorService executor = Executors.newFixedThreadPool(members.size());
        CountDownLatch ready = new CountDownLatch(members.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (String member : members) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return service.recommendComment(id, member);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int inserted = 0;
            for (Future<Boolean> result : results) {
                if (result.get(20, TimeUnit.SECONDS)) inserted++;
            }
            assertThat(inserted).isEqualTo(3);
            assertThat(service.recommendComment(id, "a")).isFalse();
            assertThat(jdbc.queryForObject("select count(*) from commentrecommend where commentnum=?", Integer.class, id))
                    .isEqualTo(3);
            assertThat(comments.findById(id).orElseThrow().getRecommend()).isEqualTo(3);
            assertThat(service.deleteComment(id)).isTrue();
            assertThat(service.recommendComment(id, "a")).isFalse();
            assertThat(jdbc.queryForObject("select count(*) from commentrecommend where commentnum=?", Integer.class, id))
                    .isZero();
        } finally {
            start.countDown();
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
            jdbc.update("delete from commentrecommend where commentnum=?", id);
            comments.deleteById(id);
        }
    }
}
