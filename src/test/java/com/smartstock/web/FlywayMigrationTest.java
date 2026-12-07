package com.smartstock.web;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifie que Flyway applique bien toutes les migrations sur une base vierge
 * (H2 en mode MySQL) et que les structures attendues existent.
 */
@SpringBootTest
@ActiveProfiles("test")
class FlywayMigrationTest {

    @Autowired
    private Flyway flyway;
    @Autowired
    private JdbcTemplate jdbc;

    /** Une requete qui compile prouve que toutes les colonnes existent. */
    private void verifierColonnes(String sql) {
        assertEquals(0, jdbc.queryForList(sql).size(), "Requete attendue sans ligne : " + sql);
    }

    @Test
    @DisplayName("Les cinq migrations sont appliquees avec succes")
    void migrationsAppliquees() {
        List<String> versions = Arrays.stream(flyway.info().applied())
                .filter(info -> info.getState() == MigrationState.SUCCESS)
                .map(MigrationInfo::getVersion)
                .map(v -> v == null ? "null" : v.getVersion())
                .toList();
        assertEquals(List.of("1", "2", "3", "4", "5"), versions);
    }

    @Test
    @DisplayName("Les tables et colonnes du journal et du moteur existent")
    void structuresPresentes() {
        // Requete directe : la table doit exister et etre interrogeable.
        assertEquals(0, jdbc.queryForObject("select count(*) from stock_movements", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from app_settings", Integer.class));

        verifierColonnes("select lead_time_days, coverage_days, pack_size from products");
        verifierColonnes("select statut from sales");
        verifierColonnes("select produit_id, type, quantite, quantite_avant, quantite_apres, motif from stock_movements");
    }

    @Test
    @DisplayName("Les parametres par defaut du moteur sont initialises")
    void parametresParDefaut() {
        Double z = jdbc.queryForObject("select service_level_z from app_settings where id = 1", Double.class);
        assertTrue(z != null && z > 1.6 && z < 1.7);
    }
}
