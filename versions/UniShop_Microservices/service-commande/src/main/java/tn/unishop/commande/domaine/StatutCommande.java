package tn.unishop.commande.domaine;

import java.util.EnumSet;
import java.util.Set;

/** Cycle de vie (repris du monolithe) : EN_ATTENTE → VALIDEE → EXPEDIEE → LIVREE ; annulation avant expédition. */
public enum StatutCommande {
    EN_ATTENTE, VALIDEE, EXPEDIEE, LIVREE, ANNULEE;

    public Set<StatutCommande> suivants() {
        return switch (this) {
            case EN_ATTENTE -> EnumSet.of(VALIDEE, ANNULEE);
            case VALIDEE -> EnumSet.of(EXPEDIEE, ANNULEE);
            case EXPEDIEE -> EnumSet.of(LIVREE);
            case LIVREE, ANNULEE -> EnumSet.noneOf(StatutCommande.class);
        };
    }

    public boolean peutPasserA(StatutCommande cible) {
        return cible != null && suivants().contains(cible);
    }
}
