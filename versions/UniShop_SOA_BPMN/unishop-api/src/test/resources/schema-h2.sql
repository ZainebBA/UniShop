-- Schéma de test : identique à database/unishop_db.sql, sans CREATE DATABASE / USE / ENGINE
-- (exécuté par H2 en mode de compatibilité MySQL).
DROP ALL OBJECTS;

CREATE TABLE Produit (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  description TEXT,
  prix DECIMAL(10,2) NOT NULL,
  categorie VARCHAR(80) NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  CONSTRAINT chk_produit_prix CHECK (prix >= 0),
  CONSTRAINT chk_produit_stock CHECK (stock >= 0)
);

CREATE TABLE Client (
  id INT PRIMARY KEY AUTO_INCREMENT,
  nom VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL
);

CREATE TABLE Commande (
  id INT PRIMARY KEY AUTO_INCREMENT,
  client_id INT NOT NULL,
  date_commande TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  statut VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
  montant_total DECIMAL(10,2) NOT NULL DEFAULT 0,
  CONSTRAINT chk_commande_statut CHECK (statut IN ('EN_ATTENTE','VALIDEE','EXPEDIEE','LIVREE','ANNULEE')),
  CONSTRAINT fk_commande_client FOREIGN KEY (client_id) REFERENCES Client(id)
);

CREATE TABLE LigneCommande (
  commande_id INT NOT NULL,
  produit_id INT NOT NULL,
  quantite INT NOT NULL,
  prix_unitaire DECIMAL(10,2) NOT NULL,
  PRIMARY KEY (commande_id, produit_id),
  CONSTRAINT fk_ligne_commande FOREIGN KEY (commande_id) REFERENCES Commande(id),
  CONSTRAINT fk_ligne_produit FOREIGN KEY (produit_id) REFERENCES Produit(id),
  CONSTRAINT chk_ligne_quantite CHECK (quantite > 0)
);

-- Jeu de données identique au script MySQL (ids 1 à 4)
INSERT INTO Produit (nom, description, prix, categorie, stock) VALUES
  ('Ordinateur portable', 'Ordinateur portable pour les études et le développement.', 1899.000, 'Informatique', 12),
  ('Souris sans fil', 'Souris sans fil avec récepteur USB.', 49.900, 'Accessoires', 40),
  ('Clavier USB', 'Clavier USB AZERTY.', 69.000, 'Accessoires', 25),
  ('Casque audio', 'Casque audio filaire avec microphone.', 119.500, 'Audio', 18);
