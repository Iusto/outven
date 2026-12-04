package com.example.outven;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

import java.util.ArrayList;
import java.util.List;

import com.example.outven.entity.Board;
import com.example.outven.repository.BoardRepository;

@SpringBootApplication
public class OutvenApplication extends SpringBootServletInitializer {
	
	@Bean
	@Profile("demo")
	CommandLineRunner init(BoardRepository boardRepository) {
	    return args -> {
	        if (boardRepository.count() == 0) {
	            List<Board> sampleBoards = new ArrayList<>();
	            for (int i = 1; i <= 10; i++) {
	                Board board = new Board();
	                board.setBoardTitle("테스트 게시글 " + i);
	                board.setBoardContent("Redis 캐시 실험용");
		        board.setBoardCategory("자유 게시판");
	                board.setBoardRecommend(i);  // 추천수
	                board.setBoardHit(100 - i);     // 조회수

	                sampleBoards.add(board);
	            }
	            boardRepository.saveAll(sampleBoards);
	        }
	    };
	}


    public static void main(String[] args) {
        SpringApplication.run(OutvenApplication.class, args);
    }

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(OutvenApplication.class);
    }
}
