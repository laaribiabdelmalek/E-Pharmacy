-- ============================================================================
-- E-PHARMACIE — Jeu de données de démonstration (v3.0)
-- À exécuter après sql/schema.sql :
--   mysql -u root -p e_pharmacie < sql/data_sample.sql
--
-- Comptes de démonstration (hash BCrypt $2a$10$) :
--   admin      / admin123  (ADMIN)     — déjà créé par schema.sql
--   pharmacien / pharma123 (PHARMACIEN)
--   employe    / emp123    (EMPLOYE)
-- ============================================================================

USE e_pharmacie;

-- Utilisateurs de démonstration supplémentaires
INSERT INTO utilisateur (nom, prenom, login, mot_de_passe_hash, role, statut)
VALUES
    ('Bennani', 'Salma', 'pharmacien', '$2a$10$T5Nq/dB9/6b8W.uc8gQeqOsVIKoFh8rV5ouRdtCyHLz/snjT0/Dr2', 'PHARMACIEN', 'ACTIF'),
    ('Alami', 'Karim', 'employe', '$2a$10$trMcahFu.qQu6IS1uQpeXut4T6Inv9/Y.K98LjF.aEQU4AUA0ZY8W', 'EMPLOYE', 'ACTIF')
ON DUPLICATE KEY UPDATE
    mot_de_passe_hash = VALUES(mot_de_passe_hash),
    role = VALUES(role),
    statut = VALUES(statut);

-- Fournisseurs de démonstration
INSERT INTO fournisseur (ice, raison_sociale, nom_commercial, telephone, email, adresse, ville, nom_contact, statut)
VALUES
    ('001599887700012', 'Cooper Pharma Maroc', 'Cooper Pharma', '0522334455', 'commandes@cooperpharma.ma', 'Zone Industrielle Aïn Sebaâ', 'Casablanca', 'M. Tazi', 'ACTIF'),
    ('001899999000015', 'Sothema Laboratoires', 'Sothema', '0522445566', 'commercial@sothema.ma', 'Bouskoura Zone Industrielle', 'Casablanca', 'Mme Berrada', 'ACTIF');

-- Médicaments de démonstration (quantités cohérentes avec les lots ci-dessous)
INSERT INTO medicament (nom_commercial, dci, dosage, forme_pharmaceutique, conditionnement, laboratoire, type_medicament, conditions_conservation, categorie, prix_vente_public, seuil_minimal, statut, quantite_disponible, ordonnance_requise)
VALUES
    ('Doliprane 1000mg', 'Paracétamol', '1000 mg', 'COMPRIME', 'Boîte de 8', 'Sanofi', 'PRINCEPS', '< 25°C', 'Antalgique', 16.50, 20, 'COMMERCIALISE', 100, FALSE),
    ('Augmentin 1g Adulte', 'Amoxicilline / Acide clavulanique', '1000 mg / 125 mg', 'SACHET', 'Boîte de 12', 'GSK', 'PRINCEPS', '< 25°C', 'Antibiotique', 98.00, 15, 'COMMERCIALISE', 45, TRUE),
    ('Amoxicilline Laprophan 500mg', 'Amoxicilline', '500 mg', 'GELULE', 'Boîte de 12', 'Laprophan', 'GENERIQUE', '< 25°C', 'Antibiotique', 42.50, 15, 'COMMERCIALISE', 60, TRUE);

-- Clients de démonstration
INSERT INTO client (nom, prenom, telephone, email, adresse, credit, plafond_credit, statut)
VALUES
    ('El Fassi', 'Nadia', '0661998877', 'nadia.elfassi@gmail.com', '12 Rue de la Liberté, Guéliz, Marrakech', 0.00, 1500.00, 'ACTIF'),
    ('El Amrani', 'Youssef', '0662112233', 'y.elamrani@exemple.ma', '45 Avenue Allal El Fassi, Marrakech', 0.00, 1000.00, 'ACTIF');

-- Approvisionnement initial et lots associés (cohérence FEFO)
INSERT INTO approvisionnement (id_fournisseur, id_utilisateur, date_approvisionnement, montant_total, statut)
VALUES (1, 1, NOW(), 5495.00, 'Reçu');

SET @last_appro_id = LAST_INSERT_ID();

INSERT INTO ligne_approvisionnement (id_approvisionnement, id_medicament, date_reception, quantite_commandee, quantite_recue, prix_achat_unitaire)
VALUES
    (@last_appro_id, 1, CURDATE(), 100, 100, 11.50),
    (@last_appro_id, 2, CURDATE(), 45, 45, 68.00),
    (@last_appro_id, 3, CURDATE(), 60, 60, 21.42);

INSERT INTO lot (id_ligne_approvisionnement, numero_lot, date_expiration, quantite_initiale, quantite_restante)
SELECT id_ligne_approvisionnement, CONCAT('LOT-INIT-', id_medicament, '-A'), DATE_ADD(CURDATE(), INTERVAL 18 MONTH), quantite_recue, quantite_recue
FROM ligne_approvisionnement
WHERE id_approvisionnement = @last_appro_id;
