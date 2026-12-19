package tn.unishop.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.annotation.WebInitParam;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Autorise l'appel de l'API depuis un front-end hébergé sur une autre origine (CORS)
 * et répond directement aux requêtes de pré-vérification OPTIONS.
 */
@WebFilter(filterName = "CorsFilter", urlPatterns = "/api/*",
        initParams = @WebInitParam(name = "allowedOrigin", value = "*"))
public class CorsFilter implements Filter {
    private String origineAutorisee = "*";

    @Override
    public void init(FilterConfig config) {
        String valeur = config.getInitParameter("allowedOrigin");
        if (valeur != null && !valeur.isBlank()) origineAutorisee = valeur;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        resp.setHeader("Access-Control-Allow-Origin", origineAutorisee);
        resp.setHeader("Access-Control-Allow-Methods", "GET, HEAD, POST, PUT, PATCH, DELETE, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
        resp.setHeader("Access-Control-Expose-Headers", "Location");
        resp.setHeader("Access-Control-Max-Age", "3600");
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }
        chain.doFilter(request, response);
    }
}
