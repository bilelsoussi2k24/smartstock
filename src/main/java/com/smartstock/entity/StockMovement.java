package com.smartstock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Mouvement de stock : la trace de <b>toute</b> variation d'une quantite.
 *
 * <p>Regle d'or : on n'ecrit jamais {@code produits.quantite_stock} sans creer
 * un mouvement dans la meme transaction. Ainsi, la somme des mouvements
 * explique toujours le stock courant :</p>
 *
 * <pre>
 * quantiteActuelle = stockInitial + Σ entrees - Σ sorties
 * </pre>
 *
 * <p>Les colonnes {@code quantiteAvant} et {@code quantiteApres} sont
 * volontairement stockees : c'est ce qui permet au jury (ou a un auditeur)
 * de rejouer l'historique sans recalculer quoi que ce soit.</p>
 */
@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "produit_id", nullable = false)
    private Produit produit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    /** Quantite du mouvement, toujours positive : le type donne le sens. */
    @Column(nullable = false)
    private int quantite;

    @Column(name = "quantite_avant", nullable = false)
    private int quantiteAvant;

    @Column(name = "quantite_apres", nullable = false)
    private int quantiteApres;

    @Column(nullable = false)
    private LocalDateTime date = LocalDateTime.now();

    @Column(length = 255)
    private String motif;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "utilisateur_id")
    private User utilisateur;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "vente_id")
    private Vente vente;

    public StockMovement() {
    }

    public StockMovement(Produit produit, MovementType type, int quantite,
                         int quantiteAvant, int quantiteApres,
                         String motif, User utilisateur, Vente vente) {
        this.produit = produit;
        this.type = type;
        this.quantite = quantite;
        this.quantiteAvant = quantiteAvant;
        this.quantiteApres = quantiteApres;
        this.motif = motif;
        this.utilisateur = utilisateur;
        this.vente = vente;
        this.date = LocalDateTime.now();
    }

    /** Variation signee : +5 pour une entree, -3 pour une vente. */
    public int getVariation() {
        return type.isEntree() ? quantite : -quantite;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Produit getProduit() {
        return produit;
    }

    public void setProduit(Produit produit) {
        this.produit = produit;
    }

    public MovementType getType() {
        return type;
    }

    public void setType(MovementType type) {
        this.type = type;
    }

    public int getQuantite() {
        return quantite;
    }

    public void setQuantite(int quantite) {
        this.quantite = quantite;
    }

    public int getQuantiteAvant() {
        return quantiteAvant;
    }

    public void setQuantiteAvant(int quantiteAvant) {
        this.quantiteAvant = quantiteAvant;
    }

    public int getQuantiteApres() {
        return quantiteApres;
    }

    public void setQuantiteApres(int quantiteApres) {
        this.quantiteApres = quantiteApres;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public User getUtilisateur() {
        return utilisateur;
    }

    public void setUtilisateur(User utilisateur) {
        this.utilisateur = utilisateur;
    }

    public Vente getVente() {
        return vente;
    }

    public void setVente(Vente vente) {
        this.vente = vente;
    }
}
