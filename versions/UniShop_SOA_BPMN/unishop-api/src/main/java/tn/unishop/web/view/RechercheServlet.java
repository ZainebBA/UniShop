package tn.unishop.web.view;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /recherche?q=... : recherche par nom ou catégorie. */
@WebServlet("/recherche")
public class RechercheServlet extends AbstractViewServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String terme = req.getParameter("q") == null ? "" : req.getParameter("q").trim();
        req.setAttribute("terme", terme);
        req.setAttribute("produits", app().produitService().rechercher(terme));
        afficher("recherche", req, resp);
    }
}
