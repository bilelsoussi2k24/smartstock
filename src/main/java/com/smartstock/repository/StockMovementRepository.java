package com.smartstock.repository;

import com.smartstock.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    /** Journal complet, du plus recent au plus ancien (id tranche les egalites de date). */
    List<StockMovement> findAllByOrderByDateDescIdDesc();

    List<StockMovement> findByProduitIdOrderByDateDescIdDesc(Long produitId);

    List<StockMovement> findByDateBetweenOrderByDateDesc(LocalDateTime debut, LocalDateTime fin);

    long countByProduitId(Long produitId);
}
