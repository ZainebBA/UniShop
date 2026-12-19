package tn.unishop.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Cycle de vie d'une commande. Les transitions autorisées sont centralisées ici
 * au lieu d'être dispersées dans les Servlets.
 *
 * EN_ATTENTE → VALIDEE → EXPEDIEE → LIVREE
 *      └──────────┴──→ ANNULEE (le stock est alors restitué)
 */
public enum StatutCommande {
    EN_ATTENTE, VALIDEE, EXPEDIEE, LIVREE, ANNULEE;

    public Set<StatutCommande> suivantsAutorises() {
        return switch (this) {
            case EN_ATTENTE -> EnumSet.of(VALIDEE, ANNULEE);
            case VALIDEE -> EnumSet.of(EXPEDIEE, ANNULEE);
            case EXPEDIEE -> EnumSet.of(LIVREE);
            case LIVREE, ANNULEE -> EnumSet.noneOf(StatutCommande.class);
        };
    }

    public boolean peutPasserA(StatutCommande cible) {
        return cible != null && suivantsAutorises().contains(cible);
    }
}
