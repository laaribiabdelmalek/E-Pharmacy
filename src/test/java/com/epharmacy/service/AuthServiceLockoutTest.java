package com.epharmacy.service;

import com.epharmacy.dao.AuditLogDAO;
import com.epharmacy.dao.UtilisateurDAO;
import com.epharmacy.exception.UnauthorizedException;
import com.epharmacy.model.AuditLog;
import com.epharmacy.model.Utilisateur;
import com.epharmacy.util.PasswordUtils;
import com.epharmacy.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tests du verrouillage par force brute dans AuthService")
public class AuthServiceLockoutTest {

    private static final String VALID_HASH = PasswordUtils.hashPassword("ValidPassword1!");

    @AfterEach
    void tearDown() {
        SessionManager.getInstance().fermerSession();
    }

    // Dummy DAO pour tester la logique de lockout sans connexion MySQL active
    private static class MockUtilisateurDAO extends UtilisateurDAO {
        @Override
        public Utilisateur findByLogin(String login) {
            if ("target_user".equalsIgnoreCase(login) || "valid_user".equalsIgnoreCase(login)) {
                Utilisateur u = new Utilisateur();
                u.setIdUtilisateur(99);
                u.setLogin(login);
                u.setMotDePasseHash(VALID_HASH);
                u.setRole("EMPLOYE");
                u.setStatut("ACTIF");
                return u;
            }
            if ("inactive_user".equalsIgnoreCase(login)) {
                Utilisateur u = new Utilisateur();
                u.setIdUtilisateur(100);
                u.setLogin("inactive_user");
                u.setMotDePasseHash(VALID_HASH);
                u.setRole("EMPLOYE");
                u.setStatut("INACTIF");
                return u;
            }
            return null;
        }
    }

    private static class MockAuditDAO extends AuditLogDAO {
        @Override
        public void insert(AuditLog log) {
            // no-op pour les tests unitaires
        }

        @Override
        public void insert(Connection conn, AuditLog log) {
            // no-op
        }
    }

    @Test
    @DisplayName("5 échecs consécutifs déclenchent le verrouillage temporaire du compte")
    void testLockoutApres5Echecs() {
        AuthService authService = new AuthService(new MockUtilisateurDAO(), new MockAuditDAO());
        String login = "target_user";

        // 4 échecs
        for (int i = 0; i < 4; i++) {
            assertNull(authService.authentifier(login, "WrongPassword"),
                    "L'authentification avec mauvais mot de passe doit retourner null");
            assertFalse(authService.isLocked(login), "Le compte ne doit pas encore être verrouillé");
        }

        // 5ème échec
        assertNull(authService.authentifier(login, "WrongPassword"));
        assertTrue(authService.isLocked(login), "Le compte doit être verrouillé après 5 échecs");
        assertTrue(authService.getRemainingLockSeconds(login) > 0, "Il doit rester du temps de verrouillage");

        // Toute tentative subséquente doit lever UnauthorizedException
        assertThrows(UnauthorizedException.class, () -> authService.authentifier(login, "ValidPassword1!"));
    }

    @Test
    @DisplayName("Connexion valide réussit et compte inactif lève UnauthorizedException")
    void testConnexionValideEtInactif() {
        AuthService authService = new AuthService(new MockUtilisateurDAO(), new MockAuditDAO());

        Utilisateur ok = authService.authentifier(" valid_user ", "ValidPassword1!");
        assertNotNull(ok);
        assertEquals("EMPLOYE", ok.getRole());

        assertThrows(UnauthorizedException.class,
                () -> authService.authentifier("inactive_user", "ValidPassword1!"));
    }
}
