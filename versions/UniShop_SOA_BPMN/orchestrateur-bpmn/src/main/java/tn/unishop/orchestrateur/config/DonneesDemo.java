package tn.unishop.orchestrateur.config;

import org.camunda.bpm.engine.IdentityService;
import org.camunda.bpm.engine.identity.Group;
import org.camunda.bpm.engine.identity.User;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Crée le groupe « gestionnaires » (candidats de la tâche humaine « Valider la commande »)
 * et l'utilisateur gestionnaire / gestionnaire. L'administrateur demo est aussi ajouté au groupe.
 */
@Component
public class DonneesDemo implements ApplicationRunner {
    static final String GROUPE = "gestionnaires";
    private final IdentityService identite;

    public DonneesDemo(IdentityService identite) {
        this.identite = identite;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (identite.createGroupQuery().groupId(GROUPE).count() == 0) {
            Group groupe = identite.newGroup(GROUPE);
            groupe.setName("Gestionnaires des commandes");
            groupe.setType("WORKFLOW");
            identite.saveGroup(groupe);
        }
        if (identite.createUserQuery().userId("gestionnaire").count() == 0) {
            User u = identite.newUser("gestionnaire");
            u.setFirstName("Gestionnaire");
            u.setLastName("UniShop");
            u.setPassword("gestionnaire");
            u.setEmail("gestionnaire@unishop.tn");
            identite.saveUser(u);
            identite.createMembership("gestionnaire", GROUPE);
        }
        if (identite.createUserQuery().userId("demo").memberOfGroup(GROUPE).count() == 0
                && identite.createUserQuery().userId("demo").count() == 1) {
            identite.createMembership("demo", GROUPE);
        }
    }
}
