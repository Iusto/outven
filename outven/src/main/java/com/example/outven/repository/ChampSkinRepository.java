package com.example.outven.repository;

import com.example.outven.entity.Champ_skin;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ChampSkinRepository extends JpaRepository<Champ_skin, Integer> {
    List<Champ_skin> findByChampCode(int champCode);
    Champ_skin findByChampCodeAndSkinCode(int champCode, int skinCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Champ_skin s where s.champCode = :champCode and s.skinCode = :skinCode")
    Optional<Champ_skin> forRating(int champCode, int skinCode);
}
