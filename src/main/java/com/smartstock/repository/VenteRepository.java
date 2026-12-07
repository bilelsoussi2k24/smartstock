package com.smartstock.repository;

import com.smartstock.entity.Vente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface VenteRepository extends JpaRepository<Vente, Long> {

    List<Vente> findAllByOrderByDateDesc();

    List<Vente> findTop5ByOrderByDateDesc();

    List<Vente> findByDateBetweenOrderByDateDesc(LocalDateTime debut, LocalDateTime fin);

    List<Vente> findByDateGreaterThanEqualOrderByDateAsc(LocalDateTime debut);
}
