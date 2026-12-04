package com.example.outven.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

@Entity
@Table(name = "commentrecommend", uniqueConstraints = @UniqueConstraint(
        name = "uk_commentrecommend_member", columnNames = {"commentnum", "memberid"}))
@Data
public class CommentRecommend {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

    @Column(name = "commentnum", nullable = false)
    private int commentNum;
    @Column(name = "memberid", nullable = false)
    private String memberId;
    
    public CommentRecommend() {}
    
    public CommentRecommend(int commentNum, String memberId) {
        this.commentNum = commentNum;
        this.memberId = memberId;
    }
}
