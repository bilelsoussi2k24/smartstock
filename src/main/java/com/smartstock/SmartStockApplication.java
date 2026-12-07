package com.smartstock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée de l'application web SmartStock.
 *
 * <p>L'ancienne application console reste disponible dans les paquets
 * {@code com.smartstock.main}, {@code com.smartstock.model} et
 * {@code com.smartstock.service} : elle n'a pas été supprimée, elle sert de
 * référence métier. Cette classe démarre la version web.</p>
 */
@SpringBootApplication
public class SmartStockApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartStockApplication.class, args);
    }
}
