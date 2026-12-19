package tn.unishop.web.view;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.unishop.config.AppContext;

import java.io.IOException;
import java.util.OptionalInt;

/** Socle des contrôleurs de pages JSP : accès aux services, rendu des vues, lecture des paramètres. */
public abstract class AbstractViewServlet extends HttpServlet {
    private static final String VUES = "/WEB-INF/views/";

    protected AppContext app() {
        return AppContext.from(getServletContext());
    }

    protected void afficher(String vue, HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher(VUES + vue + ".jsp").forward(req, resp);
    }

    /** Paramètre entier strictement positif, vide si absent ou invalide. */
    protected static OptionalInt entierPositif(HttpServletRequest req, String nom) {
        try {
            int valeur = Integer.parseInt(req.getParameter(nom));
            return valeur > 0 ? OptionalInt.of(valeur) : OptionalInt.empty();
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    protected static Integer entierOuNull(HttpServletRequest req, String nom) {
        try {
            return Integer.valueOf(req.getParameter(nom));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
