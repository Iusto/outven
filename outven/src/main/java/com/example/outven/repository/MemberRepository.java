package com.example.outven.repository;

import java.util.Optional;
import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.outven.entity.Member;

public interface MemberRepository extends JpaRepository<Member, String> {

	Optional<Member> findByMemberId(String id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.memberId = :id")
	Optional<Member> findForAccountChange(@Param("id") String id);

	// 🔹 특정 역할(role)에 해당하는 회원을 조회 (페이징 적용)
	Page<Member> findByUserRole(String role, Pageable pageable);

	// 🔹 ID와 비밀번호로 회원 조회 (로그인)
	Optional<Member> findByMemberIdAndPassword(String id, String password); // ✅ 정상

	Optional<Member> findByMembernameAndEmail(String membername, String email); // 아이디 찾기

	Optional<Member> findByMemberIdAndEmail(String memberId, String email); // 비밀번호 찾기

	boolean existsByEmail(String email); // 이메일 중복

	boolean existsByMemberId(String id); // 아이디 중복

	boolean existsByNickName(String nick); // 닉네임 중복
	
	// 🔒 블랙리스트 여부 확인
	boolean existsByMemberIdAndBlacklistTrue(String memberId);

	// 🔎 블랙리스트 회원 정보 조회
	Optional<Member> findByMemberIdAndBlacklistTrue(String memberId);

}
