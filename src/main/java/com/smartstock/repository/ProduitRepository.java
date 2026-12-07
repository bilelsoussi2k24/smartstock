package com.smartstock.repository;

import com.smartstock.entity.Produit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProduitRepository extends JpaRepository<Produit, Long> {

    Optional<Produit> findByNomIgnoreCase(String nom);

    boolean existsByNomIgnoreCase(String nom);

    long countByCategorieId(Long categorieId);

    List<Produit> findByQuantiteStock(int quantiteStock);

    @Query("select p from Produit p where p.quantiteStock > 0 and p.quantiteStock <= p.seuilAlerte "
            + "order by p.quantiteStock asc")
    List<Produit> findStockFaible();

    @Query("select p from Produit p order by p.nom asc")
    List<Produit> findAllTriesParNom();

    @Query("select count(l) from LigneVente l where l.produit.id = :id")
    long countLignesVente(@Param("id") Long id);
}
