package com.example.outven.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A used author ID stays claimed while retained content can refer to it. */
@Entity
@Table(name = "outven_member_id_claim")
public class MemberIdClaim {
    @Id
    @Column(name = "id_digest", length = 64)
    private String idDigest;

    protected MemberIdClaim() {}

    public MemberIdClaim(String idDigest) {
        this.idDigest = idDigest;
    }
}
