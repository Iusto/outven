package com.example.outven;

import com.example.outven.entity.Champ_skin;
import com.example.outven.entity.Champion;
import com.example.outven.entity.Member;
import com.example.outven.repository.ChampSkinRepository;
import com.example.outven.repository.ChampionRepository;
import com.example.outven.repository.ChampionCommentRepository;
import org.springframework.data.domain.PageRequest;
import com.example.outven.repository.MemberRepository;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:catalogue;MODE=Oracle")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogueFlowTest {
    @Autowired MockMvc mvc;
    @Autowired MemberRepository members;
    @Autowired ChampionCommentRepository championComments;
    @Autowired ChampionRepository champions;
    @Autowired ChampSkinRepository skins;
    @Autowired PasswordEncoder passwords;

    @Test
    void catalogueAndSkinsAcceptMemberRatingsAndThreadedComments() throws Exception {
        Member member = new Member();
        member.setMemberId("catalogue-reader");
        member.setNickName("테스트 독자");
        member.setUserRole("user");
        member.setPassword(passwords.encode("local-fixture"));
        members.saveAndFlush(member);
        champions.saveAndFlush(new Champion(10, "테스트 챔피언", "별명", "탑", 0, "icon.png", "설명", 20, 10));
        Champ_skin skin = new Champ_skin();
        skin.setChampCode(10);
        skin.setChamp_skin_name("테스트 스킨");
        skin.setChamp_icon_img("icon.png");
        skin.setChamp_skin_img("skin.png");
        skin.setSkin_logtime(new Date());
        String skinCode = Integer.toString(skins.saveAndFlush(skin).getSkinCode());
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/login").with(csrf())
                        .param("username", "catalogue-reader").param("password", "local-fixture"))
                .andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);
        for (String list : new String[]{"/champ_board/championList", "/champ_skin/champSkinList"}) {
            mvc.perform(get(list)).andExpect(status().isOk()).andExpect(content().string(containsString("테스트 챔피언")));
        }
        mvc.perform(get("/champ_skin/champSkinView").param("champ_code", "10")).andExpect(status().isOk())
                .andExpect(content().string(containsString("테스트 스킨")));
        mvc.perform(post("/champ_board/championRateUpdate").with(csrf()).session(session)
                        .param("champ_code", "10").param("rate", "4")).andExpect(status().is3xxRedirection());
        assertThat(champions.findById(10).orElseThrow().getChamp_rate()).isEqualTo(4.0);
        mvc.perform(post("/champ_skin/skinRateUpdate").with(csrf()).session(session)
                        .param("champ_code", "10").param("skin_code", skinCode).param("rate", "5"))
                .andExpect(status().is3xxRedirection());
        assertThat(skins.findById(Integer.valueOf(skinCode)).orElseThrow().getChamp_skin_rate()).isEqualTo(5.0);
        mvc.perform(post("/champ_board/commentWrite").with(csrf()).session(session)
                        .param("champ_code", "10").param("champ_comment", "챔피언 사용 후기"))
                .andExpect(status().is3xxRedirection());
        var comments = championComments.discussion(10, PageRequest.of(0, 10));
        int parent = comments.getContent().get(0).getChamp_com_num();
        mvc.perform(post("/champ_board/recomment").with(csrf()).session(session)
                        .param("champ_code", "10").param("parent", Integer.toString(parent)).param("champ_comment", "답글입니다"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/champ_board/championView").session(session).param("champ_code", "10"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("테스트 독자")))
                .andExpect(content().string(containsString("답글입니다")));
        mvc.perform(post("/champ_skin/skinComWrite").with(csrf()).session(session)
                        .param("champ_code", "10").param("skin_code", skinCode).param("champskin_com", "스킨 사용 후기"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/champ_skin/champSkinView").session(session).param("champ_code", "10").param("skin_code", skinCode))
                .andExpect(status().isOk()).andExpect(content().string(containsString("스킨 사용 후기")));
    }

}
