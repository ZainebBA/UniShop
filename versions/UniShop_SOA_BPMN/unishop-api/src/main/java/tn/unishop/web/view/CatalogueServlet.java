package tn.unishop.web.view;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** GET /produits : catalogue complet. */
@WebServlet("/produits")
public class CatalogueServlet extends AbstractViewServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("produits", app().produitService().lister());
        req.setAttribute("categories", app().produitService().listerCategories());
        afficher("catalogue", req, resp);
    }
}
