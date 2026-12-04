package com.example.outven;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.example.outven.entity.Board;
import com.example.outven.repository.BoardRepository;
import com.example.outven.service.BoardService;

import jakarta.persistence.EntityManager;

@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.show-sql=false",
        "logging.level.org.hibernate.orm.metrics=OFF"
})
@ActiveProfiles("test")
class HomeBoardQueryTest {
    private static final List<String> CATEGORIES = List.of("이미지게시판", "패치 & 정보 게시판", "팁 & 공략 게시판",
            "포지션 게시판", "사건 & 사고 게시판");
    private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "createdAt");
    private static final int WARMUPS = 10;
    private static final int SAMPLES = 40;

    @Autowired BoardService service;
    @Autowired BoardRepository boards;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    @Test
    @Transactional
    void fullHomePanelsReturnIdenticalPostsWithSixFewerStatements() {
        List<Object[]> posts = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            posts.add(new Object[] {CATEGORIES.get(i % CATEGORIES.size()), "fixture-author", "fixture-" + i,
                    i % 11, Timestamp.valueOf(LocalDateTime.of(2025, 1, 1, 0, 0).plusSeconds(i))});
        }
        jdbc.batchUpdate("""
                insert into board (boardnum,boardcategory,memberid,boardtitle,boardrecommend,
                                   createdat,boardhit,boardreportcount)
                values (board_sequence_generator.nextval,?,?,?,?,?,0,0)
                """, posts);

        Statistics stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long[] beforeMicros = new long[SAMPLES], afterMicros = new long[SAMPLES];
        for (int i = 0; i < WARMUPS + SAMPLES; i++) {
            boolean baselineFirst = i % 2 == 0;
            Sample first = readPanels(baselineFirst, stats);
            Sample second = readPanels(!baselineFirst, stats);
            Sample baseline = baselineFirst ? first : second;
            Sample improved = baselineFirst ? second : first;
            assertThat(baseline.posts).hasSize(52).isEqualTo(improved.posts);
            assertThat(baseline.statements).isEqualTo(12);
            assertThat(improved.statements).isEqualTo(6);
            if (i >= WARMUPS) {
                beforeMicros[i - WARMUPS] = baseline.micros;
                afterMicros[i - WARMUPS] = improved.micros;
            }
        }
        System.out.printf("HOME_QUERY rows=500 warmups=%d samples=%d beforeSQL=12 afterSQL=6 "
                + "beforeP50us=%d beforeP95us=%d afterP50us=%d afterP95us=%d%n",
                WARMUPS, SAMPLES, percentile(beforeMicros, .5), percentile(beforeMicros, .95),
                percentile(afterMicros, .5), percentile(afterMicros, .95));
        System.out.println("before_us=" + Arrays.toString(beforeMicros));
        System.out.println("after_us=" + Arrays.toString(afterMicros));
    }

    private Sample readPanels(boolean withPageTotals, Statistics stats) {
        em.clear();
        long previousStatements = stats.getPrepareStatementCount();
        long start = System.nanoTime();
        List<Board> posts = new ArrayList<>();
        PageRequest topEight = PageRequest.of(0, 8, NEWEST);
        posts.addAll(withPageTotals ? service.getRecommendedBoards(5, topEight).getContent()
                : service.getHomeRecommendations(5, topEight));
        for (int i = 0; i < CATEGORIES.size(); i++) {
            PageRequest page = PageRequest.of(0, i == 0 ? 4 : 10, NEWEST);
            String category = CATEGORIES.get(i);
            posts.addAll(withPageTotals ? boards.findByBoardCategory(category, page).getContent()
                    : service.getHomeCategory(category, page));
        }
        long duration = (System.nanoTime() - start) / 1000;
        return new Sample(duration, stats.getPrepareStatementCount() - previousStatements,
                posts.stream().map(Board::getBoardNum).toList());
    }

    private static long percentile(long[] values, double fraction) {
        return Arrays.stream(values).sorted().toArray()[(int) Math.ceil(values.length * fraction) - 1];
    }

    private record Sample(long micros, long statements, List<Integer> posts) {}
}
