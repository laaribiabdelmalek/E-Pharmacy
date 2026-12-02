# Modélisation MERISE Complète — Système d'Information E-PHARMACIE (v3.0)

Ce dossier présente l'étude et la modélisation **MERISE** complète du système d'information **E-PHARMACIE**, établie exclusivement à partir du schéma SQL (`sql/schema.sql`), du jeu de données (`sql/data_sample.sql`) et de l'implémentation Java (`model/`, `dao/`, `service/`, `security/`, `print/`, `ui/`).

---

## Table des matières

1. [Règles de Gestion (RG) & Acteurs du Système](#1-règles-de-gestion-rg--acteurs-du-système)
2. [Dictionnaire des Données (DD) Épuré](#2-dictionnaire-des-données-dd-épuré)
3. [Matrice des Dépendances Fonctionnelles (MDF) & Couverture Minimale](#3-matrice-des-dépendances-fonctionnelles-mdf--couverture-minimale)
4. [Modèle Conceptuel des Données (MCD)](#4-modèle-conceptuel-des-données-mcd)
5. [Modèle Logique des Données (MLD) Relationnel](#5-modèle-logique-des-données-mld-relationnel)
6. [Modèle Conceptuel des Communications (MCC / Diagramme des Flux)](#6-modèle-conceptuel-des-communications-mcc--diagramme-des-flux)
7. [Modèle Organisationnel des Traitements (MOT)](#7-modèle-organisationnel-des-traitements-mot)

---

## 1. Règles de Gestion (RG) & Acteurs du Système

### 1.1. Règles de Gestion Métier

#### A. Gestion du Catalogue, des Stocks et Stratégie FEFO
- **RG-01 — Traçabilité par lots et stratégie FEFO :** Tout stock physique de médicament est géré par lots (`lot`) rattachés à une ligne d'approvisionnement. Lors d'une vente, le prélèvement s'effectue automatiquement selon la règle **FEFO** (*First Expired, First Out* : tri par `date_expiration ASC`) via `LotDAO.findDisponiblesByMedicament`.
- **RG-02 — Exclusion des lots expirés :** Un lot dont `date_expiration < CURDATE()` est considéré comme expiré (`Lot.isExpire()`) ; il est exclu du prélèvement FEFO, exclu du calcul de `quantite_disponible`, et toute tentative de vente sur un lot expiré est rejetée (`VenteService.enregistrerVente`).
- **RG-03 — Alerte de péremption proche :** Les lots non expirés et non vides (`quantite_restante > 0`) dont la date d'expiration est comprise dans les **90 jours** à venir (`date_expiration <= CURDATE() + 90 jours`) remontent en alerte sur le tableau de bord et dans le suivi des lots (`StockService.getLotsExpirationProche`).
- **RG-04 — Calcul et cohérence du stock disponible :** La quantité disponible d'un médicament (`medicament.quantite_disponible`) est recalculée transactionnellement (`StockService.recalculerStockDisponible`) comme la somme des `quantite_restante` des lots non expirés et non vides du médicament.
- **RG-05 — Transition automatique de statut & Seuil minimal :**
  - Si `quantite_disponible == 0` et que le médicament est `COMMERCIALISE`, son statut bascule automatiquement vers `EN_RUPTURE`.
  - Si `quantite_disponible > 0` et que le médicament est `EN_RUPTURE`, il repasse automatiquement à `COMMERCIALISE`.
  - Tout médicament `COMMERCIALISE` ou `EN_RUPTURE` dont `quantite_disponible <= seuil_minimal` (défaut `10`) déclenche une alerte de stock faible (`MedicamentDAO.findAlertesStock`).
- **RG-06 — Concurrence sur les stocks et comptes clients :** Les opérations critiques (vente, annulation de vente, règlement client, réception d'approvisionnement) s'exécutent dans des transactions JDBC (`autoCommit = false`) avec verrouillage pessimiste `SELECT ... FOR UPDATE` sur les lignes `lot`, `client`, `vente` et `approvisionnement`.

#### B. Gestion des Ventes (POS), Ordonnances et Crédits Clients
- **RG-07 — Ordonnance médicale obligatoire :** Si un médicament possède l'indicateur `ordonnance_requise = TRUE`, l'opérateur POS doit explicitement confirmer la vérification de la validité de l'ordonnance médicale avant l'ajout au panier (`VentePanel.ajouterAuPanier`). La présence de médicaments sous ordonnance est consignée dans le journal d'audit (`[Médicaments sous ordonnance inclus]`).
- **RG-08 — Intégrité d'une vente et typage monétaire :** Une vente doit contenir au moins une ligne (`quantite > 0`, `prix_unitaire_vente >= 0`). Tous les montants (`prix_vente_public`, `prix_unitaire_vente`, `sous_total`, `montant_total`, `credit`, `plafond_credit`, `montant`) sont calculés en `BigDecimal` avec arrondi `RoundingMode.HALF_UP` à 2 décimales.
- **RG-09 — Modes de paiement et vente comptoir :** Une vente peut être réglée en `ESPECES`, `CARTE` ou `CREDIT`. Pour une vente comptant (`ESPECES` ou `CARTE`), l'identification du client est facultative (`id_client` peut être `NULL`, libellé « Comptoir »).
- **RG-10 — Contrôle strict des ventes à crédit :** Une vente avec `mode_paiement = 'CREDIT'` impose obligatoirement :
  1. La sélection d'un client enregistré (`id_client` non nul) au statut `ACTIF`.
  2. Le respect du plafond de crédit : `client.credit + vente.montant_total <= client.plafond_credit` (défaut `1000.00` DH). À défaut, la transaction est annulée.
- **RG-11 — Annulation de vente :** Seule une vente au statut `VALIDEE` peut être annulée (`VenteService.annulerVente`), exclusivement par un utilisateur `ADMIN` ou `PHARMACIEN`, avec saisie d'un motif. L'annulation passe le statut de la vente à `ANNULEE`, restitue les quantités aux lots d'origine, recalcule `quantite_disponible` et `statut` des médicaments concernés, et défalque le montant du `credit` client (plancher à `0.00`) si la vente était à `CREDIT`.
- **RG-12 — Édition de justificatifs :** Chaque vente validée permet l'édition d'un ticket de caisse thermique 80 mm (`TicketPrintable`, numéro `VNT-XXXX`) et/ou d'une facture officielle A4 (`FacturePrintable`, numéro `FAC-AAAA-XXXX` avec mentions fiscales de `parametres_societe` et montant en toutes lettres en Dirhams).

#### C. Gestion des Règlements Clients
- **RG-13 — Règlement de dette client :** Tout règlement (`paiement_client`) doit avoir un montant strictement positif (`montant > 0`) et inférieur ou égal à la dette en cours (`montant <= client.credit`). Le mode de règlement autorisé est `ESPECES`, `CARTE` ou `VIREMENT`. Le solde `client.credit` est décrémenté atomiquement dans la même transaction.

#### D. Gestion des Approvisionnements et Réceptions
- **RG-14 — Processus d'approvisionnement en deux étapes :**
  1. **Création de commande (`creerCommande`) :** Nécessite un fournisseur actif et au moins une ligne (`quantite_commandee > 0`, `prix_achat_unitaire >= 0`). L'approvisionnement est créé au statut `En attente`, avec `quantite_recue = 0`, `date_reception = NULL`, et `montant_total` égal au total estimé (`SUM(quantite_commandee * prix_achat_unitaire)`). Un Bon de Commande A4 (`BonCommandePrintable`, `BC-AAAA-XXXX`) peut être imprimé.
  2. **Validation de réception (`validerReception`) :** Applicable uniquement aux commandes `En attente`. Au moins une unité doit être réceptionnée (`SUM(quantite_recue) > 0`).
- **RG-15 — Réception partielle ou totale et création des lots :**
  - Si `SUM(quantite_recue) < SUM(quantite_commandee)`, le statut final de l'approvisionnement passe à `Partiellement reçu` ; sinon à `Reçu`.
  - Le `montant_total` final est recalculé sur les quantités réellement reçues (`SUM(quantite_recue * prix_achat_unitaire)`).
  - Pour chaque ligne avec `quantite_recue > 0`, `date_reception` prend la date du jour et un lot est créé avec `quantite_initiale = quantite_restante = quantite_recue` et `date_expiration > date_du_jour` (défaut `+2 ans` si non renseignée). Si le numéro de lot est vide, le système génère un code unique `LOT-YYYYMMDD-XXXX`. Le couple `(id_ligne_approvisionnement, numero_lot)` est unique.
- **RG-16 — Annulation d'approvisionnement :** Une commande ne peut être annulée (`statut = 'Annulé'`) que lorsqu'elle est au statut `En attente` (`ApprovisionnementService.annulerCommande`).

#### E. Sécurité, RBAC, Suppression Logique, Paramétrage et Audit
- **RG-17 — Contrôle d'accès basé sur les rôles (RBAC) :** Trois rôles existent (`ADMIN`, `PHARMACIEN`, `EMPLOYE`) :
  - `ADMIN` : accès complet (utilisateurs, paramètres société & thème, annulation de ventes, modification des prix en POS, ventes, approvisionnements, stocks, clients, fournisseurs, catalogue).
  - `PHARMACIEN` : accès complet à l'activité officinale (ventes, modification de prix unitaire au POS, annulation de ventes, approvisionnements et réceptions, règlements clients, gestion catalogue/stock/tiers) ; pas d'accès aux modules `Utilisateurs` et `Paramètres`.
  - `EMPLOYE` : accès opérationnel (POS, consultation/gestion courante catalogue, stocks, clients, fournisseurs, approvisionnements), mais **prix unitaire en lecture seule au POS** (`inPrix` verrouillé sur `prix_vente_public`), interdiction d'annuler une vente (`AccessControl.require("ADMIN", "PHARMACIEN")`), et pas d'accès aux modules `Utilisateurs` et `Paramètres`.
- **RG-18 — Politique de mot de passe et protection anti-brute-force :**
  - Tout mot de passe doit contenir au minimum 8 caractères dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial, et est stocké haché en **BCrypt** (`mot_de_passe_hash`).
  - Après **5 tentatives de connexion échouées consécutives** sur un login, le compte est temporairement verrouillé pendant **60 secondes** (`AuthService`). Un compte au statut `INACTIF` se voit refuser la connexion.
- **RG-19 — Garde-fous d'administration :** Un administrateur connecté ne peut ni rétrograder son propre rôle ni désactiver son propre compte. Le système interdit la désactivation ou rétrogradation du **dernier administrateur actif** (`countActiveAdmins() <= 1`).
- **RG-20 — Suppression logique (*Soft Delete*) :** Aucune fiche maître (`utilisateur`, `fournisseur`, `client`, `medicament`) n'est supprimée physiquement ; la suppression bascule son statut vers `INACTIF`.
- **RG-21 — Traçabilité & Journal d'audit (`audit_log`) :** Toute action sensible (connexions réussies/échouées/refusées, déconnexion, vente, annulation de vente, création/réception/annulation de commande, règlement crédit, CRUD utilisateurs/clients/médicaments, changement de mot de passe, modification des paramètres via `ParametresService`) est tracée dans `audit_log` avec horodatage, entité cible (`entite`, `id_entite`) et `id_utilisateur` (nullable en cas d'échec sur login inconnu ou de suppression de l'utilisateur via `ON DELETE SET NULL`).
- **RG-22 — Paramètres société singleton :** La table `parametres_societe` est un singleton (`id = 1`) stockant la raison sociale, les identifiants fiscaux (`ice`, `identifiant_fiscal`, `rc`, `patente`), les coordonnées, le message de pied de ticket et le thème visuel (`CLAIR`, `SOMBRE`, `SYSTEME`).

---

### 1.2. Identification des Acteurs

| Catégorie | Acteur | Rôle / Responsabilités dans le SI |
|---|---|---|
| **Acteurs internes** | **Administrateur (`ADMIN`)** | Gère les comptes utilisateurs et habilitations RBAC, configure les paramètres légaux/fiscaux et le thème de l'officine, supervise l'audit, et dispose de tous les droits officinaux (ventes, annulations, stocks, achats). |
| **Acteurs internes** | **Pharmacien (`PHARMACIEN`)** | Gère le catalogue des médicaments, contrôle la délivrance sous ordonnance, réalise et annule des ventes, peut ajuster le prix unitaire en caisse, pilote les approvisionnements et encaisse les règlements de crédit client. |
| **Acteurs internes** | **Employé (`EMPLOYE`)** | Accueille le client au comptoir (POS), vérifie la présence d'une ordonnance si requise, enregistre les ventes au prix public imposé (lecture seule), gère les fiches courantes (clients, stock, réceptions) sans pouvoir annuler de vente ni accéder à l'administration. |
| **Acteurs internes** | **Système E-PHARMACIE (Automate)** | Applique les règles transactionnelles (FEFO, verrouillage `FOR UPDATE`, calcul des totaux et stocks, bascule automatique `COMMERCIALISE`/`EN_RUPTURE`, verrouillage anti-brute-force, génération `LOT-YYYYMMDD-XXXX`, journalisation `audit_log`). |
| **Acteurs externes** | **Client** | Particulier de passage (*Comptoir*) ou client enregistré disposant d'un compte crédit plafonné. Sollicite des médicaments (avec ordonnance le cas échéant), règle au comptant (`ESPECES`/`CARTE`) ou à `CREDIT`, rembourse ses créances (`paiement_client`) et reçoit son ticket/facture. |
| **Acteurs externes** | **Fournisseur** | Grossiste ou laboratoire pharmaceutique (`ICE`, raison sociale, contact). Reçoit les bons de commande (`BC-AAAA-XXXX`) et assure la livraison des lots de médicaments avec numéros de lot et dates d'expiration. |

---

## 2. Dictionnaire des Données (DD) Épuré

Pour respecter la norme MERISE (absence de synonymes et de polysèmes), chaque propriété portant le même nom dans plusieurs tables SQL (ex. `nom`, `statut`, `ice`, `montant_total`, `mode_paiement`, `nom_commercial`) est désambiguïsée par un code unique, avec mention explicite de la colonne physique dans `sql/schema.sql`. Les clés étrangères sont exclues en tant que propriétés propres (elles apparaîtront par migration au MLD).

| Code / Nom de la donnée | Signification / Description | Type & Taille | Nature | Règle de calcul / Contraintes | Entité / Table associée |
|---|---|---|---|---|---|
| `id_utilisateur` | Identifiant unique du compte utilisateur | `INT` (Auto-incrément) | E | Clé primaire (`PK`), non nul | `UTILISATEUR` (`utilisateur`) |
| `nom_utilisateur` *(SQL: `nom`)* | Nom de famille de l'utilisateur | `VARCHAR(100)` | E | Obligatoire (`NOT NULL`) | `UTILISATEUR` (`utilisateur`) |
| `prenom_utilisateur` *(SQL: `prenom`)* | Prénom de l'utilisateur | `VARCHAR(100)` | E | Obligatoire (`NOT NULL`) | `UTILISATEUR` (`utilisateur`) |
| `login` | Identifiant unique de connexion | `VARCHAR(50)` | E | `NOT NULL`, `UNIQUE`, normalisé (`trim`) | `UTILISATEUR` (`utilisateur`) |
| `mot_de_passe_hash` | Empreinte cryptographique du mot de passe | `VARCHAR(255)` | E | `NOT NULL`, hachage BCrypt (`$2a$10$`) ; mot de passe source >= 8 car. (maj, min, chiffre, spécial) | `UTILISATEUR` (`utilisateur`) |
| `role` | Rôle RBAC attribué à l'utilisateur | `ENUM(20)` | E | Valeurs : `ADMIN`, `PHARMACIEN`, `EMPLOYE` ; défaut `EMPLOYE` | `UTILISATEUR` (`utilisateur`) |
| `statut_utilisateur` *(SQL: `statut`)* | État logique du compte utilisateur | `ENUM(10)` | E | Valeurs : `ACTIF`, `INACTIF` ; défaut `ACTIF` | `UTILISATEUR` (`utilisateur`) |
| `date_creation` | Date et heure de création du compte | `DATETIME` | E | `NOT NULL`, défaut `CURRENT_TIMESTAMP` | `UTILISATEUR` (`utilisateur`) |
| `id_param` *(SQL: `id`)* | Identifiant technique du profil société | `INT` | P | `PK`, valeur singleton fixe `1` | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `nom_pharmacie` | Dénomination officielle de l'officine | `VARCHAR(150)` | P | `NOT NULL` | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `ice_societe` *(SQL: `ice`)* | Identifiant Commun de l'Entreprise (pharmacie) | `VARCHAR(30)` | P | Optionnel, imprimé sur ticket, facture et BC | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `identifiant_fiscal` | Numéro d'Identification Fiscale (I.F.) | `VARCHAR(30)` | P | Optionnel, imprimé sur facture A4 | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `rc` | Numéro au Registre du Commerce | `VARCHAR(30)` | P | Optionnel, imprimé sur facture A4 | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `patente` | Numéro de taxe professionnelle (Patente) | `VARCHAR(30)` | P | Optionnel, imprimé sur facture A4 | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `telephone_societe` *(SQL: `telephone`)* | Numéro de téléphone de la pharmacie | `VARCHAR(30)` | P | Optionnel | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `email_societe` *(SQL: `email`)* | Adresse courriel de la pharmacie | `VARCHAR(100)` | P | Optionnel | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `adresse_societe` *(SQL: `adresse`)* | Adresse postale de l'officine | `VARCHAR(255)` | P | Optionnel | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `ville_societe` *(SQL: `ville`)* | Ville d'implantation de la pharmacie | `VARCHAR(100)` | P | Optionnel | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `message_ticket` | Mention affichée en pied de ticket thermique | `VARCHAR(255)` | P | Défaut : `'Merci de votre visite et prompt rétablissement !'` | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `theme_app` | Thème visuel de l'interface graphique | `VARCHAR(20)` | P | `NOT NULL`, valeurs applicatives : `CLAIR`, `SOMBRE`, `SYSTEME` ; défaut `CLAIR` | `PARAMETRES_SOCIETE` (`parametres_societe`) |
| `id_fournisseur` | Identifiant unique du fournisseur | `INT` (Auto-incrément) | E | `PK`, non nul | `FOURNISSEUR` (`fournisseur`) |
| `ice_fournisseur` *(SQL: `ice`)* | Identifiant Commun de l'Entreprise (fournisseur) | `VARCHAR(30)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `raison_sociale` | Dénomination juridique du fournisseur | `VARCHAR(150)` | E | `NOT NULL` | `FOURNISSEUR` (`fournisseur`) |
| `nom_commercial_fournisseur` *(SQL: `nom_commercial`)* | Enseigne ou nom commercial du fournisseur | `VARCHAR(150)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `telephone_fournisseur` *(SQL: `telephone`)* | Téléphone du fournisseur | `VARCHAR(30)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `email_fournisseur` *(SQL: `email`)* | Adresse courriel du fournisseur | `VARCHAR(100)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `adresse_fournisseur` *(SQL: `adresse`)* | Adresse postale du fournisseur | `VARCHAR(255)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `ville_fournisseur` *(SQL: `ville`)* | Ville du fournisseur | `VARCHAR(100)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `nom_contact` | Nom de l'interlocuteur commercial | `VARCHAR(100)` | E | Optionnel | `FOURNISSEUR` (`fournisseur`) |
| `statut_fournisseur` *(SQL: `statut`)* | État logique du fournisseur | `ENUM(10)` | E | Valeurs : `ACTIF`, `INACTIF` ; défaut `ACTIF` | `FOURNISSEUR` (`fournisseur`) |
| `id_medicament` | Identifiant unique du médicament | `INT` (Auto-incrément) | E | `PK`, non nul | `MEDICAMENT` (`medicament`) |
| `nom_commercial_med` *(SQL: `nom_commercial`)* | Nom de spécialité du médicament | `VARCHAR(150)` | E | `NOT NULL` | `MEDICAMENT` (`medicament`) |
| `dci` | Dénomination Commune Internationale | `VARCHAR(150)` | E | Optionnel (ex. Paracétamol) | `MEDICAMENT` (`medicament`) |
| `dosage` | Concentration du principe actif | `VARCHAR(80)` | E | Optionnel (ex. `1000 mg`) | `MEDICAMENT` (`medicament`) |
| `forme_pharmaceutique` | Forme galénique (comprimé, gélule, sachet...) | `VARCHAR(80)` | E | Optionnel | `MEDICAMENT` (`medicament`) |
| `conditionnement` | Format de boîte / présentation | `VARCHAR(100)` | E | Optionnel (ex. `Boîte de 8`) | `MEDICAMENT` (`medicament`) |
| `laboratoire` | Laboratoire fabricant | `VARCHAR(100)` | E | Optionnel | `MEDICAMENT` (`medicament`) |
| `type_medicament` | Catégorie réglementaire (`PRINCEPS`, `GENERIQUE`...) | `VARCHAR(50)` | E | Optionnel | `MEDICAMENT` (`medicament`) |
| `conditions_conservation` | Contraintes de température/stockage | `VARCHAR(100)` | E | Optionnel (ex. `< 25°C`) | `MEDICAMENT` (`medicament`) |
| `categorie` | Classe thérapeutique | `VARCHAR(100)` | E | Optionnel (ex. `Antalgique`, `Antibiotique`) | `MEDICAMENT` (`medicament`) |
| `prix_vente_public` | Prix unitaire de vente public (DH) | `DECIMAL(10,2)` | E | `NOT NULL`, `CHECK (prix_vente_public >= 0)` | `MEDICAMENT` (`medicament`) |
| `seuil_minimal` | Seuil de déclenchement d'alerte de stock faible | `INT` | P | `NOT NULL`, défaut `10`, `CHECK (seuil_minimal >= 0)` | `MEDICAMENT` (`medicament`) |
| `statut_medicament` *(SQL: `statut`)* | État de disponibilité / commercialisation | `ENUM(15)` | C / E | `COMMERCIALISE`, `EN_RUPTURE`, `INACTIF` ; défaut `EN_RUPTURE` ; bascule auto selon `quantite_disponible` (sauf `INACTIF`) | `MEDICAMENT` (`medicament`) |
| `quantite_disponible` | Stock total vendable non expiré | `INT` | C | Persisté par recalcul : `SUM(lot.quantite_restante)` où `lot.date_expiration >= CURDATE()` ; `>= 0` | `MEDICAMENT` (`medicament`) |
| `ordonnance_requise` | Indicateur de prescription médicale obligatoire | `BOOLEAN` | E | `NOT NULL`, défaut `FALSE` | `MEDICAMENT` (`medicament`) |
| `id_client` | Identifiant unique du client | `INT` (Auto-incrément) | E | `PK`, non nul | `CLIENT` (`client`) |
| `nom_client` *(SQL: `nom`)* | Nom de famille du client | `VARCHAR(100)` | E | `NOT NULL` | `CLIENT` (`client`) |
| `prenom_client` *(SQL: `prenom`)* | Prénom du client | `VARCHAR(100)` | E | `NOT NULL` | `CLIENT` (`client`) |
| `telephone_client` *(SQL: `telephone`)* | Numéro de téléphone du client | `VARCHAR(30)` | E | Optionnel | `CLIENT` (`client`) |
| `email_client` *(SQL: `email`)* | Adresse courriel du client | `VARCHAR(100)` | E | Optionnel | `CLIENT` (`client`) |
| `adresse_client` *(SQL: `adresse`)* | Adresse postale du client | `VARCHAR(255)` | E | Optionnel | `CLIENT` (`client`) |
| `date_inscription` | Date d'enregistrement du client | `DATE` | E | Défaut `CURRENT_DATE` | `CLIENT` (`client`) |
| `credit` | Solde de dette client en cours (DH) | `DECIMAL(10,2)` | C | Défaut `0.00`, `>= 0` ; `SUM(ventes VALIDEE à CREDIT) - SUM(paiement_client)` ; `<= plafond_credit` lors d'une vente | `CLIENT` (`client`) |
| `plafond_credit` | Limite maximale d'encours crédit autorisée (DH) | `DECIMAL(10,2)` | P | `NOT NULL`, défaut `1000.00`, `CHECK (plafond_credit >= 0)` | `CLIENT` (`client`) |
| `statut_client` *(SQL: `statut`)* | État logique de la fiche client | `ENUM(10)` | E | Valeurs : `ACTIF`, `INACTIF` ; défaut `ACTIF` | `CLIENT` (`client`) |
| `id_approvisionnement` | Identifiant unique de la commande d'approvisionnement | `INT` (Auto-incrément) | E | `PK`, non nul | `APPROVISIONNEMENT` (`approvisionnement`) |
| `date_approvisionnement` | Date et heure de création de la commande | `DATETIME` | E | `NOT NULL`, défaut `CURRENT_TIMESTAMP` | `APPROVISIONNEMENT` (`approvisionnement`) |
| `montant_total_appro` *(SQL: `montant_total`)* | Montant total de l'approvisionnement (DH) | `DECIMAL(10,2)` | C | À la commande : `SUM(quantite_commandee * prix_achat_unitaire)` ; à la réception : `SUM(quantite_recue * prix_achat_unitaire)` ; `>= 0` | `APPROVISIONNEMENT` (`approvisionnement`) |
| `statut_appro` *(SQL: `statut`)* | État d'avancement de l'approvisionnement | `ENUM(20)` | E | `En attente`, `Partiellement reçu`, `Reçu`, `Annulé` ; défaut `En attente` | `APPROVISIONNEMENT` (`approvisionnement`) |
| `id_ligne_approvisionnement` | Identifiant unique de la ligne d'approvisionnement | `INT` (Auto-incrément) | E | `PK`, non nul | `LIGNE_APPROVISIONNEMENT` (`ligne_approvisionnement`) |
| `date_reception` | Date effective de réception de la ligne | `DATE` | E | `NULL` tant que non reçue ou si `quantite_recue = 0` | `LIGNE_APPROVISIONNEMENT` (`ligne_approvisionnement`) |
| `quantite_commandee` | Quantité commandée au fournisseur | `INT` | E | `NOT NULL`, `CHECK (quantite_commandee > 0)` | `LIGNE_APPROVISIONNEMENT` (`ligne_approvisionnement`) |
| `quantite_recue` | Quantité effectivement livrée et contrôlée | `INT` | E | `NOT NULL`, défaut `0`, `CHECK (quantite_recue >= 0)` | `LIGNE_APPROVISIONNEMENT` (`ligne_approvisionnement`) |
| `prix_achat_unitaire` | Prix unitaire d'achat négocié (DH) | `DECIMAL(10,2)` | E | `NOT NULL`, défaut `0.00`, `CHECK (prix_achat_unitaire >= 0)` | `LIGNE_APPROVISIONNEMENT` (`ligne_approvisionnement`) |
| `id_lot` | Identifiant unique du lot physique | `INT` (Auto-incrément) | E | `PK`, non nul | `LOT` (`lot`) |
| `numero_lot` | Numéro de lot fabricant ou généré (`LOT-YYYYMMDD-XXXX`) | `VARCHAR(80)` | E | `NOT NULL`, unique par ligne (`UNIQUE(id_ligne_approvisionnement, numero_lot)`) | `LOT` (`lot`) |
| `date_expiration` | Date de péremption du lot | `DATE` | E | `NOT NULL`, strictement `> date_du_jour` à la réception | `LOT` (`lot`) |
| `quantite_initiale` | Quantité entrée en stock lors de la réception du lot | `INT` | E | `NOT NULL`, `CHECK (quantite_initiale > 0)`, `= quantite_recue` à la création | `LOT` (`lot`) |
| `quantite_restante` | Solde physique restant dans le lot | `INT` | C / E | `NOT NULL`, `CHECK (quantite_restante >= 0)` ; `quantite_initiale - SUM(qte vendues VALIDEE) + SUM(qte annulées)` | `LOT` (`lot`) |
| `id_vente` | Identifiant unique de la transaction de vente | `INT` (Auto-incrément) | E | `PK`, non nul | `VENTE` (`vente`) |
| `date_vente` | Date et heure de validation de la vente | `DATETIME` | E | `NOT NULL`, défaut `CURRENT_TIMESTAMP` | `VENTE` (`vente`) |
| `montant_total_vente` *(SQL: `montant_total`)* | Montant total TTC de la vente (DH) | `DECIMAL(10,2)` | C | `SUM(ligne_vente.sous_total)` arrondi `HALF_UP` à 2 décimales ; `>= 0` | `VENTE` (`vente`) |
| `mode_paiement_vente` *(SQL: `mode_paiement`)* | Mode de règlement de la vente | `ENUM(10)` | E | `ESPECES`, `CARTE`, `CREDIT` ; défaut `ESPECES` | `VENTE` (`vente`) |
| `statut_vente` *(SQL: `statut`)* | État de validité de la vente | `ENUM(10)` | E | `VALIDEE`, `ANNULEE` ; défaut `VALIDEE` | `VENTE` (`vente`) |
| `id_ligne_vente` | Identifiant technique de la ligne de vente | `INT` (Auto-incrément) | E | `PK` technique en MLD/SQL (porte l'association `CONTENIR`) | `CONTENIR` / `ligne_vente` |
| `quantite_vendue` *(SQL: `quantite`)* | Quantité prélevée sur le lot pour cette vente | `INT` | E | `NOT NULL`, `CHECK (quantite > 0)` | `CONTENIR` / `ligne_vente` |
| `prix_unitaire_vente` | Prix unitaire appliqué lors de la vente (DH) | `DECIMAL(10,2)` | E | `NOT NULL`, `>= 0` (verrouillé à `prix_vente_public` pour `EMPLOYE`) | `CONTENIR` / `ligne_vente` |
| `sous_total` | Montant de la ligne de vente (DH) | `DECIMAL(10,2)` | C | `quantite_vendue * prix_unitaire_vente` (arrondi `HALF_UP`, 2 décimales) ; `>= 0` | `CONTENIR` / `ligne_vente` |
| `id_paiement` | Identifiant unique du règlement client | `INT` (Auto-incrément) | E | `PK`, non nul | `PAIEMENT_CLIENT` (`paiement_client`) |
| `montant_paiement` *(SQL: `montant`)* | Montant encaissé pour solder le crédit (DH) | `DECIMAL(10,2)` | E | `NOT NULL`, `0 < montant <= client.credit` | `PAIEMENT_CLIENT` (`paiement_client`) |
| `mode_paiement_reglement` *(SQL: `mode_paiement`)* | Moyen de règlement du crédit | `ENUM(10)` | E | `ESPECES`, `CARTE`, `VIREMENT` ; défaut `ESPECES` | `PAIEMENT_CLIENT` (`paiement_client`) |
| `date_paiement` | Date et heure d'encaissement du règlement | `DATETIME` | E | `NOT NULL`, défaut `CURRENT_TIMESTAMP` | `PAIEMENT_CLIENT` (`paiement_client`) |
| `id_audit` | Identifiant unique de l'événement d'audit | `INT` (Auto-incrément) | E | `PK`, non nul | `AUDIT_LOG` (`audit_log`) |
| `action` | Code de l'action exécutée | `VARCHAR(50)` | E | `NOT NULL` (ex. `VENTE_EFFECTUEE`, `ANNULATION_VENTE`, `REGLEMENT_CREDIT`) | `AUDIT_LOG` (`audit_log`) |
| `entite` | Type d'entité métier concernée | `VARCHAR(50)` | E | `NOT NULL` (ex. `VENTE`, `CLIENT`, `UTILISATEUR`, `APPROVISIONNEMENT`) | `AUDIT_LOG` (`audit_log`) |
| `id_entite` | Identifiant de l'occurrence métier auditée | `INT` | E | Nullable (ex. login inconnu lors d'un échec d'authentification) | `AUDIT_LOG` (`audit_log`) |
| `details` | Description détaillée et contextualisée de l'événement | `TEXT` | E | Optionnel | `AUDIT_LOG` (`audit_log`) |
| `date_action` | Horodatage de l'événement audité | `DATETIME` | E | `NOT NULL`, défaut `CURRENT_TIMESTAMP` | `AUDIT_LOG` (`audit_log`) |

> **Synonymes et attributs transitoires écartés du DD :**
> Les attributs Java suivants présents dans `model/` sont issus de jointures SQL ou de calculs d'affichage et ont été exclus du dictionnaire pour éviter toute redondance : `Lot.nomMedicament`, `Lot.idMedicament`, `LigneApprovisionnement.nomMedicament`, `LigneVente.nomMedicament`, `LigneVente.numeroLot`, `LigneVente.dosage`, `Vente.nomClient`, `Vente.nomUtilisateur`, `Approvisionnement.nomFournisseur`, `Approvisionnement.nomUtilisateur`, `PaiementClient.nomClient`, `PaiementClient.nomUtilisateur`, `AuditLog.loginUtilisateur`, ainsi que les méthodes de formatage (`getNomComplet()`).

---

## 3. Matrice des Dépendances Fonctionnelles (MDF) & Couverture Minimale

### 3.1. Matrice des Dépendances Fonctionnelles Élémentaires et Directes

Les colonnes représentent les **identifiants** (sources des DF) et les lignes les **propriétés non-clés** (cibles). Le symbole `1` indique une **dépendance fonctionnelle élémentaire et directe** (`Identifiant -> Propriété`).

> Légende des identifiants en colonnes :
> - **I1** : `id_utilisateur` | **I2** : `id_param` | **I3** : `id_fournisseur` | **I4** : `id_medicament` | **I5** : `id_client`
> - **I6** : `id_approvisionnement` | **I7** : `id_ligne_approvisionnement` | **I8** : `id_lot` | **I9** : `id_vente`
> - **I10** : `(id_vente, id_lot)` *(ou clé technique `id_ligne_vente`)* | **I11** : `id_paiement` | **I12** : `id_audit`

| Propriété non-clé | I1 | I2 | I3 | I4 | I5 | I6 | I7 | I8 | I9 | I10 | I11 | I12 |
|---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| `nom_utilisateur`, `prenom_utilisateur`, `login`, `mot_de_passe_hash`, `role`, `statut_utilisateur`, `date_creation` | **1** | | | | | | | | | | | |
| `nom_pharmacie`, `ice_societe`, `identifiant_fiscal`, `rc`, `patente`, `telephone_societe`, `email_societe`, `adresse_societe`, `ville_societe`, `message_ticket`, `theme_app` | | **1** | | | | | | | | | | |
| `ice_fournisseur`, `raison_sociale`, `nom_commercial_fournisseur`, `telephone_fournisseur`, `email_fournisseur`, `adresse_fournisseur`, `ville_fournisseur`, `nom_contact`, `statut_fournisseur` | | | **1** | | | | | | | | | |
| `nom_commercial_med`, `dci`, `dosage`, `forme_pharmaceutique`, `conditionnement`, `laboratoire`, `type_medicament`, `conditions_conservation`, `categorie`, `prix_vente_public`, `seuil_minimal`, `statut_medicament`, `quantite_disponible`, `ordonnance_requise` | | | | **1** | | | | | | | | |
| `nom_client`, `prenom_client`, `telephone_client`, `email_client`, `adresse_client`, `date_inscription`, `credit`, `plafond_credit`, `statut_client` | | | | | **1** | | | | | | | |
| `date_approvisionnement`, `montant_total_appro`, `statut_appro` | | | | | | **1** | | | | | | |
| `date_reception`, `quantite_commandee`, `quantite_recue`, `prix_achat_unitaire` | | | | | | | **1** | | | | | |
| `numero_lot`, `date_expiration`, `quantite_initiale`, `quantite_restante` | | | | | | | | **1** | | | | |
| `date_vente`, `montant_total_vente`, `mode_paiement_vente`, `statut_vente` | | | | | | | | | **1** | | | |
| `quantite_vendue`, `prix_unitaire_vente`, `sous_total` | | | | | | | | | | **1** | | |
| `montant_paiement`, `mode_paiement_reglement`, `date_paiement` | | | | | | | | | | | **1** | |
| `action`, `entite`, `id_entite`, `details`, `date_action` | | | | | | | | | | | | **1** |

**Dépendances fonctionnelles supplémentaires entre identifiants (justifiant les associations `1,1 - 0,n` et `0,1 - 0,n`) :**
- `id_approvisionnement -> id_fournisseur, id_utilisateur`
- `id_ligne_approvisionnement -> id_approvisionnement, id_medicament`
- `id_lot -> id_ligne_approvisionnement`
- `id_vente -> id_utilisateur` et `id_vente -> id_client` *(fonctionnelle partielle / optionnelle : 0 ou 1 client)*
- `id_paiement -> id_client, id_utilisateur`
- `id_audit -> id_utilisateur` *(fonctionnelle partielle / optionnelle : 0 ou 1 utilisateur)*

---

### 3.2. Couverture Minimale (Regroupement par Identifiant)

Par application de la couverture minimale (suppression des redondances et regroupement des attributs ayant même partie gauche), on obtient les **11 ensembles d'entités** et **1 ensemble d'association porteuse de données** :

1. **`id_utilisateur`** -> `nom_utilisateur`, `prenom_utilisateur`, `login`, `mot_de_passe_hash`, `role`, `statut_utilisateur`, `date_creation` *(Entité `UTILISATEUR`)*
2. **`id_param`** -> `nom_pharmacie`, `ice_societe`, `identifiant_fiscal`, `rc`, `patente`, `telephone_societe`, `email_societe`, `adresse_societe`, `ville_societe`, `message_ticket`, `theme_app` *(Entité `PARAMETRES_SOCIETE`)*
3. **`id_fournisseur`** -> `ice_fournisseur`, `raison_sociale`, `nom_commercial_fournisseur`, `telephone_fournisseur`, `email_fournisseur`, `adresse_fournisseur`, `ville_fournisseur`, `nom_contact`, `statut_fournisseur` *(Entité `FOURNISSEUR`)*
4. **`id_medicament`** -> `nom_commercial_med`, `dci`, `dosage`, `forme_pharmaceutique`, `conditionnement`, `laboratoire`, `type_medicament`, `conditions_conservation`, `categorie`, `prix_vente_public`, `seuil_minimal`, `statut_medicament`, `quantite_disponible`, `ordonnance_requise` *(Entité `MEDICAMENT`)*
5. **`id_client`** -> `nom_client`, `prenom_client`, `telephone_client`, `email_client`, `adresse_client`, `date_inscription`, `credit`, `plafond_credit`, `statut_client` *(Entité `CLIENT`)*
6. **`id_approvisionnement`** -> `date_approvisionnement`, `montant_total_appro`, `statut_appro`, `[id_fournisseur, id_utilisateur]` *(Entité `APPROVISIONNEMENT`)*
7. **`id_ligne_approvisionnement`** -> `date_reception`, `quantite_commandee`, `quantite_recue`, `prix_achat_unitaire`, `[id_approvisionnement, id_medicament]` *(Entité `LIGNE_APPROVISIONNEMENT`)*
8. **`id_lot`** -> `numero_lot`, `date_expiration`, `quantite_initiale`, `quantite_restante`, `[id_ligne_approvisionnement]` *(Entité `LOT`)*
9. **`id_vente`** -> `date_vente`, `montant_total_vente`, `mode_paiement_vente`, `statut_vente`, `[id_utilisateur, id_client?]` *(Entité `VENTE`)*
10. **`(id_vente, id_lot)`** *(représenté techniquement par `id_ligne_vente`)* -> `quantite_vendue`, `prix_unitaire_vente`, `sous_total` *(Association porteuse `CONTENIR` entre `VENTE` et `LOT`)*
11. **`id_paiement`** -> `montant_paiement`, `mode_paiement_reglement`, `date_paiement`, `[id_client, id_utilisateur]` *(Entité `PAIEMENT_CLIENT`)*
12. **`id_audit`** -> `action`, `entite`, `id_entite`, `details`, `date_action`, `[id_utilisateur?]` *(Entité `AUDIT_LOG`)*

---

## 4. Modèle Conceptuel des Données (MCD)

### 4.1. Liste des Entités

1. **`UTILISATEUR`** (`#id_utilisateur`, `nom_utilisateur`, `prenom_utilisateur`, `login`, `mot_de_passe_hash`, `role`, `statut_utilisateur`, `date_creation`)
2. **`PARAMETRES_SOCIETE`** (`#id_param`, `nom_pharmacie`, `ice_societe`, `identifiant_fiscal`, `rc`, `patente`, `telephone_societe`, `email_societe`, `adresse_societe`, `ville_societe`, `message_ticket`, `theme_app`) — *Entité de paramétrage singleton (`id = 1`), sans dépendance structurelle avec les entités opérationnelles.*
3. **`FOURNISSEUR`** (`#id_fournisseur`, `ice_fournisseur`, `raison_sociale`, `nom_commercial_fournisseur`, `telephone_fournisseur`, `email_fournisseur`, `adresse_fournisseur`, `ville_fournisseur`, `nom_contact`, `statut_fournisseur`)
4. **`MEDICAMENT`** (`#id_medicament`, `nom_commercial_med`, `dci`, `dosage`, `forme_pharmaceutique`, `conditionnement`, `laboratoire`, `type_medicament`, `conditions_conservation`, `categorie`, `prix_vente_public`, `seuil_minimal`, `statut_medicament`, `quantite_disponible`, `ordonnance_requise`)
5. **`CLIENT`** (`#id_client`, `nom_client`, `prenom_client`, `telephone_client`, `email_client`, `adresse_client`, `date_inscription`, `credit`, `plafond_credit`, `statut_client`)
6. **`APPROVISIONNEMENT`** (`#id_approvisionnement`, `date_approvisionnement`, `montant_total_appro`, `statut_appro`)
7. **`LIGNE_APPROVISIONNEMENT`** (`#id_ligne_approvisionnement`, `date_reception`, `quantite_commandee`, `quantite_recue`, `prix_achat_unitaire`)
8. **`LOT`** (`#id_lot`, `numero_lot`, `date_expiration`, `quantite_initiale`, `quantite_restante`)
9. **`VENTE`** (`#id_vente`, `date_vente`, `montant_total_vente`, `mode_paiement_vente`, `statut_vente`)
10. **`PAIEMENT_CLIENT`** (`#id_paiement`, `montant_paiement`, `mode_paiement_reglement`, `date_paiement`)
11. **`AUDIT_LOG`** (`#id_audit`, `action`, `entite`, `id_entite`, `details`, `date_action`)

---

### 4.2. Liste des Associations et Justification des Cardinalités

| Association | Entité 1 (Cardinalité) | Entité 2 (Cardinalité) | Propriétés portées | Justification métier des cardinalités |
|---|---|---|---|---|
| **`EFFECTUER_VENTE`** | `UTILISATEUR` `(0,n)` | `VENTE` `(1,1)` | *Aucune* | Un utilisateur peut enregistrer 0 à n ventes (un `ADMIN` peut ne jamais vendre) ; une vente est obligatoirement effectuée par 1 et 1 seul vendeur. |
| **`CONCERNER_VENTE`** | `CLIENT` `(0,n)` | `VENTE` `(0,1)` | *Aucune* | Un client enregistré peut effectuer 0 à n achats ; une vente concerne 0 client (vente comptoir anonyme) ou 1 seul client identifié (obligatoire si paiement `CREDIT`). |
| **`CONTENIR`** *(donne `ligne_vente`)* | `VENTE` `(1,n)` | `LOT` `(0,n)` | `quantite_vendue`, `prix_unitaire_vente`, `sous_total` | Une vente valide contient au moins 1 lot prélevé (une vente vide est interdite par `VenteService`) ; un lot peut être prélevé dans 0 à n ventes distinctes (selon l'ordre FEFO). |
| **`EFFECTUER_PAIEMENT`** | `CLIENT` `(0,n)` | `PAIEMENT_CLIENT` `(1,1)` | *Aucune* | Un client peut effectuer 0 à n règlements de dette ; un règlement appartient à 1 et 1 seul client. |
| **`ENCAISSER`** | `UTILISATEUR` `(0,n)` | `PAIEMENT_CLIENT` `(1,1)` | *Aucune* | Un utilisateur peut encaisser 0 à n règlements ; un règlement est obligatoirement encaissé par 1 et 1 seul utilisateur. |
| **`FOURNIR`** | `FOURNISSEUR` `(0,n)` | `APPROVISIONNEMENT` `(1,1)` | *Aucune* | Un fournisseur peut recevoir 0 à n commandes d'approvisionnement ; une commande est adressée à 1 et 1 seul fournisseur. |
| **`INITIER_APPRO`** | `UTILISATEUR` `(0,n)` | `APPROVISIONNEMENT` `(1,1)` | *Aucune* | Un utilisateur peut initier 0 à n commandes d'approvisionnement ; chaque commande est créée par 1 et 1 seul utilisateur. |
| **`COMPOSER`** | `APPROVISIONNEMENT` `(1,n)` | `LIGNE_APPROVISIONNEMENT` `(1,1)` | *Aucune* | Une commande comporte au moins 1 ligne de médicament (`creerCommande` interdit les commandes vides) ; une ligne appartient à 1 et 1 seule commande (`ON DELETE CASCADE`). |
| **`REFERENCER`** | `MEDICAMENT` `(0,n)` | `LIGNE_APPROVISIONNEMENT` `(1,1)` | *Aucune* | Un médicament peut figurer dans 0 à n lignes d'approvisionnement ; une ligne d'approvisionnement porte sur 1 et 1 seul médicament. |
| **`GENERER_LOT`** | `LIGNE_APPROVISIONNEMENT` `(0,n)` | `LOT` `(1,1)` | *Aucune* | Une ligne d'approvisionnement génère 0 lot tant qu'elle est `En attente`, `Annulé` ou non reçue (`quantite_recue = 0`), et 1 ou plusieurs lots distincts à la réception (`UNIQUE(id_ligne_approvisionnement, numero_lot)`) ; un lot provient d'1 et 1 seule ligne d'approvisionnement. |
| **`TRACER`** | `UTILISATEUR` `(0,n)` | `AUDIT_LOG` `(0,1)` | *Aucune* | Un utilisateur génère 0 à n journaux d'audit ; une trace d'audit référence 0 ou 1 utilisateur (`NULL` en cas d'échec de connexion sur login inconnu ou suppression via `ON DELETE SET NULL`). |

---

### 4.3. Diagramme Conceptuel des Données (Mermaid `erDiagram`)

> *Note de représentation :* La syntaxe Mermaid `erDiagram` utilisant la notation *Crow's Foot*, l'association porteuse de données `CONTENIR` (entre `VENTE (1,n)` et `LOT (0,n)`) est représentée par le nœud associatif `CONTENIR_ligne_vente` contenant ses propriétés (`quantite_vendue`, `prix_unitaire_vente`, `sous_total`).

```mermaid
erDiagram
    UTILISATEUR {
        int id_utilisateur PK
        varchar nom_utilisateur
        varchar prenom_utilisateur
        varchar login UK
        varchar mot_de_passe_hash
        enum role
        enum statut_utilisateur
        datetime date_creation
    }

    PARAMETRES_SOCIETE {
        int id_param PK
        varchar nom_pharmacie
        varchar ice_societe
        varchar identifiant_fiscal
        varchar rc
        varchar patente
        varchar telephone_societe
        varchar email_societe
        varchar adresse_societe
        varchar ville_societe
        varchar message_ticket
        varchar theme_app
    }

    FOURNISSEUR {
        int id_fournisseur PK
        varchar ice_fournisseur
        varchar raison_sociale
        varchar nom_commercial_fournisseur
        varchar telephone_fournisseur
        varchar email_fournisseur
        varchar adresse_fournisseur
        varchar ville_fournisseur
        varchar nom_contact
        enum statut_fournisseur
    }

    MEDICAMENT {
        int id_medicament PK
        varchar nom_commercial_med
        varchar dci
        varchar dosage
        varchar forme_pharmaceutique
        varchar conditionnement
        varchar laboratoire
        varchar type_medicament
        varchar conditions_conservation
        varchar categorie
        decimal prix_vente_public
        int seuil_minimal
        enum statut_medicament
        int quantite_disponible
        boolean ordonnance_requise
    }

    CLIENT {
        int id_client PK
        varchar nom_client
        varchar prenom_client
        varchar telephone_client
        varchar email_client
        varchar adresse_client
        date date_inscription
        decimal credit
        decimal plafond_credit
        enum statut_client
    }

    APPROVISIONNEMENT {
        int id_approvisionnement PK
        datetime date_approvisionnement
        decimal montant_total_appro
        enum statut_appro
    }

    LIGNE_APPROVISIONNEMENT {
        int id_ligne_approvisionnement PK
        date date_reception
        int quantite_commandee
        int quantite_recue
        decimal prix_achat_unitaire
    }

    LOT {
        int id_lot PK
        varchar numero_lot
        date date_expiration
        int quantite_initiale
        int quantite_restante
    }

    VENTE {
        int id_vente PK
        datetime date_vente
        decimal montant_total_vente
        enum mode_paiement_vente
        enum statut_vente
    }

    CONTENIR_ligne_vente {
        int quantite_vendue
        decimal prix_unitaire_vente
        decimal sous_total
    }

    PAIEMENT_CLIENT {
        int id_paiement PK
        decimal montant_paiement
        enum mode_paiement_reglement
        datetime date_paiement
    }

    AUDIT_LOG {
        int id_audit PK
        varchar action
        varchar entite
        int id_entite
        text details
        datetime date_action
    }

    UTILISATEUR ||--o{ VENTE : "EFFECTUER_VENTE (0,n - 1,1)"
    CLIENT |o--o{ VENTE : "CONCERNER_VENTE (0,n - 0,1)"
    VENTE ||--|{ CONTENIR_ligne_vente : "CONTENIR (1,n)"
    LOT ||--o{ CONTENIR_ligne_vente : "CONTENIR (0,n)"
    CLIENT ||--o{ PAIEMENT_CLIENT : "EFFECTUER_PAIEMENT (0,n - 1,1)"
    UTILISATEUR ||--o{ PAIEMENT_CLIENT : "ENCAISSER (0,n - 1,1)"
    FOURNISSEUR ||--o{ APPROVISIONNEMENT : "FOURNIR (0,n - 1,1)"
    UTILISATEUR ||--o{ APPROVISIONNEMENT : "INITIER_APPRO (0,n - 1,1)"
    APPROVISIONNEMENT ||--|{ LIGNE_APPROVISIONNEMENT : "COMPOSER (1,n - 1,1)"
    MEDICAMENT ||--o{ LIGNE_APPROVISIONNEMENT : "REFERENCER (0,n - 1,1)"
    LIGNE_APPROVISIONNEMENT ||--o{ LOT : "GENERER_LOT (0,n - 1,1)"
    UTILISATEUR |o--o{ AUDIT_LOG : "TRACER (0,n - 0,1)"
```

---

## 5. Modèle Logique des Données (MLD) Relationnel

### 5.1. Règles de Passage du MCD au MLD

1. **Transformation des entités :** Chaque entité du MCD devient une table relationnelle ; son identifiant devient sa clé primaire (`PK`) et ses attributs deviennent ses colonnes.
2. **Associations de type `(1,1) - (0,n)` ou `(1,1) - (1,n)` (migration de clé étrangère obligatoire `NOT NULL`) :**
   - `EFFECTUER_VENTE` : `#id_utilisateur` migre dans `vente`.
   - `EFFECTUER_PAIEMENT` : `#id_client` migre dans `paiement_client`.
   - `ENCAISSER` : `#id_utilisateur` migre dans `paiement_client`.
   - `FOURNIR` : `#id_fournisseur` migre dans `approvisionnement`.
   - `INITIER_APPRO` : `#id_utilisateur` migre dans `approvisionnement`.
   - `COMPOSER` : `#id_approvisionnement` migre dans `ligne_approvisionnement` (`ON DELETE CASCADE`).
   - `REFERENCER` : `#id_medicament` migre dans `ligne_approvisionnement`.
   - `GENERER_LOT` : `#id_ligne_approvisionnement` migre dans `lot`.
3. **Associations de type `(0,1) - (0,n)` (migration de clé étrangère facultative `NULL`) :**
   - `CONCERNER_VENTE` : `#id_client` migre dans `vente` avec valeur autorisée `NULL` (pour les ventes comptoir anonymes).
   - `TRACER` : `#id_utilisateur` migre dans `audit_log` avec valeur autorisée `NULL` (`ON DELETE SET NULL`).
4. **Association porteuse de type `(1,n) - (0,n)` :**
   - L'association `CONTENIR` entre `VENTE` et `LOT` devient la table de relation `ligne_vente` recevant les clés étrangères `#id_vente` (`ON DELETE CASCADE`) et `#id_lot`, ainsi que ses propriétés propres (`quantite`, `prix_unitaire_vente`, `sous_total`). Conformément à l'implémentation MySQL/JDBC (`sql/schema.sql`), une clé primaire technique auto-incrémentée `id_ligne_vente` lui est attribuée pour faciliter le suivi ORM/DAO (`RETURN_GENERATED_KEYS`).
5. **Restitution des noms physiques SQL :** Les noms désambiguïsés dans le DD reprennent leurs noms exacts de `sql/schema.sql` au niveau relationnel (le préfixe/contexte de table levant toute polysémie).

---

### 5.2. Schéma Relationnel Normalisé (3NF) — Correspondance Exacte avec `sql/schema.sql`

Toutes les relations ci-dessous respectent la **3e Forme Normale (3NF)** : chaque attribut non-clé dépend pleinement et directement de la clé primaire, sans dépendance transitive entre attributs non-clés (les attributs calculés persistés `quantite_disponible`, `montant_total`, `sous_total`, `credit` sont des dénormalisations contrôlées gérées transactionnellement par la couche `service/`).

1. **`utilisateur`** (`<u>id_utilisateur</u>`, `nom`, `prenom`, `login`, `mot_de_passe_hash`, `role`, `statut`, `date_creation`)
   - *Contrainte :* `login` UNIQUE.
2. **`parametres_societe`** (`<u>id</u>`, `nom_pharmacie`, `ice`, `identifiant_fiscal`, `rc`, `patente`, `telephone`, `email`, `adresse`, `ville`, `message_ticket`, `theme_app`)
   - *Contrainte :* Singleton (`id = 1`).
3. **`fournisseur`** (`<u>id_fournisseur</u>`, `ice`, `raison_sociale`, `nom_commercial`, `telephone`, `email`, `adresse`, `ville`, `nom_contact`, `statut`)
4. **`medicament`** (`<u>id_medicament</u>`, `nom_commercial`, `dci`, `dosage`, `forme_pharmaceutique`, `conditionnement`, `laboratoire`, `type_medicament`, `conditions_conservation`, `categorie`, `prix_vente_public`, `seuil_minimal`, `statut`, `quantite_disponible`, `ordonnance_requise`)
5. **`client`** (`<u>id_client</u>`, `nom`, `prenom`, `telephone`, `email`, `adresse`, `date_inscription`, `credit`, `plafond_credit`, `statut`)
6. **`approvisionnement`** (`<u>id_approvisionnement</u>`, `#id_fournisseur`, `#id_utilisateur`, `date_approvisionnement`, `montant_total`, `statut`)
   - *Références :* `#id_fournisseur` -> `fournisseur(id_fournisseur)` ; `#id_utilisateur` -> `utilisateur(id_utilisateur)`.
7. **`ligne_approvisionnement`** (`<u>id_ligne_approvisionnement</u>`, `#id_approvisionnement`, `#id_medicament`, `date_reception`, `quantite_commandee`, `quantite_recue`, `prix_achat_unitaire`)
   - *Références :* `#id_approvisionnement` -> `approvisionnement(id_approvisionnement) ON DELETE CASCADE` ; `#id_medicament` -> `medicament(id_medicament)`.
8. **`lot`** (`<u>id_lot</u>`, `#id_ligne_approvisionnement`, `numero_lot`, `date_expiration`, `quantite_initiale`, `quantite_restante`)
   - *Références :* `#id_ligne_approvisionnement` -> `ligne_approvisionnement(id_ligne_approvisionnement)` ; `UNIQUE (id_ligne_approvisionnement, numero_lot)`.
9. **`vente`** (`<u>id_vente</u>`, `#id_utilisateur`, `#id_client`, `date_vente`, `montant_total`, `mode_paiement`, `statut`)
   - *Références :* `#id_utilisateur` -> `utilisateur(id_utilisateur)` ; `#id_client` -> `client(id_client)` *(nullable)*.
10. **`ligne_vente`** (`<u>id_ligne_vente</u>`, `#id_vente`, `#id_lot`, `quantite`, `prix_unitaire_vente`, `sous_total`)
    - *Références :* `#id_vente` -> `vente(id_vente) ON DELETE CASCADE` ; `#id_lot` -> `lot(id_lot)`.
11. **`paiement_client`** (`<u>id_paiement</u>`, `#id_client`, `#id_utilisateur`, `montant`, `mode_paiement`, `date_paiement`)
    - *Références :* `#id_client` -> `client(id_client)` ; `#id_utilisateur` -> `utilisateur(id_utilisateur)`.
12. **`audit_log`** (`<u>id_audit</u>`, `#id_utilisateur`, `action`, `entite`, `id_entite`, `details`, `date_action`)
    - *Références :* `#id_utilisateur` -> `utilisateur(id_utilisateur) ON DELETE SET NULL` *(nullable)*.

**Bilan de conformité :** Les 12 tables du MLD correspondent exactement aux 12 tables de `sql/schema.sql`, et l'ensemble des 100 colonnes SQL (88 attributs propres du DD + 12 clés étrangères issues des associations) est couvert sans écart.

---

## 6. Modèle Conceptuel des Communications (MCC / Diagramme des Flux)

### 6.1. Tableau Récapitulatif des Flux par Processus Majeur

#### Processus 1 — Vente au comptoir (POS), Ordonnance & Annulation
| N° Flux | Émetteur | Récepteur | Données échangées | Support / Événement déclencheur |
|---|---|---|---|---|
| **F1** | `Client` | `Employé / Pharmacien` | Liste des médicaments demandés, quantités, éventuelle ordonnance médicale, identité client (si crédit ou facture nominative) | Demande verbale + ordonnance papier au comptoir |
| **F2** | `Employé / Pharmacien` | `Système E-PHARMACIE` | Articles sélectionnés, quantités, prix unitaire (si `PHARMACIEN`/`ADMIN`), confirmation contrôle ordonnance, mode de paiement (`ESPECES`/`CARTE`/`CREDIT`), `#id_client` | Saisie interactive dans l'écran POS (`VentePanel`) |
| **F3** | `Système E-PHARMACIE` | `Employé / Pharmacien` | Alerte ordonnance requise, résultat contrôle stock FEFO, contrôle plafond crédit, confirmation de validation (`id_vente`, `montant_total`) | Boîte de dialogue modale & message de confirmation |
| **F4** | `Client` | `Employé / Pharmacien` | Règlement comptant (`ESPECES` / `CARTE`) ou engagement de dette (`CREDIT`) | Encaissement en caisse |
| **F5** | `Système E-PHARMACIE` | `Client` | Ticket de caisse 80 mm (`VNT-XXXX`) et/ou Facture officielle A4 (`FAC-AAAA-XXXX`) avec mentions légales et montant en lettres | Impression papier / Aperçu (`TicketPrintable`, `FacturePrintable`) |
| **F6** | `Pharmacien / Admin` | `Système E-PHARMACIE` | Demande d'annulation (`id_vente`, `motif`) -> déclenche restitution des lots, mise à jour crédit client et journalisation | Action « Annuler la Vente » (`VenteService.annulerVente`) |

#### Processus 2 — Approvisionnement Fournisseur & Réception des Lots
| N° Flux | Émetteur | Récepteur | Données échangées | Support / Événement déclencheur |
|---|---|---|---|---|
| **F7** | `Pharmacien / Admin / Employé` | `Système E-PHARMACIE` | Sélection du fournisseur (`#id_fournisseur`), médicaments, quantités commandées, prix d'achat unitaires | Saisie formulaire Étape 1 (`ApprovisionnementPanel`) |
| **F8** | `Système E-PHARMACIE` | `Fournisseur` | Bon de Commande A4 (`BC-AAAA-XXXX`) : liste articles, quantités commandées, montant estimé, coordonnées pharmacie | Impression / envoi du document (`BonCommandePrintable`) |
| **F9** | `Fournisseur` | `Pharmacien / Employé` | Livraison physique des colis de médicaments + bordereau de livraison (quantités livrées, `numero_lot`, `date_expiration`) | Réception physique à l'officine |
| **F10** | `Pharmacien / Employé` | `Système E-PHARMACIE` | Quantités reçues (`quantite_recue`), prix d'achat ajustés, `numero_lot`, `date_expiration` par ligne | Formulaire modal Étape 2 (« Réceptionner la livraison ») |
| **F11** | `Système E-PHARMACIE` | `Pharmacien / Employé` | Statut final (`Reçu` ou `Partiellement reçu`), confirmation création des lots FEFO et mise à jour des stocks médicaments | Retour transactionnel (`validerReception`) |

#### Processus 3 — Règlement de Crédit Client
| N° Flux | Émetteur | Récepteur | Données échangées | Support / Événement déclencheur |
|---|---|---|---|---|
| **F12** | `Client` | `Employé / Pharmacien` | Demande de remboursement + somme versée (`ESPECES`, `CARTE` ou `VIREMENT`) | Présentation du client pour solder tout ou partie de son crédit |
| **F13** | `Employé / Pharmacien` | `Système E-PHARMACIE` | `#id_client`, `montant` réglé, `mode_paiement` | Dialogue « Enregistrer un Règlement de Crédit » (`ClientPanel`) |
| **F14** | `Système E-PHARMACIE` | `Employé / Pharmacien` | Nouveau solde `client.credit` recalculé et confirmation d'enregistrement (`paiement_client`) | Validation transactionnelle (`ClientService.enregistrerReglement`) |

#### Processus 4 — Administration, Sécurité & Audit
| N° Flux | Émetteur | Récepteur | Données échangées | Support / Événement déclencheur |
|---|---|---|---|---|
| **F15** | `Employé / Pharmacien / Admin` | `Système E-PHARMACIE` | `login`, mot de passe en clair | Écran d'authentification (`LoginFrame`) |
| **F16** | `Système E-PHARMACIE` | `Utilisateur connecté` | Session ouverte selon rôle RBAC ou message de refus / verrouillage 60 s après 5 échecs | Résultat `AuthService.authentifier` |
| **F17** | `Admin` | `Système E-PHARMACIE` | Création/modification/désactivation de comptes (`utilisateur`), réinitialisation mot de passe, paramètres légaux/fiscaux et thème (`parametres_societe`) | Panneaux `UtilisateurPanel` et `ParametresPanel` |
| **F18** | `Système E-PHARMACIE` | `Base Audit (audit_log)` | Enregistrement horodaté (`id_utilisateur`, `action`, `entite`, `id_entite`, `details`) pour toute opération métier ou de sécurité | Automatique dans `AuthService`, `VenteService`, `ApprovisionnementService`, `ClientService`, `MedicamentService`, `UtilisateurService`, `ParametresService` |

---

### 6.2. Diagramme de Flux (Mermaid `flowchart`)

```mermaid
flowchart LR
    Client["Client (Comptoir / Enregistré)"]
    Fournisseur["Fournisseur"]
    Vendeur["Employé / Pharmacien"]
    Admin["Administrateur"]
    SI["Système d'Information E-PHARMACIE"]

    Client -->|"F1 : Demande médicaments + Ordonnance"| Vendeur
    Client -->|"F4 : Paiement comptant ou crédit"| Vendeur
    Client -->|"F12 : Versement règlement dette"| Vendeur

    Vendeur -->|"F2 : Saisie panier POS + Contrôle ordonnance"| SI
    SI -->|"F3 : Validation FEFO / Plafond crédit"| Vendeur
    SI -->|"F5 : Ticket 80mm / Facture A4"| Client
    Vendeur -->|"F6 : Annulation vente + Motif (Pharmacien/Admin)"| SI

    Vendeur -->|"F7 : Commande fournisseur"| SI
    SI -->|"F8 : Bon de Commande A4 (BC)"| Fournisseur
    Fournisseur -->|"F9 : Livraison colis + Lots + Dates exp."| Vendeur
    Vendeur -->|"F10 : Saisie réception & lots"| SI
    SI -->|"F11 : MAJ Stock FEFO & Statut appro"| Vendeur

    Vendeur -->|"F13 : Saisie règlement crédit"| SI
    SI -->|"F14 : Nouveau solde crédit"| Vendeur

    Vendeur -->|"F15 : Identifiants connexion"| SI
    Admin -->|"F15 : Identifiants connexion"| SI
    SI -->|"F16 : Ouverture session RBAC / Verrouillage"| Vendeur
    SI -->|"F16 : Ouverture session ADMIN"| Admin
    Admin -->|"F17 : Gestion comptes RBAC & Paramètres société"| SI
    SI -->|"F18 : Journalisation continue audit_log"| SI
```

---

## 7. Modèle Organisationnel des Traitements (MOT)

### 7.1. Processus 1 : Vente au Comptoir (POS), Ordonnance & Annulation

#### Tableau MOT — Vente POS & Annulation
| Période / Enchaînement | Événement déclencheur | Opération / Traitement | Règles d'émission & Résultat | Poste de travail / Acteur | Nature |
|---|---|---|---|---|---|
| **T1** (À la demande client) | Arrivée du client au comptoir avec demande et éventuelle ordonnance | Accueil du client, sélection du client (ou `-- Vente comptoir --`) et recherche des médicaments | Si `ordonnance_requise = TRUE` : contrôle visuel de l'ordonnance papier et confirmation modale obligatoire ; `EMPLOYE` a le prix bloqué sur `prix_vente_public` | Comptoir / `Employé` ou `Pharmacien` | **I** |
| **T2** (Validation panier) | Clic sur « Valider la Vente » | Préparation des lignes selon stratégie **FEFO** (`StockService.decrementerStock`) | Si stock insuffisant -> exception et blocage ; sinon répartition sur les lots les plus proches de la péremption (non expirés) | Système / `E-PHARMACIE` | **A** |
| **T3** (Transaction SQL) | Lignes FEFO constituées | Contrôle solvabilité (`CREDIT`), verrouillage `FOR UPDATE`, insertion `vente` + `ligne_vente`, décrément `lot`, recalcul `medicament`, trace `audit_log` | Si `CREDIT` et (`id_client` absent OU `INACTIF` OU `credit + total > plafond`) -> **Rollback** + alerte ; sinon **Commit** (`statut = 'VALIDEE'`) | Système / `E-PHARMACIE` | **A** |
| **T4** (Post-validation) | Vente validée avec succès | Choix d'impression justificatif et remise au client | Édition `TicketPrintable` (80 mm) ou `FacturePrintable` (A4) avec données `parametres_societe` et remise physique au client | Comptoir / `Employé` ou `Pharmacien` | **I / M** |
| **T5** (Exceptionnel — Retour / Erreur) | Demande d'annulation sur une vente `VALIDEE` | Vérification rôle (`ADMIN` ou `PHARMACIEN`), saisie motif, restitution `lot.quantite_restante`, recalcul stock médicament, ajustement `client.credit`, trace `audit_log` | Vente passe à `ANNULEE` ; si `EMPLOYE` -> action désactivée / refusée (`UnauthorizedException`) | Back-office / `Pharmacien` ou `Admin` (+ Système) | **I + A** |

#### Diagramme en couloirs (Swimlanes) — Vente POS
```mermaid
flowchart TD
    subgraph Client_Lane["Client (Externe)"]
        C1["Formule demande + présente ordonnance"]
        C2["Règle comptant ou crédit et reçoit Ticket / Facture"]
    end

    subgraph Vendeur_Lane["Employé / Pharmacien (Comptoir POS)"]
        V1["Sélectionne client et médicament"]
        V2["Vérifie ordonnance si requise et saisit quantité / mode paiement"]
        V3["Déclenche impression Ticket 80mm ou Facture A4"]
        V4["Annule vente VALIDEE avec motif (Pharmacien / Admin uniquement)"]
    end

    subgraph Systeme_Lane["Système E-PHARMACIE (Automatique)"]
        S1["Alloue les lots non expirés selon FEFO"]
        S2["Vérifie plafond crédit si mode CREDIT + Verrouille FOR UPDATE"]
        S3["Enregistre vente, ligne_vente, décrémente lots, recalcule stock et trace audit_log"]
        S4["Restitue lots, recalcule stock, déduit crédit client et trace ANNULATION_VENTE"]
    end

    C1 --> V1
    V1 --> V2
    V2 --> S1
    S1 --> S2
    S2 --> S3
    S3 --> V3
    V3 --> C2
    V4 --> S4
```

---

### 7.2. Processus 2 : Approvisionnement Fournisseur & Réception des Lots

#### Tableau MOT — Approvisionnement & Réception
| Période / Enchaînement | Événement déclencheur | Opération / Traitement | Règles d'émission & Résultat | Poste de travail / Acteur | Nature |
|---|---|---|---|---|---|
| **T1** (Besoin de réapprovisionnement) | Alerte stock faible (`quantite_disponible <= seuil_minimal`) ou besoin officinal | Saisie du bon de commande fournisseur (fournisseur actif, lignes médicaments, quantités, prix d'achat) | Calcul du `montant_total` estimé ; enregistrement `approvisionnement` (`En attente`) + `ligne_approvisionnement` (`quantite_recue = 0`) + trace `COMMANDE_CREEE` | Bureau gestion / `Pharmacien`, `Admin` ou `Employé` | **I + A** |
| **T2** (Transmission commande) | Commande enregistrée | Aperçu, impression et transmission du Bon de Commande A4 (`BC-AAAA-XXXX`) au fournisseur | Document envoyé au fournisseur ; commande reste `En attente` (annulable via `annulerCommande` tant qu'elle n'est pas réceptionnée) | Bureau gestion / `Pharmacien` ou `Employé` | **I / M** |
| **T3** (Livraison physique) | Réception des colis et du bon de livraison fournisseur | Contrôle physique des quantités livrées, des numéros de lot et des dates de péremption | Vérification conformité physique ; ouverture du dialogue de réception sur la commande `En attente` | Zone réception / `Pharmacien` ou `Employé` | **M** |
| **T4** (Validation informatique) | Saisie des quantités reçues, `numero_lot` et `date_expiration` (`> today`) | Exécution de `validerReception` dans une transaction atomique (`FOR UPDATE`) | Si `totalReçu = 0` ou `date_expiration <= today` -> rejet ; sinon insertion des lots (génération `LOT-YYYYMMDD-XXXX` si vide), recalcul `quantite_disponible` et statut médicament (`COMMERCIALISE`), MAJ statut (`Partiellement reçu` ou `Reçu`) et trace `LIVRAISON_VALIDEE` | Système / `E-PHARMACIE` | **I + A** |

#### Diagramme en couloirs (Swimlanes) — Approvisionnement & Réception
```mermaid
flowchart TD
    subgraph Gestionnaire_Lane["Pharmacien / Employé / Admin"]
        G1["Crée commande fournisseur (fournisseur actif + lignes)"]
        G2["Imprime et transmet Bon de Commande A4"]
        G3["Contrôle colis reçus, saisit quantités reçues, N° lots et dates expiration"]
    end

    subgraph Fournisseur_Lane["Fournisseur (Externe)"]
        F1["Reçoit Bon de Commande BC-AAAA-XXXX"]
        F2["Expédie médicaments avec lots et dates de péremption"]
    end

    subgraph Systeme_Appro["Système E-PHARMACIE (Automatique)"]
        SA1["Enregistre approvisionnement En attente + trace COMMANDE_CREEE"]
        SA2["Valide date_expiration > aujourd'hui et totalReçu > 0"]
        SA3["Crée lots FEFO, recalcule stocks & statuts médicaments, passe en Reçu / Partiellement reçu + audit_log"]
    end

    G1 --> SA1
    SA1 --> G2
    G2 --> F1
    F1 --> F2
    F2 --> G3
    G3 --> SA2
    SA2 --> SA3
```

---

### 7.3. Processus 3 : Règlement de Crédit Client

#### Tableau MOT — Règlement de Crédit Client
| Période / Enchaînement | Événement déclencheur | Opération / Traitement | Règles d'émission & Résultat | Poste de travail / Acteur | Nature |
|---|---|---|---|---|---|
| **T1** (Présentation du client) | Le client souhaite rembourser tout ou partie de son crédit | Sélection de la fiche client et ouverture du dialogue de règlement ; contrôle de l'existence d'une dette (`credit > 0`) | Si `credit == 0` -> message d'information ; sinon pré-remplissage du montant avec le solde dû | Comptoir / `Employé`, `Pharmacien` ou `Admin` | **I** |
| **T2** (Saisie et encaissement) | Versement effectif en `ESPECES`, `CARTE` ou `VIREMENT` | Saisie du montant réglé et du mode de paiement | Validation de saisie (`montant > 0`) et encaissement physique/TPE | Comptoir / `Employé`, `Pharmacien` ou `Admin` | **M + I** |
| **T3** (Mise à jour transactionnelle) | Confirmation de l'agent | Verrouillage client (`FOR UPDATE`), contrôle `montant <= credit`, décrémentation `client.credit`, insertion `paiement_client`, trace `REGLEMENT_CREDIT` | Si `montant > credit` -> **Rollback** + alerte ; sinon **Commit** et rafraîchissement du solde client | Système / `E-PHARMACIE` | **A** |

#### Diagramme en couloirs (Swimlanes) — Règlement Client
```mermaid
flowchart TD
    subgraph Client_Reg_Lane["Client (Externe)"]
        CR1["Se présente pour régler sa dette et remet le paiement"]
    end

    subgraph Agent_Lane["Employé / Pharmacien / Admin"]
        AG1["Sélectionne client et ouvre dialogue règlement"]
        AG2["Encaisse somme et saisit montant + mode (ESPECES / CARTE / VIREMENT)"]
    end

    subgraph Systeme_Reg_Lane["Système E-PHARMACIE (Automatique)"]
        SR1["Vérifie client.credit > 0 et verrouille fiche client FOR UPDATE"]
        SR2["Contrôle montant > 0 et montant <= credit"]
        SR3["Décrémente client.credit, insère paiement_client et trace REGLEMENT_CREDIT dans audit_log"]
    end

    CR1 --> AG1
    AG1 --> SR1
    SR1 --> AG2
    AG2 --> SR2
    SR2 --> SR3
```

---

### Synthèse de Vérification de Cohérence (100 %)

- **DD <-> MDF <-> MCD <-> MLD :** Les **88 propriétés non-clés / identifiants** du Dictionnaire des Données Épuré figurent intégralement dans la Matrice des Dépendances Fonctionnelles, la Couverture Minimale et les **11 entités + 1 association porteuse (`CONTENIR`)** du MCD.
- **MCD <-> `sql/schema.sql` :** La dérivation du MLD produit exactement les **12 tables** de [sql/schema.sql](sql/schema.sql) (`utilisateur`, `parametres_societe`, `fournisseur`, `medicament`, `client`, `approvisionnement`, `ligne_approvisionnement`, `lot`, `vente`, `ligne_vente`, `paiement_client`, `audit_log`) avec l'ensemble de leurs clés primaires, clés étrangères, contraintes d'unicité et contraintes d'intégrité référentielle.
- **RG <-> MCC <-> MOT :** Chaque règle métier implémentée dans `service/` (`VenteService`, `ApprovisionnementService`, `ClientService`, `StockService`, `AuthService`, `UtilisateurService`, `MedicamentService`, `ParametresService`) et `security/AccessControl` est reflétée dans les flux d'information et les traitements par poste.
