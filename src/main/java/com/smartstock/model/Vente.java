package com.smartstock.model;

import com.smartstock.exception.DonneeInvalideException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Une vente réalisée dans SmartStock, composée de plusieurs lignes.
 *
 * <p>La liste des lignes est encapsulée : on ne peut pas la modifier de
 * l'extérieur. On ajoute une ligne uniquement via {@link #ajouterLigne(LigneVente)},
 * et {@link #getLignes()} renvoie une vue non modifiable. Le total est calculé
 * à la demande, il n'est donc jamais incohérent.</p>
 *
 * <p>بالدارجة: الفاتورة فيها ليستة المنتجات المبيوعة. ما نسمحوش لأي حد
 * يبدّل الليستة من برّا: نزيدو المنتجات بـ ajouterLigne برك.
 * المبلغ الجملي يتحسب وقت الطلب، هكا ما يغلطش أبدا.</p>
 */
public class Vente {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final int id;
    private final LocalDateTime date;
    private final List<LigneVente> lignes;

    /**
     * @param id   identifiant de la vente
     * @param date date de la vente (date du jour si {@code null})
     */
    public Vente(int id, LocalDateTime date) {
        if (id <= 0) {
            throw new IllegalArgumentException("L'identifiant d'une vente doit être positif.");
        }
        this.id = id;
        this.date = date != null ? date : LocalDateTime.now();
        this.lignes = new ArrayList<>();
    }

    public int getId() {
        return id;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public String getDateFormatee() {
        return date.format(FORMAT_DATE);
    }

    /**
     * Ajoute une ligne à la vente.
     *
     * @throws DonneeInvalideException si la ligne est {@code null}
     */
    public void ajouterLigne(LigneVente ligne) {
        if (ligne == null) {
            throw new DonneeInvalideException("La ligne de vente est obligatoire.");
        }
        lignes.add(ligne);
    }

    /**
     * @return une vue non modifiable des lignes de la vente
     */
    public List<LigneVente> getLignes() {
        return Collections.unmodifiableList(lignes);
    }

    public int getNombreLignes() {
        return lignes.size();
    }

    /**
     * @return nombre total d'unités vendues dans cette vente
     */
    public int getQuantiteTotale() {
        int total = 0;
        for (LigneVente ligne : lignes) {
            total += ligne.getQuantite();
        }
        return total;
    }

    /**
     * @return somme des totaux des lignes, arrondie à 2 décimales
     */
    public BigDecimal getTotal() {
        return lignes.stream()
                .map(LigneVente::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String toString() {
        return "Vente n° " + id + " du " + getDateFormatee()
                + " - " + getNombreLignes() + " ligne(s) - total " + getTotal().toPlainString() + " DT";
    }
}
