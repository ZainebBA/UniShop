package tn.unishop.web.view;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.exception.ResourceNotFoundException;

import java.io.IOException;
import java.util.OptionalInt;

/** GET /produit?id=... : fiche produit. */
@WebServlet("/produit")
public class DetailProduitServlet extends AbstractViewServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        OptionalInt id = entierPositif(req, "id");
        if (id.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Identifiant invalide.");
            return;
        }
        try {
            req.setAttribute("produit", app().produitService().obtenir(id.getAsInt()));
            afficher("detailProduit", req, resp);
        } catch (ResourceNotFoundException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }
}
