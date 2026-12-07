package com.smartstock.web.dto;

import java.math.BigDecimal;

/** Produit vendu et quantite cumulee, pour les classements et graphiques. */
public record ProduitVendu(String nom, long quantite, BigDecimal chiffreAffaires) {
}
