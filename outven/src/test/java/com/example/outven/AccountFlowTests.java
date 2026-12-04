package com.example.outven;

import com.example.outven.entity.Member;
import com.example.outven.entity.Board;
import com.example.outven.dto.MemberDTO;
import com.example.outven.entity.PasswordReset;
import com.example.outven.repository.BoardRepository;
import com.example.outven.repository.MemberRepository;
import com.example.outven.repository.PasswordResetRepository;
import com.example.outven.service.PasswordRecovery;
import com.example.outven.service.MemberService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=${OUTVEN_ACCOUNT_TEST_URL:jdbc:h2:mem:accountflows;MODE=Oracle;DB_CLOSE_DELAY=-1}")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountFlowTests {
    @Autowired MockMvc mvc;
    @Autowired MemberRepository members;
    @Autowired PasswordResetRepository resets;
    @Autowired PasswordRecovery recovery;
    @Autowired PasswordEncoder passwords;
    @Autowired MemberService accountService;
    @Autowired BoardRepository boards;
    @MockitoBean JavaMailSender mailbox;

    @Test
    void signupConfirmsEmailAndInsertsOrdinaryMember() throws Exception {
        String email = "new@example.invalid";
        var session = new MockHttpSession();
        mvc.perform(get("/joinForm").session(session)).andExpect(status().isOk());
        mvc.perform(post("/email/sendCode").with(csrf()).session(session).param("email", email))
                .andExpect(content().string("success"));
        mvc.perform(post("/email/verifyCode").with(csrf()).session(session)
                .param("email", email).param("code", emailedCode(email))).andExpect(content().string("success"));
        mvc.perform(post("/join").with(csrf()).session(session).param("memberId", "signup1")
                .param("password", "NewPassword123!").param("email", email).param("nickName", "sample")
                .param("memberName", "Sample").param("phone", "010").param("address", "Local")
                .param("year", "1990").param("month", "1").param("day", "2"))
                .andExpect(redirectedUrl("/loginForm"));
        assertThat(members.findById("signup1").orElseThrow().getUserRole()).isEqualTo("user");
    }

    @Test
    void mailedCredentialIsBoundToOneAccountAndExpires() {
        Member owner = account("expiry1");
        Member other = account("expiry2");
        recovery.request(owner.getMemberId(), owner.getEmail());
        String code = emailedCode(owner.getEmail());
        PasswordReset issued = resets.findById(owner.getMemberId()).orElseThrow();
        assertThat(issued.getTokenDigest()).hasSize(64).isNotEqualTo(code);
        assertThat(recovery.reset(other.getMemberId(), code, "Changed123!")).isFalse();
        resets.saveAndFlush(new PasswordReset(owner.getMemberId(), issued.getTokenDigest(), LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1)));
        assertThat(recovery.reset(owner.getMemberId(), code, "Changed123!")).isFalse();
        assertThat(passwords.matches("Original123!", members.findById(owner.getMemberId()).orElseThrow().getPassword())).isTrue();
    }

    @Test
    void registeredAddressGetsOneCodeDuringResendWindow() {
        Member member = account("resend1");
        recovery.request(member.getMemberId(), "old@example.invalid");
        verifyNoInteractions(mailbox);
        recovery.request(member.getMemberId(), member.getEmail());
        String digest = resets.findById(member.getMemberId()).orElseThrow().getTokenDigest();
        recovery.request(member.getMemberId(), member.getEmail());
        assertThat(emailedCode(member.getEmail())).hasSize(43);
        assertThat(resets.findById(member.getMemberId()).orElseThrow().getTokenDigest()).isEqualTo(digest);
    }

    @Test
    void concurrentConfirmationsCommitOneReset() throws Exception {
        Member member = account("race1");
        recovery.request(member.getMemberId(), member.getEmail());
        String code = emailedCode(member.getEmail());
        var start = new CountDownLatch(1);
        Callable<Boolean> confirm = () -> { start.await(); return recovery.reset(member.getMemberId(), code, "Changed123!"); };
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(confirm);
            var second = pool.submit(confirm);
            start.countDown();
            assertThat(java.util.List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(resets.existsById(member.getMemberId())).isFalse();
    }

    @Test
    void resetThroughFormsChangesCredentialsAndExpiresExistingLogin() throws Exception {
        Member member = account("form1");
        MockHttpSession originalSession = login(member.getMemberId(), "Original123!");
        mvc.perform(get("/membersearch")).andExpect(status().isOk());
        mvc.perform(post("/pwsearch").with(csrf()).param("member_id", member.getMemberId()).param("email", member.getEmail()))
                .andExpect(status().isOk()).andExpect(view().name("member/pwResetForm"));
        mvc.perform(post("/pwReset").with(csrf()).param("member_id", member.getMemberId())
                .param("code", emailedCode(member.getEmail())).param("password1", "Changed123!").param("password2", "Changed123!"))
                .andExpect(redirectedUrl("/loginForm"));
        mvc.perform(get("/modifyForm").session(originalSession)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/modifyForm").session(login(member.getMemberId(), "Changed123!")))
                .andExpect(status().isOk());
    }

    @Test
    void withdrawalRequiresCurrentPasswordAndClearsOutstandingReset() throws Exception {
        Member member = account("leave1");
        MockHttpSession session = login(member.getMemberId(), "Original123!");
        recovery.request(member.getMemberId(), member.getEmail());
        mvc.perform(post("/memberLeave").session(session).with(csrf()).param("password1", "mistyped"))
                .andExpect(view().name("member/modifyForm"));
        assertThat(members.existsById(member.getMemberId())).isTrue();
        mvc.perform(post("/memberLeave").session(session).with(csrf()).param("password1", "Original123!"))
                .andExpect(redirectedUrl("/loginForm"));
        assertThat(members.existsById(member.getMemberId())).isFalse();
        assertThat(resets.existsById(member.getMemberId())).isFalse();
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void withdrawalPreservesOldAuthorAndAllowsNewIdWithSameContact() throws Exception {
        MemberDTO original = signup("oldwriter", "writer@example.invalid");
        assertThat(accountService.joinMember(original)).isTrue();
        Board post = new Board();
        post.setBoardTitle("Synthetic author history");
        post.setMemberId(original.getMemberId());
        boards.saveAndFlush(post);

        assertThat(accountService.memberLeave(original.getMemberId(), original.getPassword())).isTrue();
        mvc.perform(get("/member/checkId").param("id", original.getMemberId())).andExpect(content().string("true"));
        assertThat(accountService.joinMember(original)).isFalse();
        original.setMemberId("newwriter");
        assertThat(accountService.joinMember(original)).isTrue();
        assertThat(boards.findById(post.getBoardNum()).orElseThrow().getMemberId()).isEqualTo("oldwriter");
    }

    @Test
    void signupDuringWithdrawalCannotClaimRetiredId() throws Exception {
        MemberDTO first = signup("idtransition", "first@example.invalid");
        assertThat(accountService.joinMember(first)).isTrue();
        MemberDTO later = signup(first.getMemberId(), "later@example.invalid");
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var withdrawal = pool.submit(() -> {
                start.await();
                return accountService.memberLeave(first.getMemberId(), first.getPassword());
            });
            var registration = pool.submit(() -> {
                start.await();
                return accountService.joinMember(later);
            });
            start.countDown();
            assertThat(withdrawal.get(10, TimeUnit.SECONDS)).isTrue();
            assertThat(registration.get(10, TimeUnit.SECONDS)).isFalse();
        } finally {
            pool.shutdownNow();
        }
        assertThat(accountService.checkId(first.getMemberId())).isTrue();
        assertThat(members.existsById(first.getMemberId())).isFalse();
    }

    @Test
    void profileUsesSignedInAccountAndReauthenticates() throws Exception {
        Member member = account("profile1");
        MockHttpSession session = login(member.getMemberId(), "Original123!");
        mvc.perform(post("/modify").session(session).with(csrf()).param("currentPassword", "old-invalid")
                .param("membername", "updated").param("email", "profile@example.invalid")
                .param("address", "local").param("phone", "010"))
                .andExpect(view().name("member/modifyForm"));
        assertThat(members.findById(member.getMemberId()).orElseThrow().getEmail()).isEqualTo(member.getEmail());
        mvc.perform(post("/modify").session(session).with(csrf()).param("currentPassword", "Original123!")
                .param("membername", "updated").param("email", "profile@example.invalid")
                .param("address", "local").param("phone", "010"))
                .andExpect(redirectedUrl("/loginForm"));
        assertThat(members.findById(member.getMemberId()).orElseThrow().getEmail()).isEqualTo("profile@example.invalid");
        assertThat(session.isInvalid()).isTrue();
    }

    private MockHttpSession login(String id, String password) throws Exception {
        var response = mvc.perform(post("/login").with(csrf()).param("username", id).param("password", password))
                .andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) response.getRequest().getSession(false);
    }

    private Member account(String id) {
        Member member = new Member();
        member.setMemberId(id);
        member.setEmail(id + "@example.invalid");
        member.setUserRole("user");
        member.setPassword(passwords.encode("Original123!"));
        return members.saveAndFlush(member);
    }

    private MemberDTO signup(String id, String email) {
        var member = new MemberDTO();
        member.setMemberId(id);
        member.setMemberName("Sample");
        member.setNickName("previous-nickname");
        member.setEmail(email);
        member.setBirthDate(LocalDate.of(1990, 1, 2));
        member.setPassword("Ordinary123!");
        return member;
    }

    private String emailedCode(String email) {
        var captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailbox).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getTo()).containsExactly(email);
        return message.getText().lines().reduce((first, last) -> last).orElseThrow();
    }
}
