package tn.unishop.web.view;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.dto.CommandeRequest;
import tn.unishop.exception.BusinessRuleException;
import tn.unishop.exception.ResourceNotFoundException;
import tn.unishop.exception.ValidationException;
import tn.unishop.model.Commande;

import java.io.IOException;
import java.util.OptionalInt;

/**
 * GET  /commande?id=... : formulaire de commande.
 * POST /commande        : soumission. Le contrôleur ne fait plus que traduire le formulaire
 * en CommandeRequest et choisir la vue ; toutes les règles sont dans CommandeService.
 */
@WebServlet("/commande")
public class CommandeServlet extends AbstractViewServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        OptionalInt id = entierPositif(req, "id");
        if (id.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Identifiant invalide.");
            return;
        }
        try {
            req.setAttribute("produit", app().produitService().obtenir(id.getAsInt()));
            afficher("commande", req, resp);
        } catch (ResourceNotFoundException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        OptionalInt produitId = entierPositif(req, "produitId");
        if (produitId.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Identifiant de produit invalide.");
            return;
        }
        CommandeRequest demande = CommandeRequest.unProduit(
                req.getParameter("nom"), req.getParameter("email"),
                produitId.getAsInt(), entierOuNull(req, "quantite"));
        try {
            Commande commande = app().commandeService().passerCommande(demande);
            req.setAttribute("commande", commande);
            afficher("confirmation", req, resp);
        } catch (ValidationException e) {
            reafficherFormulaire(req, resp, produitId.getAsInt(), e.getErreurs().values().iterator().next());
        } catch (BusinessRuleException e) {
            reafficherFormulaire(req, resp, produitId.getAsInt(), e.getMessage());
        } catch (ResourceNotFoundException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }

    private void reafficherFormulaire(HttpServletRequest req, HttpServletResponse resp, int produitId, String erreur)
            throws ServletException, IOException {
        req.setAttribute("erreur", erreur);
        req.setAttribute("saisieNom", req.getParameter("nom"));
        req.setAttribute("saisieEmail", req.getParameter("email"));
        req.setAttribute("saisieQuantite", req.getParameter("quantite"));
        req.setAttribute("produit", app().produitService().obtenir(produitId));
        afficher("commande", req, resp);
    }
}
