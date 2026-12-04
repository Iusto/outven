package com.example.outven;

import com.example.outven.entity.Board;
import com.example.outven.entity.Member;
import com.example.outven.repository.BoardRepository;
import com.example.outven.repository.MemberRepository;
import com.example.outven.service.AdminMemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:securityflows;MODE=Oracle")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityFlowTests {
    private static final String PASSWORD = "LocalTest123!";
    @Autowired MockMvc mvc;
    @Autowired MemberRepository members;
    @Autowired BoardRepository boards;
    @Autowired PasswordEncoder passwords;
    @Autowired AdminMemberService admin;

    @Test
    void adminPagesAndServiceEnforceAdminRole() throws Exception {
        addMember("ordinary", "user");
        MockHttpSession user = login("ordinary");
        mvc.perform(get("/admin/manage")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/manage").session(user)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/update-blacklist").session(user).with(csrf())
                        .param("memberId", "ordinary").param("blacklist", "true"))
                .andExpect(status().isForbidden());
        assertThat(members.findById("ordinary").orElseThrow().isBlacklist()).isFalse();
        assertThatThrownBy(admin::listMembers).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void adminFormAndAjaxUpdatesRequireCsrfAndBulkUpdatesAreAtomic() throws Exception {
        addMember("operator", "admin");
        addMember("level-user", "user");
        MockHttpSession session = login("operator");
        mvc.perform(get("/admin/manage").session(session))
                .andExpect(status().isOk()).andExpect(content().string(containsString("level-user")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        String url = "/admin/updateMembers";
        String batch = "[{\"memberId\":\"level-user\",\"level\":4,\"exp\":12345}]";
        mvc.perform(post(url).session(session).contentType(MediaType.APPLICATION_JSON).content(batch))
                .andExpect(status().isForbidden());
        mvc.perform(post(url).session(session).with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON).content(batch))
                .andExpect(status().isNoContent());
        assertThat(members.findById("level-user").orElseThrow().getMember_exp()).isEqualTo("12345");
        mvc.perform(post(url).session(session).with(csrf().asHeader()).contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"memberId\":\"level-user\",\"level\":5,\"exp\":1},"
                                + "{\"memberId\":\"absent\",\"level\":1,\"exp\":2}]"))
                .andExpect(status().isBadRequest());
        assertThat(members.findById("level-user").orElseThrow().getMember_level()).isEqualTo("4");
    }

    @Test
    void roleChangesAndSuspensionsTakeEffectForExistingLogins() throws Exception {
        addMember("supervisor", "admin");
        addMember("moderator", "user");
        MockHttpSession supervisor = login("supervisor");
        MockHttpSession previous = login("moderator");
        mvc.perform(post("/admin/update-role").session(supervisor).with(csrf())
                        .param("memberId", "moderator").param("role", "admin"))
                .andExpect(redirectedUrl("/admin/manage"));
        mvc.perform(get("/admin/manage").session(previous))
                .andExpect(redirectedUrl("/loginForm?expired"));
        MockHttpSession promoted = login("moderator");
        mvc.perform(get("/admin/manage").session(promoted)).andExpect(status().isOk());
        mvc.perform(post("/admin/update-blacklist").session(supervisor).with(csrf())
                        .param("memberId", "moderator").param("blacklist", "true"))
                .andExpect(redirectedUrl("/admin/manage"));
        mvc.perform(get("/admin/manage").session(promoted)).andExpect(redirectedUrl("/loginForm?expired"));
        mvc.perform(post("/login").with(csrf()).param("username", "moderator").param("password", PASSWORD))
                .andExpect(redirectedUrl("/loginForm?error"));
    }

    @Test
    void boardFormsUseSignedInAuthorAndPostLogout() throws Exception {
        addMember("author", "user");
        addMember("reader", "user");
        MockHttpSession author = login("author");
        MockHttpSession reader = login("reader");
        String category = "자유 게시판";
        mvc.perform(get("/board/writeForm").session(author).param("category", category))
                .andExpect(status().isOk()).andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(multipart("/board/write").session(author).with(csrf()).param("board_title", "회귀 테스트")
                        .param("board_content", "본문").param("board_category", category))
                .andExpect(status().is3xxRedirection());
        Board board = boards.findAll().stream().filter(b -> "author".equals(b.getMemberId())).findFirst().orElseThrow();
        String id = Integer.toString(board.getBoardNum());
        assertThat(board.getNickName()).isEqualTo("author-nick");
        mvc.perform(post("/board/commentWrite").session(reader).with(csrf())
                        .param("board_num", id).param("comment_content", "댓글 확인").param("category", category))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/board/view").session(author).param("board_num", id).param("category", category))
                .andExpect(status().isOk()).andExpect(content().string(containsString("댓글 확인")));
        mvc.perform(post("/board/delete").session(reader).with(csrf()).param("board_num", id))
                .andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(reader).with(csrf())).andExpect(redirectedUrl("/"));
        assertThat(reader.isInvalid()).isTrue();
    }

    @Test
    void rememberMeRestoresTheSameAuthorOnLegacyImageBoardRoutes() throws Exception {
        addMember("artist", "user");
        var signedIn = mvc.perform(post("/login").with(csrf()).param("username", "artist")
                        .param("password", PASSWORD).param("remember-me", "on"))
                .andExpect(redirectedUrl("/")).andReturn();
        var cookie = signedIn.getResponse().getCookie("remember-me");
        assertThat(cookie).isNotNull();
        var restored = mvc.perform(get("/board/writeForm").param("category", "이미지게시판").cookie(cookie))
                .andExpect(status().isOk()).andExpect(content().string(containsString("회원정보수정"))).andReturn();
        var session = (MockHttpSession) restored.getRequest().getSession(false);
        mvc.perform(multipart("/board/imageBoardWrite").session(session).with(csrf())
                        .param("board_title", "테스트 그림").param("board_content", "설명"))
                .andExpect(status().is3xxRedirection());
        Board image = boards.findAll().stream().filter(b -> "artist".equals(b.getMemberId())).findFirst().orElseThrow();
        assertThat(image.getBoardCategory()).isEqualTo("이미지게시판");
        String id = Integer.toString(image.getBoardNum());
        mvc.perform(get("/board/imageBoardList").param("name", "subject").param("keyword", "테스트 그림"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("테스트 그림")));
        mvc.perform(get("/board/imageBoardView").param("board_num", id)).andExpect(status().is3xxRedirection());
        mvc.perform(multipart("/board/imageBoardModify").session(session).with(csrf()).param("board_num", id)
                        .param("board_title", "수정된 그림").param("board_content", "설명"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/board/view").param("board_num", id).param("category", "이미지게시판"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("수정된 그림")));
        mvc.perform(post("/board/imageBoardDelete").session(session).with(csrf()).param("board_num", id))
                .andExpect(redirectedUrl("/board/imageBoardList"));
        assertThat(boards.existsById(image.getBoardNum())).isFalse();
    }

    @Test
    void existingBoardCategoryNamesStillRender() throws Exception {
        for (String storedCategory : java.util.List.of("자유게시판", "팬아트/카툰 게시판")) {
            Board board = new Board();
            board.setBoardCategory(storedCategory);
            board.setBoardTitle("기존 " + storedCategory);
            boards.saveAndFlush(board);
            mvc.perform(get("/board/view").param("board_num", Integer.toString(board.getBoardNum())))
                    .andExpect(status().isOk()).andExpect(content().string(containsString(board.getBoardTitle())));
        }
    }

    private MockHttpSession login(String id) throws Exception {
        var result = mvc.perform(post("/login").with(csrf()).param("username", id).param("password", PASSWORD))
                .andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private void addMember(String id, String role) {
        Member member = new Member();
        member.setMemberId(id);
        member.setNickName(id + "-nick");
        member.setUserRole(role);
        member.setPassword(passwords.encode(PASSWORD));
        member.setMember_level("1");
        member.setMember_exp("0");
        members.saveAndFlush(member);
    }
}
