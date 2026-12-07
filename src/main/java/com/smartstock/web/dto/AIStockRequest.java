package com.smartstock.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Question posee a l'assistant, en francais ou en anglais.
 * La longueur est limitee pour eviter les envois abusifs.
 */
public record AIStockRequest(
        @NotBlank(message = "La question ne peut pas etre vide.")
        @Size(max = 500, message = "La question ne doit pas depasser 500 caracteres.")
        String question) {
}
