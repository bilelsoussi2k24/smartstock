package com.smartstock.web.service;

import com.smartstock.entity.Role;
import com.smartstock.entity.User;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.exception.RessourceIntrouvableException;
import com.smartstock.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Gestion des comptes : creation, role, activation et reinitialisation du mot de passe.
 *
 * <p>Regles de securite appliquees ici (et pas seulement dans l'interface) :</p>
 * <ul>
 *   <li>le mot de passe est toujours hache en BCrypt, jamais stocke en clair ;</li>
 *   <li>le nom d'utilisateur est unique et normalise en minuscules ;</li>
 *   <li>le dernier administrateur actif ne peut etre ni retire ni desactive,
 *       sinon plus personne ne pourrait administrer l'application.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class UtilisateurService {

    private final UserRepository utilisateurs;
    private final PasswordEncoder encoder;

    public UtilisateurService(UserRepository utilisateurs, PasswordEncoder encoder) {
        this.utilisateurs = utilisateurs;
        this.encoder = encoder;
    }

    public List<User> lister() {
        return utilisateurs.findAll(Sort.by(Sort.Direction.ASC, "username"));
    }

    public User trouver(Long id) {
        return utilisateurs.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Utilisateur introuvable (id " + id + ")."));
    }

    public long compterAdministrateurs() {
        return utilisateurs.countByRoleAndEnabledTrue(Role.ADMIN);
    }

    @Transactional
    public User creer(String username, String nomComplet, String motDePasse, Role role) {
        String identifiant = username == null ? "" : username.trim().toLowerCase();
        if (identifiant.length() < 3 || identifiant.length() > 50) {
            throw new RegleMetierException("L'identifiant doit contenir entre 3 et 50 caracteres.");
        }
        if (utilisateurs.existsByUsername(identifiant)) {
            throw new RegleMetierException("L'identifiant « " + identifiant + " » est deja utilise.");
        }
        verifierMotDePasse(motDePasse);
        if (nomComplet == null || nomComplet.isBlank()) {
            throw new RegleMetierException("Le nom complet est obligatoire.");
        }
        User utilisateur = new User(identifiant, encoder.encode(motDePasse), nomComplet.trim(),
                role == null ? Role.EMPLOYEE : role);
        return utilisateurs.save(utilisateur);
    }

    @Transactional
    public User changerRole(Long id, Role role) {
        User utilisateur = trouver(id);
        if (utilisateur.isAdmin() && role != Role.ADMIN) {
            verifierDernierAdmin(utilisateur);
        }
        utilisateur.setRole(role == null ? Role.EMPLOYEE : role);
        return utilisateurs.save(utilisateur);
    }

    @Transactional
    public User basculerActivation(Long id, String usernameConnecte) {
        User utilisateur = trouver(id);
        if (utilisateur.getUsername().equalsIgnoreCase(usernameConnecte) && utilisateur.isEnabled()) {
            throw new RegleMetierException("Vous ne pouvez pas desactiver votre propre compte.");
        }
        if (utilisateur.isAdmin() && utilisateur.isEnabled()) {
            verifierDernierAdmin(utilisateur);
        }
        utilisateur.setEnabled(!utilisateur.isEnabled());
        return utilisateurs.save(utilisateur);
    }

    @Transactional
    public void reinitialiserMotDePasse(Long id, String motDePasse) {
        verifierMotDePasse(motDePasse);
        User utilisateur = trouver(id);
        utilisateur.setPassword(encoder.encode(motDePasse));
        utilisateurs.save(utilisateur);
    }

    private void verifierDernierAdmin(User utilisateur) {
        if (utilisateurs.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new RegleMetierException("Impossible : « " + utilisateur.getUsername()
                    + " » est le dernier administrateur actif.");
        }
    }

    private void verifierMotDePasse(String motDePasse) {
        if (motDePasse == null || motDePasse.length() < 6) {
            throw new RegleMetierException("Le mot de passe doit contenir au moins 6 caracteres.");
        }
    }
}
