package com.example.outven.repository;

import com.example.outven.entity.SkinComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SkinCommentRepository extends JpaRepository<SkinComment, Integer> {
    @Query("select c from SkinComment c where c.skinCode = :code "
            + "order by case when c.skin_re_ref = 0 then c.skin_com_num else c.skin_re_ref end desc, c.skin_re_seq, c.skin_com_num")
    Page<SkinComment> discussion(int code, Pageable pageable);

    @Modifying
    @Query("update SkinComment c set c.skin_re_seq = c.skin_re_seq + 1 "
            + "where c.skin_re_ref = :thread and c.skin_re_seq > :sequence")
    int updateSkinSeq(int thread, int sequence);
}
