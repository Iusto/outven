package com.example.outven.repository;

import com.example.outven.entity.CommentRecommend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRecommendRepository extends JpaRepository<CommentRecommend, Long> {
    boolean existsByCommentNumAndMemberId(int commentNum, String memberId);

    @Modifying
    @Query("delete from CommentRecommend r where r.commentNum = :commentNum")
    void deleteForComment(@Param("commentNum") int commentNum);
}
