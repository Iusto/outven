package com.example.outven.repository;

import com.example.outven.entity.Champion;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ChampionRepository extends JpaRepository<Champion, Integer> {
    @Query("select c from Champion c order by c.champ_code")
    Page<Champion> catalogue(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Champion c where c.champ_code = :champCode")
    Optional<Champion> forRating(int champCode);
}
