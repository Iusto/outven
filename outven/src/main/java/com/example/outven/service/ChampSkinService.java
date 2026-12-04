package com.example.outven.service;

import com.example.outven.entity.Champion;
import com.example.outven.entity.Champ_skin;
import com.example.outven.entity.Champskinrate;
import com.example.outven.entity.SkinComment;
import com.example.outven.repository.ChampionRepository;
import com.example.outven.repository.ChampSkinRepository;
import com.example.outven.repository.ChampSkinRateRepository;
import com.example.outven.repository.SkinCommentRepository;
import com.example.outven.service.security.MemberPrincipal;
import java.util.Date;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChampSkinService {
    private final ChampionRepository champions;
    private final ChampSkinRepository skins;
    private final ChampSkinRateRepository ratings;
    private final SkinCommentRepository comments;

    public Page<Champion> champions(Pageable pageable) {
        return champions.catalogue(pageable);
    }

    public Champion champion(int champCode) {
        return champions.findById(champCode).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Champ_skin> skins(int champCode) {
        return skins.findByChampCode(champCode);
    }

    public Champ_skin skin(int champCode, int skinCode) {
        Champ_skin skin = skins.findByChampCodeAndSkinCode(champCode, skinCode);
        if (skin == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return skin;
    }

    public Page<SkinComment> comments(int code, Pageable pageable) {
        return comments.discussion(code, pageable);
    }

    public boolean hasRated(int champCode, int skinCode, String memberId) {
        return ratings.existsByChampCodeAndSkinCodeAndMemberId(champCode, skinCode, memberId);
    }

    @Transactional
    public void rate(int champCode, int skinCode, String memberId, int rate) {
        Champ_skin item = skins.forRating(champCode, skinCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (hasRated(champCode, skinCode, memberId)) return;
        ratings.save(new Champskinrate(champCode, skinCode, memberId, rate));
        double average = ratings.getAverageRate(champCode, skinCode).orElseThrow();
        item.setChamp_skin_rate(Math.round(average * 100) / 100.0);
    }

    @Transactional
    public void addComment(int champCode, int skinCode, MemberPrincipal member, String content, Integer parentId) {
        skin(champCode, skinCode);
        SkinComment comment = new SkinComment();
        comment.setChampCode(champCode);
        comment.setSkinCode(skinCode);
        comment.setMember_id(member.getMemberId());
        comment.setNick_name(member.getNickName());
        comment.setChampskin_com(content);
        comment.setComment_logtime(new Date());
        if (parentId == null) {
            comments.save(comment);
            comment.setSkin_re_ref(comment.getSkin_com_num());
            return;
        }
        SkinComment parent = comments.findById(parentId)
                .filter(row -> row.getChampCode() == champCode && row.getSkinCode() == skinCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        int thread = parent.getSkin_re_ref() == 0 ? parentId : parent.getSkin_re_ref();
        comments.updateSkinSeq(thread, parent.getSkin_re_seq());
        comment.setSkin_re_ref(thread);
        comment.setSkin_re_lev(parent.getSkin_re_lev() + 1);
        comment.setSkin_re_seq(parent.getSkin_re_seq() + 1);
        comments.save(comment);
    }
}
