package com.example.outven.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.outven.entity.Board_comment;

import jakarta.persistence.LockModeType;

public interface BoardCommentRepository extends JpaRepository<Board_comment, Integer> {

	// 특정 게시글의 댓글 목록 조회 (대댓글 포함)
	Page<Board_comment> findByBoardNum(int boardNum, Pageable pageable);

	// 부모 댓글 기준으로 대댓글 가져오기
	List<Board_comment> findByParentCommentNum(int parentCommentNum);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Board_comment c where c.comment_num = :commentNum")
	Optional<Board_comment> findForUpdate(@Param("commentNum") int commentNum);
}
