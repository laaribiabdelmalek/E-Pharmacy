package com.epharmacy.service;

import com.epharmacy.dao.AuditLogDAO;
import com.epharmacy.dao.UtilisateurDAO;
import com.epharmacy.exception.BusinessException;
import com.epharmacy.exception.UnauthorizedException;
import com.epharmacy.model.AuditLog;
import com.epharmacy.model.Utilisateur;
import com.epharmacy.util.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tests des règles métier UtilisateurService")
public class UtilisateurServiceTest {

    @AfterEach
    void tearDown() {
        SessionManager.getInstance().fermerSession();
    }

    @Test
    @DisplayName("Test mot de passe valide standard")
    void testMotDePasseValide() {
        assertTrue(UtilisateurService.validerComplexiteMotDePasse("Admin@1234"));
        assertTrue(UtilisateurService.validerComplexiteMotDePasse("P@ssw0rd2026"));
        assertTrue(UtilisateurService.validerComplexiteMotDePasse("Complexe#1"));
    }

    @Test
    @DisplayName("Test mot de passe faible rejeté")
    void testMotDePasseFaible() {
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("court1!"));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("sansmajuscule1!"));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("SANSMINUSCULE1!"));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("SansChiffre!"));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("SansSpecial123"));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse(""));
        assertFalse(UtilisateurService.validerComplexiteMotDePasse("   "));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Admin@1234",
            "P@ssw0rd2026",
            "Complexe#1",
            "Super!Secr3t"
    })
    @DisplayName("Validation de complexité : mots de passe valides acceptés (paramétré)")
    void testParametriseValide(String password) {
        assertTrue(UtilisateurService.validerComplexiteMotDePasse(password),
                "Le mot de passe '" + password + "' devrait être valide");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "court1!",
            "sansmajuscule1!",
            "SANSMINUSCULE1!",
            "SansChiffre!",
            "SansSpecial123",
            "",
            "       "
    })
    @DisplayName("Validation de complexité : mots de passe faibles rejetés (paramétré)")
    void testParametriseInvalide(String password) {
        assertFalse(UtilisateurService.validerComplexiteMotDePasse(password),
                "Le mot de passe faible '" + password + "' devrait être rejeté");
    }

    @Test
    @DisplayName("RBAC : les opérations UtilisateurService exigent le rôle ADMIN")
    void testRbacAdminRequis() {
        UtilisateurService service = new UtilisateurService(new UtilisateurDAO(), new AuditLogDAO());
        assertThrows(UnauthorizedException.class, service::getTous);

        Utilisateur emp = new Utilisateur();
        emp.setIdUtilisateur(2);
        emp.setLogin("emp");
        emp.setRole("EMPLOYE");
        SessionManager.getInstance().ouvrirSession(emp);

        assertThrows(UnauthorizedException.class, service::getTous);
        assertThrows(UnauthorizedException.class, () -> service.desactiver(1));
    }

    @Test
    @DisplayName("Garde-fous admin : interdit auto-rétrogradation, auto-désactivation et suppression du dernier admin")
    void testGardeFousAdmin() {
        Utilisateur admin = new Utilisateur();
        admin.setIdUtilisateur(1);
        admin.setNom("Admin");
        admin.setPrenom("Principal");
        admin.setLogin("admin");
        admin.setRole("ADMIN");
        admin.setStatut("ACTIF");
        SessionManager.getInstance().ouvrirSession(admin);

        UtilisateurDAO mockUserDAO = new UtilisateurDAO() {
            @Override
            public Utilisateur findById(int id) {
                return id == 1 ? admin : null;
            }

            @Override
            public Utilisateur findByLogin(String login) {
                return "admin".equalsIgnoreCase(login) ? admin : null;
            }

            @Override
            public int countActiveAdmins() {
                return 1;
            }
        };
        AuditLogDAO mockAuditDAO = new AuditLogDAO() {
            @Override public void insert(AuditLog log) {}
            @Override public void insert(Connection conn, AuditLog log) {}
        };
        UtilisateurService service = new UtilisateurService(mockUserDAO, mockAuditDAO);

        assertThrows(BusinessException.class, () -> service.desactiver(1));

        Utilisateur demoteSelf = new Utilisateur(1, "Admin", "Principal", "admin", "hash", "EMPLOYE", "ACTIF", null);
        assertThrows(BusinessException.class, () -> service.modifier(demoteSelf));

        Utilisateur deactivateSelf = new Utilisateur(1, "Admin", "Principal", "admin", "hash", "ADMIN", "INACTIF", null);
        assertThrows(BusinessException.class, () -> service.modifier(deactivateSelf));
    }
}
