package com.smartstock.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Point d'une serie (date + montant) utilisee par les graphiques. */
public record PointJour(LocalDate jour, BigDecimal montant) {
}
