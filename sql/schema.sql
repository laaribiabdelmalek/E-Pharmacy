-- ============================================================================
-- E-PHARMACIE — Script Final Propre (100 % aligné avec les DAO Java v3)
-- Identifiants Admin par défaut :
--   Login        : admin
--   Mot de passe : admin123
-- ============================================================================

DROP DATABASE IF EXISTS e_pharmacie;
CREATE DATABASE e_pharmacie
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE e_pharmacie;

-- 1. Utilisateurs (colonne mot_de_passe_hash requise par UtilisateurDAO)
CREATE TABLE utilisateur (
                             id_utilisateur INT AUTO_INCREMENT PRIMARY KEY,
                             nom VARCHAR(100) NOT NULL,
                             prenom VARCHAR(100) NOT NULL,
                             login VARCHAR(50) NOT NULL UNIQUE,
                             mot_de_passe_hash VARCHAR(255) NOT NULL,
                             role ENUM('ADMIN', 'PHARMACIEN', 'EMPLOYE') NOT NULL DEFAULT 'EMPLOYE',
                             statut ENUM('ACTIF', 'INACTIF') NOT NULL DEFAULT 'ACTIF',
                             date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Paramètres Société (aligné avec ParametresSocieteDAO)
CREATE TABLE parametres_societe (
                                    id INT PRIMARY KEY DEFAULT 1,
                                    nom_pharmacie VARCHAR(150) NOT NULL,
                                    ice VARCHAR(30),
                                    identifiant_fiscal VARCHAR(30),
                                    rc VARCHAR(30),
                                    patente VARCHAR(30),
                                    telephone VARCHAR(30),
                                    email VARCHAR(100),
                                    adresse VARCHAR(255),
                                    ville VARCHAR(100),
                                    message_ticket VARCHAR(255) DEFAULT 'Merci de votre visite et prompt rétablissement !',
                                    theme_app VARCHAR(20) NOT NULL DEFAULT 'CLAIR'
) ENGINE=InnoDB;

-- 3. Fournisseurs (aligné avec FournisseurDAO)
CREATE TABLE fournisseur (
                             id_fournisseur INT AUTO_INCREMENT PRIMARY KEY,
                             ice VARCHAR(30),
                             raison_sociale VARCHAR(150) NOT NULL,
                             nom_commercial VARCHAR(150),
                             telephone VARCHAR(30),
                             email VARCHAR(100),
                             adresse VARCHAR(255),
                             ville VARCHAR(100),
                             nom_contact VARCHAR(100),
                             statut ENUM('ACTIF', 'INACTIF') NOT NULL DEFAULT 'ACTIF'
) ENGINE=InnoDB;

-- 4. Médicaments (aligné avec MedicamentDAO)
CREATE TABLE medicament (
                            id_medicament INT AUTO_INCREMENT PRIMARY KEY,
                            nom_commercial VARCHAR(150) NOT NULL,
                            dci VARCHAR(150),
                            dosage VARCHAR(80),
                            forme_pharmaceutique VARCHAR(80),
                            conditionnement VARCHAR(100),
                            laboratoire VARCHAR(100),
                            type_medicament VARCHAR(50),
                            conditions_conservation VARCHAR(100),
                            categorie VARCHAR(100),
                            prix_vente_public DECIMAL(10,2) NOT NULL CHECK (prix_vente_public >= 0),
                            seuil_minimal INT NOT NULL DEFAULT 10 CHECK (seuil_minimal >= 0),
                            statut ENUM('COMMERCIALISE', 'EN_RUPTURE', 'INACTIF') NOT NULL DEFAULT 'EN_RUPTURE',
                            quantite_disponible INT NOT NULL DEFAULT 0 CHECK (quantite_disponible >= 0),
                            ordonnance_requise BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB;

-- 5. Clients (aligné avec ClientDAO)
CREATE TABLE client (
                        id_client INT AUTO_INCREMENT PRIMARY KEY,
                        nom VARCHAR(100) NOT NULL,
                        prenom VARCHAR(100) NOT NULL,
                        telephone VARCHAR(30),
                        email VARCHAR(100),
                        adresse VARCHAR(255),
                        date_inscription DATE DEFAULT (CURRENT_DATE),
                        credit DECIMAL(10,2) NOT NULL DEFAULT 0.00 CHECK (credit >= 0),
                        plafond_credit DECIMAL(10,2) NOT NULL DEFAULT 1000.00 CHECK (plafond_credit >= 0),
                        statut ENUM('ACTIF', 'INACTIF') NOT NULL DEFAULT 'ACTIF'
) ENGINE=InnoDB;

-- 6. Approvisionnements (aligné avec ApprovisionnementDAO)
CREATE TABLE approvisionnement (
                                   id_approvisionnement INT AUTO_INCREMENT PRIMARY KEY,
                                   id_fournisseur INT NOT NULL,
                                   id_utilisateur INT NOT NULL,
                                   date_approvisionnement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   montant_total DECIMAL(10,2) NOT NULL DEFAULT 0.00 CHECK (montant_total >= 0),
                                   statut ENUM('En attente', 'Partiellement reçu', 'Reçu', 'Annulé') NOT NULL DEFAULT 'En attente',
                                   CONSTRAINT fk_appro_fournisseur FOREIGN KEY (id_fournisseur) REFERENCES fournisseur(id_fournisseur),
                                   CONSTRAINT fk_appro_utilisateur FOREIGN KEY (id_utilisateur) REFERENCES utilisateur(id_utilisateur)
) ENGINE=InnoDB;

-- 7. Lignes d'approvisionnement (aligné avec LigneApprovisionnementDAO)
CREATE TABLE ligne_approvisionnement (
                                         id_ligne_approvisionnement INT AUTO_INCREMENT PRIMARY KEY,
                                         id_approvisionnement INT NOT NULL,
                                         id_medicament INT NOT NULL,
                                         date_reception DATE NULL,
                                         quantite_commandee INT NOT NULL CHECK (quantite_commandee > 0),
                                         quantite_recue INT NOT NULL DEFAULT 0 CHECK (quantite_recue >= 0),
                                         prix_achat_unitaire DECIMAL(10,2) NOT NULL DEFAULT 0.00 CHECK (prix_achat_unitaire >= 0),
                                         CONSTRAINT fk_ligne_appro FOREIGN KEY (id_approvisionnement) REFERENCES approvisionnement(id_approvisionnement) ON DELETE CASCADE,
                                         CONSTRAINT fk_ligne_appro_med FOREIGN KEY (id_medicament) REFERENCES medicament(id_medicament)
) ENGINE=InnoDB;

-- 8. Lots FEFO (aligné avec LotDAO)
CREATE TABLE lot (
                     id_lot INT AUTO_INCREMENT PRIMARY KEY,
                     id_ligne_approvisionnement INT NOT NULL,
                     numero_lot VARCHAR(80) NOT NULL,
                     date_expiration DATE NOT NULL,
                     quantite_initiale INT NOT NULL CHECK (quantite_initiale > 0),
                     quantite_restante INT NOT NULL CHECK (quantite_restante >= 0),
                     CONSTRAINT uk_ligne_lot UNIQUE (id_ligne_approvisionnement, numero_lot),
                     CONSTRAINT fk_lot_ligne_appro FOREIGN KEY (id_ligne_approvisionnement) REFERENCES ligne_approvisionnement(id_ligne_approvisionnement)
) ENGINE=InnoDB;

-- 9. Ventes (aligné avec VenteDAO)
CREATE TABLE vente (
                       id_vente INT AUTO_INCREMENT PRIMARY KEY,
                       id_utilisateur INT NOT NULL,
                       id_client INT NULL,
                       date_vente DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       montant_total DECIMAL(10,2) NOT NULL DEFAULT 0.00 CHECK (montant_total >= 0),
                       mode_paiement ENUM('ESPECES', 'CARTE', 'CREDIT') NOT NULL DEFAULT 'ESPECES',
                       statut ENUM('VALIDEE', 'ANNULEE') NOT NULL DEFAULT 'VALIDEE',
                       CONSTRAINT fk_vente_utilisateur FOREIGN KEY (id_utilisateur) REFERENCES utilisateur(id_utilisateur),
                       CONSTRAINT fk_vente_client FOREIGN KEY (id_client) REFERENCES client(id_client)
) ENGINE=InnoDB;

-- 10. Lignes de vente (aligné avec LigneVenteDAO)
CREATE TABLE ligne_vente (
                             id_ligne_vente INT AUTO_INCREMENT PRIMARY KEY,
                             id_vente INT NOT NULL,
                             id_lot INT NOT NULL,
                             quantite INT NOT NULL CHECK (quantite > 0),
                             prix_unitaire_vente DECIMAL(10,2) NOT NULL CHECK (prix_unitaire_vente >= 0),
                             sous_total DECIMAL(10,2) NOT NULL CHECK (sous_total >= 0),
                             CONSTRAINT fk_lv_vente FOREIGN KEY (id_vente) REFERENCES vente(id_vente) ON DELETE CASCADE,
                             CONSTRAINT fk_lv_lot FOREIGN KEY (id_lot) REFERENCES lot(id_lot)
) ENGINE=InnoDB;

-- 11. Règlements crédits clients (aligné avec PaiementClientDAO)
CREATE TABLE paiement_client (
                                 id_paiement INT AUTO_INCREMENT PRIMARY KEY,
                                 id_client INT NOT NULL,
                                 id_utilisateur INT NOT NULL,
                                 montant DECIMAL(10,2) NOT NULL CHECK (montant > 0),
                                 mode_paiement ENUM('ESPECES', 'CARTE', 'VIREMENT') NOT NULL DEFAULT 'ESPECES',
                                 date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 CONSTRAINT fk_paiement_client FOREIGN KEY (id_client) REFERENCES client(id_client),
                                 CONSTRAINT fk_paiement_utilisateur FOREIGN KEY (id_utilisateur) REFERENCES utilisateur(id_utilisateur)
) ENGINE=InnoDB;

-- 12. Journal d'audit sécurité (aligné avec AuditLogDAO)
CREATE TABLE audit_log (
                           id_audit INT AUTO_INCREMENT PRIMARY KEY,
                           id_utilisateur INT NULL,
                           action VARCHAR(50) NOT NULL,
                           entite VARCHAR(50) NOT NULL,
                           id_entite INT NULL,
                           details TEXT,
                           date_action DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           CONSTRAINT fk_audit_utilisateur FOREIGN KEY (id_utilisateur) REFERENCES utilisateur(id_utilisateur) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ============================================================================
-- DONNÉES INITIALES : Profil Pharmacie + 1 Seul Administrateur Actif
-- ============================================================================

INSERT INTO parametres_societe (id, nom_pharmacie, ice, identifiant_fiscal, rc, patente, telephone, email, adresse, ville, message_ticket, theme_app)
VALUES (
           1,
           'Pharmacie E-Pharmacie',
           '001524896000045',
           '45896321',
           'RC 14520',
           '45218963',
           '05 24 43 00 00',
           'contact@epharmacie.ma',
           'Avenue Mohammed V, Guéliz',
           'Marrakech',
           'Merci de votre visite et prompt rétablissement !',
           'CLAIR'
       );

-- Compte Administrateur Unique
-- Login        : admin
-- Mot de passe : admin123
INSERT INTO utilisateur (nom, prenom, login, mot_de_passe_hash, role, statut)
VALUES (
           'Administrateur',
           'Principal',
           'admin',
           '$2a$10$DuyQ5.dzIJ2V552D3TEwPOY3pPO9M9nnnrx4o2QA1fWsttE3tzKwu',
           'ADMIN',
           'ACTIF'
       );