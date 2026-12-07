package com.smartstock.web;

import com.smartstock.entity.Role;
import com.smartstock.entity.User;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.repository.UserRepository;
import com.smartstock.web.service.UtilisateurService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifie les regles de securite de la gestion des comptes. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UtilisateurServiceTest {

    @Autowired
    private UtilisateurService service;
    @Autowired
    private UserRepository utilisateurs;
    @Autowired
    private PasswordEncoder encoder;

    @Test
    @DisplayName("Le mot de passe est hache en BCrypt et l'identifiant normalise")
    void creationAvecMotDePasseHache() {
        User cree = service.creer("  Nouveau.User ", "Nouvel Utilisateur", "secret123", Role.EMPLOYEE);

        assertEquals("nouveau.user", cree.getUsername());
        assertNotEquals("secret123", cree.getPassword());
        assertTrue(cree.getPassword().startsWith("$2"));
        assertTrue(encoder.matches("secret123", cree.getPassword()));
        assertTrue(cree.isEnabled());
    }

    @Test
    @DisplayName("Identifiant en doublon et mot de passe trop court refuses")
    void validations() {
        service.creer("double", "Premier", "secret123", Role.EMPLOYEE);

        assertThrows(RegleMetierException.class,
                () -> service.creer("DOUBLE", "Second", "secret123", Role.EMPLOYEE));
        assertThrows(RegleMetierException.class,
                () -> service.creer("court", "Court", "123", Role.EMPLOYEE));
        assertThrows(RegleMetierException.class,
                () -> service.creer("ab", "Trop court", "secret123", Role.EMPLOYEE));
    }

    @Test
    @DisplayName("Le dernier administrateur actif ne peut pas etre retrograde")
    void dernierAdminProtege() {
        User seul = service.creer("admin_unique", "Admin Unique", "secret123", Role.ADMIN);
        // La base de test ne contient que cet administrateur actif.
        assertEquals(1, service.compterAdministrateurs());

        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> service.changerRole(seul.getId(), Role.EMPLOYEE));
        assertTrue(erreur.getMessage().contains("dernier administrateur"));
    }

    @Test
    @DisplayName("Un compte ne peut pas desactiver son propre acces")
    void autoDesactivationRefusee() {
        User compte = service.creer("titulaire", "Titulaire", "secret123", Role.ADMIN);

        assertThrows(RegleMetierException.class,
                () -> service.basculerActivation(compte.getId(), "titulaire"));
    }

    @Test
    @DisplayName("Reinitialisation du mot de passe : nouveau hash, ancien invalide")
    void reinitialisationMotDePasse() {
        User compte = service.creer("reset", "Reset", "ancien123", Role.EMPLOYEE);
        service.reinitialiserMotDePasse(compte.getId(), "nouveau123");

        User recharge = utilisateurs.findById(compte.getId()).orElseThrow();
        assertTrue(encoder.matches("nouveau123", recharge.getPassword()));
        assertFalse(encoder.matches("ancien123", recharge.getPassword()));
    }
}
