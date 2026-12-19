-- =============================================================================
-- UniShop v2 — script MySQL 8 (création de la base et données de démonstration)
-- Le schéma est inchangé par rapport à la v1 : une base existante reste compatible.
-- Seule nouveauté : la contrainte chk_commande_statut pour les nouvelles installations.
--
-- Utilisateur dédié recommandé (à exécuter avec un compte administrateur) :
--   CREATE USER IF NOT EXISTS 'unishop_user'@'localhost' IDENTIFIED BY 'CHANGE_ME';
--   GRANT SELECT, INSERT, UPDATE, DELETE ON unishop_db.* TO 'unishop_user'@'localhost';
-- =============================================================================
CREATE DATABASE IF NOT EXISTS unishop_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE unishop_db;

CREATE TABLE IF NOT EXISTS Produit (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  description TEXT,
  prix DECIMAL(10,2) NOT NULL,
  categorie VARCHAR(80) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  CONSTRAINT chk_produit_prix CHECK (prix >= 0),
  CONSTRAINT chk_produit_stock CHECK (stock >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS Client (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS Commande (
  id INT PRIMARY KEY AUTO_INCREMENT,
  client_id INT NOT NULL,
  date_commande TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
  montant_total DECIMAL(10,2) NOT NULL DEFAULT 0,
  CONSTRAINT chk_commande_statut CHECK (statut IN ('EN_ATTENTE','VALIDEE','EXPEDIEE','LIVREE','ANNULEE')),
  CONSTRAINT fk_commande_client FOREIGN KEY (client_id) REFERENCES Client(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS LigneCommande (
  commande_id INT NOT NULL,
  produit_id INT NOT NULL,
  quantite INT NOT NULL,
  prix_unitaire DECIMAL(10,2) NOT NULL,
  PRIMARY KEY (commande_id, produit_id),
  CONSTRAINT fk_ligne_commande FOREIGN KEY (commande_id) REFERENCES Commande(id),
  CONSTRAINT fk_ligne_produit FOREIGN KEY (produit_id) REFERENCES Produit(id),
  CONSTRAINT chk_ligne_quantite CHECK (quantite > 0)
) ENGINE=InnoDB;

INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Ordinateur portable', 'Ordinateur portable pour les études et le développement.', 1899.000, 'Informatique', 12
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Ordinateur portable');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Souris sans fil', 'Souris sans fil avec récepteur USB.', 49.900, 'Accessoires', 40
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Souris sans fil');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Clavier USB', 'Clavier USB AZERTY.', 69.000, 'Accessoires', 25
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Clavier USB');
INSERT INTO Produit (nom, description, prix, categorie, stock)
SELECT 'Casque audio', 'Casque audio filaire avec microphone.', 119.500, 'Audio', 18
WHERE NOT EXISTS (SELECT 1 FROM Produit WHERE nom = 'Casque audio');
