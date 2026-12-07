package com.smartstock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Parametres globaux du moteur de reapprovisionnement (une seule ligne, id = 1).
 *
 * <p>Ces valeurs sont communes a tous les produits ; chaque produit peut
 * ensuite les surcharger avec son propre delai de livraison et sa couverture
 * souhaitee. Les stocker en base (et non dans un fichier) permet de les
 * modifier depuis l'interface sans redeployer l'application.</p>
 */
@Entity
@Table(name = "app_settings")
public class AppSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Fenetre d'analyse en jours (historique de ventes utilise). */
    @Column(name = "analysis_days", nullable = false)
    private int analysisDays = 30;

    /** Coefficient z du niveau de service (1.65 = 95 %). */
    @Column(name = "service_level_z", nullable = false, precision = 4, scale = 2)
    private BigDecimal serviceLevelZ = new BigDecimal("1.65");

    @Column(name = "default_lead_time_days", nullable = false)
    private int defaultLeadTimeDays = 3;

    @Column(name = "default_coverage_days", nullable = false)
    private int defaultCoverageDays = 14;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getAnalysisDays() {
        return analysisDays;
    }

    public void setAnalysisDays(int analysisDays) {
        this.analysisDays = analysisDays;
    }

    public BigDecimal getServiceLevelZ() {
        return serviceLevelZ;
    }

    public void setServiceLevelZ(BigDecimal serviceLevelZ) {
        this.serviceLevelZ = serviceLevelZ;
    }

    public int getDefaultLeadTimeDays() {
        return defaultLeadTimeDays;
    }

    public void setDefaultLeadTimeDays(int defaultLeadTimeDays) {
        this.defaultLeadTimeDays = defaultLeadTimeDays;
    }

    public int getDefaultCoverageDays() {
        return defaultCoverageDays;
    }

    public void setDefaultCoverageDays(int defaultCoverageDays) {
        this.defaultCoverageDays = defaultCoverageDays;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
