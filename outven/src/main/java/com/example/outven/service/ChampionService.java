package com.example.outven.service;

import com.example.outven.entity.Champion;
import com.example.outven.entity.Championrate;
import com.example.outven.entity.Champion_comment;
import com.example.outven.repository.ChampionRepository;
import com.example.outven.repository.ChampionRateRepository;
import com.example.outven.repository.ChampionCommentRepository;
import com.example.outven.service.security.MemberPrincipal;
import java.util.Date;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChampionService {
    private final ChampionRepository champions;
    private final ChampionRateRepository ratings;
    private final ChampionCommentRepository comments;

    public Page<Champion> champions(Pageable pageable) {
        return champions.catalogue(pageable);
    }

    public Champion champion(int champCode) {
        return champions.findById(champCode).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Page<Champion_comment> comments(int code, Pageable pageable) {
        return comments.discussion(code, pageable);
    }

    public boolean hasRated(int champCode, String memberId) {
        return ratings.existsByChampCodeAndMemberId(champCode, memberId);
    }

    @Transactional
    public void rate(int champCode, String memberId, int rate) {
        Champion item = champions.forRating(champCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (hasRated(champCode, memberId)) return;
        ratings.save(new Championrate(champCode, rate, memberId));
        double average = ratings.getAverageRate(champCode).orElseThrow();
        item.setChamp_rate(Math.round(average * 100) / 100.0);
    }

    @Transactional
    public void addComment(int champCode, MemberPrincipal member, String content, Integer parentId) {
        champion(champCode);
        Champion_comment comment = new Champion_comment();
        comment.setChampCode(champCode);
        comment.setMember_id(member.getMemberId());
        comment.setNick_name(member.getNickName());
        comment.setChamp_comment(content);
        comment.setComment_logtime(new Date());
        if (parentId == null) {
            comments.save(comment);
            comment.setCom_re_ref(comment.getChamp_com_num());
            return;
        }
        Champion_comment parent = comments.findById(parentId)
                .filter(row -> row.getChampCode() == champCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        int thread = parent.getCom_re_ref() == 0 ? parentId : parent.getCom_re_ref();
        comments.updateComReSeq(thread, parent.getCom_re_seq());
        comment.setCom_re_ref(thread);
        comment.setCom_re_lev(parent.getCom_re_lev() + 1);
        comment.setCom_re_seq(parent.getCom_re_seq() + 1);
        comments.save(comment);
    }
}
