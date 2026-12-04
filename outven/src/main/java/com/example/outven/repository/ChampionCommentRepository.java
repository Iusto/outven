package com.example.outven.repository;

import com.example.outven.entity.Champion_comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChampionCommentRepository extends JpaRepository<Champion_comment, Integer> {
    @Query("select c from Champion_comment c where c.champCode = :code "
            + "order by case when c.com_re_ref = 0 then c.champ_com_num else c.com_re_ref end desc, c.com_re_seq, c.champ_com_num")
    Page<Champion_comment> discussion(int code, Pageable pageable);

    @Modifying
    @Query("update Champion_comment c set c.com_re_seq = c.com_re_seq + 1 "
            + "where c.com_re_ref = :thread and c.com_re_seq > :sequence")
    int updateComReSeq(int thread, int sequence);
}
